CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;

-- Message metadata (backward compatible: body stays NOT NULL with empty default)
ALTER TABLE public.messages ALTER COLUMN body SET DEFAULT '';
ALTER TABLE public.messages DROP CONSTRAINT IF EXISTS messages_body_check;
ALTER TABLE public.messages
  ADD CONSTRAINT messages_body_check CHECK (char_length(body) <= 2000);

ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS message_type text NOT NULL DEFAULT 'TEXT';
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS media_bucket text;
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS media_path text;
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS media_mime text;
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS media_size_bytes bigint;
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS media_duration_ms integer;
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS view_limit integer NOT NULL DEFAULT 0;
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS expires_at timestamptz;
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS deleted_at timestamptz;
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS payload jsonb NOT NULL DEFAULT '{}'::jsonb;

ALTER TABLE public.messages DROP CONSTRAINT IF EXISTS messages_message_type_check;
ALTER TABLE public.messages ADD CONSTRAINT messages_message_type_check
  CHECK (message_type IN ('TEXT', 'PHOTO', 'VIDEO', 'STICKER', 'GIF'));

ALTER TABLE public.messages DROP CONSTRAINT IF EXISTS messages_view_limit_check;
ALTER TABLE public.messages ADD CONSTRAINT messages_view_limit_check
  CHECK (view_limit IN (0, 1, 2));

ALTER TABLE public.messages DROP CONSTRAINT IF EXISTS messages_media_path_check;
ALTER TABLE public.messages ADD CONSTRAINT messages_media_path_check
  CHECK (
    (media_path IS NULL AND media_bucket IS NULL)
    OR (
      media_bucket = 'message-media'
      AND media_path ~ ('^' || room_id::text || '/' || sender_id::text || '/[A-Za-z0-9._/-]+$')
    )
  );

CREATE INDEX IF NOT EXISTS messages_room_id_created_at_live_idx
  ON public.messages (room_id, created_at)
  WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS public.message_views (
  message_id uuid NOT NULL REFERENCES public.messages(id) ON DELETE CASCADE,
  viewer_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  view_count integer NOT NULL DEFAULT 0 CHECK (view_count BETWEEN 0 AND 2),
  first_viewed_at timestamptz NOT NULL DEFAULT now(),
  last_viewed_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT message_views_pkey PRIMARY KEY (message_id, viewer_id)
);

CREATE INDEX IF NOT EXISTS message_views_viewer_id_idx ON public.message_views (viewer_id);

ALTER TABLE public.message_views ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.message_views FROM anon, authenticated;
GRANT SELECT ON TABLE public.message_views TO authenticated;
GRANT ALL ON TABLE public.message_views TO service_role;

DROP POLICY IF EXISTS "Users can see their own message views" ON public.message_views;
CREATE POLICY "Users can see their own message views" ON public.message_views
  FOR SELECT TO authenticated USING (auth.uid() = viewer_id);

-- Tighten direct join: no joining DM rooms directly from client.
DROP POLICY IF EXISTS "Users can join rooms" ON public.room_members;
CREATE POLICY "Users can join public rooms" ON public.room_members
  FOR INSERT TO authenticated
  WITH CHECK (
    auth.uid() = user_id
    AND EXISTS (
      SELECT 1
      FROM public.rooms r
      JOIN public.communities c ON c.id = r.community_id
      WHERE r.id = room_id
        AND r.is_direct = false
        AND c.visibility = 'PUBLIC'
    )
  );

-- Messages: keep existing member-only policies; update select to hide expired/deleted.
DROP POLICY IF EXISTS "Members can read room messages" ON public.messages;
CREATE POLICY "Members can read room messages" ON public.messages
  FOR SELECT TO authenticated USING (
    deleted_at IS NULL
    AND (expires_at IS NULL OR expires_at > now())
    AND EXISTS (
      SELECT 1 FROM public.room_members rm
      WHERE rm.room_id = messages.room_id AND rm.user_id = auth.uid()
    )
  );

-- Allow client to delete own messages only through RPC? No: keep table grants minimal.
REVOKE INSERT, UPDATE, DELETE ON TABLE public.messages FROM authenticated;
GRANT SELECT ON TABLE public.messages TO authenticated;

-- Storage bucket for private message media.
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES (
  'message-media',
  'message-media',
  false,
  52428800,
  ARRAY['image/jpeg', 'image/png', 'image/webp', 'image/gif', 'video/mp4', 'video/quicktime']
)
ON CONFLICT (id) DO UPDATE SET
  public = EXCLUDED.public,
  file_size_limit = EXCLUDED.file_size_limit,
  allowed_mime_types = EXCLUDED.allowed_mime_types;

-- Storage RLS: path = room_id/sender_id/filename
DROP POLICY IF EXISTS "Members upload message media" ON storage.objects;
CREATE POLICY "Members upload message media" ON storage.objects
  FOR INSERT TO authenticated
  WITH CHECK (
    bucket_id = 'message-media'
    AND split_part(name, '/', 2) = auth.uid()::text
    AND EXISTS (
      SELECT 1 FROM public.room_members rm
      WHERE rm.room_id::text = split_part(name, '/', 1)
        AND rm.user_id = auth.uid()
    )
  );

DROP POLICY IF EXISTS "Members read message media" ON storage.objects;
CREATE POLICY "Members read message media" ON storage.objects
  FOR SELECT TO authenticated
  USING (
    bucket_id = 'message-media'
    AND EXISTS (
      SELECT 1
      FROM public.messages m
      JOIN public.room_members rm ON rm.room_id = m.room_id AND rm.user_id = auth.uid()
      WHERE m.media_bucket = 'message-media'
        AND m.media_path = name
        AND m.deleted_at IS NULL
        AND (m.expires_at IS NULL OR m.expires_at > now())
        AND (
          m.sender_id = auth.uid()
          OR m.view_limit = 0
          OR COALESCE((SELECT mv.view_count FROM public.message_views mv WHERE mv.message_id = m.id AND mv.viewer_id = auth.uid()), 0) < m.view_limit
        )
    )
  );

-- Helper: get current username/avatar once.
CREATE OR REPLACE FUNCTION public.current_profile_snapshot()
RETURNS TABLE(username text, avatar_url text)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT p.username, p.avatar_url
  FROM public.profiles p
  WHERE p.id = auth.uid()
  LIMIT 1;
$$;

CREATE OR REPLACE FUNCTION public.send_text_message(p_room_id uuid, p_body text)
RETURNS public.messages
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_body text := btrim(coalesce(p_body, ''));
  v_name text;
  v_avatar text;
  v_row public.messages;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  IF char_length(v_body) NOT BETWEEN 1 AND 2000 THEN RAISE EXCEPTION 'invalid_message_body'; END IF;
  IF NOT EXISTS (SELECT 1 FROM public.room_members rm WHERE rm.room_id = p_room_id AND rm.user_id = me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
  SELECT username, avatar_url INTO v_name, v_avatar FROM public.current_profile_snapshot();
  INSERT INTO public.messages (room_id, sender_id, sender_name, sender_avatar_url, body, message_type, view_limit)
  VALUES (p_room_id, me, coalesce(v_name, ''), v_avatar, v_body, 'TEXT', 0)
  RETURNING * INTO v_row;
  RETURN v_row;
END;
$$;

CREATE OR REPLACE FUNCTION public.send_media_message(
  p_room_id uuid,
  p_message_type text,
  p_body text DEFAULT '',
  p_media_path text DEFAULT NULL,
  p_media_mime text DEFAULT NULL,
  p_media_size_bytes bigint DEFAULT NULL,
  p_media_duration_ms integer DEFAULT NULL,
  p_view_limit integer DEFAULT 0,
  p_payload jsonb DEFAULT '{}'::jsonb
)
RETURNS public.messages
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_type text := upper(coalesce(p_message_type, ''));
  v_body text := coalesce(p_body, '');
  v_name text;
  v_avatar text;
  v_row public.messages;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  IF v_type NOT IN ('PHOTO', 'VIDEO', 'STICKER', 'GIF') THEN RAISE EXCEPTION 'invalid_message_type'; END IF;
  IF coalesce(p_view_limit, 0) NOT IN (0, 1, 2) THEN RAISE EXCEPTION 'invalid_view_limit'; END IF;
  IF char_length(v_body) > 2000 THEN RAISE EXCEPTION 'invalid_message_body'; END IF;
  IF NOT EXISTS (SELECT 1 FROM public.room_members rm WHERE rm.room_id = p_room_id AND rm.user_id = me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
  IF v_type IN ('PHOTO', 'VIDEO') THEN
    IF p_media_path IS NULL OR p_media_path !~ ('^' || p_room_id::text || '/' || me::text || '/[A-Za-z0-9._/-]+$') THEN
      RAISE EXCEPTION 'invalid_media_path';
    END IF;
  END IF;
  SELECT username, avatar_url INTO v_name, v_avatar FROM public.current_profile_snapshot();
  INSERT INTO public.messages (
    room_id, sender_id, sender_name, sender_avatar_url, body, message_type,
    media_bucket, media_path, media_mime, media_size_bytes, media_duration_ms, view_limit, payload
  ) VALUES (
    p_room_id, me, coalesce(v_name, ''), v_avatar, v_body, v_type,
    CASE WHEN p_media_path IS NULL THEN NULL ELSE 'message-media' END,
    p_media_path, p_media_mime, p_media_size_bytes, p_media_duration_ms, coalesce(p_view_limit, 0), coalesce(p_payload, '{}'::jsonb)
  )
  RETURNING * INTO v_row;
  RETURN v_row;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_room_messages(p_room_id uuid, p_limit integer DEFAULT 100)
RETURNS TABLE (
  id uuid,
  room_id uuid,
  sender_id uuid,
  sender_name text,
  sender_avatar_url text,
  body text,
  created_at timestamptz,
  message_type text,
  media_path text,
  media_mime text,
  media_duration_ms integer,
  view_limit integer,
  my_view_count integer
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  IF NOT EXISTS (SELECT 1 FROM public.room_members rm WHERE rm.room_id = p_room_id AND rm.user_id = me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
  RETURN QUERY
  SELECT m.id, m.room_id, m.sender_id, m.sender_name, m.sender_avatar_url, m.body, m.created_at,
         m.message_type, m.media_path, m.media_mime, m.media_duration_ms, m.view_limit,
         COALESCE(mv.view_count, 0) AS my_view_count
  FROM public.messages m
  LEFT JOIN public.message_views mv ON mv.message_id = m.id AND mv.viewer_id = me
  WHERE m.room_id = p_room_id
    AND m.deleted_at IS NULL
    AND (m.expires_at IS NULL OR m.expires_at > now())
    AND (
      m.sender_id = me
      OR m.view_limit = 0
      OR COALESCE(mv.view_count, 0) < m.view_limit
    )
  ORDER BY m.created_at ASC
  LIMIT GREATEST(1, LEAST(coalesce(p_limit, 100), 200));
END;
$$;

CREATE OR REPLACE FUNCTION public.consume_message_view(p_message_id uuid)
RETURNS TABLE (allowed boolean, remaining_views integer, view_count integer, media_path text)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_msg record;
  v_count integer;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  SELECT m.* INTO v_msg
  FROM public.messages m
  JOIN public.room_members rm ON rm.room_id = m.room_id AND rm.user_id = me
  WHERE m.id = p_message_id
    AND m.deleted_at IS NULL
    AND (m.expires_at IS NULL OR m.expires_at > now());
  IF NOT FOUND THEN
    RETURN QUERY SELECT false, 0, 0, NULL::text;
    RETURN;
  END IF;
  IF v_msg.sender_id = me OR v_msg.view_limit = 0 THEN
    RETURN QUERY SELECT true, NULL::integer, COALESCE((SELECT mv.view_count FROM public.message_views mv WHERE mv.message_id = v_msg.id AND mv.viewer_id = me), 0), v_msg.media_path;
    RETURN;
  END IF;
  INSERT INTO public.message_views (message_id, viewer_id, view_count)
  VALUES (v_msg.id, me, 1)
  ON CONFLICT (message_id, viewer_id) DO UPDATE
    SET view_count = CASE
      WHEN public.message_views.view_count < v_msg.view_limit THEN public.message_views.view_count + 1
      ELSE public.message_views.view_count
    END,
    last_viewed_at = now()
  RETURNING public.message_views.view_count INTO v_count;
  RETURN QUERY SELECT v_count <= v_msg.view_limit, GREATEST(v_msg.view_limit - v_count, 0), v_count, v_msg.media_path;
END;
$$;

REVOKE ALL ON FUNCTION public.current_profile_snapshot() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.send_text_message(uuid, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.send_media_message(uuid, text, text, text, text, bigint, integer, integer, jsonb) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_room_messages(uuid, integer) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.consume_message_view(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.send_text_message(uuid, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.send_media_message(uuid, text, text, text, text, bigint, integer, integer, jsonb) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_room_messages(uuid, integer) TO authenticated;
GRANT EXECUTE ON FUNCTION public.consume_message_view(uuid) TO authenticated;
GRANT ALL ON FUNCTION public.current_profile_snapshot() TO service_role;
GRANT ALL ON FUNCTION public.send_text_message(uuid, text) TO service_role;
GRANT ALL ON FUNCTION public.send_media_message(uuid, text, text, text, text, bigint, integer, integer, jsonb) TO service_role;
GRANT ALL ON FUNCTION public.get_room_messages(uuid, integer) TO service_role;
GRANT ALL ON FUNCTION public.consume_message_view(uuid) TO service_role;

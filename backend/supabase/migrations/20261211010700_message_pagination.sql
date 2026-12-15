-- Message history pagination: newest-first page RPC with a time cursor,
-- and the legacy room-messages RPC now returns the newest rows (ascending)
-- instead of the oldest. Same membership checks, filters and row shape.

CREATE INDEX IF NOT EXISTS messages_room_id_created_at_desc_idx
  ON public.messages (room_id, created_at DESC);

CREATE OR REPLACE FUNCTION public.get_room_messages_page(
  p_room_id uuid,
  p_before timestamptz DEFAULT NULL,
  p_limit integer DEFAULT 50
)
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
  my_view_count integer,
  payload jsonb,
  reply_to_message_id uuid,
  edited_at timestamptz,
  deleted_at timestamptz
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
  SELECT m.id, m.room_id, m.sender_id, m.sender_name, m.sender_avatar_url,
         CASE WHEN m.deleted_at IS NOT NULL THEN '' ELSE m.body END AS body,
         m.created_at, m.message_type,
         CASE WHEN m.deleted_at IS NOT NULL THEN NULL ELSE m.media_path END AS media_path,
         CASE WHEN m.deleted_at IS NOT NULL THEN NULL ELSE m.media_mime END AS media_mime,
         CASE WHEN m.deleted_at IS NOT NULL THEN NULL ELSE m.media_duration_ms END AS media_duration_ms,
         m.view_limit, COALESCE(mv.view_count, 0) AS my_view_count,
         CASE WHEN m.deleted_at IS NOT NULL THEN '{}'::jsonb ELSE m.payload END AS payload,
         m.reply_to_message_id, m.edited_at, m.deleted_at
  FROM public.messages m
  LEFT JOIN public.message_views mv ON mv.message_id = m.id AND mv.viewer_id = me
  WHERE m.room_id = p_room_id
    AND (p_before IS NULL OR m.created_at < p_before)
    AND (m.expires_at IS NULL OR m.expires_at > now())
    AND (
      m.sender_id = me
      OR m.view_limit = 0
      OR COALESCE(mv.view_count, 0) < m.view_limit
      OR m.deleted_at IS NOT NULL
    )
  ORDER BY m.created_at DESC
  LIMIT GREATEST(1, LEAST(coalesce(p_limit, 50), 200));
END;
$$;

DROP FUNCTION IF EXISTS public.get_room_messages(uuid, integer);
CREATE FUNCTION public.get_room_messages(p_room_id uuid, p_limit integer DEFAULT 100)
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
  my_view_count integer,
  payload jsonb,
  reply_to_message_id uuid,
  edited_at timestamptz,
  deleted_at timestamptz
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
  SELECT newest.id, newest.room_id, newest.sender_id, newest.sender_name, newest.sender_avatar_url,
         newest.body, newest.created_at, newest.message_type, newest.media_path, newest.media_mime,
         newest.media_duration_ms, newest.view_limit, newest.my_view_count, newest.payload,
         newest.reply_to_message_id, newest.edited_at, newest.deleted_at
  FROM (
    SELECT m.id, m.room_id, m.sender_id, m.sender_name, m.sender_avatar_url,
           CASE WHEN m.deleted_at IS NOT NULL THEN '' ELSE m.body END AS body,
           m.created_at, m.message_type,
           CASE WHEN m.deleted_at IS NOT NULL THEN NULL ELSE m.media_path END AS media_path,
           CASE WHEN m.deleted_at IS NOT NULL THEN NULL ELSE m.media_mime END AS media_mime,
           CASE WHEN m.deleted_at IS NOT NULL THEN NULL ELSE m.media_duration_ms END AS media_duration_ms,
           m.view_limit, COALESCE(mv.view_count, 0) AS my_view_count,
           CASE WHEN m.deleted_at IS NOT NULL THEN '{}'::jsonb ELSE m.payload END AS payload,
           m.reply_to_message_id, m.edited_at, m.deleted_at
    FROM public.messages m
    LEFT JOIN public.message_views mv ON mv.message_id = m.id AND mv.viewer_id = me
    WHERE m.room_id = p_room_id
      AND (m.expires_at IS NULL OR m.expires_at > now())
      AND (
        m.sender_id = me
        OR m.view_limit = 0
        OR COALESCE(mv.view_count, 0) < m.view_limit
        OR m.deleted_at IS NOT NULL
      )
    ORDER BY m.created_at DESC
    LIMIT GREATEST(1, LEAST(coalesce(p_limit, 100), 200))
  ) newest
  ORDER BY newest.created_at ASC;
END;
$$;

REVOKE ALL ON FUNCTION public.get_room_messages_page(uuid, timestamptz, integer) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_room_messages(uuid, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_room_messages_page(uuid, timestamptz, integer) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_room_messages(uuid, integer) TO authenticated;
GRANT ALL ON FUNCTION public.get_room_messages_page(uuid, timestamptz, integer) TO service_role;
GRANT ALL ON FUNCTION public.get_room_messages(uuid, integer) TO service_role;

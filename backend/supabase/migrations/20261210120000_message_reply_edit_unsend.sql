-- Fix chat room UX support: reply/edit/soft-unsend.
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS reply_to_message_id uuid REFERENCES public.messages(id) ON DELETE SET NULL;
ALTER TABLE public.messages ADD COLUMN IF NOT EXISTS edited_at timestamptz;

CREATE INDEX IF NOT EXISTS messages_reply_to_idx ON public.messages (reply_to_message_id) WHERE reply_to_message_id IS NOT NULL;

DROP FUNCTION IF EXISTS public.send_text_message(uuid, text);
CREATE OR REPLACE FUNCTION public.send_text_message(p_room_id uuid, p_body text, p_reply_to_message_id uuid DEFAULT NULL)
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
  v_reply_room uuid;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  IF char_length(v_body) NOT BETWEEN 1 AND 2000 THEN RAISE EXCEPTION 'invalid_message_body'; END IF;
  IF NOT EXISTS (SELECT 1 FROM public.room_members rm WHERE rm.room_id = p_room_id AND rm.user_id = me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
  IF p_reply_to_message_id IS NOT NULL THEN
    SELECT room_id INTO v_reply_room FROM public.messages WHERE id = p_reply_to_message_id AND deleted_at IS NULL;
    IF v_reply_room IS NULL OR v_reply_room <> p_room_id THEN RAISE EXCEPTION 'invalid_reply_target'; END IF;
  END IF;
  SELECT username, avatar_url INTO v_name, v_avatar FROM public.current_profile_snapshot();
  INSERT INTO public.messages (room_id, sender_id, sender_name, sender_avatar_url, body, message_type, view_limit, reply_to_message_id)
  VALUES (p_room_id, me, coalesce(v_name, ''), v_avatar, v_body, 'TEXT', 0, p_reply_to_message_id)
  RETURNING * INTO v_row;
  RETURN v_row;
END;
$$;

DROP FUNCTION IF EXISTS public.get_room_messages(uuid, integer);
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
    AND (m.expires_at IS NULL OR m.expires_at > now())
    AND (
      m.sender_id = me
      OR m.view_limit = 0
      OR COALESCE(mv.view_count, 0) < m.view_limit
      OR m.deleted_at IS NOT NULL
    )
  ORDER BY m.created_at ASC
  LIMIT GREATEST(1, LEAST(coalesce(p_limit, 100), 200));
END;
$$;

CREATE OR REPLACE FUNCTION public.edit_message(p_message_id uuid, p_body text)
RETURNS public.messages
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_body text := btrim(coalesce(p_body, ''));
  v_row public.messages;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  IF char_length(v_body) NOT BETWEEN 1 AND 2000 THEN RAISE EXCEPTION 'invalid_message_body'; END IF;
  UPDATE public.messages
  SET body = v_body, edited_at = now()
  WHERE id = p_message_id AND sender_id = me AND deleted_at IS NULL AND message_type = 'TEXT'
  RETURNING * INTO v_row;
  IF NOT FOUND THEN RAISE EXCEPTION 'cannot_edit_message'; END IF;
  RETURN v_row;
END;
$$;

CREATE OR REPLACE FUNCTION public.unsend_message(p_message_id uuid)
RETURNS public.messages
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_row public.messages;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  UPDATE public.messages
  SET body = '', media_path = NULL, media_mime = NULL, media_size_bytes = NULL, media_duration_ms = NULL, payload = '{}'::jsonb, deleted_at = now()
  WHERE id = p_message_id AND sender_id = me AND deleted_at IS NULL
  RETURNING * INTO v_row;
  IF NOT FOUND THEN RAISE EXCEPTION 'cannot_unsend_message'; END IF;
  RETURN v_row;
END;
$$;

REVOKE ALL ON FUNCTION public.send_text_message(uuid, text, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_room_messages(uuid, integer) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.edit_message(uuid, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.unsend_message(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.send_text_message(uuid, text, uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_room_messages(uuid, integer) TO authenticated;
GRANT EXECUTE ON FUNCTION public.edit_message(uuid, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.unsend_message(uuid) TO authenticated;
GRANT ALL ON FUNCTION public.send_text_message(uuid, text, uuid) TO service_role;
GRANT ALL ON FUNCTION public.get_room_messages(uuid, integer) TO service_role;
GRANT ALL ON FUNCTION public.edit_message(uuid, text) TO service_role;
GRANT ALL ON FUNCTION public.unsend_message(uuid) TO service_role;

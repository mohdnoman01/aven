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
  payload jsonb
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
         COALESCE(mv.view_count, 0) AS my_view_count,
         m.payload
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

REVOKE ALL ON FUNCTION public.get_room_messages(uuid, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_room_messages(uuid, integer) TO authenticated;
GRANT ALL ON FUNCTION public.get_room_messages(uuid, integer) TO service_role;

-- Fix ambiguous column in get_message_receipts: the OUT parameter user_id
-- clashed with the table column of the same name in the EXISTS check.
-- (Same fix applied to the original file for local fidelity; this migration
-- carries it to environments where 20261220000400 is already recorded.)

CREATE OR REPLACE FUNCTION public.get_message_receipts(p_message uuid)
RETURNS TABLE (
  user_id uuid,
  username text,
  display_name text,
  avatar_url text,
  seen_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_room uuid;
  v_sender uuid;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  SELECT room_id, sender_id INTO v_room, v_sender
  FROM public.messages WHERE id = p_message;
  IF v_room IS NULL THEN
    RETURN;
  END IF;
  IF NOT public.is_room_member(v_room, me) THEN
    RETURN;
  END IF;
  IF me <> v_sender AND NOT EXISTS (
    SELECT 1 FROM public.message_receipts AS mr
    WHERE mr.message_id = p_message AND mr.user_id = me
  ) THEN
    RETURN;
  END IF;

  RETURN QUERY
  SELECT
    mr.user_id,
    p.username::text,
    p.display_name::text,
    p.avatar_url,
    mr.seen_at
  FROM public.message_receipts AS mr
  JOIN public.profiles AS p ON p.id = mr.user_id
  WHERE mr.message_id = p_message
    AND (mr.user_id = me OR coalesce(p.show_seen, true))
    AND NOT public.is_blocked_between(me, mr.user_id)
  ORDER BY mr.seen_at ASC;
END;
$$;

REVOKE ALL ON FUNCTION public.get_message_receipts(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_message_receipts(uuid) TO authenticated;
GRANT ALL ON FUNCTION public.get_message_receipts(uuid) TO service_role;

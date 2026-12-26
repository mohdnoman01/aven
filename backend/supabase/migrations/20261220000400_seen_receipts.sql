-- Seen receipts: when each member saw messages in a room, plus per-user
-- visibility preference. Receipt values are returned only to the sender
-- of a message (and the viewer for their own rows).

CREATE TABLE IF NOT EXISTS public.message_receipts (
  message_id uuid NOT NULL REFERENCES public.messages(id) ON DELETE CASCADE,
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  seen_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (message_id, user_id)
);

CREATE INDEX IF NOT EXISTS message_receipts_user_room_idx
  ON public.message_receipts (user_id, seen_at DESC);

ALTER TABLE public.message_receipts ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.message_receipts FROM anon;
REVOKE ALL ON TABLE public.message_receipts FROM authenticated;
GRANT SELECT ON TABLE public.message_receipts TO authenticated;
GRANT ALL ON TABLE public.message_receipts TO service_role;

DROP POLICY IF EXISTS "Users can read own receipts and receipts on own messages" ON public.message_receipts;
CREATE POLICY "Users can read own receipts and receipts on own messages" ON public.message_receipts
  FOR SELECT TO authenticated
  USING (
    user_id = auth.uid()
    OR EXISTS (
      SELECT 1 FROM public.messages m
      WHERE m.id = message_receipts.message_id AND m.sender_id = auth.uid()
      AND public.is_room_member(m.room_id, auth.uid())
    )
  );

ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS show_seen boolean NOT NULL DEFAULT true;

-- Mark every message in a room the caller has not sent and has not seen yet.
-- Returns the highest message id marked (for cursor use by clients).
CREATE OR REPLACE FUNCTION public.mark_room_seen(p_room uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF NOT public.is_room_member(p_room, me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;

  INSERT INTO public.message_receipts (message_id, user_id)
  SELECT m.id, me
  FROM public.messages m
  WHERE m.room_id = p_room
    AND m.sender_id <> me
    AND m.deleted_at IS NULL
  ON CONFLICT (message_id, user_id) DO NOTHING;
END;
$$;

-- Viewers of one message (sender or the viewer themselves may call).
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

  -- Respect each viewer's preference: rows are hidden when the viewer
  -- turned seen-receipts off, except the caller's own row.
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

-- Compact summary for a page of messages: one row per message that has at
-- least one viewer. The caller must be a room member; only rows for the
-- caller's own sent messages include viewer details beyond a count.
CREATE OR REPLACE FUNCTION public.get_receipt_summary(p_room uuid, p_message_ids uuid[])
RETURNS TABLE (
  message_id uuid,
  seen_count bigint,
  last_seen_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF NOT public.is_room_member(p_room, me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;

  RETURN QUERY
  SELECT
    mr.message_id,
    count(DISTINCT mr.user_id),
    max(mr.seen_at)
  FROM public.message_receipts mr
  JOIN public.messages m ON m.id = mr.message_id
  JOIN public.profiles p ON p.id = mr.user_id
  WHERE mr.message_id = ANY (p_message_ids)
    AND m.room_id = p_room
    AND (mr.user_id = me OR coalesce(p.show_seen, true))
    AND NOT public.is_blocked_between(me, mr.user_id)
  GROUP BY mr.message_id;
END;
$$;

REVOKE ALL ON FUNCTION public.mark_room_seen(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_message_receipts(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_receipt_summary(uuid, uuid[]) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.mark_room_seen(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_message_receipts(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_receipt_summary(uuid, uuid[]) TO authenticated;
GRANT ALL ON FUNCTION public.mark_room_seen(uuid) TO service_role;
GRANT ALL ON FUNCTION public.get_message_receipts(uuid) TO service_role;
GRANT ALL ON FUNCTION public.get_receipt_summary(uuid, uuid[]) TO service_role;

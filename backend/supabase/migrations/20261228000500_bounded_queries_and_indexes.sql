-- TODO 4: server-side row caps + missing hot-path indexes.
-- Additive only: RPC bodies gain LIMIT clauses; no signature/column changes.

-- 1) get_blocked_users: cap at 500 (UI list is per-user, typically <100).
CREATE OR REPLACE FUNCTION public.get_blocked_users()
RETURNS TABLE (id uuid, username text, display_name text, avatar_url text)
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

  RETURN QUERY
  SELECT p.id, p.username, p.display_name, p.avatar_url
  FROM public.user_blocks ub
  JOIN public.profiles p ON p.id = ub.blocked_id
  WHERE ub.blocker_id = me
  ORDER BY ub.created_at DESC
  LIMIT 500;
END;
$$;

REVOKE ALL ON FUNCTION public.get_blocked_users() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_blocked_users() TO authenticated;
GRANT ALL ON FUNCTION public.get_blocked_users() TO service_role;

-- 2) list_interest_catalog: cap at 500 rows (admin-seeded catalog).
CREATE OR REPLACE FUNCTION public.list_interest_catalog()
RETURNS TABLE (
  category_id text,
  category_label text,
  category_sort int,
  interest_id text,
  interest_label text
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
BEGIN
  IF auth.uid() IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  RETURN QUERY
  SELECT c.id, c.label, c.sort_order, i.id, i.label
  FROM public.interest_categories c
  JOIN public.interests i ON i.category_id = c.id AND i.is_active
  ORDER BY c.sort_order, i.label
  LIMIT 500;
END;
$$;

REVOKE ALL ON FUNCTION public.list_interest_catalog() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.list_interest_catalog() TO authenticated;
GRANT ALL ON FUNCTION public.list_interest_catalog() TO service_role;

-- 3) get_message_receipts: cap at 500 viewers (seen-by sheet).
CREATE OR REPLACE FUNCTION public.get_message_receipts(p_message uuid)
RETURNS TABLE (user_id uuid, username text, display_name text, avatar_url text, seen_at timestamptz)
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
  ORDER BY mr.seen_at ASC
  LIMIT 500;
END;
$$;

REVOKE ALL ON FUNCTION public.get_message_receipts(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_message_receipts(uuid) TO authenticated;
GRANT ALL ON FUNCTION public.get_message_receipts(uuid) TO service_role;

-- 4) Indexes for directional friendship scans + community member status.
CREATE INDEX IF NOT EXISTS friendships_user_status_created_idx
  ON public.friendships (user_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS friendships_friend_status_created_idx
  ON public.friendships (friend_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS community_members_user_status_idx
  ON public.community_members (user_id, status);

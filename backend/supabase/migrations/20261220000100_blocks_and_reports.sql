-- Blocking and reporting: user_blocks + reports tables, block/unblock and
-- report RPCs, and server-side enforcement so blocked pairs cannot create
-- friendships, follows, direct rooms or new direct messages. Additive.

CREATE TABLE IF NOT EXISTS public.user_blocks (
  blocker_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  blocked_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT user_blocks_pkey PRIMARY KEY (blocker_id, blocked_id),
  CONSTRAINT user_blocks_no_self CHECK (blocker_id <> blocked_id)
);

CREATE INDEX IF NOT EXISTS user_blocks_blocked_id_idx ON public.user_blocks (blocked_id);
CREATE INDEX IF NOT EXISTS user_blocks_blocker_created_idx ON public.user_blocks (blocker_id, created_at DESC);

ALTER TABLE public.user_blocks ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.user_blocks FROM anon;
REVOKE ALL ON TABLE public.user_blocks FROM authenticated;
GRANT SELECT ON TABLE public.user_blocks TO authenticated;
GRANT ALL ON TABLE public.user_blocks TO service_role;

DROP POLICY IF EXISTS "Users can read their own blocks" ON public.user_blocks;
CREATE POLICY "Users can read their own blocks" ON public.user_blocks
  FOR SELECT TO authenticated
  USING (blocker_id = auth.uid());

CREATE OR REPLACE FUNCTION public.is_blocked_between(a uuid, b uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.user_blocks ub
    WHERE (ub.blocker_id = a AND ub.blocked_id = b)
       OR (ub.blocker_id = b AND ub.blocked_id = a)
  );
$$;

REVOKE ALL ON FUNCTION public.is_blocked_between(uuid, uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_blocked_between(uuid, uuid) TO authenticated;

-- Carry over blocks recorded the old way (friendship status BLOCKED, where
-- the addressee is the blocker). Idempotent: the PK + ON CONFLICT keep
-- re-runs harmless.
INSERT INTO public.user_blocks (blocker_id, blocked_id)
SELECT friend_id, user_id
FROM public.friendships
WHERE status = 'BLOCKED'
ON CONFLICT (blocker_id, blocked_id) DO NOTHING;

CREATE OR REPLACE FUNCTION public.block_user(p_user uuid)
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
  IF p_user IS NULL OR p_user = me THEN
    RAISE EXCEPTION 'invalid_user';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM public.profiles WHERE id = p_user) THEN
    RAISE EXCEPTION 'user_not_found';
  END IF;

  INSERT INTO public.user_blocks (blocker_id, blocked_id)
  VALUES (me, p_user)
  ON CONFLICT (blocker_id, blocked_id) DO NOTHING;

  -- End the relationship in both directions (friendship and follow).
  DELETE FROM public.friendships
  WHERE (user_id = me AND friend_id = p_user)
     OR (user_id = p_user AND friend_id = me);

  DELETE FROM public.follows
  WHERE (follower_id = me AND following_id = p_user)
     OR (follower_id = p_user AND following_id = me);
END;
$$;

CREATE OR REPLACE FUNCTION public.unblock_user(p_user uuid)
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
  DELETE FROM public.user_blocks
  WHERE blocker_id = me AND blocked_id = p_user;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_blocked_users()
RETURNS TABLE (
  id uuid,
  username text,
  display_name text,
  avatar_url text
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

  RETURN QUERY
  SELECT p.id, p.username, p.display_name, p.avatar_url
  FROM public.user_blocks ub
  JOIN public.profiles p ON p.id = ub.blocked_id
  WHERE ub.blocker_id = me
  ORDER BY ub.created_at DESC;
END;
$$;

REVOKE ALL ON FUNCTION public.block_user(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.unblock_user(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_blocked_users() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.block_user(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.unblock_user(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_blocked_users() TO authenticated;

-- Blocked pairs cannot start friendships or follows (generic errors: the
-- blocked party must not learn they are blocked).
CREATE OR REPLACE FUNCTION public.reject_blocked_friendship()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
BEGIN
  IF public.is_blocked_between(NEW.user_id, NEW.friend_id) THEN
    RAISE EXCEPTION 'invalid_friend_request';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS friendships_block_guard ON public.friendships;
CREATE TRIGGER friendships_block_guard
  BEFORE INSERT ON public.friendships
  FOR EACH ROW EXECUTE FUNCTION public.reject_blocked_friendship();

CREATE OR REPLACE FUNCTION public.reject_blocked_follow()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
BEGIN
  IF public.is_blocked_between(NEW.follower_id, NEW.following_id) THEN
    RAISE EXCEPTION 'invalid_follow_request';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS follows_block_guard ON public.follows;
CREATE TRIGGER follows_block_guard
  BEFORE INSERT ON public.follows
  FOR EACH ROW EXECUTE FUNCTION public.reject_blocked_follow();

-- Blocked pairs cannot open direct rooms (same error shape as missing
-- friendship so nothing about blocks leaks). Blocked pairs cannot send
-- new messages into an existing direct room.
CREATE OR REPLACE FUNCTION public.create_or_get_direct_room(other_user uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := "auth"."uid"();
  pair_key text;
  v_room_id uuid;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF other_user IS NULL OR other_user = me THEN
    RAISE EXCEPTION 'invalid_friend' USING ERRCODE = 'P0001';
  END IF;
  IF NOT EXISTS (
    SELECT 1 FROM public.friendships
    WHERE status = 'ACCEPTED'
      AND ((user_id = me AND friend_id = other_user)
        OR (user_id = other_user AND friend_id = me))
  ) THEN
    RAISE EXCEPTION 'friendship_required' USING ERRCODE = 'P0001';
  END IF;

  pair_key := least(me::text, other_user::text) || ':' || greatest(me::text, other_user::text);

  INSERT INTO public.rooms (community_id, name, room_type, is_direct, dm_key)
  VALUES ('dm', 'Direct message', 'TEXT', true, pair_key)
  ON CONFLICT (dm_key) DO NOTHING;

  SELECT id INTO v_room_id FROM public.rooms WHERE dm_key = pair_key;

  INSERT INTO public.room_members (room_id, user_id)
  VALUES (v_room_id, me), (v_room_id, other_user)
  ON CONFLICT DO NOTHING;

  RETURN v_room_id;
END;
$$;

-- New direct messages between blocked pairs are rejected inside the send
-- RPCs below (generic membership error, block state stays hidden).

-- Public profile lookups hide blocked pairs (same shape as the latest
-- definition including the bio text cast).
CREATE OR REPLACE FUNCTION public.get_public_profile(p_user uuid)
RETURNS TABLE (
  id uuid,
  username text,
  display_name text,
  avatar_url text,
  bio text,
  interests text[],
  friendship_state text,
  follow_state text,
  mutual_friends_count bigint,
  mutual_friends_sample text[],
  is_private boolean,
  friendship_id uuid
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_friendship_state text := 'none';
  v_follow_state text := 'none';
  v_friendship_id uuid := NULL;
  v_mutual_count bigint := 0;
  v_mutual_sample text[] := '{}';
  v_interests text[] := '{}';
  f record;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  IF NOT EXISTS (SELECT 1 FROM public.profiles WHERE profiles.id = p_user) THEN
    RETURN;
  END IF;

  IF me <> p_user AND public.is_blocked_between(me, p_user) THEN
    RETURN;
  END IF;

  IF me = p_user THEN
    v_friendship_state := 'self';
    v_follow_state := 'self';
  ELSE
    SELECT fr.id, fr.status, fr.user_id INTO f
    FROM public.friendships fr
    WHERE (fr.user_id = me AND fr.friend_id = p_user)
       OR (fr.user_id = p_user AND fr.friend_id = me)
    LIMIT 1;

    IF FOUND THEN
      v_friendship_id := f.id;
      IF f.status = 'ACCEPTED' THEN
        v_friendship_state := 'accepted';
      ELSIF f.user_id = me THEN
        v_friendship_state := 'outgoing_pending';
      ELSE
        v_friendship_state := 'incoming_pending';
      END IF;
    END IF;

    IF EXISTS (
      SELECT 1 FROM public.follows fo
      WHERE fo.follower_id = me AND fo.following_id = p_user AND fo.status = 'accepted'
    ) THEN
      v_follow_state := 'following';
    ELSIF EXISTS (
      SELECT 1 FROM public.follows fo
      WHERE fo.follower_id = me AND fo.following_id = p_user AND fo.status = 'pending'
    ) THEN
      v_follow_state := 'requested';
    ELSIF EXISTS (
      SELECT 1 FROM public.follows fo
      WHERE fo.follower_id = p_user AND fo.following_id = me AND fo.status = 'accepted'
    ) THEN
      v_follow_state := 'followed_by';
    END IF;

    WITH mine AS (
      SELECT CASE WHEN user_id = me THEN friend_id ELSE user_id END AS other_id
      FROM public.friendships
      WHERE status = 'ACCEPTED' AND (user_id = me OR friend_id = me)
    ), theirs AS (
      SELECT CASE WHEN user_id = p_user THEN friend_id ELSE user_id END AS other_id
      FROM public.friendships
      WHERE status = 'ACCEPTED' AND (user_id = p_user OR friend_id = p_user)
    ), mutual AS (
      SELECT p.username
      FROM public.profiles p
      JOIN mine m ON m.other_id = p.id
      JOIN theirs t ON t.other_id = p.id
      WHERE p.id <> me AND p.id <> p_user
    )
    SELECT
      (SELECT count(*) FROM mutual),
      coalesce((SELECT array_agg(sample.username ORDER BY sample.username) FROM (SELECT mutual.username FROM mutual ORDER BY mutual.username LIMIT 3) sample), '{}'::text[])
    INTO v_mutual_count, v_mutual_sample;
  END IF;

  SELECT coalesce(array_agg(label ORDER BY label), '{}'::text[])
  INTO v_interests
  FROM (
    SELECT i.label
    FROM public.profile_interests pi
    JOIN public.interests i ON i.id = pi.interest_id
    WHERE pi.profile_id = p_user
    ORDER BY i.label
    LIMIT 3
  ) picked;

  RETURN QUERY
  SELECT
    p.id,
    p.username,
    p.display_name,
    p.avatar_url,
    p.bio::text,
    v_interests,
    v_friendship_state,
    v_follow_state,
    v_mutual_count,
    v_mutual_sample,
    coalesce(p.is_private, false),
    v_friendship_id
  FROM public.profiles p
  WHERE p.id = p_user;
END;
$$;

REVOKE ALL ON FUNCTION public.get_public_profile(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_public_profile(uuid) TO authenticated;
GRANT ALL ON FUNCTION public.get_public_profile(uuid) TO service_role;

-- Reports: written only through report_content; no client reads.
CREATE TABLE IF NOT EXISTS public.reports (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  reporter_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  target_type text NOT NULL CHECK (target_type IN ('USER', 'MESSAGE', 'ROOM')),
  target_id text NOT NULL,
  reason text NOT NULL CHECK (reason IN ('SPAM', 'HARASSMENT', 'HATE', 'SEXUAL', 'SELF_HARM', 'OTHER')),
  details varchar(500),
  status text NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'REVIEWED', 'ACTIONED', 'DISMISSED')),
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS reports_reporter_created_idx ON public.reports (reporter_id, created_at);
CREATE INDEX IF NOT EXISTS reports_status_created_idx ON public.reports (status, created_at);
CREATE INDEX IF NOT EXISTS reports_target_idx ON public.reports (target_type, target_id, created_at);

ALTER TABLE public.reports ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.reports FROM anon;
REVOKE ALL ON TABLE public.reports FROM authenticated;
GRANT INSERT ON TABLE public.reports TO authenticated;
GRANT ALL ON TABLE public.reports TO service_role;

CREATE OR REPLACE FUNCTION public.report_content(
  p_target_type text,
  p_target_id text,
  p_reason text,
  p_details text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_target uuid;
  v_room_id uuid;
  v_details text := NULLIF(btrim(coalesce(p_details, '')), '');
  v_recent integer;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  IF p_target_type NOT IN ('USER', 'MESSAGE', 'ROOM')
     OR p_reason NOT IN ('SPAM', 'HARASSMENT', 'HATE', 'SEXUAL', 'SELF_HARM', 'OTHER') THEN
    RAISE EXCEPTION 'invalid_report';
  END IF;

  IF p_target_type = 'USER' THEN
    BEGIN
      v_target := p_target_id::uuid;
    EXCEPTION WHEN invalid_text_representation THEN
      RAISE EXCEPTION 'target_not_found';
    END;
    IF v_target = me THEN
      RAISE EXCEPTION 'invalid_report';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.profiles WHERE id = v_target) THEN
      RAISE EXCEPTION 'target_not_found';
    END IF;
  ELSIF p_target_type = 'MESSAGE' THEN
    BEGIN
      v_target := p_target_id::uuid;
    EXCEPTION WHEN invalid_text_representation THEN
      RAISE EXCEPTION 'target_not_found';
    END;
    SELECT room_id AS rid INTO v_room_id FROM public.messages WHERE id = v_target;
    IF v_room_id IS NULL THEN
      RAISE EXCEPTION 'target_not_found';
    END IF;
    IF NOT public.is_room_member(v_room_id, me) THEN
      RAISE EXCEPTION 'target_not_found';
    END IF;
  ELSE
    BEGIN
      v_target := p_target_id::uuid;
    EXCEPTION WHEN invalid_text_representation THEN
      RAISE EXCEPTION 'target_not_found';
    END;
    IF NOT EXISTS (SELECT 1 FROM public.rooms WHERE id = v_target) THEN
      RAISE EXCEPTION 'target_not_found';
    END IF;
    IF NOT public.is_room_member(v_target, me) THEN
      RAISE EXCEPTION 'target_not_found';
    END IF;
  END IF;

  SELECT count(*) INTO v_recent
  FROM public.reports
  WHERE reporter_id = me AND created_at > now() - interval '1 day';
  IF v_recent >= 20 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;

  -- Duplicate report of the same target within 24h is silently ignored.
  IF EXISTS (
    SELECT 1 FROM public.reports
    WHERE reporter_id = me
      AND target_type = p_target_type
      AND target_id = p_target_id
      AND created_at > now() - interval '24 hours'
  ) THEN
    RETURN;
  END IF;

  INSERT INTO public.reports (reporter_id, target_type, target_id, reason, details)
  VALUES (me, p_target_type, p_target_id, p_reason, v_details);
END;
$$;

REVOKE ALL ON FUNCTION public.report_content(text, text, text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.report_content(text, text, text, text) TO authenticated;

-- Send guards: blocked pairs cannot message inside a direct room. The
-- other member of a direct room is read from room_members; group rooms
-- are unaffected.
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
  v_other_id uuid;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  IF char_length(v_body) NOT BETWEEN 1 AND 2000 THEN RAISE EXCEPTION 'invalid_message_body'; END IF;
  IF NOT EXISTS (SELECT 1 FROM public.room_members rm WHERE rm.room_id = p_room_id AND rm.user_id = me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
  IF EXISTS (SELECT 1 FROM public.rooms r WHERE r.id = p_room_id AND r.is_direct) THEN
    SELECT rm.user_id INTO v_other_id
    FROM public.room_members rm
    WHERE rm.room_id = p_room_id AND rm.user_id <> me
    LIMIT 1;
    IF v_other_id IS NOT NULL AND public.is_blocked_between(me, v_other_id) THEN
      RAISE EXCEPTION 'not_room_member';
    END IF;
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
  v_other_id uuid;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  IF v_type NOT IN ('PHOTO', 'VIDEO', 'STICKER', 'GIF') THEN RAISE EXCEPTION 'invalid_message_type'; END IF;
  IF coalesce(p_view_limit, 0) NOT IN (0, 1, 2) THEN RAISE EXCEPTION 'invalid_view_limit'; END IF;
  IF char_length(v_body) > 2000 THEN RAISE EXCEPTION 'invalid_message_body'; END IF;
  IF NOT EXISTS (SELECT 1 FROM public.room_members rm WHERE rm.room_id = p_room_id AND rm.user_id = me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
  IF EXISTS (SELECT 1 FROM public.rooms r WHERE r.id = p_room_id AND r.is_direct) THEN
    SELECT rm.user_id INTO v_other_id
    FROM public.room_members rm
    WHERE rm.room_id = p_room_id AND rm.user_id <> me
    LIMIT 1;
    IF v_other_id IS NOT NULL AND public.is_blocked_between(me, v_other_id) THEN
      RAISE EXCEPTION 'not_room_member';
    END IF;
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

REVOKE ALL ON FUNCTION public.send_text_message(uuid, text, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.send_media_message(uuid, text, text, text, text, bigint, integer, integer, jsonb) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.send_text_message(uuid, text, uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.send_media_message(uuid, text, text, text, text, bigint, integer, integer, jsonb) TO authenticated;
GRANT ALL ON FUNCTION public.send_text_message(uuid, text, uuid) TO service_role;
GRANT ALL ON FUNCTION public.send_media_message(uuid, text, text, text, text, bigint, integer, integer, jsonb) TO service_role;

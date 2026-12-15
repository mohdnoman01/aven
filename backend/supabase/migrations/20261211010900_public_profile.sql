-- Public profile lookup: one row describing another user (or the caller)
-- with relationship state for the signed-in user. Returns no rows for
-- missing profiles and for pairs with a blocked friendship in either
-- direction. Additive; existing clients are unaffected.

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

  IF me <> p_user AND EXISTS (
    SELECT 1 FROM public.friendships fr
    WHERE fr.status = 'BLOCKED'
      AND (
        (fr.user_id = me AND fr.friend_id = p_user)
        OR (fr.user_id = p_user AND fr.friend_id = me)
      )
  ) THEN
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
      coalesce((SELECT array_agg(username ORDER BY username) FROM (SELECT username FROM mutual ORDER BY username LIMIT 3) sample), '{}'::text[])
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
    p.bio,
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

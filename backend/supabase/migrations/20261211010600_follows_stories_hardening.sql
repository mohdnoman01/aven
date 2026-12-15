-- Follows and stories hardening: participant-scoped follow reads, pinned
-- follow participants with status-only responses, live-only story reads,
-- own-folder story media paths, and suggestion listing that respects
-- private profiles. Additive; Beta 1 clients do not use these tables.

-- Follow rows are visible to the two participants only.
DROP POLICY IF EXISTS "Authenticated users can read follows" ON public.follows;
CREATE POLICY "Users can read their follows" ON public.follows
  FOR SELECT TO authenticated
  USING (follower_id = auth.uid() OR following_id = auth.uid());

-- Responses change status only (pending -> accepted); participant ids are
-- fixed once the row exists. Unfollow/decline remain DELETEs.
CREATE OR REPLACE FUNCTION public.pin_follow_participants()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
BEGIN
  IF NEW.follower_id IS DISTINCT FROM OLD.follower_id
     OR NEW.following_id IS DISTINCT FROM OLD.following_id THEN
    RAISE EXCEPTION 'invalid_follow_change';
  END IF;
  IF OLD.status = 'pending' AND NEW.status <> 'accepted' THEN
    RAISE EXCEPTION 'invalid_follow_transition';
  END IF;
  IF OLD.status = 'accepted' AND NEW.status <> 'accepted' THEN
    RAISE EXCEPTION 'invalid_follow_transition';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS follows_pin_participants ON public.follows;
CREATE TRIGGER follows_pin_participants
  BEFORE UPDATE ON public.follows
  FOR EACH ROW EXECUTE FUNCTION public.pin_follow_participants();

CREATE INDEX IF NOT EXISTS follows_following_status_idx
  ON public.follows (following_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS follows_follower_status_idx
  ON public.follows (follower_id, status);

-- Stories are readable only while live (unexpired).
DROP POLICY IF EXISTS "Users can see allowed stories" ON public.stories;
CREATE POLICY "Users can see allowed stories" ON public.stories
  FOR SELECT TO authenticated
  USING (
    expires_at > now()
    AND (
      user_id = auth.uid()
      OR audience = 'public'
      OR EXISTS (SELECT 1 FROM public.follows f WHERE f.follower_id = auth.uid() AND f.following_id = user_id AND f.status = 'accepted')
    )
  );

-- Story rows must point at the author's own storage folder and live within
-- the 24-hour window (1 hour of clock slack).
CREATE OR REPLACE FUNCTION public.validate_story_row()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
BEGIN
  IF split_part(NEW.media_path, '/', 1) <> NEW.user_id::text THEN
    RAISE EXCEPTION 'invalid_story_media_path';
  END IF;
  IF NEW.expires_at <= now() OR NEW.expires_at > now() + interval '25 hours' THEN
    RAISE EXCEPTION 'invalid_story_expiry';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS stories_validate_row ON public.stories;
CREATE TRIGGER stories_validate_row
  BEFORE INSERT ON public.stories
  FOR EACH ROW EXECUTE FUNCTION public.validate_story_row();

CREATE INDEX IF NOT EXISTS stories_user_expires_idx
  ON public.stories (user_id, expires_at DESC);

-- A view can only be recorded on a story the viewer may currently read
-- (the stories SELECT policy already applies audience + expiry rules).
DROP POLICY IF EXISTS "Users can record own story views" ON public.story_views;
CREATE POLICY "Users can record own story views" ON public.story_views
  FOR INSERT TO authenticated
  WITH CHECK (
    user_id = auth.uid()
    AND EXISTS (SELECT 1 FROM public.stories s WHERE s.id = story_id)
  );

-- Suggestions list public profiles only and include the avatar URL.
DROP FUNCTION IF EXISTS public.get_profile_suggestions(integer);
CREATE FUNCTION public.get_profile_suggestions(p_limit integer DEFAULT 8)
RETURNS TABLE (
  id uuid,
  username text,
  bio character varying,
  shared_interest_count bigint,
  avatar_url text
)
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  safe_limit integer := least(greatest(coalesce(p_limit, 8), 1), 20);
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  RETURN QUERY
  SELECT
    p.id,
    p.username,
    p.bio,
    count(*)::bigint AS shared_interest_count,
    p.avatar_url
  FROM public.profile_interests mine
  JOIN public.profile_interests theirs
    ON theirs.interest_id = mine.interest_id
   AND theirs.profile_id <> mine.profile_id
  JOIN public.profiles p
    ON p.id = theirs.profile_id
  WHERE mine.profile_id = me
    AND NOT COALESCE(p.is_private, false)
    AND NOT EXISTS (
      SELECT 1
      FROM public.friendships f
      WHERE (f.user_id = me AND f.friend_id = theirs.profile_id)
         OR (f.user_id = theirs.profile_id AND f.friend_id = me)
    )
  GROUP BY p.id, p.username, p.bio, p.avatar_url
  ORDER BY shared_interest_count DESC, p.username ASC
  LIMIT safe_limit;
END;
$$;

REVOKE ALL ON FUNCTION public.get_profile_suggestions(integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_profile_suggestions(integer) TO authenticated;
GRANT ALL ON FUNCTION public.get_profile_suggestions(integer) TO service_role;

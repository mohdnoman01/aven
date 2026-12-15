-- Room and community visibility for members; write guards for friendships,
-- profiles and client-written join tables. Additive and Beta 1 compatible:
-- members keep every read they had; only non-member direct-room rows and
-- private-community rows stop being listed.

-- Membership helpers (boolean only; used by RLS policies below).
CREATE OR REPLACE FUNCTION public.is_room_member(p_room_id uuid, p_user_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.room_members rm
    WHERE rm.room_id = p_room_id AND rm.user_id = p_user_id
  );
$$;

CREATE OR REPLACE FUNCTION public.is_community_member(p_community_id text, p_user_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.community_members cm
    WHERE cm.community_id = p_community_id AND cm.user_id = p_user_id
  );
$$;

REVOKE ALL ON FUNCTION public.is_room_member(uuid, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.is_community_member(text, uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_room_member(uuid, uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.is_community_member(text, uuid) TO authenticated;

-- Direct rooms (is_direct) are visible to their members only; all other
-- rooms stay listable by authenticated users.
DROP POLICY IF EXISTS "Authenticated users can browse rooms" ON public.rooms;
CREATE POLICY "Authenticated users can browse rooms" ON public.rooms
  FOR SELECT TO authenticated
  USING (NOT is_direct OR public.is_room_member(id, auth.uid()));

-- Private communities are visible to their owner and members only.
DROP POLICY IF EXISTS "Authenticated users can browse communities" ON public.communities;
CREATE POLICY "Authenticated users can browse communities" ON public.communities
  FOR SELECT TO authenticated
  USING (
    visibility = 'PUBLIC'
    OR owner_id = auth.uid()
    OR public.is_community_member(id, auth.uid())
  );

-- A BLOCKED friendship row cannot be removed by the blocked participant
-- (the original requester); the participant who set the block still can.
DROP POLICY IF EXISTS "Participants can remove friendships" ON public.friendships;
CREATE POLICY "Participants can remove friendships" ON public.friendships
  FOR DELETE TO authenticated
  USING (
    (auth.uid() = user_id OR auth.uid() = friend_id)
    AND NOT (status = 'BLOCKED' AND auth.uid() = user_id)
  );

-- Friendship responses may only change status: participant ids are fixed
-- once the row exists.
CREATE OR REPLACE FUNCTION public.pin_friendship_participants()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
BEGIN
  IF NEW.user_id IS DISTINCT FROM OLD.user_id
     OR NEW.friend_id IS DISTINCT FROM OLD.friend_id THEN
    RAISE EXCEPTION 'invalid_friendship_change';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS friendships_pin_participants ON public.friendships;
CREATE TRIGGER friendships_pin_participants
  BEFORE UPDATE ON public.friendships
  FOR EACH ROW EXECUTE FUNCTION public.pin_friendship_participants();

-- Profile avatar URLs must be https URLs served from this project's public
-- avatars bucket under the owner's own folder.
CREATE OR REPLACE FUNCTION public.validate_profile_avatar_url()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
BEGIN
  IF NEW.avatar_url IS NULL THEN
    RETURN NEW;
  END IF;
  IF NEW.avatar_url ~ '\s'
     OR NEW.avatar_url !~ ('^https://[^/]+/storage/v1/object/public/avatars/'
                            || NEW.id::text || '/') THEN
    RAISE EXCEPTION 'invalid_avatar_url';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS profiles_validate_avatar_url ON public.profiles;
CREATE TRIGGER profiles_validate_avatar_url
  BEFORE INSERT OR UPDATE OF avatar_url ON public.profiles
  FOR EACH ROW EXECUTE FUNCTION public.validate_profile_avatar_url();

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'profiles_avatar_url_length'
  ) THEN
    ALTER TABLE public.profiles
      ADD CONSTRAINT profiles_avatar_url_length
      CHECK (avatar_url IS NULL OR char_length(avatar_url) <= 512) NOT VALID;
  END IF;
END;
$$;

-- Hourly write limits for client-written social tables.
CREATE INDEX IF NOT EXISTS friendships_user_created_idx
  ON public.friendships (user_id, created_at);

CREATE OR REPLACE FUNCTION public.enforce_friendship_rate_limit()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
DECLARE
  recent_count integer;
BEGIN
  SELECT count(*) INTO recent_count
  FROM public.friendships
  WHERE user_id = NEW.user_id
    AND created_at > now() - interval '1 hour';
  IF recent_count >= 60 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS friendships_rate_limit ON public.friendships;
CREATE TRIGGER friendships_rate_limit
  BEFORE INSERT ON public.friendships
  FOR EACH ROW EXECUTE FUNCTION public.enforce_friendship_rate_limit();

CREATE OR REPLACE FUNCTION public.enforce_follow_rate_limit()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
DECLARE
  recent_count integer;
BEGIN
  SELECT count(*) INTO recent_count
  FROM public.follows
  WHERE follower_id = NEW.follower_id
    AND created_at > now() - interval '1 hour';
  IF recent_count >= 60 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS follows_rate_limit ON public.follows;
CREATE TRIGGER follows_rate_limit
  BEFORE INSERT ON public.follows
  FOR EACH ROW EXECUTE FUNCTION public.enforce_follow_rate_limit();

-- Community join/leave go through definer functions so membership writes
-- keep one audited path (with its own hourly limit).
CREATE OR REPLACE FUNCTION public.join_community(p_community_id text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  recent_count integer;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM public.communities WHERE id = p_community_id) THEN
    RAISE EXCEPTION 'community_not_found';
  END IF;
  SELECT count(*) INTO recent_count
  FROM public.community_members
  WHERE user_id = me
    AND joined_at > now() - interval '1 hour';
  IF recent_count >= 120 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;
  INSERT INTO public.community_members (community_id, user_id, role, status)
  VALUES (p_community_id, me, 'MEMBER', 'ACTIVE')
  ON CONFLICT (community_id, user_id) DO NOTHING;
END;
$$;

CREATE OR REPLACE FUNCTION public.leave_community(p_community_id text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
BEGIN
  IF auth.uid() IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;
  DELETE FROM public.community_members
  WHERE community_id = p_community_id AND user_id = auth.uid();
END;
$$;

REVOKE ALL ON FUNCTION public.join_community(text) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.leave_community(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.join_community(text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.leave_community(text) TO authenticated;

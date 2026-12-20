-- Messaging rate limits, public-only community joins, friends-only story
-- reads, and server-side profile search. Additive; existing clients keep
-- working (group chat sends are unaffected by the direct-message rules).

-- Per-sender message limits enforced for every insert path.
CREATE INDEX IF NOT EXISTS messages_sender_created_idx
  ON public.messages (sender_id, created_at);

CREATE OR REPLACE FUNCTION public.enforce_message_rate_limit()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
DECLARE
  v_minute integer;
  v_hour integer;
BEGIN
  IF NEW.sender_id IS NULL THEN
    RETURN NEW;
  END IF;

  SELECT count(*) INTO v_minute
  FROM public.messages
  WHERE sender_id = NEW.sender_id
    AND created_at > now() - interval '60 seconds';
  IF v_minute >= 30 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;

  SELECT count(*) INTO v_hour
  FROM public.messages
  WHERE sender_id = NEW.sender_id
    AND created_at > now() - interval '1 hour';
  IF v_hour >= 600 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;

  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS messages_rate_limit ON public.messages;
CREATE TRIGGER messages_rate_limit
  BEFORE INSERT ON public.messages
  FOR EACH ROW EXECUTE FUNCTION public.enforce_message_rate_limit();

-- Community joins require a PUBLIC community (or an existing membership).
CREATE OR REPLACE FUNCTION public.join_community(p_community_id text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  recent_count integer;
  v_visibility text;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  SELECT visibility INTO v_visibility
  FROM public.communities
  WHERE id = p_community_id;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'community_not_found';
  END IF;

  IF v_visibility <> 'PUBLIC'
     AND NOT EXISTS (
       SELECT 1 FROM public.community_members cm
       WHERE cm.community_id = p_community_id AND cm.user_id = me
     )
     AND NOT EXISTS (
       SELECT 1 FROM public.communities c
       WHERE c.id = p_community_id AND c.owner_id = me
     ) THEN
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

REVOKE ALL ON FUNCTION public.join_community(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.join_community(text) TO authenticated;

-- Stories: owner always; PUBLIC audience for any non-blocked signed-in
-- user; FRIENDS audience only for accepted friends. Expiry always applies.
DROP POLICY IF EXISTS "Users can see allowed stories" ON public.stories;
CREATE POLICY "Users can see allowed stories" ON public.stories
  FOR SELECT TO authenticated
  USING (
    expires_at > now()
    AND (
      user_id = auth.uid()
      OR (
        audience = 'public'
        AND NOT public.is_blocked_between(auth.uid(), user_id)
      )
      OR (
        audience = 'friends'
        AND EXISTS (
          SELECT 1 FROM public.friendships f
          WHERE f.status = 'ACCEPTED'
            AND (
              (f.user_id = auth.uid() AND f.friend_id = user_id)
              OR (f.user_id = user_id AND f.friend_id = auth.uid())
            )
        )
      )
    )
  );

CREATE OR REPLACE FUNCTION public.can_view_story_object(p_name text)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.stories s
    WHERE s.media_path = p_name
      AND s.expires_at > now()
      AND (
        s.user_id = auth.uid()
        OR (
          s.audience = 'public'
          AND NOT public.is_blocked_between(auth.uid(), s.user_id)
        )
        OR (
          s.audience = 'friends'
          AND EXISTS (
            SELECT 1 FROM public.friendships f
            WHERE f.status = 'ACCEPTED'
              AND (
                (f.user_id = auth.uid() AND f.friend_id = s.user_id)
                OR (f.user_id = s.user_id AND f.friend_id = auth.uid())
              )
          )
        )
      )
  );
$$;

REVOKE ALL ON FUNCTION public.can_view_story_object(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.can_view_story_object(text) TO authenticated;

DROP POLICY IF EXISTS "Users can read allowed story media" ON storage.objects;
CREATE POLICY "Users can read allowed story media" ON storage.objects
  FOR SELECT TO authenticated
  USING (bucket_id = 'stories' AND public.can_view_story_object(name));

-- Profile search: server-side prefix matching with blocked-pair exclusion
-- and a per-user hourly limit (tracked in a small activity table).
CREATE TABLE IF NOT EXISTS public.profile_search_activity (
  user_id uuid NOT NULL,
  searched_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS profile_search_activity_user_idx
  ON public.profile_search_activity (user_id, searched_at);

ALTER TABLE public.profile_search_activity ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.profile_search_activity FROM anon;
REVOKE ALL ON TABLE public.profile_search_activity FROM authenticated;
GRANT ALL ON TABLE public.profile_search_activity TO service_role;
CREATE OR REPLACE FUNCTION public.search_profiles(p_query text, p_limit integer DEFAULT 20)
RETURNS TABLE (
  id uuid,
  username text,
  display_name text,
  avatar_url text,
  friendship_state text
)
LANGUAGE plpgsql
VOLATILE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_query text := btrim(coalesce(p_query, ''));
  v_prefix text;
  v_limit integer := least(greatest(coalesce(p_limit, 20), 1), 20);
  v_recent integer;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  IF char_length(v_query) < 2 THEN
    RETURN;
  END IF;

  DELETE FROM public.profile_search_activity
  WHERE user_id = me AND searched_at <= now() - interval '1 hour';

  SELECT count(*) INTO v_recent
  FROM public.profile_search_activity
  WHERE user_id = me AND searched_at > now() - interval '1 hour';
  IF v_recent >= 120 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;

  INSERT INTO public.profile_search_activity (user_id) VALUES (me);

  v_prefix := replace(replace(replace(lower(v_query), '\', '\\'), '%', '\%'), '_', '\_');

  RETURN QUERY
  SELECT
    p.id,
    p.username::text,
    p.display_name::text,
    p.avatar_url,
    CASE
      WHEN EXISTS (
        SELECT 1 FROM public.friendships f
        WHERE f.status = 'ACCEPTED'
          AND (
            (f.user_id = me AND f.friend_id = p.id)
            OR (f.user_id = p.id AND f.friend_id = me)
          )
      ) THEN 'accepted'
      WHEN EXISTS (
        SELECT 1 FROM public.friendships f
        WHERE f.status = 'PENDING' AND f.user_id = me AND f.friend_id = p.id
      ) THEN 'outgoing_pending'
      WHEN EXISTS (
        SELECT 1 FROM public.friendships f
        WHERE f.status = 'PENDING' AND f.user_id = p.id AND f.friend_id = me
      ) THEN 'incoming_pending'
      ELSE 'none'
    END AS friendship_state
  FROM public.profiles p
  WHERE p.id <> me
    AND NOT public.is_blocked_between(me, p.id)
    AND (
      lower(p.username) LIKE v_prefix || '%'
      OR lower(p.display_name) LIKE v_prefix || '%'
    )
  ORDER BY p.username ASC
  LIMIT v_limit;
END;
$$;

REVOKE ALL ON FUNCTION public.search_profiles(text, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.search_profiles(text, integer) TO authenticated;
GRANT ALL ON FUNCTION public.search_profiles(text, integer) TO service_role;

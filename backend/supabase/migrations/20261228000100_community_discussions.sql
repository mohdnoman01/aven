-- Community discussions: persistent posts/comments/starters (Reddit-style),
-- distinct from room chat. RLS-enforced CRUD + moderator RPCs for pin /
-- force-delete / member moderation. Reports reuse the existing reports
-- table, extended with POST/COMMENT/COMMUNITY targets. Additive.

-- ---------------------------------------------------------------------------
-- Helpers (SECURITY DEFINER so policies can read membership without
-- tripping the own-row RLS on community_members)
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.is_active_community_member(p_community text, p_user uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.community_members cm
    WHERE cm.community_id = p_community AND cm.user_id = p_user AND cm.status = 'ACTIVE'
  );
$$;

CREATE OR REPLACE FUNCTION public.is_community_moderator(p_community text, p_user uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.community_members cm
    WHERE cm.community_id = p_community AND cm.user_id = p_user
      AND cm.status = 'ACTIVE' AND cm.role IN ('OWNER', 'MODERATOR')
  )
  OR EXISTS (
    SELECT 1 FROM public.communities c
    WHERE c.id = p_community AND c.owner_id = p_user
  );
$$;

REVOKE ALL ON FUNCTION public.is_active_community_member(text, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.is_community_moderator(text, uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_active_community_member(text, uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.is_community_moderator(text, uuid) TO authenticated;

CREATE OR REPLACE FUNCTION public.set_row_updated_at()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
  NEW.updated_at := now();
  RETURN NEW;
END;
$$;

-- ---------------------------------------------------------------------------
-- Tables
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.community_posts (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  community_id text NOT NULL REFERENCES public.communities(id) ON DELETE CASCADE,
  author_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
  title text NOT NULL CHECK (char_length(btrim(title)) BETWEEN 1 AND 200),
  body text NOT NULL DEFAULT '' CHECK (char_length(body) <= 10000),
  post_type text NOT NULL DEFAULT 'DISCUSSION'
    CHECK (post_type IN ('DISCUSSION', 'QUESTION', 'RESOURCE', 'ANNOUNCEMENT')),
  is_pinned boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  deleted_at timestamptz
);

CREATE INDEX IF NOT EXISTS community_posts_feed_idx
  ON public.community_posts (community_id, is_pinned DESC, created_at DESC)
  WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS public.post_comments (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  post_id uuid NOT NULL REFERENCES public.community_posts(id) ON DELETE CASCADE,
  author_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
  parent_comment_id uuid REFERENCES public.post_comments(id) ON DELETE CASCADE,
  body text NOT NULL CHECK (char_length(btrim(body)) BETWEEN 1 AND 4000),
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  deleted_at timestamptz
);

CREATE INDEX IF NOT EXISTS post_comments_post_idx
  ON public.post_comments (post_id, created_at)
  WHERE deleted_at IS NULL;

CREATE TABLE IF NOT EXISTS public.community_discussion_starters (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  community_id text NOT NULL REFERENCES public.communities(id) ON DELETE CASCADE,
  prompt text NOT NULL CHECK (char_length(btrim(prompt)) BETWEEN 1 AND 200),
  created_by uuid REFERENCES auth.users(id) ON DELETE SET NULL,
  sort_order integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS discussion_starters_community_idx
  ON public.community_discussion_starters (community_id, sort_order, created_at);

DROP TRIGGER IF EXISTS community_posts_set_updated_at ON public.community_posts;
CREATE TRIGGER community_posts_set_updated_at
  BEFORE UPDATE ON public.community_posts
  FOR EACH ROW EXECUTE FUNCTION public.set_row_updated_at();

DROP TRIGGER IF EXISTS post_comments_set_updated_at ON public.post_comments;
CREATE TRIGGER post_comments_set_updated_at
  BEFORE UPDATE ON public.post_comments
  FOR EACH ROW EXECUTE FUNCTION public.set_row_updated_at();

-- Rate limits on direct inserts (mirrors RPC-style limits elsewhere).
CREATE OR REPLACE FUNCTION public.enforce_discussion_rate_limits()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  v_count integer;
BEGIN
  IF TG_TABLE_NAME = 'community_posts' THEN
    SELECT count(*) INTO v_count FROM public.community_posts
    WHERE author_id = NEW.author_id AND created_at > now() - interval '1 hour';
    IF v_count >= 30 THEN RAISE EXCEPTION 'rate_limited'; END IF;
  ELSIF TG_TABLE_NAME = 'post_comments' THEN
    SELECT count(*) INTO v_count FROM public.post_comments
    WHERE author_id = NEW.author_id AND created_at > now() - interval '1 hour';
    IF v_count >= 240 THEN RAISE EXCEPTION 'rate_limited'; END IF;
  END IF;
  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.enforce_discussion_rate_limits() FROM PUBLIC;

DROP TRIGGER IF EXISTS community_posts_rate_limit ON public.community_posts;
CREATE TRIGGER community_posts_rate_limit
  BEFORE INSERT ON public.community_posts
  FOR EACH ROW EXECUTE FUNCTION public.enforce_discussion_rate_limits();

DROP TRIGGER IF EXISTS post_comments_rate_limit ON public.post_comments;
CREATE TRIGGER post_comments_rate_limit
  BEFORE INSERT ON public.post_comments
  FOR EACH ROW EXECUTE FUNCTION public.enforce_discussion_rate_limits();

-- ---------------------------------------------------------------------------
-- RLS: posts
-- ---------------------------------------------------------------------------
ALTER TABLE public.community_posts ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.community_posts FROM anon, authenticated;
GRANT SELECT, INSERT ON TABLE public.community_posts TO authenticated;
-- Column-level UPDATE: authors can edit content / soft-delete, but can
-- never touch community_id, author_id, is_pinned or timestamps directly.
GRANT UPDATE (title, body, post_type, deleted_at) ON TABLE public.community_posts TO authenticated;
GRANT ALL ON TABLE public.community_posts TO service_role;

DROP POLICY IF EXISTS "Visible community posts are readable" ON public.community_posts;
CREATE POLICY "Visible community posts are readable" ON public.community_posts
  FOR SELECT TO authenticated
  USING (
    deleted_at IS NULL
    AND EXISTS (SELECT 1 FROM public.communities c WHERE c.id = community_id)
  );

DROP POLICY IF EXISTS "Active members create posts" ON public.community_posts;
CREATE POLICY "Active members create posts" ON public.community_posts
  FOR INSERT TO authenticated
  WITH CHECK (
    author_id = auth.uid()
    AND is_pinned = false
    AND public.is_active_community_member(community_id, auth.uid())
  );

DROP POLICY IF EXISTS "Authors edit own posts" ON public.community_posts;
CREATE POLICY "Authors edit own posts" ON public.community_posts
  FOR UPDATE TO authenticated
  USING (author_id = auth.uid() AND deleted_at IS NULL)
  WITH CHECK (author_id = auth.uid());

-- ---------------------------------------------------------------------------
-- RLS: comments (reply target must be a live comment on a live post)
-- ---------------------------------------------------------------------------
ALTER TABLE public.post_comments ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.post_comments FROM anon, authenticated;
GRANT SELECT, INSERT ON TABLE public.post_comments TO authenticated;
GRANT UPDATE (body, deleted_at) ON TABLE public.post_comments TO authenticated;
GRANT ALL ON TABLE public.post_comments TO service_role;

DROP POLICY IF EXISTS "Visible post comments are readable" ON public.post_comments;
CREATE POLICY "Visible post comments are readable" ON public.post_comments
  FOR SELECT TO authenticated
  USING (
    deleted_at IS NULL
    AND EXISTS (
      SELECT 1 FROM public.community_posts p
      JOIN public.communities c ON c.id = p.community_id
      WHERE p.id = post_id AND p.deleted_at IS NULL
    )
  );

DROP POLICY IF EXISTS "Active members comment" ON public.post_comments;
CREATE POLICY "Active members comment" ON public.post_comments
  FOR INSERT TO authenticated
  WITH CHECK (
    author_id = auth.uid()
    AND EXISTS (
      SELECT 1 FROM public.community_posts p
      WHERE p.id = post_id AND p.deleted_at IS NULL
        AND public.is_active_community_member(p.community_id, auth.uid())
    )
    AND (
      parent_comment_id IS NULL
      OR EXISTS (
        SELECT 1 FROM public.post_comments parent
        WHERE parent.id = parent_comment_id
          AND parent.post_id = post_id AND parent.deleted_at IS NULL
      )
    )
  );

DROP POLICY IF EXISTS "Authors edit own comments" ON public.post_comments;
CREATE POLICY "Authors edit own comments" ON public.post_comments
  FOR UPDATE TO authenticated
  USING (author_id = auth.uid() AND deleted_at IS NULL)
  WITH CHECK (author_id = auth.uid());

-- ---------------------------------------------------------------------------
-- RLS: discussion starters (moderator-configured empty-state prompts)
-- ---------------------------------------------------------------------------
ALTER TABLE public.community_discussion_starters ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.community_discussion_starters FROM anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.community_discussion_starters TO authenticated;
GRANT ALL ON TABLE public.community_discussion_starters TO service_role;

DROP POLICY IF EXISTS "Visible community starters are readable" ON public.community_discussion_starters;
CREATE POLICY "Visible community starters are readable" ON public.community_discussion_starters
  FOR SELECT TO authenticated
  USING (EXISTS (SELECT 1 FROM public.communities c WHERE c.id = community_id));

DROP POLICY IF EXISTS "Moderators manage starters" ON public.community_discussion_starters;
CREATE POLICY "Moderators manage starters" ON public.community_discussion_starters
  FOR ALL TO authenticated
  USING (public.is_community_moderator(community_id, auth.uid()))
  WITH CHECK (public.is_community_moderator(community_id, auth.uid()));

-- Member roster: active members may read the roster of their communities
-- (needed for in-app community member lists / moderation pickers).
DROP POLICY IF EXISTS "Members can read community rosters" ON public.community_members;
CREATE POLICY "Members can read community rosters" ON public.community_members
  FOR SELECT TO authenticated
  USING (public.is_active_community_member(community_id, auth.uid()));

-- ---------------------------------------------------------------------------
-- Moderator RPCs (pin / force soft-delete / member moderation). Role-rank
-- checks cannot be expressed as plain policies, hence SECURITY DEFINER.
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.set_post_pinned(p_post uuid, p_pinned boolean)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_community text;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'not_authenticated'; END IF;
  SELECT community_id INTO v_community FROM public.community_posts WHERE id = p_post;
  IF v_community IS NULL THEN RAISE EXCEPTION 'post_not_found'; END IF;
  IF NOT public.is_community_moderator(v_community, me) THEN
    RAISE EXCEPTION 'not_moderator';
  END IF;
  UPDATE public.community_posts SET is_pinned = p_pinned WHERE id = p_post;
END;
$$;

REVOKE ALL ON FUNCTION public.set_post_pinned(uuid, boolean) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_post_pinned(uuid, boolean) TO authenticated;

CREATE OR REPLACE FUNCTION public.moderate_delete_post(p_post uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_community text;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'not_authenticated'; END IF;
  SELECT community_id INTO v_community FROM public.community_posts WHERE id = p_post;
  IF v_community IS NULL THEN RAISE EXCEPTION 'post_not_found'; END IF;
  IF NOT public.is_community_moderator(v_community, me) THEN
    RAISE EXCEPTION 'not_moderator';
  END IF;
  UPDATE public.community_posts SET deleted_at = now() WHERE id = p_post;
END;
$$;

REVOKE ALL ON FUNCTION public.moderate_delete_post(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.moderate_delete_post(uuid) TO authenticated;

CREATE OR REPLACE FUNCTION public.moderate_delete_comment(p_comment uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_community text;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'not_authenticated'; END IF;
  SELECT p.community_id INTO v_community
  FROM public.post_comments pc
  JOIN public.community_posts p ON p.id = pc.post_id
  WHERE pc.id = p_comment;
  IF v_community IS NULL THEN RAISE EXCEPTION 'comment_not_found'; END IF;
  IF NOT public.is_community_moderator(v_community, me) THEN
    RAISE EXCEPTION 'not_moderator';
  END IF;
  UPDATE public.post_comments SET deleted_at = now() WHERE id = p_comment;
END;
$$;

REVOKE ALL ON FUNCTION public.moderate_delete_comment(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.moderate_delete_comment(uuid) TO authenticated;

CREATE OR REPLACE FUNCTION public.remove_community_member(p_community text, p_user uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_my_role text;
  v_target_role text;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'not_authenticated'; END IF;
  IF NOT public.is_community_moderator(p_community, me) THEN
    RAISE EXCEPTION 'not_moderator';
  END IF;
  SELECT role INTO v_my_role FROM public.community_members
  WHERE community_id = p_community AND user_id = me;
  -- Community owner_id also counts as OWNER even without a member row.
  IF v_my_role IS NULL THEN v_my_role := 'OWNER'; END IF;
  SELECT role INTO v_target_role FROM public.community_members
  WHERE community_id = p_community AND user_id = p_user;
  IF v_target_role IS NULL THEN RAISE EXCEPTION 'member_not_found'; END IF;
  IF v_target_role = 'OWNER' THEN RAISE EXCEPTION 'cannot_moderate_owner'; END IF;
  IF v_my_role <> 'OWNER' AND v_target_role = 'MODERATOR' THEN
    RAISE EXCEPTION 'insufficient_role';
  END IF;
  DELETE FROM public.community_members
  WHERE community_id = p_community AND user_id = p_user;
END;
$$;

REVOKE ALL ON FUNCTION public.remove_community_member(text, uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.remove_community_member(text, uuid) TO authenticated;

CREATE OR REPLACE FUNCTION public.set_community_member_status(p_community text, p_user uuid, p_status text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_my_role text;
  v_target_role text;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'not_authenticated'; END IF;
  IF p_status NOT IN ('ACTIVE', 'BANNED') THEN RAISE EXCEPTION 'invalid_status'; END IF;
  IF NOT public.is_community_moderator(p_community, me) THEN
    RAISE EXCEPTION 'not_moderator';
  END IF;
  SELECT role INTO v_my_role FROM public.community_members
  WHERE community_id = p_community AND user_id = me;
  IF v_my_role IS NULL THEN v_my_role := 'OWNER'; END IF;
  SELECT role INTO v_target_role FROM public.community_members
  WHERE community_id = p_community AND user_id = p_user;
  IF v_target_role IS NULL THEN RAISE EXCEPTION 'member_not_found'; END IF;
  IF v_target_role = 'OWNER' THEN RAISE EXCEPTION 'cannot_moderate_owner'; END IF;
  IF v_my_role <> 'OWNER' AND v_target_role = 'MODERATOR' THEN
    RAISE EXCEPTION 'insufficient_role';
  END IF;
  UPDATE public.community_members SET status = p_status
  WHERE community_id = p_community AND user_id = p_user;
END;
$$;

REVOKE ALL ON FUNCTION public.set_community_member_status(text, uuid, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_community_member_status(text, uuid, text) TO authenticated;

-- Member roster with display info (active members / moderators only).
CREATE OR REPLACE FUNCTION public.get_community_members(p_community text)
RETURNS TABLE (
  user_id uuid,
  username text,
  display_name text,
  avatar_url text,
  role text,
  status text,
  joined_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'not_authenticated'; END IF;
  IF NOT public.is_active_community_member(p_community, me)
     AND NOT public.is_community_moderator(p_community, me) THEN
    RAISE EXCEPTION 'not_member';
  END IF;
  RETURN QUERY
  SELECT cm.user_id, p.username::text, p.display_name::text, p.avatar_url,
         cm.role, cm.status, cm.joined_at
  FROM public.community_members cm
  JOIN public.profiles p ON p.id = cm.user_id
  WHERE cm.community_id = p_community
  ORDER BY cm.joined_at ASC
  LIMIT 200;
END;
$$;

REVOKE ALL ON FUNCTION public.get_community_members(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_community_members(text) TO authenticated;

-- ---------------------------------------------------------------------------
-- Reports: extend target types to POST / COMMENT / COMMUNITY.
-- ---------------------------------------------------------------------------
ALTER TABLE public.reports DROP CONSTRAINT IF EXISTS reports_target_type_check;
ALTER TABLE public.reports
  ADD CONSTRAINT reports_target_type_check
  CHECK (target_type IN ('USER', 'MESSAGE', 'ROOM', 'POST', 'COMMENT', 'COMMUNITY'));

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
  v_community text;
  v_details text := NULLIF(btrim(coalesce(p_details, '')), '');
  v_recent integer;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  IF p_target_type NOT IN ('USER', 'MESSAGE', 'ROOM', 'POST', 'COMMENT', 'COMMUNITY')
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
  ELSIF p_target_type = 'ROOM' THEN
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
  ELSIF p_target_type = 'POST' THEN
    BEGIN
      v_target := p_target_id::uuid;
    EXCEPTION WHEN invalid_text_representation THEN
      RAISE EXCEPTION 'target_not_found';
    END;
    SELECT community_id INTO v_community
    FROM public.community_posts
    WHERE id = v_target AND deleted_at IS NULL;
    IF v_community IS NULL
       OR NOT EXISTS (SELECT 1 FROM public.communities c WHERE c.id = v_community) THEN
      RAISE EXCEPTION 'target_not_found';
    END IF;
  ELSIF p_target_type = 'COMMENT' THEN
    BEGIN
      v_target := p_target_id::uuid;
    EXCEPTION WHEN invalid_text_representation THEN
      RAISE EXCEPTION 'target_not_found';
    END;
    SELECT p.community_id INTO v_community
    FROM public.post_comments pc
    JOIN public.community_posts p ON p.id = pc.post_id
    WHERE pc.id = v_target AND pc.deleted_at IS NULL AND p.deleted_at IS NULL;
    IF v_community IS NULL
       OR NOT EXISTS (SELECT 1 FROM public.communities c WHERE c.id = v_community) THEN
      RAISE EXCEPTION 'target_not_found';
    END IF;
  ELSE -- COMMUNITY: target_id is the community slug (text id)
    IF NOT EXISTS (SELECT 1 FROM public.communities c WHERE c.id = p_target_id) THEN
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

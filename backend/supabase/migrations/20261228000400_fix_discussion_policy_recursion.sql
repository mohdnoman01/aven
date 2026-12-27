-- Fix RLS infinite recursion in community discussions policies.
-- post_comments policies queried community_posts and post_comments itself,
-- which re-entered their own policies (42P17). Security-definer helpers
-- break the cycle; the policies are recreated on top of them.

CREATE OR REPLACE FUNCTION public.discussion_post_visible(p_post uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.community_posts p
    JOIN public.communities c ON c.id = p.community_id
    WHERE p.id = p_post AND p.deleted_at IS NULL
  );
$$;

CREATE OR REPLACE FUNCTION public.discussion_comment_visible(p_comment uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.post_comments pc
    WHERE pc.id = p_comment AND pc.deleted_at IS NULL
  );
$$;

REVOKE ALL ON FUNCTION public.discussion_post_visible(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.discussion_post_visible(uuid) TO authenticated;
REVOKE ALL ON FUNCTION public.discussion_comment_visible(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.discussion_comment_visible(uuid) TO authenticated;

DROP POLICY IF EXISTS "Visible post comments are readable" ON public.post_comments;
CREATE POLICY "Visible post comments are readable" ON public.post_comments
  FOR SELECT TO authenticated
  USING (
    deleted_at IS NULL
    AND public.discussion_post_visible(post_id)
  );

DROP POLICY IF EXISTS "Active members comment" ON public.post_comments;
CREATE POLICY "Active members comment" ON public.post_comments
  FOR INSERT TO authenticated
  WITH CHECK (
    author_id = auth.uid()
    AND public.discussion_post_visible(post_id)
    AND EXISTS (
      SELECT 1 FROM public.community_posts p
      WHERE p.id = post_id AND p.deleted_at IS NULL
        AND public.is_active_community_member(p.community_id, auth.uid())
    )
    AND (
      parent_comment_id IS NULL
      OR (
        public.discussion_comment_visible(parent_comment_id)
        AND EXISTS (
          SELECT 1 FROM public.post_comments parent
          WHERE parent.id = parent_comment_id AND parent.post_id = post_id
        )
      )
    )
  );

-- Authors soft-delete own posts/comments: allow setting deleted_at.
-- The SELECT policy excludes soft-deleted rows, so an author must still be
-- able to see (and thus update) their own row after it is soft-deleted.
DROP POLICY IF EXISTS "Visible community posts are readable" ON public.community_posts;
CREATE POLICY "Visible community posts are readable" ON public.community_posts
  FOR SELECT TO authenticated
  USING (
    author_id = auth.uid()
    OR (
      deleted_at IS NULL
      AND EXISTS (SELECT 1 FROM public.communities c WHERE c.id = community_id)
    )
  );

DROP POLICY IF EXISTS "Authors edit own posts" ON public.community_posts;
CREATE POLICY "Authors edit own posts" ON public.community_posts
  FOR UPDATE TO authenticated
  USING (author_id = auth.uid())
  WITH CHECK (author_id = auth.uid());

DROP POLICY IF EXISTS "Authors edit own comments" ON public.post_comments;
CREATE POLICY "Authors edit own comments" ON public.post_comments
  FOR UPDATE TO authenticated
  USING (author_id = auth.uid())
  WITH CHECK (
    author_id = auth.uid()
    AND (parent_comment_id IS NULL OR public.discussion_comment_visible(parent_comment_id))
  );

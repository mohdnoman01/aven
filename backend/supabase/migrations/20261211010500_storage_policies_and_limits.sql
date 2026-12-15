-- Storage access rules and bucket upload limits for avatars and stories.
-- Own-folder writes use split_part(name, '/', 1) = owner uid, matching the
-- object naming used by the client ({uid}/avatar.jpg, {uid}/... stories).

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
        OR s.audience = 'public'
        OR EXISTS (
          SELECT 1 FROM public.follows f
          WHERE f.follower_id = auth.uid()
            AND f.following_id = s.user_id
            AND f.status = 'accepted'
        )
      )
  );
$$;

REVOKE ALL ON FUNCTION public.can_view_story_object(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.can_view_story_object(text) TO authenticated;

-- avatars (public bucket): own-folder writes, readable objects.
DROP POLICY IF EXISTS "Users can upload own avatar" ON storage.objects;
CREATE POLICY "Users can upload own avatar" ON storage.objects
  FOR INSERT TO authenticated
  WITH CHECK (bucket_id = 'avatars' AND split_part(name, '/', 1) = auth.uid()::text);

DROP POLICY IF EXISTS "Users can update own avatar" ON storage.objects;
CREATE POLICY "Users can update own avatar" ON storage.objects
  FOR UPDATE TO authenticated
  USING (bucket_id = 'avatars' AND split_part(name, '/', 1) = auth.uid()::text)
  WITH CHECK (bucket_id = 'avatars' AND split_part(name, '/', 1) = auth.uid()::text);

DROP POLICY IF EXISTS "Users can delete own avatar" ON storage.objects;
CREATE POLICY "Users can delete own avatar" ON storage.objects
  FOR DELETE TO authenticated
  USING (bucket_id = 'avatars' AND split_part(name, '/', 1) = auth.uid()::text);

DROP POLICY IF EXISTS "Avatars are readable" ON storage.objects;
CREATE POLICY "Avatars are readable" ON storage.objects
  FOR SELECT TO authenticated
  USING (bucket_id = 'avatars');

-- stories (private bucket): own-folder writes; reads only for story viewers
-- of a live (unexpired) story row pointing at the object.
DROP POLICY IF EXISTS "Users can upload own story media" ON storage.objects;
CREATE POLICY "Users can upload own story media" ON storage.objects
  FOR INSERT TO authenticated
  WITH CHECK (bucket_id = 'stories' AND split_part(name, '/', 1) = auth.uid()::text);

DROP POLICY IF EXISTS "Users can update own story media" ON storage.objects;
CREATE POLICY "Users can update own story media" ON storage.objects
  FOR UPDATE TO authenticated
  USING (bucket_id = 'stories' AND split_part(name, '/', 1) = auth.uid()::text)
  WITH CHECK (bucket_id = 'stories' AND split_part(name, '/', 1) = auth.uid()::text);

DROP POLICY IF EXISTS "Users can delete own story media" ON storage.objects;
CREATE POLICY "Users can delete own story media" ON storage.objects
  FOR DELETE TO authenticated
  USING (bucket_id = 'stories' AND split_part(name, '/', 1) = auth.uid()::text);

DROP POLICY IF EXISTS "Users can read allowed story media" ON storage.objects;
CREATE POLICY "Users can read allowed story media" ON storage.objects
  FOR SELECT TO authenticated
  USING (bucket_id = 'stories' AND public.can_view_story_object(name));

-- Bucket upload limits (idempotent).
UPDATE storage.buckets
SET file_size_limit = 2097152,
    allowed_mime_types = ARRAY['image/jpeg', 'image/png', 'image/webp']
WHERE id = 'avatars';

UPDATE storage.buckets
SET public = false,
    file_size_limit = 5242880,
    allowed_mime_types = ARRAY['image/jpeg', 'image/png', 'image/webp']
WHERE id = 'stories';

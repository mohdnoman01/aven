-- Fix storage folder policies: storage.foldername() returned empty for
-- single-level paths on the hosted project, so own-folder checks failed.
-- split_part(name, '/', 1) is unambiguous: first path segment = owner uid.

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

DROP POLICY IF EXISTS "Users can upload own story media" ON storage.objects;
CREATE POLICY "Users can upload own story media" ON storage.objects
  FOR INSERT TO authenticated
  WITH CHECK (bucket_id = 'stories' AND split_part(name, '/', 1) = auth.uid()::text);

DROP POLICY IF EXISTS "Users can delete own story media" ON storage.objects;
CREATE POLICY "Users can delete own story media" ON storage.objects
  FOR DELETE TO authenticated
  USING (bucket_id = 'stories' AND split_part(name, '/', 1) = auth.uid()::text);

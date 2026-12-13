-- F8 avatars + F9 stories (local only; apply remotely via Supabase CLI later)

INSERT INTO storage.buckets (id, name, public)
VALUES ('avatars', 'avatars', true), ('stories', 'stories', false)
ON CONFLICT (id) DO NOTHING;

DROP POLICY IF EXISTS "Users can upload own avatar" ON storage.objects;
CREATE POLICY "Users can upload own avatar" ON storage.objects
  FOR INSERT TO authenticated
  WITH CHECK (bucket_id = 'avatars' AND (storage.foldername(name))[1] = auth.uid()::text);

DROP POLICY IF EXISTS "Users can update own avatar" ON storage.objects;
CREATE POLICY "Users can update own avatar" ON storage.objects
  FOR UPDATE TO authenticated
  USING (bucket_id = 'avatars' AND (storage.foldername(name))[1] = auth.uid()::text);

DROP POLICY IF EXISTS "Users can delete own avatar" ON storage.objects;
CREATE POLICY "Users can delete own avatar" ON storage.objects
  FOR DELETE TO authenticated
  USING (bucket_id = 'avatars' AND (storage.foldername(name))[1] = auth.uid()::text);

CREATE TABLE IF NOT EXISTS public.stories (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  audience text NOT NULL DEFAULT 'friends' CHECK (audience IN ('public', 'friends')),
  media_path text NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  expires_at timestamptz NOT NULL DEFAULT (now() + interval '24 hours')
);

CREATE INDEX IF NOT EXISTS stories_user_created_idx ON public.stories (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS stories_expires_at_idx ON public.stories (expires_at);

CREATE TABLE IF NOT EXISTS public.story_views (
  story_id uuid NOT NULL REFERENCES public.stories(id) ON DELETE CASCADE,
  user_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  viewed_at timestamptz NOT NULL DEFAULT now(),
  PRIMARY KEY (story_id, user_id)
);

ALTER TABLE public.stories ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.story_views ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.stories, public.story_views FROM anon;
GRANT SELECT, INSERT, DELETE ON public.stories TO authenticated;
GRANT SELECT, INSERT ON public.story_views TO authenticated;
GRANT ALL ON public.stories, public.story_views TO service_role;

DROP POLICY IF EXISTS "Users can see allowed stories" ON public.stories;
CREATE POLICY "Users can see allowed stories" ON public.stories
  FOR SELECT TO authenticated
  USING (
    user_id = auth.uid()
    OR audience = 'public'
    OR EXISTS (SELECT 1 FROM public.follows f WHERE f.follower_id = auth.uid() AND f.following_id = user_id AND f.status = 'accepted')
  );

DROP POLICY IF EXISTS "Users can post own stories" ON public.stories;
CREATE POLICY "Users can post own stories" ON public.stories
  FOR INSERT TO authenticated
  WITH CHECK (user_id = auth.uid());

DROP POLICY IF EXISTS "Users can delete own stories" ON public.stories;
CREATE POLICY "Users can delete own stories" ON public.stories
  FOR DELETE TO authenticated
  USING (user_id = auth.uid());

DROP POLICY IF EXISTS "Users can view allowed story views" ON public.story_views;
CREATE POLICY "Users can view allowed story views" ON public.story_views
  FOR SELECT TO authenticated
  USING (
    user_id = auth.uid()
    OR EXISTS (SELECT 1 FROM public.stories s WHERE s.id = story_id AND s.user_id = auth.uid())
  );

DROP POLICY IF EXISTS "Users can record own story views" ON public.story_views;
CREATE POLICY "Users can record own story views" ON public.story_views
  FOR INSERT TO authenticated
  WITH CHECK (user_id = auth.uid());

DROP POLICY IF EXISTS "Users can upload own story media" ON storage.objects;
CREATE POLICY "Users can upload own story media" ON storage.objects
  FOR INSERT TO authenticated
  WITH CHECK (bucket_id = 'stories' AND (storage.foldername(name))[1] = auth.uid()::text);

DROP POLICY IF EXISTS "Users can delete own story media" ON storage.objects;
CREATE POLICY "Users can delete own story media" ON storage.objects
  FOR DELETE TO authenticated
  USING (bucket_id = 'stories' AND (storage.foldername(name))[1] = auth.uid()::text);

DROP POLICY IF EXISTS "Users can read allowed story media" ON storage.objects;
CREATE POLICY "Users can read allowed story media" ON storage.objects
  FOR SELECT TO authenticated
  USING (
    bucket_id = 'stories'
    AND EXISTS (
      SELECT 1 FROM public.stories s
      WHERE s.media_path = name
        AND (s.user_id = auth.uid() OR s.audience = 'public'
             OR EXISTS (SELECT 1 FROM public.follows f WHERE f.follower_id = auth.uid() AND f.following_id = s.user_id AND f.status = 'accepted'))
    )
  );

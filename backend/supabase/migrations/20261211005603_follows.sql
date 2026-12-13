ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS is_private boolean NOT NULL DEFAULT false;

CREATE TABLE IF NOT EXISTS public.follows (
  follower_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  following_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  status text NOT NULL DEFAULT 'accepted' CHECK (status IN ('accepted', 'pending')),
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT follows_pkey PRIMARY KEY (follower_id, following_id),
  CONSTRAINT follows_no_self CHECK (follower_id <> following_id)
);

CREATE INDEX IF NOT EXISTS follows_following_id_idx ON public.follows (following_id, created_at DESC);
CREATE INDEX IF NOT EXISTS follows_follower_id_idx ON public.follows (follower_id, created_at DESC);

ALTER TABLE public.follows ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.follows FROM anon;
REVOKE ALL ON TABLE public.follows FROM authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.follows TO authenticated;
GRANT ALL ON TABLE public.follows TO service_role;

DROP POLICY IF EXISTS "Authenticated users can read follows" ON public.follows;
CREATE POLICY "Authenticated users can read follows" ON public.follows
  FOR SELECT TO authenticated
  USING (true);

DROP POLICY IF EXISTS "Users can follow others" ON public.follows;
CREATE POLICY "Users can follow others" ON public.follows
  FOR INSERT TO authenticated
  WITH CHECK (
    auth.uid() = follower_id
    AND (
      (status = 'accepted' AND NOT EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = following_id AND p.is_private))
      OR (status = 'pending' AND EXISTS (SELECT 1 FROM public.profiles p WHERE p.id = following_id AND p.is_private))
    )
  );

DROP POLICY IF EXISTS "Users can respond to follow requests" ON public.follows;
CREATE POLICY "Users can respond to follow requests" ON public.follows
  FOR UPDATE TO authenticated
  USING (auth.uid() = following_id)
  WITH CHECK (auth.uid() = following_id);

DROP POLICY IF EXISTS "Users can unfollow" ON public.follows;
CREATE POLICY "Users can unfollow" ON public.follows
  FOR DELETE TO authenticated
  USING (auth.uid() = follower_id OR auth.uid() = following_id);

CREATE TABLE IF NOT EXISTS public.interests (
  id text NOT NULL CHECK (id ~ '^[a-z0-9_]{3,32}$'),
  label text NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT interests_pkey PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS public.profile_interests (
  profile_id uuid NOT NULL REFERENCES public.profiles(id) ON DELETE CASCADE,
  interest_id text NOT NULL REFERENCES public.interests(id) ON DELETE CASCADE,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT profile_interests_pkey PRIMARY KEY (profile_id, interest_id)
);

CREATE INDEX IF NOT EXISTS profile_interests_interest_id_idx
  ON public.profile_interests (interest_id);

INSERT INTO public.interests (id, label)
VALUES
  ('default', 'Default'),
  ('design', 'Design'),
  ('sound', 'Sound'),
  ('build', 'Build'),
  ('writing', 'Writing'),
  ('film', 'Film'),
  ('food', 'Food')
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.interests (id, label)
SELECT DISTINCT
  community_id,
  initcap(replace(community_id, '_', ' '))
FROM public.rooms
WHERE community_id <> 'dm'
  AND community_id ~ '^[a-z0-9_]{3,32}$'
ON CONFLICT (id) DO NOTHING;

ALTER TABLE public.interests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.profile_interests ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.interests FROM anon, authenticated;
REVOKE ALL ON TABLE public.profile_interests FROM anon, authenticated;
GRANT SELECT ON TABLE public.interests TO authenticated;
GRANT SELECT ON TABLE public.profile_interests TO authenticated;
GRANT ALL ON TABLE public.interests TO service_role;
GRANT ALL ON TABLE public.profile_interests TO service_role;

DROP POLICY IF EXISTS "Authenticated users can view interests" ON public.interests;
CREATE POLICY "Authenticated users can view interests" ON public.interests
  FOR SELECT TO authenticated
  USING (true);

DROP POLICY IF EXISTS "Users can view their own interests" ON public.profile_interests;
CREATE POLICY "Users can view their own interests" ON public.profile_interests
  FOR SELECT TO authenticated
  USING (auth.uid() = profile_id);

CREATE OR REPLACE FUNCTION public.set_my_interests(p_interest_ids text[])
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  ids text[];
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  ids := ARRAY(
    SELECT DISTINCT btrim(value)
    FROM unnest(coalesce(p_interest_ids, '{}'::text[])) AS value
    WHERE value IS NOT NULL AND btrim(value) <> ''
  );

  IF coalesce(array_length(ids, 1), 0) > 8 THEN
    RAISE EXCEPTION 'too_many_interests' USING ERRCODE = 'P0001';
  END IF;

  IF EXISTS (
    SELECT 1 FROM unnest(ids) AS interest_id
    WHERE interest_id !~ '^[a-z0-9_]{3,32}$'
  ) THEN
    RAISE EXCEPTION 'invalid_interest' USING ERRCODE = 'P0001';
  END IF;

  IF EXISTS (
    SELECT 1 FROM unnest(ids) AS interest_id
    WHERE NOT EXISTS (
      SELECT 1 FROM public.interests i WHERE i.id = interest_id
    )
  ) THEN
    RAISE EXCEPTION 'invalid_interest' USING ERRCODE = 'P0001';
  END IF;

  DELETE FROM public.profile_interests WHERE profile_id = me;

  INSERT INTO public.profile_interests (profile_id, interest_id)
  SELECT me, interest_id FROM unnest(ids) AS interest_id;
END;
$$;

CREATE OR REPLACE FUNCTION public.get_profile_suggestions(p_limit integer DEFAULT 8)
RETURNS TABLE (
  id uuid,
  username text,
  bio character varying,
  shared_interest_count bigint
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
    count(*)::bigint AS shared_interest_count
  FROM public.profile_interests mine
  JOIN public.profile_interests theirs
    ON theirs.interest_id = mine.interest_id
   AND theirs.profile_id <> mine.profile_id
  JOIN public.profiles p
    ON p.id = theirs.profile_id
  WHERE mine.profile_id = me
    AND NOT EXISTS (
      SELECT 1
      FROM public.friendships f
      WHERE (f.user_id = me AND f.friend_id = theirs.profile_id)
         OR (f.user_id = theirs.profile_id AND f.friend_id = me)
    )
  GROUP BY p.id, p.username, p.bio
  ORDER BY shared_interest_count DESC, p.username ASC
  LIMIT safe_limit;
END;
$$;

REVOKE ALL ON FUNCTION public.set_my_interests(text[]) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_profile_suggestions(integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_my_interests(text[]) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_profile_suggestions(integer) TO authenticated;
GRANT ALL ON FUNCTION public.set_my_interests(text[]) TO service_role;
GRANT ALL ON FUNCTION public.get_profile_suggestions(integer) TO service_role;

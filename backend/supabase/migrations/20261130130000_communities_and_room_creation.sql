CREATE TABLE IF NOT EXISTS public.communities (
  "id" text NOT NULL CHECK (id ~ '^(dm|[a-z0-9_]{3,32})$'),
  "name" text NOT NULL CHECK (char_length(btrim(name)) BETWEEN 1 AND 80),
  "description" text,
  "rules" text,
  "visibility" text NOT NULL DEFAULT 'PUBLIC' CHECK (visibility IN ('PUBLIC', 'PRIVATE')),
  "interest_id" text REFERENCES public.interests(id) ON DELETE SET NULL,
  "owner_id" uuid REFERENCES auth.users(id) ON DELETE SET NULL,
  "created_at" timestamptz NOT NULL DEFAULT now(),
  "updated_at" timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT "communities_pkey" PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS public.community_members (
  "community_id" text NOT NULL REFERENCES public.communities(id) ON DELETE CASCADE,
  "user_id" uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  "role" text NOT NULL DEFAULT 'MEMBER' CHECK (role IN ('OWNER', 'MEMBER', 'MODERATOR')),
  "status" text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PENDING', 'BANNED')),
  "joined_at" timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT "community_members_pkey" PRIMARY KEY (community_id, user_id)
);

CREATE INDEX IF NOT EXISTS community_members_user_id_idx
  ON public.community_members (user_id);

INSERT INTO public.communities (id, name, visibility, interest_id, owner_id)
SELECT id, label, 'PUBLIC', id, NULL
FROM public.interests
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.communities (id, name, visibility, interest_id, owner_id)
SELECT 'dm', 'Direct messages', 'PRIVATE', NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM public.communities WHERE id = 'dm');

INSERT INTO public.community_members (community_id, user_id, role, status)
SELECT DISTINCT r.community_id, rm.user_id, 'MEMBER', 'ACTIVE'
FROM public.room_members rm
JOIN public.rooms r ON r.id = rm.room_id
WHERE r.community_id <> 'dm'
  AND EXISTS (SELECT 1 FROM public.communities c WHERE c.id = r.community_id)
ON CONFLICT DO NOTHING;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'rooms_community_id_fkey'
  ) THEN
    ALTER TABLE public.rooms
      ADD CONSTRAINT rooms_community_id_fkey
      FOREIGN KEY (community_id) REFERENCES public.communities(id)
      ON UPDATE CASCADE ON DELETE RESTRICT
      NOT VALID;
  END IF;
END;
$$;

ALTER TABLE public.communities ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.community_members ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.communities FROM anon, authenticated;
REVOKE ALL ON TABLE public.community_members FROM anon, authenticated;
GRANT SELECT ON TABLE public.communities TO authenticated;
GRANT SELECT ON TABLE public.community_members TO authenticated;
GRANT ALL ON TABLE public.communities TO service_role;
GRANT ALL ON TABLE public.community_members TO service_role;

DROP POLICY IF EXISTS "Authenticated users can browse communities" ON public.communities;
CREATE POLICY "Authenticated users can browse communities" ON public.communities
  FOR SELECT TO authenticated USING (true);

DROP POLICY IF EXISTS "Users can see their own community membership" ON public.community_members;
CREATE POLICY "Users can see their own community membership" ON public.community_members
  FOR SELECT TO authenticated USING (auth.uid() = user_id);

CREATE OR REPLACE FUNCTION public.create_community(p_name text, p_interest_id text)
RETURNS text
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_slug text;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  IF p_interest_id IS NULL
    OR p_interest_id !~ '^[a-z0-9_]{3,32}$'
    OR NOT EXISTS (SELECT 1 FROM public.interests WHERE id = p_interest_id) THEN
    RAISE EXCEPTION 'invalid_interest' USING ERRCODE = 'P0001';
  END IF;

  v_slug := lower(regexp_replace(btrim(p_name), '[^a-zA-Z0-9]+', '_', 'g'));
  v_slug := trim(both '_' from v_slug);

  IF char_length(btrim(p_name)) NOT BETWEEN 3 AND 60
    OR v_slug !~ '^[a-z0-9_]{3,32}$' THEN
    RAISE EXCEPTION 'invalid_community_name' USING ERRCODE = 'P0001';
  END IF;

  IF EXISTS (SELECT 1 FROM public.communities WHERE id = v_slug) THEN
    RAISE EXCEPTION 'community_name_taken' USING ERRCODE = 'P0001';
  END IF;

  INSERT INTO public.communities (id, name, visibility, interest_id, owner_id)
  VALUES (v_slug, btrim(p_name), 'PUBLIC', p_interest_id, me);

  INSERT INTO public.community_members (community_id, user_id, role, status)
  VALUES (v_slug, me, 'OWNER', 'ACTIVE');

  RETURN v_slug;
END;
$$;

CREATE OR REPLACE FUNCTION public.create_room(
  p_name text,
  p_community_id text,
  p_room_type text DEFAULT 'TEXT'
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_room_id uuid;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  IF p_name IS NULL OR char_length(btrim(p_name)) NOT BETWEEN 1 AND 80 THEN
    RAISE EXCEPTION 'invalid_room_name' USING ERRCODE = 'P0001';
  END IF;

  IF coalesce(p_room_type, 'TEXT') NOT IN ('TEXT', 'VOICE') THEN
    RAISE EXCEPTION 'invalid_room_type' USING ERRCODE = 'P0001';
  END IF;

  IF p_community_id IS NULL OR NOT EXISTS (
    SELECT 1 FROM public.communities
    WHERE id = p_community_id AND visibility = 'PUBLIC'
  ) THEN
    RAISE EXCEPTION 'invalid_community' USING ERRCODE = 'P0001';
  END IF;

  INSERT INTO public.rooms (community_id, name, room_type, is_direct)
  VALUES (p_community_id, btrim(p_name), coalesce(p_room_type, 'TEXT'), false)
  RETURNING id INTO v_room_id;

  INSERT INTO public.room_members (room_id, user_id)
  VALUES (v_room_id, me)
  ON CONFLICT DO NOTHING;

  INSERT INTO public.community_members (community_id, user_id, role, status)
  VALUES (p_community_id, me, 'MEMBER', 'ACTIVE')
  ON CONFLICT DO NOTHING;

  RETURN v_room_id;
END;
$$;

REVOKE ALL ON FUNCTION public.create_community(text, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.create_room(text, text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.create_community(text, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.create_room(text, text, text) TO authenticated;
GRANT ALL ON FUNCTION public.create_community(text, text) TO service_role;
GRANT ALL ON FUNCTION public.create_room(text, text, text) TO service_role;

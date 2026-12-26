-- Room identity v2: interest catalog tables, exactly-3 room interests,
-- room picture bucket, and updated room RPCs. Additive; the seed data for
-- the catalog is applied by the owner from
-- backend/supabase/seed-data/interest_catalog.csv (see apply script note
-- in docs/BETA3_PART2_TODAY.local.md / OWNER QUEUE).

-- ---------------------------------------------------------------------------
-- Interest catalog (owned by migrations only; clients read)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.interest_categories (
  id text PRIMARY KEY CHECK (id ~ '^[a-z0-9_]{3,32}$'),
  label text NOT NULL,
  sort_order int NOT NULL DEFAULT 0
);

ALTER TABLE public.interests
  ADD COLUMN IF NOT EXISTS category_id text REFERENCES public.interest_categories(id),
  ADD COLUMN IF NOT EXISTS is_active boolean NOT NULL DEFAULT true;

CREATE INDEX IF NOT EXISTS interests_category_idx
  ON public.interests (category_id, label);

ALTER TABLE public.interest_categories ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.interest_categories FROM anon;
REVOKE ALL ON TABLE public.interest_categories FROM authenticated;
GRANT SELECT ON TABLE public.interest_categories TO authenticated;
GRANT ALL ON TABLE public.interest_categories TO service_role;

DROP POLICY IF EXISTS "Signed-in users can read interest categories" ON public.interest_categories;
CREATE POLICY "Signed-in users can read interest categories" ON public.interest_categories
  FOR SELECT TO authenticated
  USING (true);

-- Category rows first (so the legacy mapping below can reference them).
INSERT INTO public.interest_categories (id, label, sort_order) VALUES
  ('ai_data', 'AI and Data', 6),
  ('anime_manga', 'Anime and Manga', 4),
  ('art_design', 'Art and Design', 12),
  ('books_writing', 'Books and Writing', 14),
  ('career', 'Career and Jobs', 26),
  ('cars_bikes', 'Cars and Bikes', 21),
  ('creators', 'Content Creation', 27),
  ('education', 'Education and Study', 9),
  ('fashion_beauty', 'Fashion and Beauty', 20),
  ('finance', 'Money and Finance', 8),
  ('fitness_wellness', 'Fitness and Wellness', 16),
  ('food', 'Food and Cooking', 17),
  ('gaming', 'Gaming', 1),
  ('hobbies', 'Hobbies and Making', 25),
  ('humor_social', 'Fun and Hangouts', 23),
  ('languages', 'Languages and Culture', 10),
  ('movies_tv', 'Movies and TV', 3),
  ('music', 'Music', 2),
  ('performing_arts', 'Performing Arts', 24),
  ('pets_animals', 'Pets and Animals', 19),
  ('photo_video', 'Photography and Video', 13),
  ('programming', 'Programming and Software', 5),
  ('science_space', 'Science and Space', 11),
  ('society', 'Society and Impact', 28),
  ('sports', 'Sports', 15),
  ('startups_business', 'Startups and Business', 7),
  ('tech_gadgets', 'Tech and Gadgets', 22),
  ('travel_outdoors', 'Travel and Outdoors', 18)
ON CONFLICT (id) DO UPDATE SET label = EXCLUDED.label, sort_order = EXCLUDED.sort_order;

-- Legacy id mapping from the old seed vocabulary.
UPDATE public.interests SET category_id = 'art_design' WHERE id = 'design';
UPDATE public.interests SET category_id = 'music' WHERE id = 'sound';
UPDATE public.interests SET category_id = 'programming' WHERE id = 'build';
UPDATE public.interests SET category_id = 'books_writing' WHERE id = 'writing';
UPDATE public.interests SET category_id = 'movies_tv' WHERE id = 'film';
UPDATE public.interests SET category_id = 'food' WHERE id = 'food';
UPDATE public.interests SET is_active = false WHERE id = 'default';

-- ---------------------------------------------------------------------------
-- Room interests: exactly 3 catalog interests per user-created room
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.room_interests (
  room_id uuid NOT NULL REFERENCES public.rooms(id) ON DELETE CASCADE,
  position smallint NOT NULL CHECK (position BETWEEN 1 AND 3),
  interest_id text NOT NULL REFERENCES public.interests(id) ON DELETE RESTRICT,
  CONSTRAINT room_interests_pkey PRIMARY KEY (room_id, position),
  CONSTRAINT room_interests_unique UNIQUE (room_id, interest_id)
);

CREATE INDEX IF NOT EXISTS room_interests_interest_idx
  ON public.room_interests (interest_id);

ALTER TABLE public.room_interests ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.room_interests FROM anon;
REVOKE ALL ON TABLE public.room_interests FROM authenticated;
GRANT SELECT ON TABLE public.room_interests TO authenticated;
GRANT ALL ON TABLE public.room_interests TO service_role;

DROP POLICY IF EXISTS "Signed-in users can read room interests" ON public.room_interests;
CREATE POLICY "Signed-in users can read room interests" ON public.room_interests
  FOR SELECT TO authenticated
  USING (
    EXISTS (
      SELECT 1 FROM public.rooms r
      WHERE r.id = room_interests.room_id
        AND (
          NOT coalesce(r.is_direct, false)
          OR public.is_room_member(r.id, auth.uid())
        )
    )
  );

-- Catalog listing for pickers (active only, grouped by category).
CREATE OR REPLACE FUNCTION public.list_interest_catalog()
RETURNS TABLE (
  category_id text,
  category_label text,
  category_sort int,
  interest_id text,
  interest_label text
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
BEGIN
  IF auth.uid() IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  RETURN QUERY
  SELECT
    c.id,
    c.label,
    c.sort_order,
    i.id,
    i.label
  FROM public.interest_categories c
  JOIN public.interests i ON i.category_id = c.id AND i.is_active
  ORDER BY c.sort_order ASC, c.label ASC, i.label ASC;
END;
$$;

REVOKE ALL ON FUNCTION public.list_interest_catalog() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.list_interest_catalog() TO authenticated;
GRANT ALL ON FUNCTION public.list_interest_catalog() TO service_role;

-- ---------------------------------------------------------------------------
-- Room picture storage (public bucket, admin writes only)
-- ---------------------------------------------------------------------------
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES ('room-avatars', 'room-avatars', true, 2097152, ARRAY['image/jpeg', 'image/png', 'image/webp'])
ON CONFLICT (id) DO UPDATE SET
  public = EXCLUDED.public,
  file_size_limit = EXCLUDED.file_size_limit,
  allowed_mime_types = EXCLUDED.allowed_mime_types;

CREATE OR REPLACE FUNCTION public.room_avatar_room_id(p_name text)
RETURNS uuid
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
  v_first text := split_part(p_name, '/', 1);
BEGIN
  RETURN v_first::uuid;
EXCEPTION WHEN invalid_text_representation THEN
  RETURN NULL;
END;
$$;

REVOKE ALL ON FUNCTION public.room_avatar_room_id(text) FROM PUBLIC;

DROP POLICY IF EXISTS "Room admins can upload room avatars" ON storage.objects;
CREATE POLICY "Room admins can upload room avatars" ON storage.objects
  FOR INSERT TO authenticated
  WITH CHECK (
    bucket_id = 'room-avatars'
    AND public.room_avatar_room_id(name) IS NOT NULL
    AND public.room_role_rank(coalesce(public.my_room_role(public.room_avatar_room_id(name)), 'MEMBER')) >= 2
  );

DROP POLICY IF EXISTS "Room admins can update room avatars" ON storage.objects;
CREATE POLICY "Room admins can update room avatars" ON storage.objects
  FOR UPDATE TO authenticated
  USING (
    bucket_id = 'room-avatars'
    AND public.room_avatar_room_id(name) IS NOT NULL
    AND public.room_role_rank(coalesce(public.my_room_role(public.room_avatar_room_id(name)), 'MEMBER')) >= 2
  )
  WITH CHECK (
    bucket_id = 'room-avatars'
    AND public.room_avatar_room_id(name) IS NOT NULL
    AND public.room_role_rank(coalesce(public.my_room_role(public.room_avatar_room_id(name)), 'MEMBER')) >= 2
  );

DROP POLICY IF EXISTS "Room admins can delete room avatars" ON storage.objects;
CREATE POLICY "Room admins can delete room avatars" ON storage.objects
  FOR DELETE TO authenticated
  USING (
    bucket_id = 'room-avatars'
    AND public.room_avatar_room_id(name) IS NOT NULL
    AND public.room_role_rank(coalesce(public.my_room_role(public.room_avatar_room_id(name)), 'MEMBER')) >= 2
  );

DROP POLICY IF EXISTS "Room avatars are readable" ON storage.objects;
CREATE POLICY "Room avatars are readable" ON storage.objects
  FOR SELECT TO authenticated
  USING (bucket_id = 'room-avatars');

-- Room columns for v2 identity.
ALTER TABLE public.rooms
  ADD COLUMN IF NOT EXISTS avatar_path text;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'rooms_avatar_path_valid'
  ) THEN
    ALTER TABLE public.rooms
      ADD CONSTRAINT rooms_avatar_path_valid CHECK (
        avatar_path IS NULL
        OR avatar_path ~ ('^' || id::text || '/[A-Za-z0-9._-]+$')
      );
  END IF;
END;
$$;

-- ---------------------------------------------------------------------------
-- v2 room RPCs (new signatures; Part 1 versions stay for old clients)
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.sanitize_room_text(p_text text)
RETURNS text
LANGUAGE plpgsql
IMMUTABLE
AS $$
BEGIN
  -- Strip control chars and bidi overrides (U+202A..U+202E, U+2066..U+2069).
  RETURN regexp_replace(
    coalesce(p_text, ''),
    '[[:cntrl:]' || chr(8234) || '-' || chr(8238) || chr(8294) || '-' || chr(8297) || ']',
    '', 'g'
  );
END;
$$;

REVOKE ALL ON FUNCTION public.sanitize_room_text(text) FROM PUBLIC;

CREATE OR REPLACE FUNCTION public.validate_room_interests(p_interest_ids text[])
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  v_id text;
  v_count int := 0;
BEGIN
  IF p_interest_ids IS NULL OR cardinality(p_interest_ids) <> 3 THEN
    RAISE EXCEPTION 'invalid_room_interests' USING ERRCODE = 'P0001';
  END IF;

  FOREACH v_id IN ARRAY p_interest_ids LOOP
    v_count := v_count + 1;
    IF NOT EXISTS (
      SELECT 1 FROM public.interests i
      WHERE i.id = v_id AND i.is_active
    ) THEN
      RAISE EXCEPTION 'invalid_room_interests' USING ERRCODE = 'P0001';
    END IF;
  END LOOP;

  IF (
    SELECT count(DISTINCT x) FROM unnest(p_interest_ids) AS x
  ) <> 3 THEN
    RAISE EXCEPTION 'invalid_room_interests' USING ERRCODE = 'P0001';
  END IF;
END;
$$;

REVOKE ALL ON FUNCTION public.validate_room_interests(text[]) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.validate_room_interests(text[]) TO authenticated;

CREATE OR REPLACE FUNCTION public.create_room_with_details_v2(
  p_name text,
  p_community_id text,
  p_description text DEFAULT NULL,
  p_interest_ids text[] DEFAULT '{}',
  p_rules text DEFAULT NULL,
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
  v_name text := public.sanitize_room_text(btrim(coalesce(p_name, '')));
  v_desc text := NULLIF(public.sanitize_room_text(btrim(coalesce(p_description, ''))), '');
  v_rules text := NULLIF(public.sanitize_room_text(btrim(coalesce(p_rules, ''))), '');
  v_pos int := 0;
  v_interest text;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  IF char_length(v_name) NOT BETWEEN 3 AND 40 THEN
    RAISE EXCEPTION 'invalid_room_name' USING ERRCODE = 'P0001';
  END IF;
  IF coalesce(p_room_type, 'TEXT') NOT IN ('TEXT', 'VOICE') THEN
    RAISE EXCEPTION 'invalid_room_type' USING ERRCODE = 'P0001';
  END IF;
  IF v_desc IS NOT NULL AND char_length(v_desc) > 280 THEN
    RAISE EXCEPTION 'invalid_room_description' USING ERRCODE = 'P0001';
  END IF;
  IF v_rules IS NOT NULL AND char_length(v_rules) > 600 THEN
    RAISE EXCEPTION 'invalid_room_rules' USING ERRCODE = 'P0001';
  END IF;

  PERFORM public.validate_room_interests(p_interest_ids);

  IF p_community_id IS NULL OR NOT EXISTS (
    SELECT 1 FROM public.communities
    WHERE id = p_community_id AND visibility = 'PUBLIC'
  ) THEN
    RAISE EXCEPTION 'invalid_community' USING ERRCODE = 'P0001';
  END IF;

  INSERT INTO public.rooms (community_id, name, room_type, is_direct, description, tags, rules, created_by)
  VALUES (p_community_id, v_name, coalesce(p_room_type, 'TEXT'), false, v_desc, '{}', v_rules, me)
  RETURNING id INTO v_room_id;

  FOREACH v_interest IN ARRAY p_interest_ids LOOP
    v_pos := v_pos + 1;
    INSERT INTO public.room_interests (room_id, position, interest_id)
    VALUES (v_room_id, v_pos, v_interest);
  END LOOP;

  INSERT INTO public.room_members (room_id, user_id, role)
  VALUES (v_room_id, me, 'OWNER')
  ON CONFLICT DO NOTHING;

  INSERT INTO public.community_members (community_id, user_id, role, status)
  VALUES (p_community_id, me, 'MEMBER', 'ACTIVE')
  ON CONFLICT DO NOTHING;

  PERFORM public.post_system_message(v_room_id, v_name || ' room created');
  RETURN v_room_id;
END;
$$;

REVOKE ALL ON FUNCTION public.create_room_with_details_v2(text, text, text, text[], text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.create_room_with_details_v2(text, text, text, text[], text, text) TO authenticated;
GRANT ALL ON FUNCTION public.create_room_with_details_v2(text, text, text, text[], text, text) TO service_role;

-- Settings v2: name/description/interests in one call (admins; platform rooms rejected).
CREATE OR REPLACE FUNCTION public.update_room_settings_v2(
  p_room uuid,
  p_name text DEFAULT NULL,
  p_description text DEFAULT NULL,
  p_interest_ids text[] DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_role text := public.my_room_role(p_room);
  v_name text := NULLIF(public.sanitize_room_text(btrim(coalesce(p_name, ''))), '');
  v_desc text := CASE WHEN p_description IS NULL THEN NULL
                      ELSE NULLIF(public.sanitize_room_text(btrim(p_description)), '') END;
  v_interest text;
  v_pos int := 0;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF v_role IS NULL OR public.room_role_rank(v_role) < 2 THEN
    RAISE EXCEPTION 'not_room_admin';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM public.room_members WHERE room_id = p_room AND role = 'OWNER') THEN
    RAISE EXCEPTION 'platform_room_readonly';
  END IF;

  IF v_name IS NOT NULL AND char_length(v_name) NOT BETWEEN 3 AND 40 THEN
    RAISE EXCEPTION 'invalid_room_name' USING ERRCODE = 'P0001';
  END IF;
  IF v_desc IS NOT NULL AND char_length(v_desc) > 280 THEN
    RAISE EXCEPTION 'invalid_room_description' USING ERRCODE = 'P0001';
  END IF;
  IF p_interest_ids IS NOT NULL THEN
    PERFORM public.validate_room_interests(p_interest_ids);
  END IF;

  UPDATE public.rooms SET
    name = coalesce(v_name, name),
    description = coalesce(v_desc, description)
  WHERE id = p_room;

  IF p_interest_ids IS NOT NULL THEN
    DELETE FROM public.room_interests WHERE room_id = p_room;
    FOREACH v_interest IN ARRAY p_interest_ids LOOP
      v_pos := v_pos + 1;
      INSERT INTO public.room_interests (room_id, position, interest_id)
      VALUES (p_room, v_pos, v_interest);
    END LOOP;
  END IF;

  PERFORM public.post_system_message(p_room, 'Room info updated');
END;
$$;

CREATE OR REPLACE FUNCTION public.set_room_avatar(p_room uuid, p_path text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_role text := public.my_room_role(p_room);
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF v_role IS NULL OR public.room_role_rank(v_role) < 2 THEN
    RAISE EXCEPTION 'not_room_admin';
  END IF;
  IF p_path IS NULL OR p_path !~ ('^' || p_room::text || '/[A-Za-z0-9._-]+$') THEN
    RAISE EXCEPTION 'invalid_room_avatar_path' USING ERRCODE = 'P0001';
  END IF;
  IF NOT EXISTS (
    SELECT 1 FROM storage.objects
    WHERE bucket_id = 'room-avatars' AND name = p_path
  ) THEN
    RAISE EXCEPTION 'invalid_room_avatar_path' USING ERRCODE = 'P0001';
  END IF;

  UPDATE public.rooms SET avatar_path = p_path WHERE id = p_room;
  PERFORM public.post_system_message(p_room, 'Room picture updated');
END;
$$;

REVOKE ALL ON FUNCTION public.update_room_settings_v2(uuid, text, text, text[]) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.set_room_avatar(uuid, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.update_room_settings_v2(uuid, text, text, text[]) TO authenticated;
GRANT EXECUTE ON FUNCTION public.set_room_avatar(uuid, text) TO authenticated;

-- Room summary v2: identity + interests + owner/admin people (public rooms
-- readable by any signed-in user; DMs members only, reduced shape).
CREATE OR REPLACE FUNCTION public.get_room_summary_v2(p_room uuid)
RETURNS TABLE (
  id uuid,
  name text,
  room_type text,
  community_id text,
  avatar_path text,
  description text,
  tags text[],
  interests text[],
  rules text,
  calls_enabled boolean,
  member_count bigint,
  my_role text,
  joined boolean,
  is_direct_flag boolean,
  owner_id uuid,
  owner_username text,
  owner_display_name text,
  owner_avatar_url text,
  admins jsonb
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  RETURN QUERY
  WITH owner_row AS (
    SELECT rm.user_id, p.username, p.display_name, p.avatar_url
    FROM public.room_members rm
    JOIN public.profiles p ON p.id = rm.user_id
    WHERE rm.room_id = p_room AND rm.role = 'OWNER'
    LIMIT 1
  ), admin_rows AS (
    SELECT coalesce(jsonb_agg(
      jsonb_build_object(
        'user_id', rm.user_id,
        'username', p.username,
        'display_name', p.display_name,
        'avatar_url', p.avatar_url
      ) ORDER BY p.username
    ), '[]'::jsonb) AS admins
    FROM public.room_members rm
    JOIN public.profiles p ON p.id = rm.user_id
    WHERE rm.room_id = p_room AND rm.role = 'ADMIN'
  )
  SELECT
    r.id,
    r.name::text,
    r.room_type::text,
    r.community_id::text,
    r.avatar_path,
    r.description::text,
    coalesce(r.tags, '{}'),
    coalesce((
      SELECT array_agg(ri.interest_id ORDER BY ri.position)
      FROM public.room_interests ri
      WHERE ri.room_id = r.id
    ), '{}'),
    r.rules::text,
    coalesce(r.calls_enabled, false),
    (SELECT count(*) FROM public.room_members rm WHERE rm.room_id = r.id),
    (SELECT rm.role FROM public.room_members rm WHERE rm.room_id = r.id AND rm.user_id = me),
    EXISTS (SELECT 1 FROM public.room_members rm2 WHERE rm2.room_id = r.id AND rm2.user_id = me),
    coalesce(r.is_direct, false),
    owner_row.user_id,
    owner_row.username::text,
    owner_row.display_name::text,
    owner_row.avatar_url,
    admin_rows.admins
  FROM public.rooms r
  LEFT JOIN owner_row ON true
  CROSS JOIN admin_rows
  WHERE r.id = p_room
    AND (
      NOT coalesce(r.is_direct, false)
      OR EXISTS (SELECT 1 FROM public.room_members rm3 WHERE rm3.room_id = r.id AND rm3.user_id = me)
    );
END;
$$;

REVOKE ALL ON FUNCTION public.get_room_summary_v2(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_room_summary_v2(uuid) TO authenticated;
GRANT ALL ON FUNCTION public.get_room_summary_v2(uuid) TO service_role;

-- Discovery v2: identity fields + interest filter (tag param kept for
-- compatibility but matches catalog interests).
CREATE OR REPLACE FUNCTION public.discover_rooms_v2(
  p_tag text DEFAULT NULL,
  p_interest text DEFAULT NULL,
  p_query text DEFAULT NULL,
  p_limit integer DEFAULT 20,
  p_offset integer DEFAULT 0
)
RETURNS TABLE (
  id uuid,
  name text,
  room_type text,
  community_id text,
  avatar_path text,
  description text,
  interests text[],
  member_count bigint,
  last_activity_at timestamptz,
  joined boolean
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_limit integer := least(greatest(coalesce(p_limit, 20), 1), 50);
  v_offset integer := least(greatest(coalesce(p_offset, 0), 0), 100);
  v_tag text := NULLIF(lower(btrim(coalesce(p_tag, ''))), '');
  v_interest text := NULLIF(btrim(coalesce(p_interest, '')), '');
  v_query text := NULLIF(btrim(coalesce(p_query, '')), '');
  v_prefix text;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  IF v_query IS NOT NULL THEN
    v_prefix := replace(replace(replace(lower(v_query), '\', '\\'), '%', '\%'), '_', '\_');
  END IF;

  RETURN QUERY
  SELECT
    r.id,
    r.name::text,
    r.room_type::text,
    r.community_id::text,
    r.avatar_path,
    r.description::text,
    coalesce((
      SELECT array_agg(ri.interest_id ORDER BY ri.position)
      FROM public.room_interests ri
      WHERE ri.room_id = r.id
    ), '{}'),
    (SELECT count(*) FROM public.room_members rm WHERE rm.room_id = r.id),
    (SELECT max(m.created_at) FROM public.messages m WHERE m.room_id = r.id),
    EXISTS (SELECT 1 FROM public.room_members rm2 WHERE rm2.room_id = r.id AND rm2.user_id = me)
  FROM public.rooms r
  JOIN public.communities c ON c.id = r.community_id
  WHERE coalesce(r.is_direct, false) = false
    AND c.visibility = 'PUBLIC'
    AND (
      v_tag IS NULL
      OR coalesce(r.tags, '{}') @> ARRAY[v_tag]
      OR EXISTS (
        SELECT 1 FROM public.room_interests ri
        WHERE ri.room_id = r.id AND ri.interest_id = v_tag
      )
    )
    AND (
      v_interest IS NULL
      OR r.community_id = v_interest
      OR EXISTS (
        SELECT 1 FROM public.room_interests ri2
        WHERE ri2.room_id = r.id AND ri2.interest_id = v_interest
      )
    )
    AND (v_query IS NULL OR lower(r.name) LIKE '%' || v_prefix || '%')
  ORDER BY r.name ASC
  LIMIT v_limit
  OFFSET v_offset;
END;
$$;

REVOKE ALL ON FUNCTION public.discover_rooms_v2(text, text, text, integer, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.discover_rooms_v2(text, text, text, integer, integer) TO authenticated;
GRANT ALL ON FUNCTION public.discover_rooms_v2(text, text, text, integer, integer) TO service_role;

-- Ownership transfer on account deletion (runs before profiles/auth delete):
-- earliest admin becomes owner, else earliest member; empty rooms archive.
CREATE OR REPLACE FUNCTION public.transfer_room_ownership(p_user uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  r record;
  v_successor uuid;
BEGIN
  FOR r IN
    SELECT rm.room_id FROM public.room_members rm
    WHERE rm.user_id = p_user AND rm.role = 'OWNER'
  LOOP
    SELECT rm2.user_id INTO v_successor
    FROM public.room_members rm2
    WHERE rm2.room_id = r.room_id AND rm2.user_id <> p_user
    ORDER BY
      CASE WHEN rm2.role = 'ADMIN' THEN 0 ELSE 1 END,
      rm2.joined_at ASC
    LIMIT 1;

    IF v_successor IS NOT NULL THEN
      UPDATE public.room_members SET role = 'OWNER'
      WHERE room_id = r.room_id AND user_id = v_successor;
      PERFORM public.post_system_message(r.room_id, 'Room ownership transferred');
    ELSE
      UPDATE public.rooms
      SET description = 'Archived room',
          community_id = community_id
      WHERE id = r.room_id;
    END IF;
  END LOOP;
END;
$$;

REVOKE ALL ON FUNCTION public.transfer_room_ownership(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.transfer_room_ownership(uuid) TO service_role;

CREATE OR REPLACE FUNCTION public.delete_my_account()
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'not_authenticated';
  END IF;

  PERFORM public.transfer_room_ownership(me);

  UPDATE public.messages
  SET sender_id = NULL,
      sender_name = 'Deleted user',
      sender_avatar_url = NULL
  WHERE sender_id = me;

  DELETE FROM public.room_read_state WHERE user_id = me;
  DELETE FROM public.message_reactions WHERE user_id = me;
  DELETE FROM public.message_receipts WHERE user_id = me;

  DELETE FROM public.profiles WHERE id = me;
  DELETE FROM auth.users WHERE id = me;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_account() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.delete_my_account() FROM anon;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated;

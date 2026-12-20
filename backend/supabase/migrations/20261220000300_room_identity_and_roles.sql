-- Room identity and moderation: description, tags, rules, member roles,
-- room bans, and definer RPCs for settings, membership and discovery.
-- Additive; platform rooms stay ownerless and read-only for users.

ALTER TABLE public.rooms
  ADD COLUMN IF NOT EXISTS description varchar(280),
  ADD COLUMN IF NOT EXISTS tags text[] NOT NULL DEFAULT '{}',
  ADD COLUMN IF NOT EXISTS rules varchar(600),
  ADD COLUMN IF NOT EXISTS calls_enabled boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS created_by uuid REFERENCES auth.users(id) ON DELETE SET NULL;

CREATE OR REPLACE FUNCTION public.validate_room_tags()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
DECLARE
  v_tag text;
BEGIN
  IF cardinality(NEW.tags) > 5 THEN
    RAISE EXCEPTION 'invalid_room_tags';
  END IF;
  FOREACH v_tag IN ARRAY NEW.tags LOOP
    IF v_tag !~ '^[a-z0-9_]{2,24}$' THEN
      RAISE EXCEPTION 'invalid_room_tags';
    END IF;
  END LOOP;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS rooms_validate_tags ON public.rooms;
CREATE TRIGGER rooms_validate_tags
  BEFORE INSERT OR UPDATE OF tags ON public.rooms
  FOR EACH ROW EXECUTE FUNCTION public.validate_room_tags();

ALTER TABLE public.room_members
  ADD COLUMN IF NOT EXISTS role text NOT NULL DEFAULT 'MEMBER';

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'room_members_role_valid'
  ) THEN
    ALTER TABLE public.room_members
      ADD CONSTRAINT room_members_role_valid
      CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER'));
  END IF;
END;
$$;

CREATE INDEX IF NOT EXISTS room_members_room_role_idx
  ON public.room_members (room_id, role);

CREATE TABLE IF NOT EXISTS public.room_bans (
  room_id uuid NOT NULL REFERENCES public.rooms(id) ON DELETE CASCADE,
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  banned_by uuid REFERENCES auth.users(id) ON DELETE SET NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT room_bans_pkey PRIMARY KEY (room_id, user_id)
);

CREATE INDEX IF NOT EXISTS room_bans_user_idx ON public.room_bans (user_id, room_id);

ALTER TABLE public.room_bans ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.room_bans FROM anon;
REVOKE ALL ON TABLE public.room_bans FROM authenticated;
GRANT SELECT ON TABLE public.room_bans TO authenticated;
GRANT ALL ON TABLE public.room_bans TO service_role;

DROP POLICY IF EXISTS "Members can read room bans" ON public.room_bans;
CREATE POLICY "Members can read room bans" ON public.room_bans
  FOR SELECT TO authenticated
  USING (public.is_room_member(room_id, auth.uid()));

-- Helpers used by the RPCs below.

CREATE OR REPLACE FUNCTION public.my_room_role(p_room uuid)
RETURNS text
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT rm.role
  FROM public.room_members rm
  WHERE rm.room_id = p_room AND rm.user_id = auth.uid();
$$;

CREATE OR REPLACE FUNCTION public.room_role_rank(p_role text)
RETURNS integer
LANGUAGE sql
IMMUTABLE
SET search_path TO ''
AS $$
  SELECT CASE p_role
           WHEN 'OWNER' THEN 3
           WHEN 'ADMIN' THEN 2
           ELSE 1
         END;
$$;

REVOKE ALL ON FUNCTION public.my_room_role(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.room_role_rank(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.my_room_role(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.room_role_rank(text) TO authenticated;

-- Room join policy also rejects banned users.
CREATE OR REPLACE FUNCTION public.is_room_banned(p_room uuid, p_user uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.room_bans rb
    WHERE rb.room_id = p_room AND rb.user_id = p_user
  );
$$;

REVOKE ALL ON FUNCTION public.is_room_banned(uuid, uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_room_banned(uuid, uuid) TO authenticated;

DROP POLICY IF EXISTS "Users can join public rooms" ON public.room_members;
CREATE POLICY "Users can join public rooms" ON public.room_members
  FOR INSERT TO authenticated
  WITH CHECK (
    auth.uid() = user_id
    AND NOT public.is_room_banned(room_members.room_id, auth.uid())
    AND EXISTS (
      SELECT 1
      FROM public.rooms r
      JOIN public.communities c ON c.id = r.community_id
      WHERE r.id = room_members.room_id
        AND r.is_direct = false
        AND c.visibility = 'PUBLIC'
    )
  );

-- Belt and suspenders: reject banned rejoins even if a policy is bypassed
-- by a future definer path.
CREATE OR REPLACE FUNCTION public.reject_banned_room_join()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
BEGIN
  IF public.is_room_banned(NEW.room_id, NEW.user_id) THEN
    RAISE EXCEPTION 'room_ban_active';
  END IF;
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS room_members_ban_guard ON public.room_members;
CREATE TRIGGER room_members_ban_guard
  BEFORE INSERT ON public.room_members
  FOR EACH ROW EXECUTE FUNCTION public.reject_banned_room_join();

-- Create a room with identity details (additive peer of create_room).
CREATE OR REPLACE FUNCTION public.create_room_with_details(
  p_name text,
  p_community_id text,
  p_room_type text DEFAULT 'TEXT',
  p_description text DEFAULT NULL,
  p_tags text[] DEFAULT '{}',
  p_rules text DEFAULT NULL
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_room_id uuid;
  v_tags text[] := coalesce(p_tags, '{}');
  v_tag text;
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

  IF p_description IS NOT NULL AND char_length(p_description) > 280 THEN
    RAISE EXCEPTION 'invalid_room_description' USING ERRCODE = 'P0001';
  END IF;

  IF p_rules IS NOT NULL AND char_length(p_rules) > 600 THEN
    RAISE EXCEPTION 'invalid_room_rules' USING ERRCODE = 'P0001';
  END IF;

  IF cardinality(v_tags) > 5 THEN
    RAISE EXCEPTION 'invalid_room_tags' USING ERRCODE = 'P0001';
  END IF;

  FOREACH v_tag IN ARRAY v_tags LOOP
    IF v_tag !~ '^[a-z0-9_]{2,24}$' THEN
      RAISE EXCEPTION 'invalid_room_tags' USING ERRCODE = 'P0001';
    END IF;
  END LOOP;

  IF p_community_id IS NULL OR NOT EXISTS (
    SELECT 1 FROM public.communities
    WHERE id = p_community_id AND visibility = 'PUBLIC'
  ) THEN
    RAISE EXCEPTION 'invalid_community' USING ERRCODE = 'P0001';
  END IF;

  INSERT INTO public.rooms (community_id, name, room_type, is_direct, description, tags, rules, created_by)
  VALUES (p_community_id, btrim(p_name), coalesce(p_room_type, 'TEXT'), false, p_description, v_tags, p_rules, me)
  RETURNING id INTO v_room_id;

  INSERT INTO public.room_members (room_id, user_id, role)
  VALUES (v_room_id, me, 'OWNER')
  ON CONFLICT DO NOTHING;

  INSERT INTO public.community_members (community_id, user_id, role, status)
  VALUES (p_community_id, me, 'MEMBER', 'ACTIVE')
  ON CONFLICT DO NOTHING;

  RETURN v_room_id;
END;
$$;

REVOKE ALL ON FUNCTION public.create_room_with_details(text, text, text, text, text[], text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.create_room_with_details(text, text, text, text, text[], text) TO authenticated;
GRANT ALL ON FUNCTION public.create_room_with_details(text, text, text, text, text[], text) TO service_role;

-- Settings: OWNER/ADMIN only; platform rooms (no OWNER member) rejected.
CREATE OR REPLACE FUNCTION public.update_room_settings(
  p_room uuid,
  p_description text DEFAULT NULL,
  p_tags text[] DEFAULT NULL,
  p_rules text DEFAULT NULL,
  p_calls_enabled boolean DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_role text := public.my_room_role(p_room);
  v_tag text;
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

  IF p_description IS NOT NULL AND char_length(p_description) > 280 THEN
    RAISE EXCEPTION 'invalid_room_description' USING ERRCODE = 'P0001';
  END IF;
  IF p_rules IS NOT NULL AND char_length(p_rules) > 600 THEN
    RAISE EXCEPTION 'invalid_room_rules' USING ERRCODE = 'P0001';
  END IF;
  IF p_tags IS NOT NULL THEN
    IF cardinality(p_tags) > 5 THEN
      RAISE EXCEPTION 'invalid_room_tags' USING ERRCODE = 'P0001';
    END IF;
    FOREACH v_tag IN ARRAY p_tags LOOP
      IF v_tag !~ '^[a-z0-9_]{2,24}$' THEN
        RAISE EXCEPTION 'invalid_room_tags' USING ERRCODE = 'P0001';
      END IF;
    END LOOP;
  END IF;

  UPDATE public.rooms SET
    description = coalesce(p_description, description),
    tags = coalesce(p_tags, tags),
    rules = coalesce(p_rules, rules),
    calls_enabled = coalesce(p_calls_enabled, calls_enabled)
  WHERE id = p_room;
END;
$$;

CREATE OR REPLACE FUNCTION public.set_room_member_role(p_room uuid, p_user uuid, p_role text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF public.my_room_role(p_room) <> 'OWNER' THEN
    RAISE EXCEPTION 'not_room_owner';
  END IF;
  IF p_role NOT IN ('ADMIN', 'MEMBER') THEN
    RAISE EXCEPTION 'invalid_role';
  END IF;
  IF p_user = me THEN
    RAISE EXCEPTION 'invalid_role_change';
  END IF;

  UPDATE public.room_members
  SET role = p_role
  WHERE room_id = p_room AND user_id = p_user;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.remove_room_member(p_room uuid, p_user uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_actor_role text := public.my_room_role(p_room);
  v_target_role text;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF v_actor_role IS NULL OR public.room_role_rank(v_actor_role) < 2 THEN
    RAISE EXCEPTION 'not_room_admin';
  END IF;

  SELECT role INTO v_target_role
  FROM public.room_members
  WHERE room_id = p_room AND user_id = p_user;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
  IF public.room_role_rank(v_target_role) >= public.room_role_rank(v_actor_role) THEN
    RAISE EXCEPTION 'cannot_remove_member';
  END IF;

  DELETE FROM public.room_members
  WHERE room_id = p_room AND user_id = p_user;
END;
$$;

CREATE OR REPLACE FUNCTION public.ban_room_member(p_room uuid, p_user uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_actor_role text := public.my_room_role(p_room);
  v_target_role text;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF v_actor_role IS NULL OR public.room_role_rank(v_actor_role) < 2 THEN
    RAISE EXCEPTION 'not_room_admin';
  END IF;

  SELECT role INTO v_target_role
  FROM public.room_members
  WHERE room_id = p_room AND user_id = p_user;
  IF v_target_role IS NOT NULL
     AND public.room_role_rank(v_target_role) >= public.room_role_rank(v_actor_role) THEN
    RAISE EXCEPTION 'cannot_ban_member';
  END IF;
  IF p_user = me THEN
    RAISE EXCEPTION 'cannot_ban_member';
  END IF;

  INSERT INTO public.room_bans (room_id, user_id, banned_by)
  VALUES (p_room, p_user, me)
  ON CONFLICT (room_id, user_id) DO NOTHING;

  DELETE FROM public.room_members
  WHERE room_id = p_room AND user_id = p_user;
END;
$$;

CREATE OR REPLACE FUNCTION public.delete_room_message(p_message uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_room uuid;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  SELECT room_id INTO v_room FROM public.messages WHERE id = p_message;
  IF v_room IS NULL THEN
    RAISE EXCEPTION 'message_not_found';
  END IF;

  IF public.room_role_rank(coalesce(public.my_room_role(v_room), 'MEMBER')) < 2 THEN
    RAISE EXCEPTION 'not_room_admin';
  END IF;

  UPDATE public.messages
  SET body = '', media_path = NULL, media_mime = NULL, media_size_bytes = NULL,
      media_duration_ms = NULL, payload = '{}'::jsonb, deleted_at = now()
  WHERE id = p_message AND deleted_at IS NULL;
END;
$$;

REVOKE ALL ON FUNCTION public.update_room_settings(uuid, text, text[], text, boolean) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.set_room_member_role(uuid, uuid, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.remove_room_member(uuid, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.ban_room_member(uuid, uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.delete_room_message(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.update_room_settings(uuid, text, text[], text, boolean) TO authenticated;
GRANT EXECUTE ON FUNCTION public.set_room_member_role(uuid, uuid, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.remove_room_member(uuid, uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.ban_room_member(uuid, uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.delete_room_message(uuid) TO authenticated;

-- Room summary for the About sheet: public rooms for any signed-in user,
-- direct rooms for members only.
CREATE OR REPLACE FUNCTION public.get_room_summary(p_room uuid)
RETURNS TABLE (
  id uuid,
  name text,
  room_type text,
  community_id text,
  description text,
  tags text[],
  rules text,
  calls_enabled boolean,
  member_count bigint,
  my_role text,
  joined boolean,
  is_direct_flag boolean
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
  SELECT
    r.id,
    r.name::text,
    r.room_type::text,
    r.community_id::text,
    r.description::text,
    coalesce(r.tags, '{}'),
    r.rules::text,
    coalesce(r.calls_enabled, false),
    (SELECT count(*) FROM public.room_members rm WHERE rm.room_id = r.id),
    (SELECT rm.role FROM public.room_members rm WHERE rm.room_id = r.id AND rm.user_id = me),
    EXISTS (SELECT 1 FROM public.room_members rm2 WHERE rm2.room_id = r.id AND rm2.user_id = me),
    coalesce(r.is_direct, false)
  FROM public.rooms r
  WHERE r.id = p_room
    AND (
      NOT coalesce(r.is_direct, false)
      OR EXISTS (SELECT 1 FROM public.room_members rm3 WHERE rm3.room_id = r.id AND rm3.user_id = me)
    );
END;
$$;

CREATE OR REPLACE FUNCTION public.get_room_members(
  p_room uuid,
  p_limit integer DEFAULT 50,
  p_before timestamptz DEFAULT NULL
)
RETURNS TABLE (
  user_id uuid,
  username text,
  display_name text,
  avatar_url text,
  role text,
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
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF NOT public.is_room_member(p_room, me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;

  RETURN QUERY
  SELECT
    rm.user_id,
    p.username::text,
    p.display_name::text,
    p.avatar_url,
    coalesce(rm.role, 'MEMBER')::text,
    rm.joined_at
  FROM public.room_members rm
  JOIN public.profiles p ON p.id = rm.user_id
  WHERE rm.room_id = p_room
    AND (p_before IS NULL OR rm.joined_at < p_before)
    AND NOT public.is_blocked_between(me, rm.user_id)
  ORDER BY rm.joined_at DESC
  LIMIT least(greatest(coalesce(p_limit, 50), 1), 100);
END;
$$;

CREATE OR REPLACE FUNCTION public.discover_rooms(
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
  description text,
  tags text[],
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
    r.description::text,
    coalesce(r.tags, '{}'),
    (SELECT count(*) FROM public.room_members rm WHERE rm.room_id = r.id),
    (SELECT max(m.created_at) FROM public.messages m WHERE m.room_id = r.id),
    EXISTS (SELECT 1 FROM public.room_members rm2 WHERE rm2.room_id = r.id AND rm2.user_id = me)
  FROM public.rooms r
  JOIN public.communities c ON c.id = r.community_id
  WHERE coalesce(r.is_direct, false) = false
    AND c.visibility = 'PUBLIC'
    AND (v_tag IS NULL OR r.tags @> ARRAY[v_tag])
    AND (v_interest IS NULL OR r.community_id = v_interest)
    AND (v_query IS NULL OR lower(r.name) LIKE '%' || v_prefix || '%')
  ORDER BY r.name ASC
  LIMIT v_limit
  OFFSET v_offset;
END;
$$;

REVOKE ALL ON FUNCTION public.get_room_summary(uuid) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.get_room_members(uuid, integer, timestamptz) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.discover_rooms(text, text, text, integer, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_room_summary(uuid) TO authenticated;
GRANT EXECUTE ON FUNCTION public.get_room_members(uuid, integer, timestamptz) TO authenticated;
GRANT EXECUTE ON FUNCTION public.discover_rooms(text, text, text, integer, integer) TO authenticated;
GRANT ALL ON FUNCTION public.get_room_summary(uuid) TO service_role;
GRANT ALL ON FUNCTION public.get_room_members(uuid, integer, timestamptz) TO service_role;
GRANT ALL ON FUNCTION public.discover_rooms(text, text, text, integer, integer) TO service_role;

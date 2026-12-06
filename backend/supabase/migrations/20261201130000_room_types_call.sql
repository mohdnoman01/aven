CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;

DO $$
BEGIN
  IF EXISTS (
    SELECT 1
    FROM pg_constraint
    WHERE conname = 'rooms_room_type_check'
      AND conrelid = 'public.rooms'::regclass
  ) THEN
    ALTER TABLE public.rooms DROP CONSTRAINT rooms_room_type_check;
  END IF;
END;
$$;

ALTER TABLE public.rooms
  ADD CONSTRAINT rooms_room_type_check
  CHECK (room_type IN ('TEXT', 'VOICE', 'CALL'));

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
  v_type text := upper(coalesce(p_room_type, 'TEXT'));
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  IF p_name IS NULL OR char_length(btrim(p_name)) NOT BETWEEN 1 AND 80 THEN
    RAISE EXCEPTION 'invalid_room_name' USING ERRCODE = 'P0001';
  END IF;

  IF v_type NOT IN ('TEXT', 'VOICE', 'CALL') THEN
    RAISE EXCEPTION 'invalid_room_type' USING ERRCODE = 'P0001';
  END IF;

  IF p_community_id IS NULL OR NOT EXISTS (
    SELECT 1 FROM public.communities
    WHERE id = p_community_id AND visibility = 'PUBLIC'
  ) THEN
    RAISE EXCEPTION 'invalid_community' USING ERRCODE = 'P0001';
  END IF;

  INSERT INTO public.rooms (community_id, name, room_type, is_direct)
  VALUES (p_community_id, btrim(p_name), v_type, false)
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

REVOKE ALL ON FUNCTION public.create_room(text, text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.create_room(text, text, text) TO authenticated;
GRANT ALL ON FUNCTION public.create_room(text, text, text) TO service_role;

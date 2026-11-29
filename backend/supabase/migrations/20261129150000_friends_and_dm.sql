ALTER TABLE public.rooms ADD COLUMN IF NOT EXISTS is_direct boolean NOT NULL DEFAULT false;
ALTER TABLE public.rooms ADD COLUMN IF NOT EXISTS dm_key text;

CREATE UNIQUE INDEX IF NOT EXISTS rooms_dm_key_unique
  ON public.rooms (dm_key);

CREATE TABLE IF NOT EXISTS public.friendships (
  "id" uuid NOT NULL DEFAULT gen_random_uuid(),
  "user_id" uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  "friend_id" uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  "status" text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'BLOCKED')),
  "created_at" timestamptz NOT NULL DEFAULT now(),
  "updated_at" timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT "friendships_pkey" PRIMARY KEY (id),
  CONSTRAINT "friendships_no_self" CHECK (user_id <> friend_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS friendships_pair_unique
  ON public.friendships (least(user_id::text, friend_id::text), greatest(user_id::text, friend_id::text));

CREATE INDEX IF NOT EXISTS friendships_friend_id_idx
  ON public.friendships (friend_id, status);

ALTER TABLE public.friendships ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.friendships FROM anon;
REVOKE ALL ON TABLE public.friendships FROM authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.friendships TO authenticated;
GRANT ALL ON TABLE public.friendships TO service_role;

DROP POLICY IF EXISTS "Users can read their friendships" ON public.friendships;
CREATE POLICY "Users can read their friendships" ON public.friendships
  FOR SELECT TO authenticated
  USING (auth.uid() = user_id OR auth.uid() = friend_id);

DROP POLICY IF EXISTS "Users can send friend requests" ON public.friendships;
CREATE POLICY "Users can send friend requests" ON public.friendships
  FOR INSERT TO authenticated
  WITH CHECK (auth.uid() = user_id AND status = 'PENDING');

DROP POLICY IF EXISTS "Addressees can respond to friend requests" ON public.friendships;
CREATE POLICY "Addressees can respond to friend requests" ON public.friendships
  FOR UPDATE TO authenticated
  USING (auth.uid() = friend_id AND status = 'PENDING')
  WITH CHECK (auth.uid() = friend_id AND status IN ('ACCEPTED', 'BLOCKED'));

DROP POLICY IF EXISTS "Participants can remove friendships" ON public.friendships;
CREATE POLICY "Participants can remove friendships" ON public.friendships
  FOR DELETE TO authenticated
  USING (auth.uid() = user_id OR auth.uid() = friend_id);

CREATE OR REPLACE FUNCTION public.set_friendships_updated_at()
RETURNS trigger
LANGUAGE plpgsql
SET search_path TO ''
AS $$
BEGIN
  NEW.updated_at := now();
  RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS friendships_updated_at ON public.friendships;
CREATE TRIGGER friendships_updated_at
  BEFORE UPDATE ON public.friendships
  FOR EACH ROW EXECUTE FUNCTION public.set_friendships_updated_at();

CREATE OR REPLACE FUNCTION public.create_or_get_direct_room(other_user uuid)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := "auth"."uid"();
  pair_key text;
  v_room_id uuid;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF other_user IS NULL OR other_user = me THEN
    RAISE EXCEPTION 'invalid_friend' USING ERRCODE = 'P0001';
  END IF;
  IF NOT EXISTS (
    SELECT 1 FROM public.friendships
    WHERE status = 'ACCEPTED'
      AND ((user_id = me AND friend_id = other_user)
        OR (user_id = other_user AND friend_id = me))
  ) THEN
    RAISE EXCEPTION 'friendship_required' USING ERRCODE = 'P0001';
  END IF;

  pair_key := least(me::text, other_user::text) || ':' || greatest(me::text, other_user::text);

  INSERT INTO public.rooms (community_id, name, room_type, is_direct, dm_key)
  VALUES ('dm', 'Direct message', 'TEXT', true, pair_key)
  ON CONFLICT (dm_key) DO NOTHING;

  SELECT id INTO v_room_id FROM public.rooms WHERE dm_key = pair_key;

  INSERT INTO public.room_members (room_id, user_id)
  VALUES (v_room_id, me), (v_room_id, other_user)
  ON CONFLICT DO NOTHING;

  RETURN v_room_id;
END;
$$;

REVOKE ALL ON FUNCTION public.create_or_get_direct_room(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.create_or_get_direct_room(uuid) TO authenticated;

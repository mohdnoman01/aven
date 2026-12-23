-- Conversations list, read state, reactions, notify levels, system
-- messages (gated), and deletion cleanup hooks. Additive.

-- ---------------------------------------------------------------------------
-- App settings (system-message gate; see below)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.app_settings (
  key text PRIMARY KEY,
  value boolean NOT NULL DEFAULT false,
  updated_at timestamptz NOT NULL DEFAULT now()
);

INSERT INTO public.app_settings (key, value)
VALUES ('system_messages_enabled', false)
ON CONFLICT (key) DO NOTHING;

ALTER TABLE public.app_settings ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.app_settings FROM anon;
REVOKE ALL ON TABLE public.app_settings FROM authenticated;
GRANT SELECT ON TABLE public.app_settings TO authenticated;
GRANT ALL ON TABLE public.app_settings TO service_role;

DROP POLICY IF EXISTS "Signed-in users can read app settings" ON public.app_settings;
CREATE POLICY "Signed-in users can read app settings" ON public.app_settings
  FOR SELECT TO authenticated
  USING (true);

CREATE OR REPLACE FUNCTION public.system_messages_enabled()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT coalesce((SELECT value FROM public.app_settings WHERE key = 'system_messages_enabled'), false);
$$;

REVOKE ALL ON FUNCTION public.system_messages_enabled() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.system_messages_enabled() TO authenticated;

-- ---------------------------------------------------------------------------
-- Profiles: read-receipt preference (reciprocal, default on)
-- ---------------------------------------------------------------------------
ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS show_read_receipts boolean NOT NULL DEFAULT true;

CREATE OR REPLACE FUNCTION public.set_show_read_receipts(p_value boolean)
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
  UPDATE public.profiles SET show_read_receipts = p_value WHERE id = me;
END;
$$;

REVOKE ALL ON FUNCTION public.set_show_read_receipts(boolean) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_show_read_receipts(boolean) TO authenticated;

-- ---------------------------------------------------------------------------
-- Read state (per room per user; monotonic cursor)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.room_read_state (
  room_id uuid NOT NULL REFERENCES public.rooms(id) ON DELETE CASCADE,
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  last_read_message_id uuid REFERENCES public.messages(id) ON DELETE SET NULL,
  last_read_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT room_read_state_pkey PRIMARY KEY (room_id, user_id)
);

CREATE INDEX IF NOT EXISTS room_read_state_user_idx
  ON public.room_read_state (user_id, last_read_at DESC);

ALTER TABLE public.room_read_state ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.room_read_state FROM anon;
REVOKE ALL ON TABLE public.room_read_state FROM authenticated;
GRANT SELECT ON TABLE public.room_read_state TO authenticated;
GRANT ALL ON TABLE public.room_read_state TO service_role;

CREATE OR REPLACE FUNCTION public.can_see_read_state(p_room uuid, p_user uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT
    auth.uid() = p_user
    OR (
      public.is_room_member(p_room, auth.uid())
      AND public.is_room_member(p_room, p_user)
      AND coalesce((SELECT show_read_receipts FROM public.profiles WHERE id = auth.uid()), true)
      AND coalesce((SELECT show_read_receipts FROM public.profiles WHERE id = p_user), true)
      AND NOT public.is_blocked_between(auth.uid(), p_user)
      AND (SELECT count(*) FROM public.room_members rm WHERE rm.room_id = p_room) <= 50
    );
$$;

REVOKE ALL ON FUNCTION public.can_see_read_state(uuid, uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.can_see_read_state(uuid, uuid) TO authenticated;

DROP POLICY IF EXISTS "Users can read visible read state" ON public.room_read_state;
CREATE POLICY "Users can read visible read state" ON public.room_read_state
  FOR SELECT TO authenticated
  USING (public.can_see_read_state(room_id, user_id));

ALTER PUBLICATION supabase_realtime ADD TABLE public.room_read_state;

CREATE OR REPLACE FUNCTION public.mark_room_read(p_room uuid, p_message_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_current uuid;
  v_new_at timestamptz;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF NOT public.is_room_member(p_room, me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;

  SELECT created_at INTO v_new_at FROM public.messages
  WHERE id = p_message_id AND room_id = p_room;
  IF v_new_at IS NULL THEN
    RETURN;
  END IF;

  INSERT INTO public.room_read_state (room_id, user_id, last_read_message_id, last_read_at)
  VALUES (p_room, me, p_message_id, v_new_at)
  ON CONFLICT (room_id, user_id) DO UPDATE SET
    last_read_message_id = EXCLUDED.last_read_message_id,
    last_read_at = EXCLUDED.last_read_at
  WHERE public.room_read_state.last_read_at < EXCLUDED.last_read_at;

  GET DIAGNOSTICS v_new_at = ROW_COUNT;
  -- row_count is 0 when the cursor would not advance (cheap no-op)
END;
$$;

REVOKE ALL ON FUNCTION public.mark_room_read(uuid, uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.mark_room_read(uuid, uuid) TO authenticated;

-- ---------------------------------------------------------------------------
-- Reactions
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.message_reactions (
  message_id uuid NOT NULL REFERENCES public.messages(id) ON DELETE CASCADE,
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  emoji text NOT NULL CHECK (emoji IN ('heart', 'laugh', 'surprised', 'sad', 'angry', 'thumbs_up')),
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT message_reactions_pkey PRIMARY KEY (message_id, user_id)
);

CREATE INDEX IF NOT EXISTS message_reactions_message_idx
  ON public.message_reactions (message_id);

ALTER TABLE public.message_reactions ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.message_reactions FROM anon;
REVOKE ALL ON TABLE public.message_reactions FROM authenticated;
GRANT SELECT ON TABLE public.message_reactions TO authenticated;
GRANT ALL ON TABLE public.message_reactions TO service_role;

DROP POLICY IF EXISTS "Room members can read reactions" ON public.message_reactions;
CREATE POLICY "Room members can read reactions" ON public.message_reactions
  FOR SELECT TO authenticated
  USING (
    EXISTS (
      SELECT 1 FROM public.messages m
      WHERE m.id = message_reactions.message_id
        AND public.is_room_member(m.room_id, auth.uid())
    )
  );

ALTER PUBLICATION supabase_realtime ADD TABLE public.message_reactions;

CREATE OR REPLACE FUNCTION public.set_message_reaction(p_message uuid, p_emoji text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_room uuid;
  v_sender uuid;
  v_deleted timestamptz;
  v_recent integer;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  SELECT room_id, sender_id, deleted_at INTO v_room, v_sender, v_deleted
  FROM public.messages WHERE id = p_message;
  IF v_room IS NULL THEN
    RAISE EXCEPTION 'message_not_found';
  END IF;
  IF NOT public.is_room_member(v_room, me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
  IF v_deleted IS NOT NULL THEN
    RAISE EXCEPTION 'message_unsent';
  END IF;
  IF p_emoji IS NOT NULL AND public.is_blocked_between(me, v_sender) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;

  SELECT count(*) INTO v_recent
  FROM public.message_reactions
  WHERE user_id = me AND created_at > now() - interval '1 minute';
  IF v_recent >= 60 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;

  IF p_emoji IS NULL THEN
    DELETE FROM public.message_reactions
    WHERE message_id = p_message AND user_id = me;
  ELSE
    INSERT INTO public.message_reactions (message_id, user_id, emoji)
    VALUES (p_message, me, p_emoji)
    ON CONFLICT (message_id, user_id) DO UPDATE SET emoji = EXCLUDED.emoji, created_at = now();
  END IF;
END;
$$;

REVOKE ALL ON FUNCTION public.set_message_reaction(uuid, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_message_reaction(uuid, text) TO authenticated;

-- ---------------------------------------------------------------------------
-- Notify levels
-- ---------------------------------------------------------------------------
ALTER TABLE public.room_members
  ADD COLUMN IF NOT EXISTS notify_level text NOT NULL DEFAULT 'REPLIES';

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'room_members_notify_level_valid'
  ) THEN
    ALTER TABLE public.room_members
      ADD CONSTRAINT room_members_notify_level_valid
      CHECK (notify_level IN ('ALL', 'REPLIES', 'OFF'));
  END IF;
END;
$$;

UPDATE public.room_members rm
SET notify_level = 'ALL'
FROM public.rooms r
WHERE r.id = rm.room_id AND coalesce(r.is_direct, false);

CREATE OR REPLACE FUNCTION public.set_room_notify_level(p_room uuid, p_level text)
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
  IF p_level NOT IN ('ALL', 'REPLIES', 'OFF') THEN
    RAISE EXCEPTION 'invalid_notify_level';
  END IF;
  IF NOT public.is_room_member(p_room, me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;

  UPDATE public.room_members
  SET notify_level = p_level
  WHERE room_id = p_room AND user_id = me;
END;
$$;

REVOKE ALL ON FUNCTION public.set_room_notify_level(uuid, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_room_notify_level(uuid, text) TO authenticated;

-- ---------------------------------------------------------------------------
-- System messages (definer-only writers; gated for older clients)
-- ---------------------------------------------------------------------------
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'messages_message_type_check'
  ) THEN
    ALTER TABLE public.messages DROP CONSTRAINT messages_message_type_check;
  END IF;
  ALTER TABLE public.messages
    ADD CONSTRAINT messages_message_type_check
    CHECK (message_type IN ('TEXT', 'PHOTO', 'VIDEO', 'STICKER', 'GIF', 'SYSTEM'));
END;
$$;

REVOKE INSERT, UPDATE, DELETE ON TABLE public.messages FROM authenticated;

CREATE OR REPLACE FUNCTION public.post_system_message(p_room uuid, p_text text)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  v_id uuid;
BEGIN
  IF NOT public.system_messages_enabled() THEN
    RETURN NULL;
  END IF;
  IF p_text IS NULL OR char_length(btrim(p_text)) NOT BETWEEN 1 AND 300 THEN
    RETURN NULL;
  END IF;

  INSERT INTO public.messages (room_id, sender_id, sender_name, body, message_type, view_limit)
  VALUES (p_room, NULL, '', btrim(p_text), 'SYSTEM', 0)
  RETURNING id INTO v_id;
  RETURN v_id;
END;
$$;

REVOKE ALL ON FUNCTION public.post_system_message(uuid, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.post_system_message(uuid, text) TO service_role;

-- ---------------------------------------------------------------------------
-- Conversations list (DMs or rooms, last-activity ordered)
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.get_my_conversations(
  p_kind text DEFAULT NULL,
  p_limit integer DEFAULT 50
)
RETURNS TABLE (
  room_id uuid,
  kind text,
  name text,
  avatar_path text,
  peer_id uuid,
  peer_username text,
  peer_display_name text,
  peer_avatar_url text,
  last_message_preview text,
  last_message_at timestamptz,
  unread_count bigint,
  muted boolean,
  notify_level text
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_kind text := CASE WHEN p_kind IN ('DM', 'ROOM') THEN p_kind ELSE NULL END;
  v_limit int := least(greatest(coalesce(p_limit, 50), 1), 100);
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;

  RETURN QUERY
  WITH joined AS (
    SELECT r.id, r.name, coalesce(r.is_direct, false) AS is_direct,
           coalesce(r.avatar_path, '') AS avatar_path
    FROM public.rooms r
    JOIN public.room_members rm ON rm.room_id = r.id AND rm.user_id = me
  ), last_msg AS (
    SELECT DISTINCT ON (m.room_id)
      m.room_id,
      CASE
        WHEN m.deleted_at IS NOT NULL THEN 'Message unsent'
        WHEN m.message_type = 'PHOTO' THEN 'Photo'
        WHEN m.message_type = 'VIDEO' THEN 'Video'
        WHEN m.message_type IN ('STICKER', 'GIF') THEN 'Sticker'
        WHEN m.message_type = 'SYSTEM' THEN left(btrim(m.body), 80)
        ELSE left(btrim(m.body), 80)
      END AS preview,
      m.created_at AS at
    FROM public.messages m
    JOIN joined j ON j.id = m.room_id
    ORDER BY m.room_id, m.created_at DESC
  ), peer AS (
    SELECT
      j.id AS room_id,
      other.user_id AS peer_user_id,
      p.username::text AS peer_name,
      p.display_name::text AS peer_display,
      p.avatar_url AS peer_avatar
    FROM joined j
    JOIN public.room_members other
      ON other.room_id = j.id AND other.user_id <> me
    JOIN public.profiles p ON p.id = other.user_id
    WHERE j.is_direct
  )
  SELECT
    j.id,
    CASE WHEN j.is_direct THEN 'DM'::text ELSE 'ROOM'::text END,
    CASE
      WHEN j.is_direct THEN coalesce(peer.peer_display, peer.peer_name, 'Direct message')
      ELSE j.name::text
    END,
    CASE WHEN j.is_direct THEN ''::text ELSE j.avatar_path END,
    peer.peer_user_id,
    peer.peer_name,
    peer.peer_display,
    peer.peer_avatar,
    lm.preview,
    lm.at,
    (
      SELECT count(*)
      FROM public.messages m2
      WHERE m2.room_id = j.id
        AND m2.sender_id <> me
        AND coalesce(m2.message_type, 'TEXT') <> 'SYSTEM'
        AND (m2.expires_at IS NULL OR m2.expires_at > now())
        AND (
          rs.last_read_at IS NULL
          OR m2.created_at > rs.last_read_at
        )
    ),
    coalesce(rm.notify_level, 'REPLIES') = 'OFF',
    coalesce(rm.notify_level, 'REPLIES')
  FROM joined j
  LEFT JOIN last_msg lm ON lm.room_id = j.id
  LEFT JOIN peer ON peer.room_id = j.id
  LEFT JOIN public.room_members rm ON rm.room_id = j.id AND rm.user_id = me
  LEFT JOIN public.room_read_state rs ON rs.room_id = j.id AND rs.user_id = me
  WHERE (v_kind IS NULL OR (v_kind = 'DM' AND j.is_direct) OR (v_kind = 'ROOM' AND NOT j.is_direct))
    AND (NOT j.is_direct OR peer.peer_user_id IS NULL OR NOT public.is_blocked_between(me, peer.peer_user_id))
  ORDER BY lm.at DESC NULLS LAST, j.id
  LIMIT v_limit;
END;
$$;

REVOKE ALL ON FUNCTION public.get_my_conversations(text, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_my_conversations(text, integer) TO authenticated;
GRANT ALL ON FUNCTION public.get_my_conversations(text, integer) TO service_role;

-- ---------------------------------------------------------------------------
-- Deletion hooks: clear read state, reactions and any push tokens later.
-- (delete_my_account is re-created from its latest definition with the
-- additional cleanups; token table arrives with migration T9.)
-- ---------------------------------------------------------------------------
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

  UPDATE public.messages
  SET sender_id = NULL,
      sender_name = 'Deleted user',
      sender_avatar_url = NULL
  WHERE sender_id = me;

  DELETE FROM public.room_read_state WHERE user_id = me;
  DELETE FROM public.message_reactions WHERE user_id = me;

  DELETE FROM public.profiles WHERE id = me;
  DELETE FROM auth.users WHERE id = me;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_account() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.delete_my_account() FROM anon;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated;

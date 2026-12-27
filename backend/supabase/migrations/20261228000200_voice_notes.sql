-- Voice notes: AUDIO message type, media validation, bucket audio mimes,
-- and chat-list / push-preview labels. Additive; supersedes send_media_message.

ALTER TABLE public.messages DROP CONSTRAINT IF EXISTS messages_message_type_check;
ALTER TABLE public.messages
  ADD CONSTRAINT messages_message_type_check
  CHECK (message_type IN ('TEXT', 'PHOTO', 'VIDEO', 'STICKER', 'GIF', 'AUDIO', 'SYSTEM'));

UPDATE storage.buckets
SET allowed_mime_types = ARRAY['image/jpeg', 'image/png', 'image/webp', 'image/gif', 'video/mp4', 'video/quicktime', 'audio/mp4', 'audio/aac', 'audio/mpeg', 'audio/ogg', 'audio/webm', 'audio/x-m4a']
WHERE id = 'message-media';

CREATE OR REPLACE FUNCTION public.send_media_message(
  p_room_id uuid,
  p_message_type text,
  p_body text DEFAULT '',
  p_media_path text DEFAULT NULL,
  p_media_mime text DEFAULT NULL,
  p_media_size_bytes bigint DEFAULT NULL,
  p_media_duration_ms integer DEFAULT NULL,
  p_view_limit integer DEFAULT 0,
  p_payload jsonb DEFAULT '{}'::jsonb
)
RETURNS public.messages
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_type text := upper(coalesce(p_message_type, ''));
  v_body text := coalesce(p_body, '');
  v_name text;
  v_avatar text;
  v_row public.messages;
  v_other_id uuid;
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'No authenticated user.'; END IF;
  IF v_type NOT IN ('PHOTO', 'VIDEO', 'STICKER', 'GIF', 'AUDIO') THEN RAISE EXCEPTION 'invalid_message_type'; END IF;
  IF coalesce(p_view_limit, 0) NOT IN (0, 1, 2) THEN RAISE EXCEPTION 'invalid_view_limit'; END IF;
  IF char_length(v_body) > 2000 THEN RAISE EXCEPTION 'invalid_message_body'; END IF;
  IF NOT EXISTS (SELECT 1 FROM public.room_members rm WHERE rm.room_id = p_room_id AND rm.user_id = me) THEN
    RAISE EXCEPTION 'not_room_member';
  END IF;
  IF EXISTS (SELECT 1 FROM public.rooms r WHERE r.id = p_room_id AND r.is_direct) THEN
    SELECT rm.user_id INTO v_other_id
    FROM public.room_members rm
    WHERE rm.room_id = p_room_id AND rm.user_id <> me
    LIMIT 1;
    IF v_other_id IS NOT NULL AND public.is_blocked_between(me, v_other_id) THEN
      RAISE EXCEPTION 'not_room_member';
    END IF;
  END IF;
  IF v_type IN ('PHOTO', 'VIDEO', 'AUDIO') THEN
    IF p_media_path IS NULL OR p_media_path !~ ('^' || p_room_id::text || '/' || me::text || '/[A-Za-z0-9._/-]+$') THEN
      RAISE EXCEPTION 'invalid_media_path';
    END IF;
  END IF;
  IF v_type = 'AUDIO' THEN
    IF p_media_duration_ms IS NULL OR p_media_duration_ms NOT BETWEEN 1 AND 300000 THEN
      RAISE EXCEPTION 'invalid_duration';
    END IF;
    IF coalesce(p_media_size_bytes, 0) > 26214400 THEN
      RAISE EXCEPTION 'invalid_media_size';
    END IF;
    IF p_media_mime IS NOT NULL AND p_media_mime NOT IN ('audio/mp4', 'audio/aac', 'audio/mpeg', 'audio/ogg', 'audio/webm', 'audio/x-m4a') THEN
      RAISE EXCEPTION 'invalid_media_mime';
    END IF;
  END IF;
  SELECT username, avatar_url INTO v_name, v_avatar FROM public.current_profile_snapshot();
  INSERT INTO public.messages (
    room_id, sender_id, sender_name, sender_avatar_url, body, message_type,
    media_bucket, media_path, media_mime, media_size_bytes, media_duration_ms, view_limit, payload
  ) VALUES (
    p_room_id, me, coalesce(v_name, ''), v_avatar, v_body, v_type,
    CASE WHEN p_media_path IS NULL THEN NULL ELSE 'message-media' END,
    p_media_path, p_media_mime, p_media_size_bytes, p_media_duration_ms, coalesce(p_view_limit, 0), coalesce(p_payload, '{}'::jsonb)
  )
  RETURNING * INTO v_row;
  RETURN v_row;
END;
$$;

REVOKE ALL ON FUNCTION public.send_media_message(uuid, text, text, text, text, bigint, integer, integer, jsonb) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.send_media_message(uuid, text, text, text, text, bigint, integer, integer, jsonb) TO authenticated;
GRANT ALL ON FUNCTION public.send_media_message(uuid, text, text, text, text, bigint, integer, integer, jsonb) TO service_role;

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
        WHEN m.message_type = 'AUDIO' THEN 'Voice message'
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

CREATE OR REPLACE FUNCTION public.get_message_for_notification(p_message_id uuid)
RETURNS TABLE (
  room_id uuid,
  room_name text,
  kind text,
  sender_id uuid,
  sender_display_name text,
  preview text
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
    m.room_id,
    CASE WHEN coalesce(r.is_direct, false) THEN 'Direct message'::text ELSE r.name::text END,
    CASE WHEN coalesce(r.is_direct, false) THEN 'DM'::text ELSE 'ROOM'::text END,
    m.sender_id,
    coalesce(p.display_name, p.username, ''),
    CASE
      WHEN m.deleted_at IS NOT NULL THEN ''::text
      WHEN m.message_type = 'PHOTO' THEN 'Photo'
      WHEN m.message_type = 'VIDEO' THEN 'Video'
      WHEN m.message_type = 'AUDIO' THEN 'Voice message'
      WHEN m.message_type IN ('STICKER', 'GIF') THEN 'Sticker'
      WHEN m.message_type = 'SYSTEM' THEN ''::text
      ELSE left(btrim(m.body), 120)
    END
  FROM public.messages m
  JOIN public.rooms r ON r.id = m.room_id
  LEFT JOIN public.profiles p ON p.id = m.sender_id
  WHERE m.id = p_message_id
    AND public.is_room_member(m.room_id, me);
END;
$$;

REVOKE ALL ON FUNCTION public.get_message_for_notification(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_message_for_notification(uuid) TO authenticated;
GRANT ALL ON FUNCTION public.get_message_for_notification(uuid) TO service_role;

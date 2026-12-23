-- Push groundwork: device tokens, notification targeting helpers, and
-- deletion cleanup. Edge Function source lives in
-- backend/supabase/functions/push-new-message/ (deploy is owner-run).

CREATE TABLE IF NOT EXISTS public.push_tokens (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  token text NOT NULL UNIQUE,
  platform text NOT NULL DEFAULT 'android' CHECK (platform = 'android'),
  app_version text,
  created_at timestamptz NOT NULL DEFAULT now(),
  last_seen_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS push_tokens_user_idx ON public.push_tokens (user_id);

ALTER TABLE public.push_tokens ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.push_tokens FROM anon;
REVOKE ALL ON TABLE public.push_tokens FROM authenticated;
GRANT SELECT ON TABLE public.push_tokens TO authenticated;
GRANT ALL ON TABLE public.push_tokens TO service_role;

DROP POLICY IF EXISTS "Users can read own push tokens" ON public.push_tokens;
CREATE POLICY "Users can read own push tokens" ON public.push_tokens
  FOR SELECT TO authenticated
  USING (user_id = auth.uid());

CREATE OR REPLACE FUNCTION public.register_push_token(p_token text, p_platform text, p_app_version text)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_recent integer;
BEGIN
  IF me IS NULL THEN
    RAISE EXCEPTION 'No authenticated user.';
  END IF;
  IF p_token IS NULL OR char_length(btrim(p_token)) < 10 THEN
    RAISE EXCEPTION 'invalid_push_token';
  END IF;
  IF coalesce(p_platform, 'android') <> 'android' THEN
    RAISE EXCEPTION 'invalid_push_token';
  END IF;

  SELECT count(*) INTO v_recent
  FROM public.push_tokens
  WHERE user_id = me AND last_seen_at > now() - interval '1 hour';
  IF v_recent >= 10 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;

  -- A token belongs to one user at a time: re-registering moves it.
  INSERT INTO public.push_tokens (user_id, token, platform, app_version, last_seen_at)
  VALUES (me, btrim(p_token), 'android', p_app_version, now())
  ON CONFLICT (token) DO UPDATE SET
    user_id = EXCLUDED.user_id,
    app_version = EXCLUDED.app_version,
    last_seen_at = now();
END;
$$;

CREATE OR REPLACE FUNCTION public.unregister_push_token(p_token text)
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
  DELETE FROM public.push_tokens
  WHERE token = btrim(coalesce(p_token, '')) AND user_id = me;
END;
$$;

REVOKE ALL ON FUNCTION public.register_push_token(text, text, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.unregister_push_token(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.register_push_token(text, text, text) TO authenticated;
GRANT EXECUTE ON FUNCTION public.unregister_push_token(text) TO authenticated;

-- Who should be notified about a new message (service role only).
-- Honors notify_level, sender exclusion, and blocked pairs.
CREATE OR REPLACE FUNCTION public.get_notification_targets(p_message_id uuid)
RETURNS TABLE (
  user_id uuid,
  token text
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  v_room uuid;
  v_sender uuid;
  v_reply_to uuid;
  v_is_direct boolean;
BEGIN
  SELECT room_id, sender_id, reply_to_message_id
  INTO v_room, v_sender, v_reply_to
  FROM public.messages
  WHERE id = p_message_id;
  IF v_room IS NULL OR v_sender IS NULL OR v_reply_to IS NULL AND false THEN
    RETURN;
  END IF;

  SELECT coalesce(is_direct, false) INTO v_is_direct
  FROM public.rooms WHERE id = v_room;

  -- The replied-to user's id (for REPLIES-level targeting).
  DECLARE
    v_replied_user uuid := NULL;
  BEGIN
    IF v_reply_to IS NOT NULL THEN
      SELECT sender_id INTO v_replied_user FROM public.messages WHERE id = v_reply_to;
    END IF;

    RETURN QUERY
    SELECT rm.user_id, pt.token
    FROM public.room_members rm
    JOIN public.push_tokens pt ON pt.user_id = rm.user_id
    WHERE rm.room_id = v_room
      AND rm.user_id <> v_sender
      AND NOT public.is_blocked_between(rm.user_id, v_sender)
      AND (
        coalesce(rm.notify_level, 'REPLIES') = 'ALL'
        OR (
          coalesce(rm.notify_level, 'REPLIES') = 'REPLIES'
          AND (
            coalesce(v_is_direct, false)
            OR (v_replied_user IS NOT NULL AND v_replied_user = rm.user_id)
          )
        )
      );
  END;
END;
$$;

REVOKE ALL ON FUNCTION public.get_notification_targets(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_notification_targets(uuid) TO service_role;

-- Message preview for the notification fetch (membership checked).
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

-- Deletion cleanup (re-created delete_my_account with token removal).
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
  DELETE FROM public.push_tokens WHERE user_id = me;

  DELETE FROM public.profiles WHERE id = me;
  DELETE FROM auth.users WHERE id = me;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_account() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.delete_my_account() FROM anon;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated;

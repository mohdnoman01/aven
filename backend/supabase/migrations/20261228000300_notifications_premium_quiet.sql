-- Persistent notification center + per-user notification preferences
-- (quiet hours, digest toggle) + premium entitlement architecture.
-- Premium stays DISABLED: every premium_* flag is seeded false and
-- has_entitlement() can never return true while flags are off.
-- Quiet hours are stored as UTC minutes-of-day (Android converts from
-- the device timezone at save time); see docs/PREMIUM_ROADMAP.md.

-- ---------------------------------------------------------------------------
-- Preferences
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.user_notification_preferences (
  user_id uuid PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
  quiet_start_min integer CHECK (quiet_start_min BETWEEN 0 AND 1439),
  quiet_end_min integer CHECK (quiet_end_min BETWEEN 0 AND 1439),
  digest_enabled boolean NOT NULL DEFAULT true,
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.user_notification_preferences ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.user_notification_preferences FROM anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.user_notification_preferences TO authenticated;
GRANT ALL ON TABLE public.user_notification_preferences TO service_role;

DROP POLICY IF EXISTS "Users manage own notification preferences" ON public.user_notification_preferences;
CREATE POLICY "Users manage own notification preferences" ON public.user_notification_preferences
  FOR ALL TO authenticated
  USING (user_id = auth.uid())
  WITH CHECK (user_id = auth.uid());

CREATE OR REPLACE FUNCTION public.is_in_quiet_hours(p_user uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
  SELECT EXISTS (
    SELECT 1 FROM public.user_notification_preferences pref
    WHERE pref.user_id = p_user
      AND pref.quiet_start_min IS NOT NULL
      AND pref.quiet_end_min IS NOT NULL
      AND (
        CASE
          WHEN pref.quiet_start_min <= pref.quiet_end_min THEN
            (extract(hour FROM now() AT TIME ZONE 'UTC') * 60
             + extract(minute FROM now() AT TIME ZONE 'UTC'))::int
              >= pref.quiet_start_min
            AND (extract(hour FROM now() AT TIME ZONE 'UTC') * 60
             + extract(minute FROM now() AT TIME ZONE 'UTC'))::int
              < pref.quiet_end_min
          ELSE
            (extract(hour FROM now() AT TIME ZONE 'UTC') * 60
             + extract(minute FROM now() AT TIME ZONE 'UTC'))::int
              >= pref.quiet_start_min
            OR (extract(hour FROM now() AT TIME ZONE 'UTC') * 60
             + extract(minute FROM now() AT TIME ZONE 'UTC'))::int
              < pref.quiet_end_min
        END
      )
  );
$$;

REVOKE ALL ON FUNCTION public.is_in_quiet_hours(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_in_quiet_hours(uuid) TO authenticated, service_role;

-- ---------------------------------------------------------------------------
-- Notifications (in-app center; push stays message-scoped via Edge Function)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.notifications (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  recipient_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  actor_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
  notification_type text NOT NULL
    CHECK (notification_type IN (
      'FRIEND_REQUEST', 'FRIEND_ACCEPTED', 'MESSAGE',
      'POST_COMMENT', 'COMMENT_REPLY', 'ANNOUNCEMENT', 'ROOM_INVITE', 'MENTION'
    )),
  entity_type text,
  entity_id uuid,
  room_id uuid REFERENCES public.rooms(id) ON DELETE SET NULL,
  community_id text,
  is_read boolean NOT NULL DEFAULT false,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS notifications_recipient_feed_idx
  ON public.notifications (recipient_id, created_at DESC);

ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.notifications FROM anon, authenticated;
GRANT SELECT ON TABLE public.notifications TO authenticated;
-- Clients may only flip is_read on their own rows (policy below).
GRANT UPDATE (is_read) ON TABLE public.notifications TO authenticated;
GRANT ALL ON TABLE public.notifications TO service_role;

DROP POLICY IF EXISTS "Users read own notifications" ON public.notifications;
CREATE POLICY "Users read own notifications" ON public.notifications
  FOR SELECT TO authenticated
  USING (recipient_id = auth.uid());

DROP POLICY IF EXISTS "Users mark own notifications read" ON public.notifications;
CREATE POLICY "Users mark own notifications read" ON public.notifications
  FOR UPDATE TO authenticated
  USING (recipient_id = auth.uid())
  WITH CHECK (recipient_id = auth.uid());

-- Single write path for triggers/RPCs. Respects self, blocks, quiet hours
-- (quiet hours suppress MESSAGE rows; the conversations unread badge still
-- surfaces those messages in-app).
CREATE OR REPLACE FUNCTION public.create_notification(
  p_recipient uuid,
  p_actor uuid,
  p_type text,
  p_entity_type text DEFAULT NULL,
  p_entity_id uuid DEFAULT NULL,
  p_room uuid DEFAULT NULL,
  p_community text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
BEGIN
  IF p_recipient IS NULL OR p_actor IS NULL OR p_recipient = p_actor THEN
    RETURN;
  END IF;
  IF public.is_blocked_between(p_recipient, p_actor) THEN
    RETURN;
  END IF;
  IF p_type = 'MESSAGE' AND public.is_in_quiet_hours(p_recipient) THEN
    RETURN;
  END IF;
  INSERT INTO public.notifications
    (recipient_id, actor_id, notification_type, entity_type, entity_id, room_id, community_id)
  VALUES (p_recipient, p_actor, p_type, p_entity_type, p_entity_id, p_room, p_community);
END;
$$;

REVOKE ALL ON FUNCTION public.create_notification(uuid, uuid, text, text, uuid, uuid, text) FROM PUBLIC;
-- Trigger functions call this as owner; no direct client execute needed.

CREATE OR REPLACE FUNCTION public.get_notifications(p_limit integer DEFAULT 50, p_before timestamptz DEFAULT NULL)
RETURNS TABLE (
  id uuid,
  recipient_id uuid,
  actor_id uuid,
  notification_type text,
  entity_type text,
  entity_id uuid,
  room_id uuid,
  room_name text,
  community_id text,
  is_read boolean,
  created_at timestamptz,
  actor_username text,
  actor_display_name text,
  actor_avatar_url text
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'not_authenticated'; END IF;
  RETURN QUERY
  SELECT n.id, n.recipient_id, n.actor_id, n.notification_type, n.entity_type,
         n.entity_id, n.room_id, r.name::text, n.community_id, n.is_read, n.created_at,
         p.username::text, p.display_name::text, p.avatar_url
  FROM public.notifications n
  LEFT JOIN public.profiles p ON p.id = n.actor_id
  LEFT JOIN public.rooms r ON r.id = n.room_id
  WHERE n.recipient_id = me
    AND (p_before IS NULL OR n.created_at < p_before)
  ORDER BY n.created_at DESC
  LIMIT least(greatest(coalesce(p_limit, 50), 1), 100);
END;
$$;

REVOKE ALL ON FUNCTION public.get_notifications(integer, timestamptz) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_notifications(integer, timestamptz) TO authenticated;

CREATE OR REPLACE FUNCTION public.mark_notification_read(p_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
BEGIN
  UPDATE public.notifications SET is_read = true
  WHERE id = p_id AND recipient_id = auth.uid();
END;
$$;

REVOKE ALL ON FUNCTION public.mark_notification_read(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.mark_notification_read(uuid) TO authenticated;

CREATE OR REPLACE FUNCTION public.mark_all_notifications_read()
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
BEGIN
  UPDATE public.notifications SET is_read = true
  WHERE recipient_id = auth.uid() AND is_read = false;
END;
$$;

REVOKE ALL ON FUNCTION public.mark_all_notifications_read() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.mark_all_notifications_read() TO authenticated;

-- ---------------------------------------------------------------------------
-- Triggers
-- ---------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.notify_friendship_insert()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
BEGIN
  IF NEW.status = 'PENDING' THEN
    PERFORM public.create_notification(
      NEW.friend_id, NEW.user_id, 'FRIEND_REQUEST', 'friendship', NEW.id, NULL, NULL);
  END IF;
  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.notify_friendship_insert() FROM PUBLIC;

DROP TRIGGER IF EXISTS friendships_notify_request ON public.friendships;
CREATE TRIGGER friendships_notify_request
  AFTER INSERT ON public.friendships
  FOR EACH ROW EXECUTE FUNCTION public.notify_friendship_insert();

CREATE OR REPLACE FUNCTION public.notify_friendship_accept()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
BEGIN
  IF OLD.status = 'PENDING' AND NEW.status = 'ACCEPTED' THEN
    PERFORM public.create_notification(
      NEW.user_id, NEW.friend_id, 'FRIEND_ACCEPTED', 'friendship', NEW.id, NULL, NULL);
  END IF;
  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.notify_friendship_accept() FROM PUBLIC;

DROP TRIGGER IF EXISTS friendships_notify_accept ON public.friendships;
CREATE TRIGGER friendships_notify_accept
  AFTER UPDATE OF status ON public.friendships
  FOR EACH ROW EXECUTE FUNCTION public.notify_friendship_accept();

CREATE OR REPLACE FUNCTION public.notify_message_insert()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  v_is_direct boolean;
  v_replied_user uuid;
  v_member record;
BEGIN
  IF NEW.deleted_at IS NOT NULL OR coalesce(NEW.message_type, 'TEXT') = 'SYSTEM' THEN
    RETURN NEW;
  END IF;
  SELECT coalesce(is_direct, false) INTO v_is_direct FROM public.rooms WHERE id = NEW.room_id;
  IF v_is_direct THEN
    SELECT rm.user_id INTO v_member
    FROM public.room_members rm
    WHERE rm.room_id = NEW.room_id AND rm.user_id <> NEW.sender_id
    LIMIT 1;
    IF v_member.user_id IS NOT NULL THEN
      PERFORM public.create_notification(
        v_member.user_id, NEW.sender_id, 'MESSAGE', 'message', NEW.id, NEW.room_id, NULL);
    END IF;
    RETURN NEW;
  END IF;
  IF NEW.reply_to_message_id IS NOT NULL THEN
    SELECT sender_id INTO v_replied_user FROM public.messages WHERE id = NEW.reply_to_message_id;
  END IF;
  FOR v_member IN
    SELECT rm.user_id, coalesce(rm.notify_level, 'REPLIES') AS lvl
    FROM public.room_members rm
    WHERE rm.room_id = NEW.room_id AND rm.user_id <> NEW.sender_id
  LOOP
    IF v_member.lvl = 'ALL'
       OR (v_member.lvl = 'REPLIES' AND v_replied_user IS NOT NULL AND v_replied_user = v_member.user_id) THEN
      PERFORM public.create_notification(
        v_member.user_id, NEW.sender_id, 'MESSAGE', 'message', NEW.id, NEW.room_id, NULL);
    END IF;
  END LOOP;
  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.notify_message_insert() FROM PUBLIC;

DROP TRIGGER IF EXISTS messages_notify_insert ON public.messages;
CREATE TRIGGER messages_notify_insert
  AFTER INSERT ON public.messages
  FOR EACH ROW EXECUTE FUNCTION public.notify_message_insert();

CREATE OR REPLACE FUNCTION public.notify_comment_insert()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  v_post_author uuid;
  v_community text;
  v_parent_author uuid;
BEGIN
  SELECT author_id, community_id INTO v_post_author, v_community
  FROM public.community_posts WHERE id = NEW.post_id;
  IF v_community IS NULL THEN RETURN NEW; END IF;
  PERFORM public.create_notification(
    v_post_author, NEW.author_id, 'POST_COMMENT', 'post', NEW.post_id, NULL, v_community);
  IF NEW.parent_comment_id IS NOT NULL THEN
    SELECT author_id INTO v_parent_author FROM public.post_comments WHERE id = NEW.parent_comment_id;
    IF v_parent_author IS NOT NULL AND v_parent_author <> v_post_author THEN
      PERFORM public.create_notification(
        v_parent_author, NEW.author_id, 'COMMENT_REPLY', 'comment', NEW.id, NULL, v_community);
    END IF;
  END IF;
  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.notify_comment_insert() FROM PUBLIC;

DROP TRIGGER IF EXISTS post_comments_notify_insert ON public.post_comments;
CREATE TRIGGER post_comments_notify_insert
  AFTER INSERT ON public.post_comments
  FOR EACH ROW EXECUTE FUNCTION public.notify_comment_insert();

CREATE OR REPLACE FUNCTION public.notify_announcement_insert()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  v_count integer;
  v_member record;
BEGIN
  IF NEW.post_type <> 'ANNOUNCEMENT' OR NEW.deleted_at IS NOT NULL THEN
    RETURN NEW;
  END IF;
  SELECT count(*) INTO v_count FROM public.community_members
  WHERE community_id = NEW.community_id AND status = 'ACTIVE';
  -- Fan-out guard: announcements never spam very large communities.
  IF v_count > 500 THEN RETURN NEW; END IF;
  FOR v_member IN
    SELECT user_id FROM public.community_members
    WHERE community_id = NEW.community_id AND status = 'ACTIVE' AND user_id <> NEW.author_id
  LOOP
    PERFORM public.create_notification(
      v_member.user_id, NEW.author_id, 'ANNOUNCEMENT', 'post', NEW.id, NULL, NEW.community_id);
  END LOOP;
  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.notify_announcement_insert() FROM PUBLIC;

DROP TRIGGER IF EXISTS community_posts_notify_announcement ON public.community_posts;
CREATE TRIGGER community_posts_notify_announcement
  AFTER INSERT ON public.community_posts
  FOR EACH ROW EXECUTE FUNCTION public.notify_announcement_insert();

-- Push targeting now also honors quiet hours (in-app rows use the same gate).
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
  IF v_room IS NULL OR v_sender IS NULL THEN
    RETURN;
  END IF;

  SELECT coalesce(is_direct, false) INTO v_is_direct
  FROM public.rooms WHERE id = v_room;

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
      AND NOT public.is_in_quiet_hours(rm.user_id)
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

-- ---------------------------------------------------------------------------
-- Premium architecture (DISABLED in MVP — flags seeded false, see roadmap)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.user_entitlements (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  entitlement_key text NOT NULL,
  entitlement_source text NOT NULL DEFAULT 'manual'
    CHECK (entitlement_source IN ('free_default', 'play_billing', 'promo', 'manual')),
  starts_at timestamptz NOT NULL DEFAULT now(),
  expires_at timestamptz,
  is_active boolean NOT NULL DEFAULT true,
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT user_entitlements_user_key_unique UNIQUE (user_id, entitlement_key)
);

ALTER TABLE public.user_entitlements ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.user_entitlements FROM anon, authenticated;
GRANT SELECT ON TABLE public.user_entitlements TO authenticated;
GRANT ALL ON TABLE public.user_entitlements TO service_role;

DROP POLICY IF EXISTS "Users read own entitlements" ON public.user_entitlements;
CREATE POLICY "Users read own entitlements" ON public.user_entitlements
  FOR SELECT TO authenticated
  USING (user_id = auth.uid());

INSERT INTO public.app_settings (key, value) VALUES
  ('premium_enabled', false),
  ('premium_purchases_enabled', false),
  ('premium_themes_enabled', false),
  ('premium_analytics_enabled', false)
ON CONFLICT (key) DO NOTHING;

CREATE OR REPLACE FUNCTION public.has_entitlement(p_key text)
RETURNS boolean
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
  v_master boolean;
  v_specific boolean;
BEGIN
  IF me IS NULL THEN RETURN false; END IF;
  SELECT coalesce((SELECT value FROM public.app_settings WHERE key = 'premium_enabled'), false)
    INTO v_master;
  IF NOT coalesce(v_master, false) THEN RETURN false; END IF;
  v_specific := CASE p_key
    WHEN 'premium_themes' THEN coalesce((SELECT value FROM public.app_settings WHERE key = 'premium_themes_enabled'), false)
    WHEN 'premium_analytics' THEN coalesce((SELECT value FROM public.app_settings WHERE key = 'premium_analytics_enabled'), false)
    ELSE true
  END;
  IF NOT v_specific THEN RETURN false; END IF;
  RETURN EXISTS (
    SELECT 1 FROM public.user_entitlements e
    WHERE e.user_id = me
      AND e.entitlement_key = p_key
      AND e.is_active
      AND e.starts_at <= now()
      AND (e.expires_at IS NULL OR e.expires_at > now())
  );
END;
$$;

REVOKE ALL ON FUNCTION public.has_entitlement(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.has_entitlement(text) TO authenticated;

CREATE OR REPLACE FUNCTION public.get_my_entitlements()
RETURNS TABLE (
  entitlement_key text,
  entitlement_source text,
  starts_at timestamptz,
  expires_at timestamptz,
  is_active boolean
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  me uuid := auth.uid();
BEGIN
  IF me IS NULL THEN RAISE EXCEPTION 'not_authenticated'; END IF;
  RETURN QUERY
  SELECT e.entitlement_key, e.entitlement_source, e.starts_at, e.expires_at, e.is_active
  FROM public.user_entitlements e
  WHERE e.user_id = me;
END;
$$;

REVOKE ALL ON FUNCTION public.get_my_entitlements() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_my_entitlements() TO authenticated;

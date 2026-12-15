-- REVIEW BEFORE APPLY
-- Account deletion: removes the caller's profile and auth user so dependent
-- rows cascade; messages the user sent in shared rooms are anonymized
-- (sender cleared, display name replaced) instead of being deleted.
-- Storage objects (avatars, story media, message media) are not removed by
-- this function; see the deletion lifecycle notes in the Beta 2 review doc.

ALTER TABLE public.messages ALTER COLUMN sender_id DROP NOT NULL;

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

  -- Keep shared-room history readable without identifying the sender.
  UPDATE public.messages
  SET sender_id = NULL,
      sender_name = 'Deleted user',
      sender_avatar_url = NULL
  WHERE sender_id = me;

  -- Cascades from profiles: follows, stories, story_views, profile_interests.
  DELETE FROM public.profiles WHERE id = me;

  -- Cascades from auth.users: friendships, community_members, room_members,
  -- message_views, app_feedback; communities keep existing (owner cleared).
  DELETE FROM auth.users WHERE id = me;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_account() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.delete_my_account() FROM anon;
GRANT EXECUTE ON FUNCTION public.delete_my_account() TO authenticated;

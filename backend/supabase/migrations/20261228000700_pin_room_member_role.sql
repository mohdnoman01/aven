-- TODO 6 fix (CRITICAL): pin room_members.role on INSERT.
-- Previously `role` was client-writable, so any authenticated user joining a
-- public room could self-promote to OWNER/ADMIN (full room takeover).
-- Now only server RPCs (create_room*, set_room_member_role, transfer) set
-- privileged roles; direct joins always land as MEMBER.

CREATE OR REPLACE FUNCTION public.pin_room_member_role()
RETURNS trigger
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path TO ''
AS $$
BEGIN
  -- Privileged roles are only ever set by the server-side RPCs
  -- (create_room*, set_room_member_role, transfer_room_ownership), which
  -- run as the definer: inside those, current_user is the definer
  -- (postgres/authenticator) even though this trigger is INVOKER, because
  -- the outer SECURITY DEFINER context sets it. Direct authenticated
  -- client inserts see current_user = 'authenticated' and get pinned.
  IF current_user IN ('postgres', 'authenticator', 'service_role') THEN
    RETURN NEW;
  END IF;
  NEW.role := 'MEMBER';
  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.pin_room_member_role() FROM PUBLIC;

DROP TRIGGER IF EXISTS pin_room_member_role ON public.room_members;
CREATE TRIGGER pin_room_member_role
  BEFORE INSERT ON public.room_members
  FOR EACH ROW EXECUTE FUNCTION public.pin_room_member_role();

-- Policy-level pin: a direct join row must carry role = 'MEMBER'.
-- (BEFORE triggers run before policy WITH CHECK, so the trigger above
-- already rewrites any forged value; this condition is belt-and-suspenders
-- for any future path that bypasses the trigger.)
DROP POLICY IF EXISTS "Users can join rooms" ON public.room_members;
CREATE POLICY "Users can join rooms" ON public.room_members
  FOR INSERT TO authenticated
  WITH CHECK (
    auth.uid() = user_id
    AND role = 'MEMBER'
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

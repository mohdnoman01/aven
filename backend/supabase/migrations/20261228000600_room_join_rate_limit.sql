-- TODO 5: room-join rate limit (the one write surface with no server limit).
-- 120 joins / 1 hour / user, counted on room_members.joined_at.
-- Additive: BEFORE INSERT trigger only; existing rows unaffected.

CREATE OR REPLACE FUNCTION public.enforce_room_join_rate_limit()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO ''
AS $$
DECLARE
  v_count int;
BEGIN
  SELECT count(*) INTO v_count
  FROM public.room_members
  WHERE user_id = NEW.user_id
    AND joined_at > now() - interval '1 hour';
  IF v_count >= 120 THEN
    RAISE EXCEPTION 'rate_limited';
  END IF;
  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.enforce_room_join_rate_limit() FROM PUBLIC;

DROP TRIGGER IF EXISTS room_join_rate_limit ON public.room_members;
CREATE TRIGGER room_join_rate_limit
  BEFORE INSERT ON public.room_members
  FOR EACH ROW EXECUTE FUNCTION public.enforce_room_join_rate_limit();

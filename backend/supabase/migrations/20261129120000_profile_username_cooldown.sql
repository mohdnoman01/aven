ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS username_changed_at timestamptz;

CREATE OR REPLACE FUNCTION public.enforce_username_change_cooldown()
  RETURNS TRIGGER
  LANGUAGE plpgsql
  SECURITY DEFINER
  SET search_path TO ''
  AS $function$
BEGIN
  NEW.username := lower(trim(NEW.username));
  NEW.username_changed_at := OLD.username_changed_at;

  IF NEW.username IS DISTINCT FROM OLD.username THEN
    IF OLD.username_changed_at IS NOT NULL
       AND OLD.username_changed_at > now() - interval '30 days' THEN
      RAISE EXCEPTION 'username_changed_recently' USING ERRCODE = 'P0001';
    END IF;
    NEW.username_changed_at := now();
  END IF;

  NEW.updated_at := now();
  RETURN NEW;
END;
$function$;

DROP TRIGGER IF EXISTS profiles_username_cooldown ON public.profiles;
CREATE TRIGGER profiles_username_cooldown
  BEFORE UPDATE ON public.profiles
  FOR EACH ROW EXECUTE FUNCTION public.enforce_username_change_cooldown();

-- Auth V1: use the username supplied at signup and expose a pre-signup
-- availability check so the client can show a friendly duplicate error.
CREATE OR REPLACE FUNCTION public.handle_new_user()
  RETURNS TRIGGER
  LANGUAGE plpgsql
  SECURITY DEFINER
  SET search_path TO ''
  AS $function$
DECLARE
  requested_username text;
  normalized_username text;
BEGIN
  requested_username := NULLIF(TRIM(NEW.raw_user_meta_data ->> 'username'), '');
  normalized_username := LOWER(requested_username);

  IF normalized_username IS NULL OR normalized_username !~ '^[a-z0-9_]{3,24}$' THEN
    RAISE EXCEPTION 'invalid_username' USING ERRCODE = 'P0001';
  END IF;

  BEGIN
    INSERT INTO public.profiles (
      id,
      username,
      display_name
    )
    VALUES (
      NEW.id,
      normalized_username,
      COALESCE(NULLIF(TRIM(NEW.raw_user_meta_data ->> 'display_name'), ''), normalized_username)
    )
    ON CONFLICT (id) DO NOTHING;
  EXCEPTION
    WHEN unique_violation THEN
      RAISE EXCEPTION 'username_taken' USING ERRCODE = 'P0001';
  END;

  RETURN NEW;
END;
$function$;

CREATE OR REPLACE FUNCTION public.is_username_available(requested_username text)
  RETURNS boolean
  LANGUAGE sql
  STABLE
  SECURITY DEFINER
  SET search_path TO ''
  AS $function$
  SELECT NOT EXISTS (
    SELECT 1
    FROM public.profiles
    WHERE lower(username) = lower(trim(requested_username))
  );
$function$;

REVOKE ALL ON FUNCTION public.is_username_available(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.is_username_available(text) TO anon, authenticated;

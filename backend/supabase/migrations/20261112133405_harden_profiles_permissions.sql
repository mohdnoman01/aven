-- Remove unnecessary privileges from anonymous users.
REVOKE ALL PRIVILEGES
ON TABLE public.profiles
FROM anon;

-- Restrict authenticated users to required operations.
REVOKE ALL PRIVILEGES
ON TABLE public.profiles
FROM authenticated;

GRANT SELECT, INSERT, UPDATE
ON TABLE public.profiles
TO authenticated;

-- Prevent application users from executing internal security function.
REVOKE EXECUTE
ON FUNCTION public.rls_auto_enable()
FROM PUBLIC, anon, authenticated;
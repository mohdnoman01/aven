-- Username-or-email login: resolve a public username to its auth email so
-- the client can call signInWithPassword(email, password). SECURITY DEFINER
-- because profiles has no email column (it lives in auth.users) and anon
-- callers must not read auth.users directly.
-- Tradeoff: anyone who knows a username can learn its email via this RPC.
-- Usernames are public identifiers; the password is never exposed.
-- Phone-only accounts have no email and keep using phone+password login.

create or replace function public.resolve_login_email(p_identifier text)
returns text
language plpgsql
stable
security definer
set search_path to ''
as $$
declare
  v_identifier text := lower(btrim(coalesce(p_identifier, '')));
  v_email text;
begin
  if v_identifier like '%@%' then
    return v_identifier;
  end if;
  if v_identifier !~ '^[a-z0-9_]{3,24}$' then
    return null;
  end if;
  select u.email into v_email
  from public.profiles p
  join auth.users u on u.id = p.id
  where lower(p.username) = v_identifier
  limit 1;
  return v_email;
end;
$$;

revoke all on function public.resolve_login_email(text) from public;
grant execute on function public.resolve_login_email(text) to anon, authenticated;

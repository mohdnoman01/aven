-- Username-or-email login resolution (resolve_login_email).
begin;
select plan(5);

create or replace function pg_temp.make_user(p_id uuid, p_username text) returns void
language plpgsql as $$
begin
  insert into auth.users (id, aud, role, email, encrypted_password, email_confirmed_at, raw_user_meta_data)
  values (p_id, 'authenticated', 'authenticated', p_username || '@test.local', '', now(),
          jsonb_build_object('username', p_username))
  on conflict (id) do nothing;
  insert into public.profiles (id, username, display_name)
  values (p_id, p_username, p_username)
  on conflict (id) do nothing;
end $$;

select pg_temp.make_user('18181818-1818-4818-8818-181818181818', 'login_user1');

-- Signed-out (anon) callers must be able to resolve before sign-in.
select set_config('role', 'anon', true);

-- 1: exact username resolves to the auth email
select is(public.resolve_login_email('login_user1'), 'login_user1@test.local',
  'username resolves to auth email');
-- 2: case/whitespace insensitive
select is(public.resolve_login_email('  LOGIN_USER1 '), 'login_user1@test.local',
  'username resolution is case and space insensitive');
-- 3: unknown username -> null
select is(public.resolve_login_email('nobody_here'), null,
  'unknown username resolves to null');
-- 4: email input passes through (normalized)
select is(public.resolve_login_email('Some@Example.com'), 'some@example.com',
  'email input passes through normalized');
-- 5: malformed identifier -> null
select is(public.resolve_login_email('bad-name!'), null,
  'malformed identifier resolves to null');

select * from finish();
rollback;

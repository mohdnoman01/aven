-- Public profile RPC (Beta 2 T15). Local stack only.
begin;
select plan(5);

create or replace function pg_temp.act_as(p_user uuid) returns void
language plpgsql as $$
begin
  perform set_config('role', 'authenticated', true);
  perform set_config('request.jwt.claims',
    jsonb_build_object('sub', p_user::text, 'role', 'authenticated', 'aud', 'authenticated')::text, true);
end $$;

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

select pg_temp.make_user('11111111-1111-1111-1111-111111111111', 'alice_t');
select pg_temp.make_user('22222222-2222-2222-2222-222222222222', 'bob_t');
select pg_temp.make_user('33333333-3333-3333-3333-333333333333', 'eve_t');
select pg_temp.make_user('44444444-4444-4444-4444-444444444444', 'carol_t');

insert into public.friendships (user_id, friend_id, status) values
  ('11111111-1111-1111-1111-111111111111', '44444444-4444-4444-4444-444444444444', 'ACCEPTED'),
  ('22222222-2222-2222-2222-222222222222', '44444444-4444-4444-4444-444444444444', 'ACCEPTED');

select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select is(
  (select friendship_state from public.get_public_profile('11111111-1111-1111-1111-111111111111')),
  'none', 'stranger sees a plain profile with no relationship');

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select mutual_friends_count from public.get_public_profile('22222222-2222-2222-2222-222222222222')),
  1::bigint, 'mutual friend count includes the shared friend');
select is(
  (select mutual_friends_sample from public.get_public_profile('22222222-2222-2222-2222-222222222222')),
  ARRAY['carol_t'], 'mutual friend sample lists the shared friend');

reset role;
insert into public.friendships (user_id, friend_id, status)
values ('22222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111', 'BLOCKED');

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.get_public_profile('22222222-2222-2222-2222-222222222222')),
  0::bigint, 'blocked pair returns no profile row');

select is(
  (select friendship_state from public.get_public_profile('11111111-1111-1111-1111-111111111111')),
  'self', 'own profile reports self state');

select * from finish();
rollback;

-- Room identity, roles and moderation (Beta 3 T3). Local stack only.
begin;
select plan(9);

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

reset role;
insert into public.communities (id, name, visibility)
values ('testcomm', 'Test Community', 'PUBLIC')
on conflict (id) do nothing;

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select public.create_room_with_details(
  'mods_t', 'testcomm', 'TEXT', 'About mods', ARRAY['gaming', 'chat'], 'Be kind.'
) as created_room \gset
create temp table pg_temp.test_room(id uuid);
insert into pg_temp.test_room values (:'created_room');
select is(
  (select joined from public.get_room_summary((select id from pg_temp.test_room))),
  true, 'creator is joined after create with details');
select is(
  (select my_role from public.get_room_summary((select id from pg_temp.test_room))),
  'OWNER', 'creator has OWNER role');
select is(
  (select tags @> ARRAY['gaming'] from public.get_room_summary((select id from pg_temp.test_room))),
  true, 'tags are stored');

select throws_ok(
  $$select public.create_room_with_details('bad_t', 'testcomm', 'TEXT', NULL, ARRAY['a','b','c','d','e','f'])$$,
  'P0001', null, 'more than five tags are rejected');

-- Bob joins as a plain member; member cannot run admin RPCs.
reset role;
insert into public.room_members (room_id, user_id)
values ((select id from pg_temp.test_room), '22222222-2222-2222-2222-222222222222'),
       ((select id from pg_temp.test_room), '33333333-3333-3333-3333-333333333333');

select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select throws_ok(
  $$select public.update_room_settings((select id from pg_temp.test_room), 'hacked')$$,
  'P0001', null, 'member cannot edit room settings');

-- Owner promotes bob to ADMIN; ADMIN cannot remove the OWNER.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select public.set_room_member_role((select id from pg_temp.test_room), '22222222-2222-2222-2222-222222222222', 'ADMIN');

select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select throws_ok(
  $$select public.remove_room_member((select id from pg_temp.test_room), '11111111-1111-1111-1111-111111111111')$$,
  'P0001', null, 'ADMIN cannot remove the OWNER');

-- Admin bans eve; eve cannot rejoin.
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select public.ban_room_member((select id from pg_temp.test_room), '33333333-3333-3333-3333-333333333333');

select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select throws_ok(
  $$insert into public.room_members (room_id, user_id) values ((select id from pg_temp.test_room), '33333333-3333-3333-3333-333333333333')$$,
  'P0001', null, 'banned user cannot rejoin');

-- Members list shows roles; blocked users are hidden from it.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select role from public.get_room_members((select id from pg_temp.test_room)) where username = 'bob_t'),
  'ADMIN', 'member list includes roles');

reset role;
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select public.block_user('22222222-2222-2222-2222-222222222222');
reset role;
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.get_room_members((select id from pg_temp.test_room)) where username = 'bob_t'),
  0::bigint, 'blocked users are hidden from the member list');

select * from finish();
rollback;

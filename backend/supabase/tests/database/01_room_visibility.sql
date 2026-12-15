-- Room visibility and DM access (Beta 2 T1/T4). Local stack only.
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

insert into public.communities (id, name, visibility)
values ('testcomm', 'Test Community', 'PUBLIC')
on conflict (id) do nothing;

-- A public room and a direct room between alice and bob.
insert into public.rooms (id, community_id, name, room_type, is_direct, dm_key)
values ('a1111111-1111-1111-1111-111111111111', 'testcomm', 'general_t', 'TEXT', false, null);
insert into public.rooms (id, community_id, name, room_type, is_direct, dm_key)
values ('a2222222-2222-2222-2222-222222222222', 'dm', 'Direct message', 'TEXT', true,
        '11111111-1111-1111-1111-111111111111:22222222-2222-2222-2222-222222222222');

insert into public.room_members (room_id, user_id) values
  ('a1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111'),
  ('a2222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111'),
  ('a2222222-2222-2222-2222-222222222222', '22222222-2222-2222-2222-222222222222');

insert into public.messages (room_id, sender_id, sender_name, body)
values ('a2222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111', 'alice_t', 'dm secret');

-- Eve (stranger) must not list the alice<->bob direct room.
select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select is(
  (select count(*) from public.rooms where id = 'a2222222-2222-2222-2222-222222222222'),
  0::bigint, 'stranger cannot see a direct room row');
select ok(
  (select count(*) from public.rooms where not is_direct) >= 1,
  'stranger can still list public rooms');

-- Alice (member) can list it and read its messages.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.rooms where id = 'a2222222-2222-2222-2222-222222222222'),
  1::bigint, 'member can see own direct room');
select is(
  (select count(*) from public.get_room_messages('a2222222-2222-2222-2222-222222222222', 10)),
  1::bigint, 'member can read direct room messages');

-- Eve cannot read messages from a room she is not a member of.
select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select throws_ok(
  $$select * from public.get_room_messages_page('a2222222-2222-2222-2222-222222222222')$$,
  'not_room_member', 'non-member message page is rejected');

select * from finish();
rollback;

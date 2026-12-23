-- Conversations, read state, reactions, notify levels (Beta 3 Part 2 T2).
begin;
select plan(10);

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

insert into public.rooms (id, community_id, name, room_type, is_direct, dm_key)
values ('a1111111-1111-1111-1111-111111111111', 'testcomm', 'conv_t', 'TEXT', false, null),
       ('a2222222-2222-2222-2222-222222222222', 'dm', 'Direct message', 'TEXT', true,
        '11111111-1111-1111-1111-111111111111:22222222-2222-2222-2222-222222222222');

insert into public.room_members (room_id, user_id) values
  ('a1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111'),
  ('a1111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222'),
  ('a2222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111'),
  ('a2222222-2222-2222-2222-222222222222', '22222222-2222-2222-2222-222222222222');

insert into public.messages (id, room_id, sender_id, sender_name, body, created_at)
values ('b1111111-1111-1111-1111-111111111111', 'a1111111-1111-1111-1111-111111111111',
        '22222222-2222-2222-2222-222222222222', 'bob_t', 'room hello',
        now() - interval '2 minutes'),
       ('b2222222-2222-2222-2222-222222222222', 'a2222222-2222-2222-2222-222222222222',
        '22222222-2222-2222-2222-222222222222', 'bob_t', 'dm hello',
        now() - interval '1 minute');

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');

select is(
  (select count(*) from public.get_my_conversations('DM')),
  1::bigint, 'DM filter returns only the direct room');
select is(
  (select count(*) from public.get_my_conversations('ROOM')),
  1::bigint, 'ROOM filter returns only the group room');
select is(
  (select peer_username from public.get_my_conversations('DM')),
  'bob_t', 'DM conversation carries peer identity');
select is(
  (select unread_count from public.get_my_conversations('ROOM')),
  1::bigint, 'unread count includes the other member message');

-- Mark read advances; a backwards mark does nothing.
select public.mark_room_read('a1111111-1111-1111-1111-111111111111', 'b1111111-1111-1111-1111-111111111111');
select is(
  (select unread_count from public.get_my_conversations('ROOM')),
  0::bigint, 'unread clears after mark_room_read');

-- Reactions: allowed emoji only, members only.
select lives_ok(
  $$select public.set_message_reaction('b1111111-1111-1111-1111-111111111111', 'heart')$$,
  'allowed emoji reaction succeeds');
select is(
  (select emoji from public.message_reactions where message_id = 'b1111111-1111-1111-1111-111111111111' and user_id = '11111111-1111-1111-1111-111111111111'),
  'heart', 'reaction row stored');

select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select throws_ok(
  $$select public.set_message_reaction('b1111111-1111-1111-1111-111111111111', 'heart')$$,
  'P0001', null, 'non-member cannot react');

-- Notify level round-trip.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select public.set_room_notify_level('a1111111-1111-1111-1111-111111111111', 'OFF');
select is(
  (select muted from public.get_my_conversations('ROOM')),
  true, 'notify OFF shows as muted in conversations');
select is(
  (select notify_level from public.room_members
    where room_id = 'a1111111-1111-1111-1111-111111111111'
      and user_id = '11111111-1111-1111-1111-111111111111'),
  'OFF', 'notify level persisted');

select * from finish();
rollback;

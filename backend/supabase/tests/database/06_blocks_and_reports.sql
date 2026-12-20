-- Blocks and reports (Beta 3 T1). Local stack only.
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

insert into public.friendships (user_id, friend_id, status) values
  ('11111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222', 'ACCEPTED');

-- Blocking removes the friendship both ways.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select lives_ok($$select public.block_user('22222222-2222-2222-2222-222222222222')$$,
  'block_user succeeds for the blocker');
select is(
  (select count(*) from public.friendships
    where (user_id = '11111111-1111-1111-1111-111111111111' and friend_id = '22222222-2222-2222-2222-222222222222')
       or (user_id = '22222222-2222-2222-2222-222222222222' and friend_id = '11111111-1111-1111-1111-111111111111')),
  0::bigint, 'blocking removes the friendship');
select is(
  (select count(*) from public.get_blocked_users()
    where id = '22222222-2222-2222-2222-222222222222'),
  1::bigint, 'blocker can list the blocked user');

-- Blocked user cannot send a friend request (generic error, no reveal).
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select throws_ok(
  $$insert into public.friendships (user_id, friend_id, status)
    values ('22222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111', 'PENDING')$$,
  'P0001', null, 'blocked user cannot send a friend request');

-- Blocked user's profile lookup returns no row.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.get_public_profile('22222222-2222-2222-2222-222222222222')),
  0::bigint, 'blocked user profile returns no row');

-- Unblock restores the ability to request again.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select public.unblock_user('22222222-2222-2222-2222-222222222222');
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select lives_ok(
  $$insert into public.friendships (user_id, friend_id, status)
    values ('22222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111', 'PENDING')$$,
  'after unblock a friend request works again');

-- Reporting: cannot report a message from a room you are not in.
reset role;
insert into public.communities (id, name, visibility)
values ('testcomm', 'Test Community', 'PUBLIC')
on conflict (id) do nothing;
insert into public.rooms (id, community_id, name, room_type, is_direct)
values ('a1111111-1111-1111-1111-111111111111', 'testcomm', 'rep_t', 'TEXT', false);
insert into public.room_members (room_id, user_id)
values ('a1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111');
insert into public.messages (id, room_id, sender_id, sender_name, body)
values ('b1111111-1111-1111-1111-111111111111', 'a1111111-1111-1111-1111-111111111111',
        '11111111-1111-1111-1111-111111111111', 'alice_t', 'reportable');

select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select throws_ok(
  $$select public.report_content('MESSAGE', 'b1111111-1111-1111-1111-111111111111', 'SPAM')$$,
  'P0001', null, 'non-member cannot report a message');

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select lives_ok(
  $$select public.report_content('MESSAGE', 'b1111111-1111-1111-1111-111111111111', 'SPAM', '  flood  ')$$,
  'member can report a message in their room');

reset role;
select is(
  (select details from public.reports where target_id = 'b1111111-1111-1111-1111-111111111111' limit 1),
  'flood', 'report details are trimmed');

select * from finish();
rollback;

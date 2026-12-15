-- Message pagination and account deletion (Beta 2 T4/T5). Local stack only.
begin;
select plan(13);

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

insert into public.communities (id, name, visibility)
values ('testcomm', 'Test Community', 'PUBLIC')
on conflict (id) do nothing;

insert into public.rooms (id, community_id, name, room_type, is_direct)
values ('a1111111-1111-1111-1111-111111111111', 'testcomm', 'busy_t', 'TEXT', false);
insert into public.room_members (room_id, user_id) values
  ('a1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111'),
  ('a1111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222');

insert into public.messages (room_id, sender_id, sender_name, body, created_at)
select 'a1111111-1111-1111-1111-111111111111',
       '11111111-1111-1111-1111-111111111111', 'alice_t', 'msg ' || g,
       timestamptz '2026-01-01 00:00:00+00' + (g || ' minutes')::interval
from generate_series(1, 150) g;

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');

-- Newest page: 50 rows, newest first.
select is(
  (select count(*) from public.get_room_messages_page('a1111111-1111-1111-1111-111111111111')),
  50::bigint, 'first page has 50 rows');
select is(
  (select body from public.get_room_messages_page('a1111111-1111-1111-1111-111111111111') limit 1),
  'msg 150', 'first page starts at the newest message');

-- Cursor page: next 50 older rows.
select is(
  (select count(*) from public.get_room_messages_page(
     'a1111111-1111-1111-1111-111111111111',
     (select min(created_at) from public.get_room_messages_page('a1111111-1111-1111-1111-111111111111')))),
  50::bigint, 'cursor page has the next 50 rows');
select is(
  (select body from public.get_room_messages_page(
     'a1111111-1111-1111-1111-111111111111',
     (select min(created_at) from public.get_room_messages_page('a1111111-1111-1111-1111-111111111111')))
   limit 1),
  'msg 100', 'cursor page continues older in order');

-- Legacy RPC now returns the newest 100, ascending.
select is(
  (select body from public.get_room_messages('a1111111-1111-1111-1111-111111111111', 100) limit 1),
  'msg 51', 'legacy RPC starts at the oldest of the newest 100');
select is(
  (select body from public.get_room_messages('a1111111-1111-1111-1111-111111111111', 100)
    order by created_at desc limit 1),
  'msg 150', 'legacy RPC ends at the newest message');

-- Account deletion: sent messages stay but lose the sender identity;
-- profile/auth rows and dependent rows are gone.
select lives_ok(
  $$select public.delete_my_account()$$,
  'delete_my_account runs for the caller');

reset role;
select is(
  (select count(*) from public.messages where body = 'msg 150' and sender_id is null),
  1::bigint, 'deleted users messages are anonymized, not removed');
select is(
  (select sender_name from public.messages where body = 'msg 150'),
  'Deleted user', 'anonymized sender display name is generic');
select is(
  (select count(*) from public.profiles where id = '11111111-1111-1111-1111-111111111111'),
  0::bigint, 'profile row is deleted');
select is(
  (select count(*) from auth.users where id = '11111111-1111-1111-1111-111111111111'),
  0::bigint, 'auth user row is deleted');
select is(
  (select count(*) from public.room_members where room_id = 'a1111111-1111-1111-1111-111111111111' and user_id = '11111111-1111-1111-1111-111111111111'),
  0::bigint, 'room memberships are removed by cascade');
select is(
  (select count(*) from public.room_members where room_id = 'a1111111-1111-1111-1111-111111111111' and user_id = '22222222-2222-2222-2222-222222222222'),
  1::bigint, 'other members are untouched');

select * from finish();
rollback;

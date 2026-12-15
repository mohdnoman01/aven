-- Friendships, profile avatar guard, and write rate limits (Beta 2 T1).
begin;
select plan(6);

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

-- A BLOCKED friendship between alice (requester) and bob (blocker).
insert into public.friendships (id, user_id, friend_id, status)
values ('f1111111-1111-1111-1111-111111111111',
        '11111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222', 'BLOCKED');

-- The blocked party (alice) cannot delete the BLOCKED row.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
delete from public.friendships where id = 'f1111111-1111-1111-1111-111111111111';
select is(
  (select count(*) from public.friendships where id = 'f1111111-1111-1111-1111-111111111111'),
  1::bigint, 'blocked party cannot delete a BLOCKED row');

-- The blocker (bob) still can.
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
delete from public.friendships where id = 'f1111111-1111-1111-1111-111111111111';
select is(
  (select count(*) from public.friendships where id = 'f1111111-1111-1111-1111-111111111111'),
  0::bigint, 'blocker can delete the row');

-- Avatar URL must be an https URL in the owner's own avatars folder.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select throws_ok(
  $$update public.profiles set avatar_url = 'https://evil.example.com/x.jpg'
    where id = '11111111-1111-1111-1111-111111111111'$$,
  'invalid_avatar_url', 'external avatar_url is rejected');
select throws_ok(
  $$update public.profiles set avatar_url = 'https://proj.supabase.co/storage/v1/object/public/avatars/22222222-2222-2222-2222-222222222222/a.jpg'
    where id = '11111111-1111-1111-1111-111111111111'$$,
  'invalid_avatar_url', 'avatar_url in another user folder is rejected');
select lives_ok(
  $$update public.profiles set avatar_url = 'https://proj.supabase.co/storage/v1/object/public/avatars/11111111-1111-1111-1111-111111111111/a.jpg'
    where id = '11111111-1111-1111-1111-111111111111'$$,
  'own-folder bucket avatar_url is accepted');

-- Rate limit: 60 friend requests in an hour already sent, the 61st fails.
reset role;
do $$
declare
  i integer;
  target_id uuid;
begin
  for i in 1..61 loop
    target_id := md5('rate-target-' || i)::uuid;
    perform pg_temp.make_user(target_id, 'rate_' || i);
  end loop;
  insert into public.friendships (user_id, friend_id, status)
  select '11111111-1111-1111-1111-111111111111', md5('rate-target-' || g)::uuid, 'PENDING'
  from generate_series(1, 60) g
  on conflict do nothing;
end $$;

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select throws_ok(
  $$insert into public.friendships (user_id, friend_id, status)
    values ('11111111-1111-1111-1111-111111111111', md5('rate-target-61')::uuid, 'PENDING')$$,
  'rate_limited', '61st friend request within an hour is rejected');

select * from finish();
rollback;

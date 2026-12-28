-- TODO 8: push token lifecycle + targeting tests.
begin;
select plan(8);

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

select pg_temp.make_user('11111111-1111-4111-8111-111111111111', 'push_alice');
select pg_temp.make_user('22222222-2222-4222-8222-222222222222', 'push_bob');
select pg_temp.make_user('33333333-3333-4333-8333-333333333333', 'push_carol');

reset role;
insert into public.communities (id, name, visibility, owner_id)
values ('push_comm', 'Push Test', 'PUBLIC', '11111111-1111-4111-8111-111111111111')
on conflict (id) do nothing;

insert into public.rooms (id, community_id, name, room_type, is_direct)
values ('c1111111-1111-4111-8111-111111111111', 'push_comm', 'Push Room', 'TEXT', false)
on conflict (id) do nothing;

insert into public.room_members (room_id, user_id, role) values
  ('c1111111-1111-4111-8111-111111111111', '11111111-1111-4111-8111-111111111111', 'OWNER'),
  ('c1111111-1111-4111-8111-111111111111', '22222222-2222-4222-8222-222222222222', 'MEMBER'),
  ('c1111111-1111-4111-8111-111111111111', '33333333-3333-4333-8333-333333333333', 'MEMBER')
on conflict do nothing;

update public.room_members set notify_level = 'ALL'
where room_id = 'c1111111-1111-4111-8111-111111111111'
  and user_id = '22222222-2222-4222-8222-222222222222';

insert into public.messages (id, room_id, sender_id, body, message_type)
values ('d1111111-1111-4111-8111-111111111111',
        'c1111111-1111-4111-8111-111111111111',
        '11111111-1111-4111-8111-111111111111', 'hello push', 'TEXT')
on conflict (id) do nothing;

-- 1-2: alice registers token; bob's row is his own
select pg_temp.act_as('11111111-1111-4111-8111-111111111111');
select lives_ok($$
  select public.register_push_token('alice-token-0001', 'android', '1.0.0')
$$, 'register token succeeds');

select pg_temp.act_as('22222222-2222-4222-8222-222222222222');
select lives_ok($$
  select public.register_push_token('bob-token-00002', 'android', '1.0.0')
$$, 'second user registers own token');

-- 3: targeting excludes sender, includes bob (carol has no token)
reset role;
select set_config('role', 'service_role', true);
select is(
  (select count(*) from public.get_notification_targets('d1111111-1111-4111-8111-111111111111')
   where user_id = '22222222-2222-4222-8222-222222222222'),
  1::bigint, 'bob is a notification target');

-- 4: sender is never a target
select is(
  (select count(*) from public.get_notification_targets('d1111111-1111-4111-8111-111111111111')
   where user_id = '11111111-1111-4111-8111-111111111111'),
  0::bigint, 'sender excluded from targets');

-- 5: bob unregisters; no longer a target
select pg_temp.act_as('22222222-2222-4222-8222-222222222222');
select lives_ok($$
  select public.unregister_push_token('bob-token-00002')
$$, 'unregister succeeds');
reset role;
select is(
  (select count(*) from public.get_notification_targets('d1111111-1111-4111-8111-111111111111')
   where user_id = '22222222-2222-4222-8222-222222222222'),
  0::bigint, 'unregistered user no longer targeted');

-- 6-7: unauthenticated register rejected (clear claims first)
reset role;
select set_config('request.jwt.claims', '{}', true);
select set_config('role', 'authenticated', true);
select throws_ok($$
  select public.register_push_token('anon-token-0001', 'android', '1.0.0')
$$, 'P0001', null, 'anonymous register rejected (no uid)');
select is(
  (select count(*) from public.push_tokens where token = 'anon-token-0001'),
  0::bigint, 'anonymous token never stored');

select * from finish();
rollback;

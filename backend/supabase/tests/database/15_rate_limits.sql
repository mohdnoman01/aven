-- TODO 5: room-join rate-limit boundary + cross-user isolation.
begin;
select plan(4);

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

select pg_temp.make_user('11111111-1111-1111-1111-111111111111', 'rl_alice');
select pg_temp.make_user('22222222-2222-2222-2222-222222222222', 'rl_bob');

reset role;
insert into public.communities (id, name, visibility, owner_id)
values ('rl_comm', 'Rate Limit Test', 'PUBLIC', '11111111-1111-1111-1111-111111111111')
on conflict (id) do nothing;

insert into public.community_members (community_id, user_id, role, status) values
  ('rl_comm', '11111111-1111-1111-1111-111111111111', 'MEMBER', 'ACTIVE'),
  ('rl_comm', '22222222-2222-2222-2222-222222222222', 'MEMBER', 'ACTIVE')
on conflict (community_id, user_id) do nothing;

insert into public.rooms (id, community_id, name, room_type, is_direct)
select ('a0000000-0000-4000-8000-' || lpad(to_hex(n), 12, '0'))::uuid,
       'rl_comm', 'R' || n, 'TEXT', false
from generate_series(1, 122) n
on conflict (id) do nothing;

-- Seed alice with 120 joins in the last hour (direct, as postgres).
insert into public.room_members (room_id, user_id, role, joined_at)
select ('a0000000-0000-4000-8000-' || lpad(to_hex(n), 12, '0'))::uuid,
       '11111111-1111-1111-1111-111111111111', 'MEMBER', now() - interval '10 minutes'
from generate_series(1, 120) n
on conflict do nothing;

-- 1: alice at limit -> next join rejected with rate_limited
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select throws_ok($$
  insert into public.room_members (room_id, user_id, role)
  values ('a0000000-0000-4000-8000-00000000007b', '11111111-1111-1111-1111-111111111111', 'MEMBER')
$$, 'P0001', 'rate_limited', 'join beyond 120/hour is rejected');

-- 2: bob unaffected (per-user isolation)
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select lives_ok($$
  insert into public.room_members (room_id, user_id, role)
  values ('a0000000-0000-4000-8000-000000000001', '22222222-2222-2222-2222-222222222222', 'MEMBER')
$$, 'other user join is not blocked by alice limit');

-- 3: alice rows older than 1h do not count (reset window)
reset role;
update public.room_members
set joined_at = now() - interval '2 hours'
where user_id = '11111111-1111-1111-1111-111111111111';
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select lives_ok($$
  insert into public.room_members (room_id, user_id, role)
  values ('a0000000-0000-4000-8000-00000000007a', '11111111-1111-1111-1111-111111111111', 'MEMBER')
$$, 'joins older than 1 hour reset the window');

-- 4: forged user_id still rejected by RLS (counter cannot be burned for victim)
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select throws_ok($$
  insert into public.room_members (room_id, user_id, role)
  values ('a0000000-0000-4000-8000-00000000007c', '11111111-1111-1111-1111-111111111111', 'MEMBER')
$$, '42501', null, 'forged user_id insert denied by RLS');

select * from finish();
rollback;

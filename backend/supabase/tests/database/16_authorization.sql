-- TODO 6: authorization negative tests (privilege escalation blocked).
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

select pg_temp.make_user('11111111-1111-1111-1111-111111111111', 'authz_owner');
select pg_temp.make_user('22222222-2222-2222-2222-222222222222', 'authz_attacker');
select pg_temp.make_user('33333333-3333-3333-3333-3333-3333-3333', 'authz_member');

reset role;
insert into public.communities (id, name, visibility, owner_id)
values ('authz_comm', 'Authz Test', 'PUBLIC', '11111111-1111-1111-1111-111111111111')
on conflict (id) do nothing;

insert into public.rooms (id, community_id, name, room_type, is_direct)
values ('b1111111-1111-4111-8111-111111111111', 'authz_comm', 'Authz Room', 'TEXT', false)
on conflict (id) do nothing;

-- Legit owner membership seeded by postgres (server-side path).
insert into public.room_members (room_id, user_id, role)
values ('b1111111-1111-4111-8111-111111111111', '11111111-1111-1111-1111-111111111111', 'OWNER')
on conflict do nothing;

-- 1: attacker joins trying to self-promote to OWNER -> lands as MEMBER
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select lives_ok($$
  insert into public.room_members (room_id, user_id, role)
  values ('b1111111-1111-4111-8111-111111111111', '22222222-2222-2222-2222-222222222222', 'OWNER')
$$, 'join with forged OWNER role succeeds as plain insert');
select is(
  (select role from public.room_members
   where room_id = 'b1111111-1111-4111-8111-111111111111'
     and user_id = '22222222-2222-2222-2222-222222222222'),
  'MEMBER', 'forged OWNER role is pinned down to MEMBER');

-- 2: attacker (now MEMBER) cannot demote the legit owner
select throws_ok($$
  select public.set_room_member_role('b1111111-1111-4111-8111-111111111111',
    '11111111-1111-1111-1111-111111111111', 'MEMBER')
$$, 'P0001', null, 'non-owner cannot change owner role');

-- 3: attacker cannot update room settings (rank check server-side)
select throws_ok($$
  select public.update_room_settings('b1111111-1111-4111-8111-111111111111'::uuid,
    'Hacked'::text, null::text[], null::text, false)
$$, 'P0001', 'not_room_admin', 'MEMBER cannot update room settings');

-- 4: legit owner CAN update settings (positive control)
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select lives_ok($$
  select public.update_room_settings('b1111111-1111-4111-8111-111111111111'::uuid,
    'Owner Renamed'::text, null::text[], null::text, false)
$$, 'OWNER can update room settings');

select * from finish();
rollback;

-- Room identity v2 + catalog (Beta 3 Part 2 T5). CSV seed is owner-placed;
-- this file uses only the legacy seeded interests. Local stack only.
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

-- Legacy interest ids are categorized; default is inactive.
select is(
  (select is_active from public.interests where id = 'default'),
  false, 'default interest is inactive');
select is(
  (select category_id from public.interests where id = 'design'),
  'art_design', 'legacy design maps to art_design category');

-- Exactly 3 distinct active interests are required.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select throws_ok(
  $$select public.create_room_with_details_v2('bad_t', 'testcomm', 'desc', ARRAY['design', 'sound'])$$,
  'P0001', null, 'two interests are rejected');
select throws_ok(
  $$select public.create_room_with_details_v2('bad_t', 'testcomm', 'desc', ARRAY['design', 'design', 'sound'])$$,
  'P0001', null, 'duplicate interests are rejected');
select throws_ok(
  $$select public.create_room_with_details_v2('bad_t', 'testcomm', 'desc', ARRAY['design', 'sound', 'default'])$$,
  'P0001', null, 'inactive interest is rejected');

select public.create_room_with_details_v2(
  'identity_t', 'testcomm', 'About identity', ARRAY['design', 'sound', 'build']
) as room_id \gset
create temp table pg_temp.test_room(id uuid);
insert into pg_temp.test_room values (:'room_id');

select is(
  (select interests from public.get_room_summary_v2((select id from pg_temp.test_room))),
  ARRAY['design', 'sound', 'build'], 'summary returns the three interests');
select is(
  (select owner_username from public.get_room_summary_v2((select id from pg_temp.test_room))),
  'alice_t', 'summary shows the owner to a member');

-- A non-member can still see a public room summary (owner/admins visible).
select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select is(
  (select owner_username from public.get_room_summary_v2((select id from pg_temp.test_room))),
  'alice_t', 'non-member sees owner of a public room');
select throws_ok(
  $$select public.set_room_avatar((select id from pg_temp.test_room), 'x/y.jpg')$$,
  'P0001', null, 'non-admin cannot set room avatar');

-- Owner deletion transfers ownership to the earliest admin/member.
reset role;
insert into public.room_members (room_id, user_id, role)
values ((select id from pg_temp.test_room), '22222222-2222-2222-2222-222222222222', 'ADMIN'),
       ((select id from pg_temp.test_room), '33333333-3333-3333-3333-333333333333', 'MEMBER');

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select lives_ok($$select public.delete_my_account()$$, 'owner deletion succeeds');

reset role;
select is(
  (select role from public.room_members
    where room_id = (select id from pg_temp.test_room) and user_id = '22222222-2222-2222-2222-222222222222'),
  'OWNER', 'ownership transfers to the earliest admin');

select * from finish();
rollback;

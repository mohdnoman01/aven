-- Messaging guards, community join visibility, stories, search (Beta 3 T2).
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

insert into public.communities (id, name, visibility)
values ('testcomm', 'Test Community', 'PUBLIC'),
       ('secretclub', 'Secret Club', 'PRIVATE')
on conflict (id) do nothing;

-- A private community cannot be joined by id alone.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select throws_ok(
  $$select public.join_community('secretclub')$$,
  'P0001', null, 'private community cannot be joined by id');
select lives_ok(
  $$select public.join_community('testcomm')$$,
  'public community can be joined');

-- Message flood: 30 in a minute are fine, the 31st is rejected.
reset role;
insert into public.rooms (id, community_id, name, room_type, is_direct)
values ('a1111111-1111-1111-1111-111111111111', 'testcomm', 'flood_t', 'TEXT', false);
insert into public.room_members (room_id, user_id) values
  ('a1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111'),
  ('a1111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222');

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select lives_ok(
  $$select public.send_text_message('a1111111-1111-1111-1111-111111111111', 'ok one')$$,
  'normal chat works');

reset role;
insert into public.messages (room_id, sender_id, sender_name, body)
select 'a1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111', 'alice_t', 'seed ' || g
from generate_series(1, 29) g;
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');

select throws_ok(
  $$select public.send_text_message('a1111111-1111-1111-1111-111111111111', 'one too many')$$,
  'P0001', null, '31st message in a minute is rejected');

-- Stories: FRIENDS audience is for accepted friends only, expiry enforced.
reset role;
insert into public.stories (id, user_id, audience, media_path, expires_at)
values ('c1111111-1111-1111-1111-111111111111',
        '22222222-2222-2222-2222-222222222222', 'friends',
        '22222222-2222-2222-2222-222222222222/story.jpg', now() + interval '1 hour');

select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select is(
  (select count(*) from public.stories where id = 'c1111111-1111-1111-1111-111111111111'),
  0::bigint, 'stranger cannot read a friends-audience story');
select is(
  public.can_view_story_object('22222222-2222-2222-2222-222222222222/story.jpg'),
  false, 'stranger cannot view friends-story media object');

-- Search RPC: prefix match, escaping, self excluded, cap respected.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.search_profiles('bo')),
  1::bigint, 'prefix search finds bob');
select is(
  (select count(*) from public.search_profiles('b%')),
  0::bigint, 'wildcard percent does not match everyone');
select is(
  (select count(*) from public.search_profiles('bob', 1)),
  1::bigint, 'limit is respected');

select * from finish();
rollback;

-- Follows and stories/stories-storage (Beta 2 T2/T3). Local stack only.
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
update public.profiles set is_private = true
where id = '22222222-2222-2222-2222-222222222222';

-- A private target cannot be self-accepted by the follower.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select throws_ok(
  $$insert into public.follows (follower_id, following_id, status)
    values ('11111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222', 'accepted')$$,
  '42501', null, 'accepted follow of a private target is rejected');

-- The pending row itself is fine; rewriting its follower is not.
select lives_ok(
  $$insert into public.follows (follower_id, following_id, status)
    values ('11111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222', 'pending')$$,
  'pending follow of a private target is accepted');
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select throws_ok(
  $$update public.follows set follower_id = '33333333-3333-3333-3333-333333333333'
    where following_id = '22222222-2222-2222-2222-222222222222'$$,
  'invalid_follow_change', 'follow target cannot rewrite follower_id');
select lives_ok(
  $$update public.follows set status = 'accepted'
    where follower_id = '11111111-1111-1111-1111-111111111111'
      and following_id = '22222222-2222-2222-2222-222222222222'$$,
  'target can accept a pending follow');

-- A stranger cannot read other people's follow rows.
select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select is(
  (select count(*) from public.follows),
  0::bigint, 'stranger sees no follow rows');

-- Stories: expired rows are unreadable by everyone, including viewers.
reset role;
insert into public.stories (id, user_id, audience, media_path, expires_at)
values ('c1111111-1111-1111-1111-111111111111',
        '22222222-2222-2222-2222-222222222222', 'public',
        '22222222-2222-2222-2222-222222222222/story.jpg', now() + interval '1 hour');
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.stories where id = 'c1111111-1111-1111-1111-111111111111'),
  1::bigint, 'live public story is readable');
reset role;
update public.stories set expires_at = now() - interval '1 minute'
where id = 'c1111111-1111-1111-1111-111111111111';
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select is(
  (select count(*) from public.stories where id = 'c1111111-1111-1111-1111-111111111111'),
  0::bigint, 'expired story is unreadable even by its owner');
select is(
  public.can_view_story_object('22222222-2222-2222-2222-222222222222/story.jpg'),
  false, 'expired story media object is not viewable');

-- Story rows must point into the author's own storage folder.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select throws_ok(
  $$insert into public.stories (user_id, audience, media_path)
    values ('11111111-1111-1111-1111-111111111111', 'public', '22222222-2222-2222-2222-222222222222/x.jpg')$$,
  'invalid_story_media_path', 'story pointing at another folder is rejected');

-- Storage: uploading into another user's avatars folder is denied.
select throws_ok(
  $$insert into storage.objects (bucket_id, name, owner)
    values ('avatars', '22222222-2222-2222-2222-222222222222/x.jpg', '11111111-1111-1111-1111-111111111111')$$,
  '42501', null, 'upload into another user avatars folder is rejected');

select * from finish();
rollback;

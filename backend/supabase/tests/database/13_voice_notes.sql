-- Voice notes: AUDIO send validation + conversation preview label.
begin;
select plan(7);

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

select pg_temp.make_user('11111111-1111-1111-1111-111111111111', 'alice_voice');
select pg_temp.make_user('22222222-2222-2222-2222-222222222222', 'bob_voice');
select pg_temp.make_user('33333333-3333-3333-3333-3333-3333-3333', 'eve_voice');

reset role;
insert into public.communities (id, name, visibility)
values ('voice_t', 'Voice Test', 'PUBLIC')
on conflict (id) do nothing;

insert into public.rooms (id, community_id, name, room_type, is_direct, dm_key)
values ('a1111111-1111-1111-1111-111111111111', 'voice_t', 'voice_room_t', 'TEXT', false, null)
on conflict (id) do nothing;

insert into public.room_members (room_id, user_id) values
  ('a1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111'),
  ('a1111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222');

-- 1: member sends a valid AUDIO message (path room/user/file, duration, mime)
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select lives_ok($$
  select public.send_media_message(
    'a1111111-1111-1111-1111-111111111111', 'AUDIO', '',
    'a1111111-1111-1111-1111-111111111111/11111111-1111-1111-1111-111111111111/voice.m4a',
    'audio/mp4', 450000, 30000, 0, '{}'::jsonb)
$$, 'valid voice note is accepted');

-- 2: AUDIO without duration is rejected
select throws_ok($$
  select public.send_media_message(
    'a1111111-1111-1111-1111-111111111111', 'AUDIO', '',
    'a1111111-1111-1111-1111-111111111111/11111111-1111-1111-1111-111111111111/voice2.m4a',
    'audio/mp4', 450000, null, 0, '{}'::jsonb)
$$, 'P0001', 'invalid_duration', 'voice note without duration is rejected');

-- 3: AUDIO with a non-audio mime is rejected
select throws_ok($$
  select public.send_media_message(
    'a1111111-1111-1111-1111-111111111111', 'AUDIO', '',
    'a1111111-1111-1111-1111-111111111111/11111111-1111-1111-1111-111111111111/voice3.m4a',
    'image/jpeg', 450000, 30000, 0, '{}'::jsonb)
$$, 'P0001', 'invalid_media_mime', 'voice note with image mime is rejected');

-- 4: AUDIO with someone else's path segment is rejected
select throws_ok($$
  select public.send_media_message(
    'a1111111-1111-1111-1111-111111111111', 'AUDIO', '',
    'a1111111-1111-1111-1111-111111111111/22222222-2222-2222-2222-222222222222/voice4.m4a',
    'audio/mp4', 450000, 30000, 0, '{}'::jsonb)
$$, 'P0001', 'invalid_media_path', 'voice note with foreign path is rejected');

-- 5: PHOTO regression still works
select lives_ok($$
  select public.send_media_message(
    'a1111111-1111-1111-1111-111111111111', 'PHOTO', '',
    'a1111111-1111-1111-1111-111111111111/11111111-1111-1111-1111-111111111111/pic.jpg',
    'image/jpeg', 123456, null, 0, '{}'::jsonb)
$$, 'photo send still works');

-- 6: non-member cannot send voice notes
select pg_temp.act_as('33333333-3333-3333-3333-3333-3333-3333');
select throws_ok($$
  select public.send_media_message(
    'a1111111-1111-1111-1111-111111111111', 'AUDIO', '',
    'a1111111-1111-1111-1111-111111111111/33333333-3333-3333-3333-3333-3333-3333/voice.m4a',
    'audio/mp4', 450000, 30000, 0, '{}'::jsonb)
$$, 'P0001', 'not_room_member', 'non-member cannot send a voice note');

-- 7: conversation preview labels the newest voice note (make AUDIO newest;
-- now() ties inside one transaction, so nudge it as the owner first)
reset role;
update public.messages set created_at = now() + interval '1 minute'
where message_type = 'AUDIO';
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select is(
  (select last_message_preview from public.get_my_conversations('ROOM')
   where room_id = 'a1111111-1111-1111-1111-111111111111'),
  'Voice message'::text, 'conversation preview labels voice notes');

select * from finish();
rollback;

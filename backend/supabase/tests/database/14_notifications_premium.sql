-- Notifications center + quiet hours + premium flags (all disabled).
begin;
select plan(12);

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

select pg_temp.make_user('11111111-1111-1111-1111-111111111111', 'alice_n');
select pg_temp.make_user('22222222-2222-2222-2222-222222222222', 'bob_n');
select pg_temp.make_user('33333333-3333-3333-3333-3333-3333-3333', 'carol_n');
select pg_temp.make_user('44444444-4444-4444-4444-444444444444', 'dan_n');
select pg_temp.make_user('55555555-5555-5555-5555-555555555555', 'eve_n');

reset role;
insert into public.communities (id, name, visibility)
values ('notif_t', 'Notif Test', 'PUBLIC')
on conflict (id) do nothing;

insert into public.community_members (community_id, user_id, role, status) values
  ('notif_t', '11111111-1111-1111-1111-111111111111', 'OWNER', 'ACTIVE'),
  ('notif_t', '22222222-2222-2222-2222-222222222222', 'MEMBER', 'ACTIVE')
on conflict (community_id, user_id) do nothing;

insert into public.rooms (id, community_id, name, room_type, is_direct, dm_key)
values ('a1111111-1111-1111-1111-111111111111', 'notif_t', 'DM', 'TEXT', true,
        '11111111-1111-1111-1111-111111111111:22222222-2222-2222-2222-222222222222'),
       ('a2222222-2222-2222-2222-222222222222', 'notif_t', 'DM2', 'TEXT', true,
        '33333333-3333-3333-3333-3333-3333-3333:44444444-4444-4444-4444-444444444444')
on conflict (id) do nothing;

insert into public.room_members (room_id, user_id) values
  ('a1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111'),
  ('a1111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222'),
  ('a2222222-2222-2222-2222-222222222222', '33333333-3333-3333-3333-3333-3333-3333'),
  ('a2222222-2222-2222-2222-222222222222', '44444444-4444-4444-4444-444444444444');

insert into public.community_posts (id, community_id, author_id, title, body)
values ('c1111111-1111-1111-1111-111111111111', 'notif_t',
        '11111111-1111-1111-1111-111111111111', 'Alice post', 'for comments');

-- 1: friend request insert creates a notification for the addressee
insert into public.friendships (id, user_id, friend_id, status)
values ('f1111111-1111-1111-1111-111111111111',
        '11111111-1111-1111-1111-111111111111',
        '22222222-2222-2222-2222-222222222222', 'PENDING')
on conflict (id) do nothing;

select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select is(
  (select notification_type from public.get_notifications()
   order by created_at desc limit 1),
  'FRIEND_REQUEST'::text, 'friend request notifies the addressee');

-- 2: accepting creates FRIEND_ACCEPTED for the requester
reset role;
update public.friendships set status = 'ACCEPTED'
where id = 'f1111111-1111-1111-1111-111111111111';

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.get_notifications() where notification_type = 'FRIEND_ACCEPTED'),
  1::bigint, 'acceptance notifies the requester');

-- 3: DM message creates a MESSAGE notification for the other member
reset role;
insert into public.messages (room_id, sender_id, sender_name, body)
values ('a1111111-1111-1111-1111-111111111111',
        '22222222-2222-2222-2222-222222222222', 'bob_n', 'hi alice');

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.get_notifications() where notification_type = 'MESSAGE'),
  1::bigint, 'direct message notifies the other member');

-- 4: post comment notifies the post author
reset role;
insert into public.post_comments (post_id, author_id, body)
values ('c1111111-1111-1111-1111-111111111111',
        '22222222-2222-2222-2222-222222222222', 'nice post');

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.get_notifications() where notification_type = 'POST_COMMENT'),
  1::bigint, 'comment notifies the post author');

-- 5: mark one read, then mark-all read
select lives_ok($$
  select public.mark_notification_read(id) from public.get_notifications() limit 1
$$, 'mark single notification read');
select lives_ok($$
  select public.mark_all_notifications_read()
$$, 'mark all notifications read');

-- 6: only one unread remains false after mark-all (total stays, read flips)
select is(
  (select count(*) from public.get_notifications() where is_read = false),
  0::bigint, 'no unread notifications after mark-all');

-- 7: blocked pair produces no MESSAGE notification (carol blocks dan)
reset role;
insert into public.user_blocks (blocker_id, blocked_id)
values ('33333333-3333-3333-3333-3333-3333-3333', '44444444-4444-4444-4444-444444444444')
on conflict do nothing;
insert into public.messages (room_id, sender_id, sender_name, body)
values ('a2222222-2222-2222-2222-222222222222',
        '44444444-4444-4444-4444-444444444444', 'dan_n', 'hi carol');

select pg_temp.act_as('33333333-3333-3333-3333-3333-3333-3333');
select is(
  (select count(*) from public.get_notifications() where notification_type = 'MESSAGE'),
  0::bigint, 'blocked sender produces no notification');

-- 8: quiet hours suppress MESSAGE notifications (dan in quiet window now)
reset role;
insert into public.user_notification_preferences (user_id, quiet_start_min, quiet_end_min)
values ('44444444-4444-4444-4444-444444444444',
        ((extract(hour from now() at time zone 'UTC') * 60
          + extract(minute from now() at time zone 'UTC'))::int + 1430) % 1440,
        ((extract(hour from now() at time zone 'UTC') * 60
          + extract(minute from now() at time zone 'UTC'))::int + 10) % 1440)
on conflict (user_id) do update
  set quiet_start_min = excluded.quiet_start_min, quiet_end_min = excluded.quiet_end_min;

insert into public.messages (room_id, sender_id, sender_name, body)
values ('a1111111-1111-1111-1111-111111111111',
        '22222222-2222-2222-2222-222222222222', 'bob_n', 'quiet test setup');

select pg_temp.act_as('44444444-4444-4444-4444-444444444444');
select is(
  public.is_in_quiet_hours('44444444-4444-4444-4444-444444444444'),
  true, 'quiet window covering now is detected');

-- directly verify suppression for a MESSAGE to dan in the DM2 room
reset role;
insert into public.messages (room_id, sender_id, sender_name, body)
values ('a2222222-2222-2222-2222-222222222222',
        '33333333-3333-3333-3333-3333-3333-3333', 'carol_n', 'are you awake?');

select pg_temp.act_as('44444444-4444-4444-4444-444444444444');
select is(
  (select count(*) from public.get_notifications() where notification_type = 'MESSAGE'),
  0::bigint, 'quiet hours suppress MESSAGE notifications');

-- 9: other users see none of alice's notifications
select pg_temp.act_as('55555555-5555-5555-5555-555555555555');
select is(
  (select count(*) from public.get_notifications()),
  0::bigint, 'notifications are private to the recipient');

-- 10: premium entitlement rows cannot activate while flags are off
reset role;
insert into public.user_entitlements (user_id, entitlement_key, entitlement_source, is_active)
values ('11111111-1111-1111-1111-111111111111', 'premium_themes', 'manual', true)
on conflict (user_id, entitlement_key) do nothing;

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  public.has_entitlement('premium_themes'),
  false, 'entitlement stays off while premium flags are false');

select * from finish();
rollback;

-- Seen receipts (Beta 3 Part 1 follow-up). Local stack only.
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

select pg_temp.make_user('11111111-1111-1111-1111-111111111111', 'alice_t');
select pg_temp.make_user('22222222-2222-2222-2222-222222222222', 'bob_t');
select pg_temp.make_user('33333333-3333-3333-3333-333333333333', 'eve_t');

reset role;
insert into public.communities (id, name, visibility)
values ('testcomm', 'Test Community', 'PUBLIC')
on conflict (id) do nothing;

insert into public.rooms (id, community_id, name, room_type, is_direct)
values ('a1111111-1111-1111-1111-111111111111', 'testcomm', 'seen_t', 'TEXT', false);

insert into public.room_members (room_id, user_id) values
  ('a1111111-1111-1111-1111-111111111111', '11111111-1111-1111-1111-111111111111'),
  ('a1111111-1111-1111-1111-111111111111', '22222222-2222-2222-2222-222222222222');

insert into public.messages (id, room_id, sender_id, sender_name, body)
values ('b1111111-1111-1111-1111-111111111111', 'a1111111-1111-1111-1111-111111111111',
        '11111111-1111-1111-1111-111111111111', 'alice_t', 'hello seen');

-- Bob opens the room: his mark lands, alice's own messages are not marked.
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select lives_ok($$select public.mark_room_seen('a1111111-1111-1111-1111-111111111111')$$,
  'member can mark the room seen');
select lives_ok($$select public.mark_room_seen('a1111111-1111-1111-1111-111111111111')$$,
  'marking twice is idempotent');

reset role;
select is(
  (select count(*) from public.message_receipts where message_id = 'b1111111-1111-1111-1111-111111111111'),
  1::bigint, 'one receipt row exists after marking');

-- Sender sees the viewer in the summary and the detail list.
select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select seen_count from public.get_receipt_summary(
     'a1111111-1111-1111-1111-111111111111',
     ARRAY['b1111111-1111-1111-1111-111111111111']::uuid[])),
  1::bigint, 'sender summary counts the viewer');
select is(
  (select username from public.get_message_receipts('b1111111-1111-1111-1111-111111111111')),
  'bob_t', 'sender can list who saw the message');

-- A non-member gets nothing from the summary.
select pg_temp.act_as('33333333-3333-3333-3333-333333333333');
select throws_ok(
  $$select * from public.get_receipt_summary(
       'a1111111-1111-1111-1111-111111111111',
       ARRAY['b1111111-1111-1111-1111-111111111111']::uuid[])$$,
  'P0001', null, 'non-member summary is rejected');

-- Viewer with show_seen=false is hidden from the sender.
reset role;
update public.profiles set show_seen = false
where id = '22222222-2222-2222-2222-222222222222';

select pg_temp.act_as('11111111-1111-1111-1111-111111111111');
select is(
  (select count(*) from public.get_receipt_summary(
     'a1111111-1111-1111-1111-111111111111',
     ARRAY['b1111111-1111-1111-1111-111111111111']::uuid[])),
  0::bigint, 'seen-off viewer is hidden from the summary');

select * from finish();
rollback;

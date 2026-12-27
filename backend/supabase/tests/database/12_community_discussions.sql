-- Community discussions: posts/comments/starters RLS + moderator RPCs + reports.
begin;
select plan(18);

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

select pg_temp.make_user('11111111-1111-1111-1111-111111111111', 'alice_disc');
select pg_temp.make_user('22222222-2222-2222-2222-222222222222', 'bob_disc');
select pg_temp.make_user('33333333-3333-3333-3333-3333-3333-3333', 'carol_disc');
select pg_temp.make_user('44444444-4444-4444-4444-444444444444', 'eve_disc');
select pg_temp.make_user('55555555-5555-5555-5555-555555555555', 'dan_disc');

reset role;
insert into public.communities (id, name, visibility, owner_id)
values ('discuss_t', 'Discussion Test', 'PUBLIC', '11111111-1111-1111-1111-111111111111')
on conflict (id) do nothing;

insert into public.community_members (community_id, user_id, role, status) values
  ('discuss_t', '11111111-1111-1111-1111-111111111111', 'OWNER', 'ACTIVE'),
  ('discuss_t', '22222222-2222-2222-2222-222222222222', 'MODERATOR', 'ACTIVE'),
  ('discuss_t', '33333333-3333-3333-3333-3333-3333-3333', 'MEMBER', 'ACTIVE'),
  ('discuss_t', '55555555-5555-5555-5555-555555555555', 'MEMBER', 'BANNED')
on conflict (community_id, user_id) do nothing;

insert into public.community_posts (id, community_id, author_id, title, body)
values ('c1111111-1111-1111-1111-111111111111', 'discuss_t',
        '22222222-2222-2222-2222-222222222222', 'Bob post', 'hello discussion'),
       ('c2222222-2222-2222-2222-222222222222', 'discuss_t',
        '33333333-3333-3333-3333-3333-3333-3333', 'Carol post', 'mine to delete');

insert into public.post_comments (id, post_id, author_id, body)
values ('d1111111-1111-1111-1111-111111111111', 'c1111111-1111-1111-1111-111111111111',
        '22222222-2222-2222-2222-222222222222', 'bob comment on bob post'),
       ('d2222222-2222-2222-2222-222222222222', 'c2222222-2222-2222-2222-222222222222',
        '22222222-2222-2222-2222-222222222222', 'bob comment on carol post');

-- 1-2: active member creates a post and can read the feed
select pg_temp.act_as('33333333-3333-3333-3333-3333-3333-3333');
select lives_ok($$
  insert into public.community_posts (community_id, author_id, title, body)
  values ('discuss_t', '33333333-3333-3333-3333-3333-3333-3333', 'Carol new', 'body')
$$, 'active member can create a post');
select is(
  (select count(*) from public.community_posts where community_id = 'discuss_t'),
  3::bigint, 'member sees all live posts in the public community');

-- 3: non-member cannot post
select pg_temp.act_as('44444444-4444-4444-4444-444444444444');
select throws_ok($$
  insert into public.community_posts (community_id, author_id, title, body)
  values ('discuss_t', '44444444-4444-4444-4444-444444444444', 'Eve post', 'nope')
$$, '42501', null, 'non-member cannot create a post');

-- 4: active member comments on a live post
select pg_temp.act_as('33333333-3333-3333-3333-3333-3333-3333');
select lives_ok($$
  insert into public.post_comments (post_id, author_id, body)
  values ('c1111111-1111-1111-1111-111111111111',
          '33333333-3333-3333-3333-3333-3333-3333', 'carol reply')
$$, 'active member can comment');

-- 5: non-member cannot comment
select pg_temp.act_as('44444444-4444-4444-4444-444444444444');
select throws_ok($$
  insert into public.post_comments (post_id, author_id, body)
  values ('c1111111-1111-1111-1111-111111111111',
          '44444444-4444-4444-4444-444444444444', 'eve comment')
$$, '42501', null, 'non-member cannot comment');

-- 6: reply parent must belong to the same post (d222 is on Carol's post)
select pg_temp.act_as('33333333-3333-3333-3333-3333-3333-3333');
select throws_ok($$
  insert into public.post_comments (post_id, author_id, parent_comment_id, body)
  values ('c1111111-1111-1111-1111-111111111111',
          '33333333-3333-3333-3333-3333-3333-3333',
          'd2222222-2222-2222-2222-222222222222', 'cross-post reply')
$$, '42501', null, 'reply parent on another post is rejected');

-- 7-8: moderator pin works; plain member cannot pin
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select lives_ok($$
  select public.set_post_pinned('c1111111-1111-1111-1111-111111111111', true)
$$, 'moderator can pin a post');
select pg_temp.act_as('33333333-3333-3333-3333-3333-3333-3333');
select throws_ok($$
  select public.set_post_pinned('c1111111-1111-1111-1111-111111111111', false)
$$, 'P0001', 'not_moderator', 'plain member cannot pin');

-- 9-10: starters are moderator-managed
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select lives_ok($$
  insert into public.community_discussion_starters (community_id, prompt, created_by)
  values ('discuss_t', 'What are you building?', '22222222-2222-2222-2222-222222222222')
$$, 'moderator can add a discussion starter');
select pg_temp.act_as('33333333-3333-3333-3333-3333-3333-3333');
select throws_ok($$
  insert into public.community_discussion_starters (community_id, prompt, created_by)
  values ('discuss_t', 'Sneaky prompt', '33333333-3333-3333-3333-3333-3333-3333')
$$, '42501', null, 'plain member cannot add a starter');

-- 11-13: reports for POST / COMMENT / COMMUNITY
select pg_temp.act_as('33333333-3333-3333-3333-3333-3333-3333');
select lives_ok($$
  select public.report_content('POST', 'c1111111-1111-1111-1111-111111111111', 'SPAM')
$$, 'member can report a post');
select lives_ok($$
  select public.report_content('COMMENT', 'd1111111-1111-1111-1111-111111111111', 'HARASSMENT')
$$, 'member can report a comment');
select lives_ok($$
  select public.report_content('COMMUNITY', 'discuss_t', 'OTHER')
$$, 'member can report a community');

-- 14-15: author soft-deletes own post; it disappears from readers
select pg_temp.act_as('33333333-3333-3333-3333-3333-3333-3333');
select lives_ok($$
  update public.community_posts set deleted_at = now()
  where id = 'c2222222-2222-2222-2222-222222222222'
$$, 'author can soft-delete own post');
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select is(
  (select count(*) from public.community_posts where id = 'c2222222-2222-2222-2222-222222222222'),
  0::bigint, 'soft-deleted post is no longer readable by other members');
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');

-- 16: banned member cannot post
select pg_temp.act_as('55555555-5555-5555-5555-555555555555');
select throws_ok($$
  insert into public.community_posts (community_id, author_id, title, body)
  values ('discuss_t', '55555555-5555-5555-5555-555555555555', 'Dan post', 'banned')
$$, '42501', null, 'banned member cannot create a post');

-- 17-18: moderator removes a member; nobody removes the owner
select pg_temp.act_as('22222222-2222-2222-2222-222222222222');
select lives_ok($$
  select public.remove_community_member('discuss_t', '55555555-5555-5555-5555-555555555555')
$$, 'moderator can remove a plain member');
select throws_ok($$
  select public.remove_community_member('discuss_t', '11111111-1111-1111-1111-111111111111')
$$, 'P0001', 'cannot_moderate_owner', 'owner cannot be removed');

select * from finish();
rollback;

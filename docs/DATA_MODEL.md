# Initial Data Model

This is a conceptual model, not a migration. Column types, indexes, constraints and RLS policies must be designed and reviewed before implementation.

## Core entities

- **profiles:** user_id, username, display_name, bio, avatar_path, privacy_settings, created_at.
- **interests:** id, slug, label.
- **user_interests:** user_id, interest_id.
- **communities:** id, name, slug, description, visibility, owner_id, created_at.
- **community_members:** community_id, user_id, role, status, joined_at.
- **rooms:** id, community_id, name, topic, room_type, created_by, created_at.
- **messages:** id, room_id, sender_id, message_type, body, media_path, created_at, expires_at, deleted_at.
- **message_reports:** id, reporter_id, message_id, reason, status, created_at.
- **user_blocks:** blocker_id, blocked_id, created_at.
- **friendships/circles:** relationship state and privacy rules to be defined after UX validation.
- **moderation_actions:** actor_id, target_type, target_id, action, reason, created_at.

## Relationship outline

- A profile can select many interests.
- A community has many members and rooms.
- A room belongs to a community and has many messages.
- A message belongs to one room and one sender.
- Reports and moderation actions must be access-restricted and auditable.

## Design rules

- Use stable UUID identifiers where appropriate.
- Add foreign keys and explicit deletion behaviour.
- Enforce unique usernames/slugs with case-insensitive rules.
- Store media in object storage; database stores references and metadata.
- Define indexes for room timelines, membership lookups and expiry jobs.
- Use server timestamps and avoid trusting client-provided ownership fields.
- Keep moderation/audit data separate from ordinary user-visible content.

## RLS questions to resolve

- Can a non-member view a public community's rooms or message history?
- Can private community members see each other's profiles?
- Who can edit/delete a message, and for how long?
- Which moderator actions are visible to the affected user?
- How do blocked users interact in shared communities?

No production schema should be deployed until these questions have explicit answers and tests.

## Beta 2 schema additions (2026-12-14)

- **profiles:** `is_private` flag; `avatar_url` must be an https URL in the
  owner's own public `avatars` bucket folder (database trigger guard).
- **follows:** follower/following pair with `status` (`pending` /
  `accepted`); private targets receive `pending` rows; reads limited to the
  two participants; hourly insert limit.
- **friendships:** hourly insert limit; blocked rows cannot be removed by
  the blocked participant; participant ids cannot change after creation.
- **rooms:** direct rooms are listed only for their members; other rooms
  remain listable by signed-in users.
- **communities:** private communities are listed only for owner/members;
  membership writes go through `join_community` / `leave_community`.
- **stories / story_views:** 24-hour rows; readable only while live and
  only by the audience rules (owner, public, accepted followers); media
  lives in the private `stories` bucket under the author's folder.
- **messages:** newest-first paging via `get_room_messages_page` with a
  time cursor; the legacy list RPC returns the newest window. Sent-message
  rows are anonymized (sender cleared) when an account is deleted.
- **Storage buckets:** `avatars` (public, 2 MiB, images) and `stories`
  (private, 5 MiB, images) sit alongside `message-media`.
- **Account deletion:** `delete_my_account()` removes the caller's profile
  and auth user; dependent rows cascade per table lifecycle notes.

## Beta 3 additions (2026-12-18)

- **user_blocks:** blocker/blocked pair (PK), blocker-only reads; writes go
  through `block_user`/`unblock_user` RPCs only.
- **reports:** reporter, target type/id (USER/MESSAGE/ROOM), reason enum,
  optional details, status workflow; no client reads; duplicates within
  24h are ignored, capped at 20 reports per user per day.
- **rooms:** `description` (≤280), `tags` (≤5, short lowercase), `rules`
  (≤600), `calls_enabled` (stored, UI later), `created_by`.
- **room_members.role:** OWNER/ADMIN/MEMBER; platform rooms have no owner.
- **room_bans:** per-room ban list consulted by the join policy.
- **messages:** per-sender limits (30/min, 600/hour) enforced on insert.
- **search:** `search_profiles` RPC (prefix match, blocked pairs excluded);
  `follow_state` stays in the public-profile result but is hidden by the
  client when follows are disabled.

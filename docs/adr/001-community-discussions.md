# ADR 001 — Community discussions as first-class persistent posts

## Context

Communities existed as data (`communities`, `community_members`) and a
Rooms discovery UI, but there was no persistent discussion layer: no posts,
no comments. The master spec requires Reddit-style persistent discussions
distinct from Discord-style room chat, with membership/moderator-gated
permissions enforced server-side.

## Decision

- New tables `community_posts` and `post_comments` (soft-delete via
  `deleted_at`, author `ON DELETE SET NULL` for account-deletion
  anonymization), plus `community_discussion_starters` for moderator-
  configured empty-state prompts.
- Authorization via RLS policies over `is_community_member` /
  moderator-role checks — no new RPC layer for CRUD; direct PostgREST
  inserts/updates are constrained by policies + CHECK constraints
  (lengths, post types). Pin/delete moderation is an UPDATE allowed for
  author or community OWNER/MODERATOR.
- Reports reuse the existing `reports` table and `report_content` RPC,
  extended with `POST` / `COMMENT` / `COMMUNITY` target types in the same
  migration (spec: extend, don't duplicate).
- Android: new `CommunityDiscussionRepository` + discussions screen in
  `feature/community`, routed separately from the Rooms screen.

## Alternatives considered

- **RPC-per-operation** (like messages): stronger central validation, but
  duplicates what RLS policies already express cleanly for simple CRUD and
  adds migration surface. Rejected for posts/comments; RPCs remain the
  pattern for multi-step invariants (sending messages, roles).
- **Reuse `rooms`/`messages` for posts**: conflates persistent content with
  live conversation (explicitly forbidden by product architecture).
  Rejected.
- **Separate `post_reports` table**: duplicates `reports`/`report_content`.
  Rejected.

## Consequences

- Community moderation (pin/remove) is policy-driven; community member
  remove/ban still needs dedicated SECURITY DEFINER RPCs (role-rank checks
  can't be expressed as a simple policy) — added in the same migration.
- Comment notifications hook into the notifications migration via trigger.
- Sorting is pinned-first then latest (cursor on `created_at`); no ranking
  algorithm in MVP.

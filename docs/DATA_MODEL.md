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

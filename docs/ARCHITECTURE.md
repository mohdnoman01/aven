# Proposed System Architecture

**Status:** Directional proposal. Validate costs, data residency, operational needs and vendor constraints before production.

## High-level components

- **Android client:** Kotlin + Jetpack Compose.
- **Web client:** Next.js; scope may be limited to marketing, community admin or a later full client.
- **Backend platform:** Supabase Auth, PostgreSQL, Realtime, Storage and Row Level Security.
- **Audio:** LiveKit for group audio proof-of-concept, subject to load, moderation and cost testing.
- **Repository and automation:** GitHub, pull requests and CI.
- **Hosting:** managed cloud services; production workloads must not depend on a personal laptop or phone.

## Request flow

1. Client authenticates and receives a user session.
2. Client calls authorised backend APIs or Supabase services.
3. PostgreSQL constraints and RLS enforce data boundaries.
4. Realtime broadcasts only events the subscriber is allowed to receive.
5. Storage access uses scoped policies and short-lived signed URLs where appropriate.
6. Audio clients obtain short-lived room tokens from a trusted server-side function after membership checks.

## Security boundaries

- Never ship service-role keys or LiveKit API secrets in client applications.
- Treat every client input as untrusted.
- Validate membership and permissions server-side for room joins, posting, moderation and uploads.
- RLS is mandatory for exposed tables; test positive and negative cases.
- HTTPS/TLS protects transport but does not provide end-to-end encryption.
- Avoid logging message bodies, tokens, call credentials or sensitive profile data.

## Data lifecycle

- Use explicit `created_at`, `updated_at` and, where applicable, `expires_at`.
- Scheduled server-side jobs may clean expired community content.
- Delete related media objects as part of lifecycle workflows.
- Define backup retention, deletion propagation, moderation retention and legal exceptions.
- Do not record calls by default.

## Reliability and scaling

Scale using measured MAU, DAU, peak concurrent connections, message throughput, audio minutes/egress, storage and geographic latency—not registrations alone.
Start with a modular managed backend. Split services only when a measured bottleneck or operational boundary justifies it.

## Environments

- Local development with non-production credentials and seeded test data.
- Staging with isolated project, storage and secrets.
- Production with least-privilege access, backups, monitoring and documented rollback.

## Open decisions

- Whether Next.js is needed in MVP beyond a landing page/admin surface.
- Supabase region and applicable India data-protection requirements.
- Realtime channel strategy and message fan-out.
- LiveKit hosting/region and moderation design.
- Whether message expiry is appropriate after user validation.

## Implemented architecture (2026-12-28)

The proposal above is now largely built. Current reality:

- **Android** (`android/AVEN/`): Kotlin + Compose + Hilt, clean layering
  feature → domain repository → data impl → network datasource (Supabase
  postgrest/storage/realtime with manual JsonObject decoding) → Postgres
  RPCs/RLS. Repositories return `Resource<T>`; single-`uiState` ViewModels.
  Chat uses reverse-layout lists with cursor pagination
  (`get_room_messages_page`), dedupe-on-merge, and `imePadding()`.
  Typing indicators use per-room `typing-<roomId>` broadcast channels
  (presence-only payloads; broadcast channels are not RLS-protected —
  accepted MVP risk, documented in `SupabaseRoomDataSource`).
- **Communities vs rooms**: `communities`/`community_members` hold
  persistent discussion data (`community_posts`, `post_comments`,
  `community_discussion_starters` since 2026-12-28); `rooms` remain live
  conversation spaces. The two are never merged; see ADR 001.
- **Media**: private `message-media` bucket; object path contract
  `<roomId>/<senderId>/<file>` enforced by CHECK + RPC + storage policies;
  signed URLs; photos compressed client-side (1600px JPEG), voice notes
  m4a/AAC ≤120 s. Metadata lives on `messages` (incl. `AUDIO` type since
  `20261228000200`).
- **Notifications**: persistent `notifications` table written by triggers
  (friendships, messages, comments, announcements) through a single
  `create_notification` helper honoring blocks and quiet hours (stored as
  UTC minutes-of-day). FCM push remains message-scoped via the
  `push-new-message` Edge Function with data-only payloads; targeting
  (`get_notification_targets`) also honors quiet hours. Push deep links
  (`aven://room/<id>`) are parsed in `AppNavigation`.
- **Premium (disabled)**: `user_entitlements` + `premium_*` app_settings
  flags (all false) + `has_entitlement` server check + compile-time
  `FeatureFlags` constants. No billing code exists. See
  `docs/PREMIUM_ROADMAP.md`.
- **Release**: tag-triggered signed AAB (+APK) via CI secrets; the
  workflow refuses to run without signing secrets; local release builds
  warn when falling back to debug signing. App targetSdk/compileSdk 35
  (libraries still 34 under AGP 8.3.1).
- Migrations `20261228000100`–`20261228000300` are written but
  **owner-deployed**; until applied, the new tables/RPCs do not exist
  remotely and related screens show mapped errors rather than stale data.

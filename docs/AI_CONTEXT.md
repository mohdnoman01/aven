# AVEN — AI Context (living file for coding agents)

Read with `AGENTS.md` first, then `docs/PROJECT_STATUS.md` and
`docs/ROADMAP.md`. Last updated: 2026-12-28 (master spec execution).

## Product vision

Conversation-first social app: "Spend less time scrolling, more time
connecting." Three distinct modules — **Communities** (persistent Reddit-style
discussions), **Rooms** (ongoing Discord-style conversation spaces),
**Messaging** (Instagram-DM-style 1:1/group/room chat). **Friends (mutual)
are the primary relationship**; follows exist only as legacy. No endless
feeds/streaks; say "You're all caught up." and stop. Target MVP milestone:
**2027-01-10**.

## Repository structure

- `android/AVEN/` — Android app (Kotlin, Compose, Hilt). Modules:
  `app` (navigation, push), `core/{common,data,database,datastore,
  designsystem,domain,model,navigation,network,ui}`,
  `feature/{auth,chat,community,discovery,home,onboarding,profile,settings}`.
- `backend/supabase/` — `migrations/` (36+ files, owner-deployed),
  `functions/push-new-message/` (only Edge Function), `tests/database/`
  (pgtap, `act_as`/`make_user` pattern), `seed-data/`, `config.toml`.
- `docs/` — ~35 docs incl. `AVEN_MASTER_AUDIT.md` (2026-12-28),
  `PREMIUM_ROADMAP.md`, `MONETIZATION_STRATEGY.md`, `SUPABASE_CAPACITY_PLAN.md`,
  `adr/` (ADRs; template at `docs/ADR_TEMPLATE.md`).
- `web/`, `infrastructure/` — exist at root; not part of the mobile MVP.

## Architecture & conventions

- Layering: feature UI → domain repo interface → data impl → network
  datasource (Supabase postgrest/storage/realtime, manual JsonObject decode)
  → Postgres RPCs/RLS. Repositories return `Resource<T>`; never surface raw
  server errors (may contain tokens). Single `uiState` per ViewModel.
- DB: snake_case, `public.` schema, `SECURITY DEFINER` +
  `SET search_path TO ''`, revoke PUBLIC / grant `authenticated` (+
  `service_role` for Edge-called RPCs), soft-delete `deleted_at`,
  helpers `is_room_member` / `is_community_member` / `is_blocked_between`.
- Media path contract (message-media bucket): `<roomId>/<senderId>/<file>`,
  enforced in CHECK constraint + RPC + storage policies. Private bucket,
  signed URLs client-side.
- Realtime: real logic in `SupabaseRoomDataSource`
  (`channel.postgresChangeFlow`, subscribe/unsubscribe per room). The
  `RealtimeManager` class is an empty stub — ignore it. Typing indicators
  use a `typing-<roomId>` broadcast channel (supabase-kt `broadcastFlow` /
  `broadcast`).
- Push: FCM optional at compile time (applies only with local
  `google-services.json`, never committed). Edge Function sends data-only
  payloads (IDs only); `PushNotifier` fetches preview with the reader's own
  session; targeting via `get_notification_targets` honors notify levels,
  blocks, and (since 2026-12-28) quiet hours.
- Chat: reverseLayout LazyColumn, cursor pagination via
  `get_room_messages_page`, dedupe by id on merge, `imePadding()` +
  `navigationBarsPadding()`, `adjustResize`. Reactions are coded strings
  (`heart`, `laugh`, …) mapped in `emojiLabel`. Receipts respect reciprocal
  `profiles.show_read_receipts`.
- Naming gotcha: `feature/community` renders the **Rooms** screen;
  community *discussions* are a separate screen/route in the same module.
- Chat tab IA decision (existing): Chat tab = personal DMs only
  (`get_my_conversations(kind='DM')`); rooms live under Community/Home.
  Group rooms appear in conversations with kind `ROOM`, not in Chat tab.

## Current development status (2026-12-28)

IMPLEMENTED (builds + unit tests pass; **not** remote/device-verified):
auth, friends, rooms (+roles/bans), communities data, text chat with
reply/edit/unsend/reactions/receipts/pagination, blocks/reports
(USER/MESSAGE/ROOM), push groundwork, **community discussions
(posts/comments/starters)**, **voice notes**, **stickers + emoji insertion**,
**persistent notification center**, **report POST/COMMENT/COMMUNITY**,
**quiet hours + prefs**, **insights screen**, **premium entitlement/flag
architecture (all disabled)**.
See `docs/AVEN_MASTER_AUDIT.md` for the full classification and
`docs/PROJECT_STATUS.md` for the tracker.

## Known issues / constraints

- Migrations are owner-deployed (`supabase db push`); no Supabase CLI on the
  dev machine — check remote state before claiming anything is applied.
- Photo upload path bug fixed 2026-12-28 (was `"rooms//--."`).
- Release: workflow must build AAB; targetSdk 34 vs Play's 35 requirement is
  an open blocker decision (AGP 8.3.1); local release fallback to debug
  signing must never ship.
- `release.jks` at repo root — confirm git-ignored before committing.
- Daily community digest generation needs a scheduled job — DEFERRED;
  preferences and model are in place.
- Two-device QA (signup, friends, posts, voice, push, blocking, deletion)
  is PLANNED verification work, not done.

## Next priorities

1. Owner: review + apply migrations `20261228000100`–`20261228000300`,
   run pgtap files 12–14, deploy `push-new-message` Edge Function + webhook.
2. Two-device verification pass per spec §16 (incl. poor-network + process
   recreation).
3. Release blockers: AAB + targetSdk decision, store assets/legal docs.
4. Then: digest job, premium feature build-out (flags stay off until then).

## Database conventions (quick reference)

- New tables touching users: cascade or `SET NULL` on account deletion so
  `delete_my_account` keeps working (posts/comments anonymize;
  notifications and entitlements cascade).
- Report targets are enum-validated in `report_content`; extend both the
  CHECK constraint and the function in the same migration.
- Triggers that create notifications must be `SECURITY DEFINER` helpers and
  must respect blocks, notify levels, and quiet hours.

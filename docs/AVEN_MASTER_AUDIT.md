2# AVEN — Master Codebase Audit

Date: 2026-12-28 · Auditor: OpenCode session (master spec §2)
Method: direct inspection of source, migrations, Gradle config, CI, docs.
Baseline build: `:app:testDebugUnitTest` passed before any change (2026-12-28).

Status legend: COMPLETE · PARTIAL · UI ONLY · BACKEND ONLY · NOT IMPLEMENTED ·
NEEDS REFACTORING. "Complete" here means code-complete; nothing below is
VERIFIED against a real remote backend/device in this audit.

## 1. Repository & architecture (as built)

- Android app lives at `android/AVEN/` (not repo root). Multi-module:
  `app`, `core/{common,data,database,datastore,designsystem,domain,model,
  navigation,network,ui}`, `feature/{auth,chat,community,discovery,home,
  onboarding,profile,settings}`.
- Layering (consistent): feature UI → domain repository interface →
  `core/data` impl → `core/network` Supabase datasource (postgrest/storage/
  realtime, manual `JsonObject` decoding) → Postgres RPCs + RLS.
- ViewModels hold a single `uiState` (mutableStateOf pattern). Repositories
  return `Resource<T>`; raw server errors are mapped to friendly messages.
- Backend: Supabase. 36 migration files (2026-11-12 → 2026-12-27), one Edge
  Function (`push-new-message`), 11 pgtap files under
  `backend/supabase/tests/database/`.
- Build: AGP 8.3.1, Kotlin 1.9.23, Compose BOM 2024.03.00, compileSdk/targetSdk
  34, minSdk 26, JDK 17 (CI) — AGP 8.3.1 predates SDK 35 support (see §8).
- CI: `android-ci.yml` (assemble+test+lint), `docs-check.yml` (markdownlint),
  `release.yml` (tag-triggered, builds **APK** `assembleRelease`, not AAB).
- Firebase is optional at compile time: `google-services` plugin + messaging
  dep apply only when `android/AVEN/app/google-services.json` exists.

## 2. Database inventory (migrations)

Tables: `profiles`, `rooms`, `room_members`, `messages`, `message_views`,
`message_receipts`, `message_reactions`, `room_read_state`, `friendships`,
`follows`, `interests`, `interest_categories`, `profile_interests`,
`room_interests`, `communities` (text slug id, visibility, owner),
`community_members` (OWNER/MODERATOR/MEMBER, ACTIVE/PENDING/BANNED),
`room_bans`, `stories`, `story_views`, `user_blocks`, `reports`,
`profile_search_activity`, `app_feedback`, `app_settings` (key/value flags,
`system_messages_enabled=false`), `push_tokens`.

Key RPCs: auth/profile (`handle_new_user`, `is_username_available`,
`get_public_profile`), friends/DM (`create_or_get_direct_room`),
communities/rooms (`create_community`, `create_room_with_details_v`,
`join_community`, `discover_rooms_v`, ownership transfer), messages
(`send_text_message`, `send_media_message`, `get_room_messages_page` cursor
pagination, `edit_message`, `unsend_message`, `consume_message_view`),
receipts (`mark_room_seen/read`, `get_message_receipts`,
`set_show_read_receipts`), reactions (`set_message_reaction`),
conversations (`get_my_conversations`), safety (`block_user`, `report_content`
for USER/MESSAGE/ROOM), room admin (roles, remove, ban, `delete_room_message`),
push (`register_push_token`, `get_notification_targets`,
`get_message_for_notification`), `delete_my_account`.

Storage buckets: `avatars` (public, 2 MB images), `stories` (private, 5 MB
images), `message-media` (private, 50 MB, image/gif/mp4 only — **no audio
mime types**), room avatars bucket (room identity v2).
Message media path contract: `<roomId>/<senderId>/<file>` enforced by CHECK
constraint, RPC regex, and storage policies.

## 3. Feature classification

| Feature | Status | Evidence / gap |
| --- | --- | --- |
| Auth (signup OTP, login, reset, session gating) | COMPLETE | Full stack + tests |
| Profiles, interests, suggestions, search | COMPLETE | `search_profiles`, suggestions RPC |
| Friends (search, request, accept, list, remove, block) | COMPLETE | `friendships` + `FriendRepository`; UI in chat feature |
| Communities (create/join/leave, members, roles data) | PARTIAL | Tables+RPCs exist; no member-management UI; Community tab renders Rooms |
| **Community discussions (posts/comments)** | **NOT IMPLEMENTED** | No `community_posts`/`post_comments` anywhere |
| Rooms (create/discover/join, roles, bans, room chat) | COMPLETE | `room_identity_v2`, `RoomAdminRepository` |
| Text messaging (DM/group/room) | COMPLETE | Realtime postgresChangeFlow in `SupabaseRoomDataSource`; dedupe merge |
| Message pagination | COMPLETE | `get_room_messages_page`; VM `loadOlder()` cursor, scroll preserved |
| Reply / edit / unsend / swipe-to-reply / long-press | COMPLETE | ChatScreen + VM; quoted preview rendered |
| Reactions (emoji-as-reaction) | COMPLETE | `message_reactions`, optimistic VM updates, 6 reaction codes |
| Read receipts + privacy switch | COMPLETE | `message_receipts`, reciprocal `show_read_receipts` |
| Chat list data (unread, preview, time) | BACKEND ONLY | `get_my_conversations` + `ConversationRepository` exist; Chat tab UI still uses joined-rooms list (DM-only, no time/unread/avatar/search) |
| Typing indicators | NOT IMPLEMENTED | No broadcast/presence usage in app code |
| Image sharing | BROKEN → fix in Phase 5 | Picker + viewer exist, but `ChatViewModel` upload path is literally `"rooms//--."`, violating the DB path regex `<roomId>/<senderId>/…`; every photo send fails server validation. No compression, no camera capture |
| Voice notes | NOT IMPLEMENTED | No AUDIO message type (DB check + client enum), no recorder/player; bucket mime list has no audio |
| Stickers | UI ONLY | Sheet says "Stickers coming soon"; `STICKER` type exists server-side |
| Emoji in message content | PARTIAL | Native IME emoji works; no in-app picker/insertion |
| Push (FCM + Edge Function) | COMPLETE (code) | Data-only payloads, targeted via `get_notification_targets`, token cleanup; compiles only with local `google-services.json`; needs device verification |
| Push deep link | BROKEN → fix in Phase 6 | `PushNotifier` emits `aven://room/<id>`; `MainActivity`/`AppNavigation` never read the intent |
| Notification center | PARTIAL | Screen+VM derive items live from pending friend/follow requests; no persistent `notifications` table, no read state, no pagination |
| Blocking / reporting | COMPLETE (USER/MESSAGE/ROOM) | `user_blocks`, `reports`, `report_content`; report types for posts/comments/communities don't exist |
| Room moderation (mute/remove/ban/delete msg) | COMPLETE | Role-rank RPCs + RoomInfo UI |
| Community moderation (posts/members) | NOT IMPLEMENTED | No post moderation, no member remove/ban RPC for communities |
| Quiet mode / digest / insights | NOT IMPLEMENTED | Per-room notify levels exist (`set_room_notify_level`); no quiet hours, digest, or insights screen. "You're all caught up." copy exists in notifications empty state |
| Premium / entitlements / flags | NOT IMPLEMENTED | No tables, no flags (except `system_messages_enabled`, `FOLLOWS_ENABLED` build config) |
| Account deletion | COMPLETE | `delete_my_account` + storage cleanup |

## 4. Frontend/backend integration gaps (priority order)

1. **Photo send path bug** — client path `"rooms//--."` vs DB regex. One-line
   class of fix, blocks all image sharing. (Phase 5)
2. **Chat list ignores `get_my_conversations`** — unread badges, timestamps,
   peer avatars, search all missing despite backend being ready. (Phase 3)
3. **Push deep link dropped** — intent never parsed. (Phase 6)
4. **Notifications are derived, not persisted** — requests disappear once
   acted on; no history, no read state. (Phase 6)
5. `RealtimeManager` (core/network) is an empty stub — real logic lives in
   `SupabaseRoomDataSource`. Harmless; leave or delete later (NEEDS CLEANUP, low).
6. `feature/community` module name vs Rooms content — documented gotcha;
   discussions screen joins this module as a distinct route.

## 5. Security considerations

- RLS enabled broadly; RPCs are `SECURITY DEFINER` with `SET search_path TO ''`,
  revoked from PUBLIC, granted to `authenticated`. Membership helpers
  (`is_room_member`, `is_community_member`, `is_blocked_between`) are the norm.
- Strengths: blocked-pair send guards in RPCs, rate limits on social writes
  and reports, storage policies scoped to own folder / room membership,
  signed URLs for message media, error mapping that never leaks raw server
  text (can contain tokens), `allowBackup=false`.
- Watch items: (a) no service-role key anywhere in client — good; Edge
  Function secrets are owner-set env only. (b) `release.jks` sits at repo
  root — verify it is git-ignored and never committed (check `.gitignore`
  before any commit). (c) Typing-indicator broadcast channels are not
  RLS-protectable in Supabase Realtime — presence leakage risk is low but real;
  document when implementing. (d) Local release builds silently fall back to
  debug signing when CI env vars are absent — must not ship to Play.
- Account deletion anonymizes messages; new tables must join that story
  (posts/comments author `ON DELETE SET NULL`, notifications cascade).

## 6. Testing gaps

- Android unit tests exist per module (auth, chat VM, community VM, data
  repos, navigation, profile, settings). No instrumented/UI tests.
- DB: 11 pgtap files covering visibility, friendships, follows/stories,
  pagination/deletion, public profile, blocks/reports, messaging guards,
  room identity/roles, receipts, conversations/reactions, room identity v2.
  No tests for discussions/voice/notifications/premium (added in this work).
- No Supabase CLI on the dev machine → migrations cannot be applied or
  pgtap-run locally; deployment and DB-test execution are owner-run steps.
- Device QA (two-device flows from spec §16) remains owner/manual work;
  this audit does not claim VERIFIED status for anything.

## 7. Release blockers

1. Release workflow builds APK, not AAB — Play requires AAB. (Phase 10 fix)
2. targetSdk 34 — Play requires 35+ for new submissions/updates (verify
   current Play Console requirements at submission time). AGP 8.3.1 caps
   compileSdk at 34 officially; SDK 35 platform is installed locally —
   attempt with time-box, else schedule AGP/Kotlin upgrade explicitly.
3. Debug-signing fallback for local release builds (see §5d).
4. Privacy policy / terms / data-safety / store listing — owner/legal work,
   tracked in `docs/PROJECT_STATUS.md`, not code.

## 8. Recommended implementation order (executed in this session)

1. Governance docs (this audit, AGENTS.md, AI_CONTEXT, status sync).
2. Community discussions: migration + RLS + pgtap + Android (model/repo/UI).
3. Chat UX: wire conversations list (search/time/unread/avatar), typing
   indicators (broadcast channel), emoji insertion, copy action.
4. Voice notes: AUDIO type migration, recorder/player, bucket mime update.
5. Images/stickers: fix upload path, compression, camera capture, sticker pack.
6. Notifications: persistent table + triggers + center UI + deep links +
   quiet-hours respect in push targeting.
7. Moderation: report POST/COMMENT/COMMUNITY, community member moderation RPCs.
8. Quiet mode settings UI, insights screen, digest toggle (daily generation
   deferred — needs a scheduled job; documented honestly).
9. Premium: `user_entitlements` + all-false flags + roadmap/strategy docs.
10. Release: AAB in workflow, SDK/signing decisions, full build+lint+tests.

## 9. Explicitly not verified

Migrations written in this session are **not applied** to any remote project
(no CLI, no remote-state check performed). Android changes are verified by
local unit tests + assemble + lint only. Two-device flows, push delivery,
and recording/playback on hardware remain **PLANNED verification work**.

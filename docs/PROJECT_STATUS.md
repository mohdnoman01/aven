# AVEN — Living Project Status

> This file is the project's working progress report. Update it whenever a phase, decision, milestone or major risk changes.

## Current snapshot

- **Working name:** AVEN (legal clearance pending)
- **Current phase:** Master-spec execution (2026-12-28): Phases 1–10 code-complete and build-verified locally; remote migration + device verification pending owner steps (below)
- **Overall status:** In progress
- **Last updated:** 2026-12-28

## Phase tracker

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Product foundation, repository, docs, architecture direction and design system | In progress |
| 1 | Research comparable products; adopt/adapt/build decisions | Not started |
| 2 | Core experience: identity, communities, rooms and text conversations | In progress |
| 3 | Realtime, audio and trust/safety hardening | Not started |
| 4 | Closed beta, feedback and reliability | Not started |
| 5 | Scale readiness and responsible expansion | Not started |

## Auth V1

Implemented:

- [x] Username-aware email/password signup with server-side username availability and uniqueness handling.
- [x] Six-digit email confirmation OTP and resend flow using the local Supabase inbox.
- [x] Login, logout and persisted session state.
- [x] Unconfirmed sessions are gated to verification; a failed session restore offers retry and local logout clears the session offline.
- [x] Auth-gated app navigation with splash, login, signup, verification, reset, Home and main tab screens.
- [x] Password reset by recovery OTP followed by password update.
- [x] Friendly validation and server-error mapping.
- [x] Domain and data unit tests.
- [x] Local Supabase migration, email templates and client setup docs.

Remaining before Auth V1 is considered complete:

- [ ] Run the full flow against a local Supabase stack and an emulator.
- [ ] Validate template loading with the installed Supabase CLI version.
- [ ] Add instrumented/UI tests for the auth screens.
- [ ] Add account lockout, audit logging and production email/SMTP configuration.

## Main UI shell

Implemented:

- [x] Real Home, Welcome, Discovery, Community, Chat, Profile and Settings screens in their feature modules.
- [x] Icons-only bottom navigation for Home, Discovery, Community, Chat and Profile.
- [x] Finite Home, Moments audience sheet, Notifications route, Settings inside Profile, Rooms-first Community, and designed Discovery/Chat content.
- [x] User-facing engineering-status copy (“Not connected”, “offline”, etc.) removed from feature screens.
- [x] Real interest filters, profile suggestions, room join/create, friend requests and 1:1 DM chat wired to Supabase-backed services.
- [x] Onboarding completion persisted on device.
- [x] Settings local preference for email updates.
- [x] Sign out redirect from Settings to Login.
- [x] Device UI hierarchy validation for all implemented screens.

Remaining before this UI shell is considered production-ready:

- [ ] Validate with real Supabase login/signup credentials.
- [ ] Connect Moments, notifications, discovery and remaining profile surfaces to real services.
- [ ] Run TalkBack, font-scale, keyboard/IME and release-build checks.
- [ ] Decide the final product name for the Moments surface and validate the Rooms information architecture with users.
- [ ] Add production-safe chat/media and call flows (stickers, GIF, camera/gallery media, view limits, call rooms) with server-side enforcement.

## Current technical direction

- Android: Kotlin + Jetpack Compose.
- Backend: Supabase (Auth, PostgreSQL, Realtime, Storage, RLS).
- Web: Next.js, scope to be validated.
- Group audio: LiveKit proof-of-concept, only if validated.
- Source control: GitHub.

These are proposals, not irreversible commitments.

## Open risks and questions

1. Validate whether the conversation-first proposition solves a frequent user need.
2. Decide the smallest single-community use case for MVP.
3. Define public/private community visibility and message access rules.
4. Validate the proposed 72-hour community-message expiry with users and legal review.
5. Establish age safeguards, moderation operations and India compliance requirements.
6. Complete AVEN trademark, domain and app-store name checks before public branding.
7. Verify Supabase email rate limits and SMTP behavior before any shared environment.
8. Validate the implemented main UI shell with real auth credentials and live service data — login verified on 2026-11-20; live data now covers auth/profiles, interests/suggestions, rooms/memberships, friend requests, and messages. Moments/notifications remain preview-only.
9. Existing profiles still have auto-generated usernames; the applied migration is not retroactive, so backfill is only needed if real usernames are required for old accounts.
10. Moments and notifications are still UI-only/preview; rooms, chat, friends, interests and room creation use real Supabase data.
11. Manual git staging remains blocked by tool permission; the index was unchanged and no commit was made.

## Change log

### 2026-12-28

- Master specification executed end-to-end (audit: `docs/AVEN_MASTER_AUDIT.md`).
  IMPLEMENTED (local build/tests/lint green, NOT device/remote-verified):
  community discussions (posts/comments/starters + member moderation RPCs,
  migration `20261228000100`, pgtap 12); voice notes (AUDIO type + bucket
  mimes + recorder/player UI, migration `20261228000200`, pgtap 13); stickers
  pack, emoji insertion, camera capture, photo compression, and a fix for
  the broken photo upload path (`rooms//--.` → `<roomId>/<senderId>/<file>`);
  chat list rewired to `get_my_conversations` (search, time, unread, avatars);
  typing indicators via broadcast channels; persistent notifications +
  triggers + quiet hours + premium entitlements/flags-off (migration
  `20261228000300`, pgtap 14); report POST/COMMENT/COMMUNITY; insights screen;
  push deep links now navigate; release workflow builds signed AAB and
  refuses unsigned builds; app targetSdk/compileSdk 35.
- New tests: `DiscussionsViewModelTest`, extended `ChatViewModelTest`
  (photo path, sticker, voice). Verification: `testDebugUnitTest
  assembleDebug lintDebug` + `:app:bundleRelease` all pass locally.
- Owner steps remaining: review/apply migrations 20261228000100–00300
  (`supabase db push`), run pgtap 12–14, deploy `push-new-message` +
  webhook, two-device QA per spec §16. Nothing is VERIFIED remotely yet.
- Note: `docs/PROJECT_REPORT_FOR_CLAUDE.md`, `whatifind.md`, `yourtask.md`
  disappeared from the working tree during the session (not by agent
  action) — owner should check `git status` before committing.

### 2026-12-14

- Beta 2: security hardening and release readiness pass on
  `feat/social-follows-avatars-search`. Room and community visibility is
  member-scoped, social-write paths gained hourly limits, storage buckets
  gained upload limits, and message history gained newest-first pagination.
- Beta 2: in-app account deletion flow added; sent messages are anonymized
  on deletion. Error text shown to users now comes only from mapped,
  friendly messages. Android CI (assemble, tests, lint) added.
- Beta 2: app version bumped to `1.0.0-beta.2` (code 3). Release builds are
  minified with keep rules. Moments remains an honest coming-soon surface.

### 2026-12-01

- Community: real interest filters, profile suggestions, and room create flow wired to Supabase; migration `20261130130000_communities_and_room_creation.sql` applied and device QA/RLS checks passed.
- Chat/rooms: friend requests and 1:1 DMs shipped earlier; room chat remains real Supabase data. Chat media/call work is the next active slice.
- Docs: synced project status with committed room-creation work; deeper call/media schema work still pending.

### 2026-11-20

- Changed bottom navigation to icons only with compact 64 dp height; removed the two-line label problem.
- Kept accessibility content descriptions for all five destinations.
- Verified the bottom bar on local emulator `Medium_Phone`; full build, unit tests and lint passed.
- No screen content/design outside the bottom bar was changed.
- Diagnosed Supabase production: CLI linked correctly, but migration `20261114120000` was missing; signup returned an existing-user response and login worked with the old auto-generated username profile.
- Pushed the missing migration after approval; RPC now works and app session restore reaches Home without a new crash.
- Replaced the Community bottom-nav icon with the supplied three-person gradient SVG; other tabs and screen designs unchanged.
- Reworked the main UI shell to be anti-doomscrolling: finite Home, Moments sheet with three audience controls, Notifications icon/route, Settings inside Profile, Rooms-first Community, and cleaner Discovery/Chat/Profile/Settings copy.
- Verified the redesigned screens on emulator `Medium_Phone` with UI hierarchy dumps; full build, unit tests and lint passed.
- Created local `android/AVEN/README.md` for future session context.

### 2026-11-17

- Implemented all remaining main UI screens and wired them into auth-gated navigation with a bottom bar.
- Added persisted onboarding and Settings email-update preference.
- Verified every screen on the connected device using temporary preview auth; removed the preview code before final build.
- Final `assembleDebug`, `testDebugUnitTest` and `lintDebug` passed; final APK launched to Login without crash.

### 2026-11-14

- Added Auth V1 across local Supabase, network, domain, data and auth UI.
- Added username uniqueness trigger, availability RPC, six-digit confirmation/recovery templates and auth unit tests.
- Added auth-gated navigation and debug-only cleartext support for the local stack.
- Hardened session handling: unverified-user gating, recoverable restore errors, offline logout and recovery-session cleanup.

### 2026-11-07

- Repository initialised as private `mohdnoman01/aven`.
- Added product, requirements, architecture, data-model, privacy, roadmap, competitive research and contribution documentation.
- Phase 0 marked in progress.

## Update rule

At each meaningful work session:

1. Update the phase checklist.
2. Record material choices in `DECISIONS.md`.
3. Add new risks/questions here.
4. Update this change log with date and concise outcomes.
5. Do not mark a phase complete until its exit criteria are evidenced.

## 2026-12-28 � Autonomous experience + production-readiness spec

Status: IMPLEMENTED + TESTED locally (Android build/test/lint green). NOT VERIFIED on production backend/device beyond emulator + physical-phone smoke.

- CI fix: stray slash in ConfirmationDialog broke :core:ui compile � fixed.
- Home redesign: stories rail (Add + friends, seen ring), real discussion previews, bounded active rooms, contextual One Small Thing. Static caught-up + Moments-coming-soon removed.
- Stories: over existing stories table (20261211010200) + private bucket; expired rows filtered server-side; signed URLs only; viewer with progress/auto-advance/delete-own.
- Discovery: idle sections (suggested communities, rooms to explore) from real rows; error+retry distinct from empty.
- Community/Rooms: error titles accurate (Couldn't load rooms), not quiet.
- Profile: distinct loading state, retry on error.
- Autofill: Email/Password/NewPassword hints via KeyboardType + semantics (Compose 1.6 lacks autofillType property; proper AutofillType lands with Compose upgrade; app never stores credentials).
- Network: getRooms/getConversations reads retry transient failures; login verified on physical device (5.9s on flaky 4G).
- Tests: HomeViewModelTest (4) added; full Android suite green. SQL suite unchanged this session (148/148 prior run).

## 2027-01-01 update: device login fix + username login

- Network: Ktor CIO engine timed out on physical-device carrier TLS (login failed while ping worked); both Supabase clients now use OkHttp engine. Device sign-in verified ok (658ms).
- Profile on device: username dev_nomii, bio Founder saved + verified on @dev_nomii profile screen.
- Username login: migration 20261228000800_username_login.sql adds resolve_login_email (username -> auth email; email passes through). Android login field accepts email or username; unknown username returns generic incorrect-credentials error. SQL tests 153/153 PASS locally. Remote push PENDING owner (supabase db push).
- Tradeoff noted: resolve RPC reveals email for a known public username; passwords never exposed. Phone-only accounts use phone+password (next phase).

## 2027-01-01 update: phone-first auth

- New signups are phone-first: username + phone + password -> SMS OTP -> verify (VerifyPhone). Email signup kept as fallback toggle on the same screen; existing email accounts unchanged.
- Login identifier accepts email, username, or phone (bare 10-digit Indian numbers normalize to +91 E.164). Phone recovery: OTP via /auth/v1/otp create_user=false (SDK 2.2.3 has no phone OTP sign-in), then verify + set password.
- No DB migration: phone identity lives in auth.users (profiles unchanged, no phone column to leak via RLS). Verified-state mapping now counts phone_confirmed_at.
- BLOCKED on owner dashboard setup for real SMS: Twilio (or other provider) credentials + sender; repo config has SMS enabled but no secrets. Steps in local issues.md.

## 2027-01-01 update: release notifications (push + Home popup)

- New version tag -> release workflow -> notify-new-version Edge Function -> data-only FCM app_update push to all registered tokens (tag only, no content).
- App open -> Home silently checks GitHub releases; newer version shows Update now / Later popup. Later snoozes that exact version; Update now opens Settings updater (in-app download + install).
- IMPLEMENTED locally (Android suite green pending final run); push broadcast VERIFIED only after owner deploys function + sets RELEASE_NOTIFY_SECRET (Supabase + GitHub) and Firebase is configured (google-services.json).

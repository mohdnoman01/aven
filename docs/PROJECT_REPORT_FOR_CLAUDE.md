# AVEN — Project Report for Claude (Code Review Handoff)

Date: 2026-12-14 (updated 2026-12-18)
Repo: `mohdnoman01/aven` (local checkout)
Current branch: `main` (feature branch `feat/social-follows-avatars-search` fully merged via PRs #8/#9/#10/#12)
Status: **Beta 2 shipped and merged.** `main` head `2a94e5f`. All 24 migrations applied in production; CI (Android + Docs) green; CD live (`v1.0.0-beta.3` and proper-signed `v1.0.0-beta.4` published); GitHub Pages site live at `https://mohdnoman01.github.io/aven/`. This report is the handoff doc for the next reviewer/agent.

Key history (newest relevant first):

- `2a94e5f` docs: add community discussion section to site (GitHub Discussions link; enable Discussions in repo settings to activate)
- `dd2bb02` docs: add aven logo to site header splash and favicon
- `28a71cd` docs: add splash intro and remove hero mockup
- `ad36928` docs: add ios plan and product research notes
- `bfe76f1` docs: add github pages landing site
- `ce7ed15` Merge PR #12 (CD fixes: plain `on:` key, simplified release workflow)
- `98999ad` chore(release): bump to 1.0.0-beta.3 (code 4)
- `2939d89` ci: signed release workflow with env-based signing
- `8e839b4` fix(db): correct public profile row return types (migrations 11000+11100)
- `871b15e` feat(profile): public profile lookup and screen (T15)
- `7cab806` feat(social): follows, search, avatars, notifications, update check (45 files)
- `8b3aac0` fix(security): sanitize storage and unknown error messages
- `9b0b1a9` chore(db): record follows and avatars/stories migrations

Secret scan (pre-commit, excluding `opencode.json`): **no JWT or email hits.** Remaining hits are benign: `service_role` grant lines in migrations (role name, not a key), `Bearer` in the sanitizer code/comments, and the public GitHub repo path in `UpdateViewModel.kt` (needed for the update check).

Intentionally **not committed**: `docs/SOCIAL_PLAN.md`, `docs/DEVICE_QA_2026-12-11.md` (still untracked), `opencode.json` (personal, never commit), and the local-only Beta 2 working docs (`docs/*.local.md`, gitignored).

## 1. What AVEN is

Android social/chat app (Kotlin + Jetpack Compose, single-activity, Hilt DI) backed by Supabase (Postgres + Auth + Storage + Realtime via supabase-kt). Beta 2 (`1.0.0-beta.4`) is shipped with CI (assemble/test/lint) and CD (tag → signed APK → GitHub prerelease); see §13 for release mechanics. Public landing site: `https://mohdnoman01.github.io/aven/` (source in `docs/index.html`, served from `main:/docs`).

Product pillars: rooms/channels, DMs, friends, follows, interest-based discovery, 24h "Moments" (stories, not yet built in UI).

## 2. Owner workflow constraints (important)

- The AI agent must **not** run: remote Supabase commands (`db push`, `link`, `functions deploy`, dashboard/API with service keys), git write commands (push/merge/commit), or read `.env*` / `local.properties` secrets.
- The owner runs remote/git/release actions himself. Agent prepares local code + migration files only.
- Never commit `opencode.json` (personal config, currently modified in worktree) or `docs/CURRENT_ISSUES.local.md` (gitignored).
- Migrations must be additive/backward-compatible (Beta 1 testers on old APKs must keep working).
- Reply language preference: short Hinglish.

## 3. Tech stack (verified in `android/AVEN/gradle/libs.versions.toml`)

| Item | Version |
|---|---|
| AGP / Kotlin / KSP | 8.3.1 / 1.9.23 / 1.9.23-1.0.19 |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 |
| app version | versionCode 2, versionName `1.0.0-beta.1` |
| Compose BOM / Material3 / Navigation | 2024.03.00 / bundled / 2.7.7 |
| Hilt | 2.51 (+ hilt-navigation-compose 1.2.0) |
| Supabase-kt (gotrue/postgrest/realtime/storage) | 2.2.3 |
| Room / DataStore | 2.6.1 / 1.0.0 (core:database, core:datastore modules exist; usage is minimal) |
| Coil | 2.6.0 |
| Coroutines / lifecycle | 1.8.0 / 2.7.0 |
| Test | JUnit 4.13.2, MockK 1.13.10, Turbine 1.1.0, kotlinx-coroutines-test |

Gradle JDK (this machine): Android Studio JBR —
`$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"` then `.\gradlew.bat` from `android/AVEN`.

Manifest permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA` (CAMERA looks unused — chat uses the system photo picker `PickVisualMedia`; candidate for removal, verify first).

## 4. Module architecture

`android/AVEN/settings.gradle.kts` modules:

- `:app` — MainActivity, nav graph (`AppNavigation.kt`), AppViewModel (auth state).
- `:core:common` (result/AppError), `:core:model` (domain models), `:core:designsystem` (theme + components incl. `AvenAvatar`), `:core:ui`, `:core:navigation` (destinations), `:core:domain` (repository interfaces), `:core:data` (repository impls + mappers + Hilt `RepositoryModule`), `:core:network` (Supabase data sources), `:core:database`, `:core:datastore`.
- Features: `:feature:auth`, `:feature:onboarding`, `:feature:home`, `:feature:discovery` (now Search), `:feature:community`, `:feature:chat` (chat + friends), `:feature:profile`, `:feature:settings` (settings + notifications + feedback).

Dependency direction: features → domain/model/designsystem; data → domain + network; network → Supabase client. Repositories expose `Resource<T>` / `Flow<Resource<T>>`. Supabase config comes from `local.properties` into `BuildConfig` in `:core:network` (URL + anon key only, never service role).

## 5. Backend (Supabase)

Project ref `<redacted>` (name "AVEN", production). CLI 3.5.0; run from repo root with `--workdir backend`, and **`--remote` is required** for hosted targets (without it, commands aim at the local Docker stack on 127.0.0.1:54322):

```powershell
supabase --workdir backend migration list --remote
supabase --workdir backend db push --remote
```

**Tables:** `profiles`, `interests`, `profile_interests`, `communities`, `community_members`, `rooms`, `room_members`, `messages`, `message_views`, `friendships`, `app_feedback`, `follows` (new), `stories`, `story_views` (new).

**Key RPCs:** `set_my_interests`, `get_profile_suggestions`, `create_community`, `create_room`, `create_or_get_direct_room`, `send_text_message`, `send_media_message`, `get_room_messages`, `consume_message_view`, `edit_message`, `unsend_message`.

**Storage buckets:** `message-media` (private, signed URLs, pre-existing), `avatars` (public, new), `stories` (private, new).

**Migrations (17 files in `backend/supabase/migrations/`):** through `20261210120000_message_reply_edit_unsend.sql` were applied before this session. Applied by owner 2026-12-14 via `db push --remote`:

- `20261211005603_follows.sql` — `follows` table (follower/following PK, no-self check), `profiles.is_private`, `follows.status` accepted/pending, RLS (insert must match target privacy; target can update/delete).
- `20261211010200_avatars_and_stories.sql` — buckets + own-folder storage policies (using `storage.foldername(name)[1]`), `stories` (audience public/friends, 24h expiry), `story_views`, RLS incl. follower-based story reads.

**Pending (created locally, NOT yet applied remotely):**

- `20261211010300_fix_storage_folder_policies.sql` — replaces avatar/story-media write policies with `split_part(name,'/',1) = auth.uid()::text`. **Owner action required:** `supabase --workdir backend db push --remote`, then commit the file. Code path confirmed: bucket `avatars` via `from("avatars")`, object name `{uid}/avatar.jpg` — so `split_part(name,'/',1)` is the owner uid. Until applied, avatar uploads fail safely (generic error, no token leak).

## 6. Feature status F1–F12 (evidence-based)

| ID | Feature | Status |
|---|---|---|
| F1 | Chat core (open room, send, realtime, reply/edit/unsend, photo picker) | Done. Emulator-verified: General card opens room with messages; DM row shows peer name. |
| F2 | Rooms browse/join/create, joined state | Done (Community screen lists rooms, join/create; Home shows joined rooms). |
| F3 | DMs | Done functionally (`create_or_get_direct_room`, accepted-friend gate). DM identity in lists resolved via `rooms.dm_key` → peer profile (RLS prevents reading others' `room_members` rows — see §8). |
| F4 | Friends (search/add/accept/decline/message) | Done. One-shot loads, in-flight guards. Full 2-device QA still pending. |
| F5 | Follows | Done + migration applied. Follow/Following in Friends search and Discovery; following-state via `getFollowingIds()`; counts on own profile. Emulator-verified follow→unfollow round-trip on prod. |
| F6 | Private accounts + follow requests | Client + schema done. Settings "Private account" switch persists `is_private`; following a private target creates `pending` row; pending requests surface in Notifications with Accept/Decline. Switch verified on emulator (ON→Saved, OFF restore). End-to-end private-flow QA needs a second account. |
| F7 | Global search | Done. Discovery is now real search (people/communities/rooms) via `SearchRepository`/`SupabaseSearchDataSource`, 300ms debounce, self excluded. Emulator-verified with a real user result. Communities Join uses `community_members` upsert. |
| F8 | Profiles / avatars | Partial. `avatar_url` plumbed everywhere avatars render (Profile, Discovery people, Friends lists, Community suggestions) into `AvenAvatar` (Coil image, initial-letter fallback). Photo upload added this session (see §7) but blocked on pending migration §5. No public profile-by-id screen; own profile only. |
| F9 | Moments (stories) | Schema + storage policies done (local, applied except §5 fix). UI is an honest "coming soon" empty state — fake preview people/sheet were removed this session. Story capture/list UI **not built**. |
| F10 | Notifications | Done (derived, no table): incoming friend requests + pending follow requests with Accept/Decline (`NotificationsViewModel`). Empty state verified on emulator; accept/decline paths compile but are not yet exercised with real pending data. |
| F11 | In-app update check | Done. Settings → About → "Check for updates" queries GitHub releases API (`UpdateViewModel`), compares versions, opens release page for download. Emulator-verified: "You're up to date (v1.0.0)." Download button appears only when a newer release exists. |
| F12 | Polish/release | Partial. Beta docs exist (`docs/BETA1_RELEASE.md`). Blockers: no CI release pipeline, `gh` CLI not installed on owner machine, Gmail SMTP broken (see §8). |

## 7. Work done in the latest session (avatar + one security fix)

**Avatar photo display — plumbing completed:**

- `SupabaseFriend` gained `avatarUrl` (search + friend/incoming/outgoing rows read `avatar_url`); `FriendMapper` passes it to domain `User`; `FriendsScreen` (3 call sites) passes `avatarUrl = friend.user.avatarUrl`.
- `ProfileSuggestion` chain (`SupabaseProfileSuggestion` ← `get_profile_suggestions` RPC `avatar_url` → `InterestMapper` → domain model default `null` keeps old constructor calls compiling) → `CommunityScreen.PersonSuggestionCard` passes `avatarUrl`, and now passes full username as `name` (initial derived inside `AvenAvatar`).
- Message bubbles still render no avatars by design (name/text only); `Message.senderAvatarUrl` exists in model/DB but is unused in UI.

**Avatar upload (new):**

- `AvenAvatar` (designsystem) now depends on Coil: if `avatarUrl` non-blank it renders `AsyncImage` (Crop), else gradient + initial. **New dependency:** `coil-compose` added to `:core:designsystem`.
- Flow: Profile → "Change photo" (`ActivityResultContracts.GetContent`, `image/*`) → `ProfileViewModel.onAvatarPicked` decodes on IO, downscales to max 1024px, re-encodes JPEG q85 → `ProfileRepository.uploadAvatar` → `SupabaseStorageDataSource.uploadAvatar` uploads to `avatars/{uid}/avatar.jpg` (upsert) and returns the public bucket URL → `SupabaseProfileDataSource.updateAvatarUrl` writes `profiles.avatar_url` → profile reload shows the photo.
- `:feature:profile` gained `libs.androidx.activity.compose`.
- Known limitation: decoded bitmaps do **not** apply EXIF orientation — camera photos with rotation metadata may upload sideways. Not yet handled.

**Security bug found + fixed during emulator QA (important):**

- Storage upload failures threw raw supabase-kt `RestException`s whose message embeds request headers **including the user's bearer JWT**. `AuthErrorMapper.toAppError`'s fallback branch put that raw message into `AppError.UnknownError`, and screens display `error.message` — i.e. the access token was rendered in the UI. Reproduced on emulator.
- Fixes: (1) `SupabaseStorageDataSource` now wraps all storage calls (`storageCall`): `RestException` → sanitized `SupabaseAuthException("Storage request failed")`, IO failures → `SupabaseNetworkException`; also applied to pre-existing `uploadMessageMedia`. (2) `AuthErrorMapper.safeUnknownMessage` drops any unknown-error message containing bearer/authorization/headers or >200 chars. Re-verified on emulator: failures now show generic "Something went wrong. Please try again."
- Note: during QA the test account's JWT was visible in local emulator logs/screenshot only (not shared). Token rotates on refresh; still, treat storage error paths as sensitive in future reviews.
- Related migration fix for the same QA: uploads failed with RLS violation because hosted `storage.foldername()` returned empty for single-level paths; replacement policies using `split_part` are in the pending migration (§5).

## 8. Known issues & risks (ranked)

1. **Pending migration blocks avatar/story uploads** — run `supabase --workdir backend db push --remote` for `20261211010300_fix_storage_folder_policies.sql`, then re-test avatar upload on device/emulator.
2. **Token-leak class of bug** — fixed for storage + unknown errors. Audit all places that can surface raw exception/server messages (`grep` for `.message` displays, `serverMessage` flows into `authMessage` whitelist is safe by design).
3. **`CommunityRepositoryImpl` is fake** — returns hardcoded sample communities ("Android Devs", "Design Enthusiasts") and join/leave/create are no-ops returning Success. The Community *rooms* list is real (rooms table); the *communities* list is not. Decide: wire real `communities` table or remove the fake list.
4. **Profiles are broadly readable by any authenticated user** (RLS permits it) — global search/follows expose username/bio/avatar of all users. Acceptable for closed beta; revisit before public launch (RPC-based privacy-safe search).
5. **Auth email broken (reported earlier session, not re-verified 2026-12-14):** Gmail SMTP fails on recover/confirmation (`500 unexpected_failure`). Mitigation in place: Confirm-email is OFF for beta. Password reset and email verification do not work until SMTP is fixed.
6. **Settings → "Delete account" is a no-op** (`TextButton(onClick = {})`). Remove or implement.
7. **CAMERA permission likely unused** (photo picker only). Verify no `TakePicture`/CameraX usage, then remove from manifest.
8. **Prod data contains QA test messages** in the General room from earlier device smoke tests (`f1_smoke_test` etc. visible on emulator). Clean or accept.
9. **Notifications Accept/Decline + private follow-request flow unverified end-to-end** — needs two accounts (A requests, B accepts). Same for 2-device realtime.
10. **`room_members` RLS** only lets a user see their own membership rows — DM peer names must be resolved via `rooms.dm_key` (already done in `SupabaseRoomDataSource.getJoinedRooms`). Don't regress this.
11. **Worktree hygiene:** `opencode.json` modified (personal — exclude from commits); `.gitignore` adds `docs/CURRENT_ISSUES.local.md`. Trash screenshots were deleted; none remain outside `src/`/`build/`.
12. **No CI/release automation:** only `.github/workflows/docs-check.yml`; `gh` not installed; releases are manual APK uploads. Version bumps are manual in `app/build.gradle.kts`.
13. **Stories (F9) UI missing** beyond schema/honest placeholder; avatar EXIF rotation unhandled (§7).

## 9. Verification evidence (2026-12-14, emulator `Medium_Phone`, API 35-class image, package `com.aven.app`, personal test account)

- Builds/tests: `:feature:chat/:community/:discovery/:settings/:profile/:home:testDebugUnitTest`, `:core:data:testDebugUnitTest`, `:app:assembleDebug` — **BUILD SUCCESSFUL** (also profile/chat/community/data compile tasks).
- Home: honest Moments text; General card tap opens General room (BUG from DEVICE_QA_2026-12-11 fixed); DM card shows peer username.
- Discovery search "tikhi" → real person row + Follow; Follow → "Following" + notice; tap again → "Unfollowed." (prod write verified post-migration).
- Profile: Followers/Following counts load.
- Settings: Private switch ON persists ("Saved.", subtitle changes), OFF restores.
- Settings → Check for updates → "You're up to date (v1.0.0)."
- Notifications: loads real (empty) state for an account with no pending requests.
- Avatar upload: picker opens, selection works; upload initially failed generic-safe (RLS) pending §5 migration. **Later verified end-to-end on the physical device** (teal test photo, then an EXIF-rotated red/blue photo rendered rotated correctly); unique-filename upload + stale-object cleanup exercised. Display uses Coil `rememberAsyncImagePainter` + `Image` (the `AsyncImage` subcompose path intermittently crashed recomposition on device once a real URL was set — fixed, see §7 update).
- Test files (16): AuthErrorMapper, AuthRepositoryImpl, FriendRepositoryImpl, InterestRepositoryImpl, MessageRepositoryImpl, ProfileSuggestionRepositoryImpl, RoomRepositoryImpl, ConsumeMessageViewUseCase, SendMediaMessageUseCase, CreateRoomUseCase, AuthValidator, NavigationDestination, SupabaseRoomDataSource, ChatViewModel, FriendsViewModel, CommunityViewModel.

## 10. Commands cheat sheet

```powershell
# Build / test (from android\AVEN)
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
.\gradlew.bat :feature:chat:testDebugUnitTest :feature:community:testDebugUnitTest :feature:discovery:testDebugUnitTest :feature:settings:testDebugUnitTest :feature:profile:testDebugUnitTest :feature:home:testDebugUnitTest

# Supabase (from repo root) - always --remote for hosted project
supabase --workdir backend migration list --remote
supabase --workdir backend db push --remote

# Local DB verify (Docker must be running)
supabase --workdir backend start
supabase --workdir backend db reset
supabase --workdir backend test db
supabase --workdir backend stop

# Release (after merge to main): bump version, commit, then tag
git tag v1.0.0-beta.5
git push origin v1.0.0-beta.5

# Emulator if no device
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd Medium_Phone -no-window -no-audio -no-boot-anim
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.aven.app/.MainActivity
```

## 11. Suggested next tasks for the reviewer

Beta 2 is shipped; the items below are the remaining Beta 3 planning input (detail in `docs/RESEARCH_NOTES.md` and `docs/IOS_KMP_PLAN.md`):

1. **Decisions needed:** SMTP/Confirm-email (currently OFF — reset/verification mail broken), story tray semantics (friends-only vs accepted-followers), social-graph endgame (North Star: friends-only graph, follows hidden in Beta 3, still secure now).
2. **Chat parity (Instagram-inspired):** reactions (`message_reactions`), opt-in seen receipts (`message_receipts` + per-chat/global off switch), first-party sticker pack, room roles (owner/admin/member) + slowmode + room info panel.
3. **Community moderation (Reddit-inspired):** rules sidebar shown pre-join, `reports` table + mod queue, restricted/private rooms. No karma/votes (product conflict).
4. **Chat themes:** built-in backgrounds first (local preference), custom uploads later for the first-1000 cohort (server-side eligibility + private `chat-themes` bucket).
5. **Two remaining QA gaps:** friend-request send/accept/decline e2e (needs a third fresh account — A/B are already friends) and delete-account e2e on a disposable account. Everything else (private follow, DM realtime, paging, EXIF avatar, public profile) was device-verified 2026-12-18.

## 12. Key files

- Nav/app: `android/AVEN/app/.../AppNavigation.kt`, `android/AVEN/core/navigation/.../NavigationDestination.kt`
- Chat: `feature/chat/.../ChatScreen.kt`, `ChatViewModel.kt`, `FriendsScreen.kt`, `FriendsViewModel.kt`
- Social: `core/network/.../SupabaseFollowDataSource.kt`, `SupabaseSearchDataSource.kt`, `SupabaseFriendDataSource.kt`, `SupabaseProfileDataSource.kt`, `SupabaseStorageDataSource.kt`
- Avatar: `core/designsystem/.../AvenAvatar.kt`, `feature/profile/.../ProfileScreen.kt`, `ProfileViewModel.kt`
- Settings/notifications/update: `feature/settings/.../SettingsScreen.kt`, `NotificationsScreen.kt`, `NotificationsViewModel.kt`, `UpdateViewModel.kt`
- DB: `backend/supabase/migrations/` (24 files through `20261211011100`), `backend/supabase/config.toml`, pgTAP tests in `backend/supabase/tests/database/`
- Site: `docs/index.html` + `docs/logo.svg` (GitHub Pages from `main:/docs`)
- Release/CI: `.github/workflows/android-ci.yml`, `.github/workflows/release.yml`, `.github/workflows/docs-check.yml`
- Research/plans: `docs/RESEARCH_NOTES.md`, `docs/IOS_KMP_PLAN.md`
- Prior QA: `docs/DEVICE_QA_2026-12-11.md`, plan: `docs/SOCIAL_PLAN.md`

## 13. Release mechanics (current, since Beta 2)

- **CI** (`.github/workflows/android-ci.yml`): PR + `main` push → Temurin JDK 17 → `:app:assembleDebug testDebugUnitTest lintDebug`. No secrets needed (blank Supabase config tolerated by `:core:network` defaults).
- **CD** (`.github/workflows/release.yml`, `contents: write`): `v*` tag push (or manual dispatch) → decode `KEYSTORE_BASE64` secret to `android/AVEN/keystore/release.jks` → `:app:assembleRelease` with `KEYSTORE_PATH`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD` env → upload artifact + create/update GitHub release (prerelease iff tag contains `-`).
- **Signing:** `app/build.gradle.kts` defines a `release` config only when the env vars exist; otherwise the release type falls back to the debug config (local builds unchanged). The first proper-signed release is `v1.0.0-beta.4` — **testers must uninstall the debug-signed app once** before installing it; after that, in-place updates work. Do not commit any `.jks` (gitignore covers `*.jks`/`*.keystore`).
- **Gotchas learned the hard way:** (1) workflows must exist on the **default branch** to register — a new workflow file on a feature branch shows its path as its name and runs zero jobs until merged to `main`. (2) YAML `on:` needs care (some parsers read it as boolean true) — current file uses plain `on:` like the working `android-ci.yml`. (3) `gradlew` is committed mode `100644`; the workflow chmods it.
- **Site:** GitHub Pages serves `main:/docs`. The hero is intentionally minimal (no phone mockup); splash animation + logo live in `docs/index.html` / `docs/logo.svg`. Community section links to GitHub Discussions (enable repo Settings → Features → Discussions to activate).

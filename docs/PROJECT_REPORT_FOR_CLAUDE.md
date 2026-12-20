# AVEN — Project Report

Date: 2026-12-18
Repo: `mohdnoman01/aven`
Current release: `1.0.0-beta.4` (versionCode 5)
Public site: <https://mohdnoman01.github.io/aven/>

## What AVEN is

Android social/chat app (Kotlin + Jetpack Compose, single-activity, Hilt DI)
backed by Supabase (Postgres + Auth + Storage + Realtime via supabase-kt).
Closed beta: testers update in place through GitHub prereleases.
Product pillars: rooms/channels, direct messages, friends, interest-based
discovery, 24h Moments (stories schema ready, UI intentionally honest-empty).

## Tech stack (verified in `android/AVEN/gradle/libs.versions.toml`)

| Item | Version |
|---|---|
| AGP / Kotlin / KSP | 8.3.1 / 1.9.23 / 1.9.23-1.0.19 |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 |
| app version | versionCode 5, versionName `1.0.0-beta.4` |
| Compose BOM / Material3 / Navigation | 2024.03.00 / bundled / 2.7.7 |
| Hilt | 2.51 (+ hilt-navigation-compose 1.2.0) |
| Supabase-kt (gotrue/postgrest/realtime/storage) | 2.2.3 |
| Room / DataStore | 2.6.1 / 1.0.0 |
| Coil | 2.6.0 |
| Coroutines / lifecycle | 1.8.0 / 2.7.0 |
| Test | JUnit 4.13.2, MockK 1.13.10, Turbine 1.1.0, kotlinx-coroutines-test |

Gradle JDK: Android Studio JBR —
`$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"` then
`.\gradlew.bat` from `android/AVEN`.

Manifest permissions: `INTERNET`, `ACCESS_NETWORK_STATE`.

## Module architecture

`android/AVEN/settings.gradle.kts` modules:

- `:app` — MainActivity, nav graph (`AppNavigation.kt`), AppViewModel (auth state).
- `:core:common` (result/AppError + `FOLLOWS_ENABLED` BuildConfig flag),
  `:core:model`, `:core:designsystem` (theme + components incl. `AvenAvatar`
  and shared safety dialogs), `:core:ui`, `:core:navigation`,
  `:core:domain` (repository interfaces), `:core:data` (implementations,
  mappers, Hilt `RepositoryModule`), `:core:network` (Supabase data sources),
  `:core:database`, `:core:datastore`.
- Features: `:feature:auth`, `:feature:onboarding`, `:feature:home`,
  `:feature:discovery` (search), `:feature:community` (rooms + room info),
  `:feature:chat` (chat + friends), `:feature:profile` (own + public),
  `:feature:settings` (settings, notifications, blocked users, feedback).

Dependency direction: features → domain/model/designsystem; data → domain +
network; network → Supabase client. Repositories expose `Resource<T>` /
`Flow<Resource<T>>`; data sources wrap REST/IO failures into sanitized
exceptions and repositories map them through one whitelist error mapper
(`AuthErrorMapper`), so raw server text never reaches the UI.

## Backend (Supabase)

Production project "AVEN". CLI runs from repo root with `--workdir backend`;
hosted operations need `--remote`. Supabase config reaches the app through
`local.properties` into `BuildConfig` in `:core:network` (URL + anon key only).

Tables: `profiles`, `interests`, `profile_interests`, `communities`,
`community_members`, `rooms`, `room_members` (with `role`), `room_bans`,
`messages`, `message_views`, `friendships`, `follows`, `app_feedback`,
`user_blocks`, `reports`, `stories`, `story_views`, `profile_search_activity`.

Key RPCs: `create_or_get_direct_room`, `send_text_message`,
`send_media_message`, `get_room_messages`, `get_room_messages_page`,
`consume_message_view`, `edit_message`, `unsend_message`, `create_room`,
`create_room_with_details`, `create_community`, `join_community`,
`leave_community`, `set_my_interests`, `get_profile_suggestions`,
`search_profiles`, `get_public_profile`, `block_user`, `unblock_user`,
`get_blocked_users`, `report_content`, `get_room_summary`,
`get_room_members`, `discover_rooms`, `update_room_settings`,
`set_room_member_role`, `remove_room_member`, `ban_room_member`,
`delete_room_message`, `delete_my_account`, `is_username_available`.

Storage buckets: `message-media` (private, signed URLs), `avatars`
(public; own-folder writes; 2 MiB, image types), `stories` (private;
own-folder writes; viewer-gated reads; 5 MiB, image types).

Migrations live in `backend/supabase/migrations/` (27 files through
`20261220000300_room_identity_and_roles.sql`, plus the two public-profile
refinements `...011000`/`...011100`). All are applied in production except
the newest Beta 3 set (`20261220*`), which the owner applies via
`db push --remote` before shipping the matching app build.
pgTAP tests live in `backend/supabase/tests/database/` (8 files, 63 assertions).

## Feature status

- **Rooms:** browse/join/create with identity (description, tags, rules,
  member count), roles (owner/admin/member), bans, member lists, discovery
  with finite paging. Platform rooms are read-only for users.
- **Chat:** direct messages (friend-gated), quoted replies, edit/unsend,
  photo messages with view limits, newest-first pagination with realtime
  merge, blocked-DM banner with composer disabled.
- **Friends:** search, send/accept/decline, friends list with DM entry.
- **Follows:** implemented but hidden from the UI in release builds behind
  `BuildConfig.FOLLOWS_ENABLED` (debug only); tables and code retained.
- **Safety:** user blocks (silent, mutual invisibility across profile,
  search, suggestions, requests and DMs), reports (user/message/room,
  dashboard-moderated), settings list of blocked users, hourly write
  limits on friendships/follows/joins/reports/messages and profile search.
- **Profiles:** own profile with photo upload (EXIF-aware), follow/friend
  counts (debug only), privacy switch (debug only), public profile screen
  reachable from search and friends lists.
- **Search:** server-side prefix search (people) + rooms/communities,
  300 ms debounce, escaped wildcards, blocked pairs excluded.
- **Notifications:** friend requests (+ follow requests in debug builds)
  with accept/decline; empty state when caught up.
- **Moments:** schema + storage ready; Home shows an honest coming-soon
  state. No stories UI yet.
- **Updates:** Settings → About → Check for updates compares versions
  including prereleases and opens the GitHub release page.

## Release mechanics

- **CI** (`.github/workflows/android-ci.yml`): PR + `main` push → Temurin
  JDK 17 → `:app:assembleDebug testDebugUnitTest lintDebug`. No secrets.
- **CD** (`.github/workflows/release.yml`): `v*` tag push (or manual
  dispatch) → decode `KEYSTORE_BASE64` → `:app:assembleRelease` with env
  signing → upload artifact → create/update GitHub release (prerelease iff
  the tag contains `-`). Workflows must exist on the default branch to
  register; `gradlew` is chmodded in-workflow (committed mode 100644).
- **Signing:** `app/build.gradle.kts` defines a `release` config only when
  `KEYSTORE_PATH`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD` env vars
  are present; otherwise release falls back to the debug config so local
  builds work unchanged. The first proper-signed release is
  `v1.0.0-beta.4`; testers on debug-signed builds (`beta.3` and earlier)
  must uninstall once before installing it.
- **Docs check:** `.github/workflows/docs-check.yml` lints committed
  Markdown (config in `.markdownlint-cli2.jsonc`).

## Commands cheat sheet

```powershell
# Build / test (from android\AVEN)
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
.\gradlew.bat lintDebug

# Supabase (from repo root)
supabase --workdir backend migration list --remote
supabase --workdir backend db push --dry-run --remote
supabase --workdir backend db push --remote

# Local DB verify (Docker must be running)
supabase --workdir backend start
supabase --workdir backend db reset
supabase --workdir backend test db
supabase --workdir backend stop

# Release: bump versionCode/versionName, commit, merge to main, then tag
git tag v1.0.0-beta.5
git push origin v1.0.0-beta.5
```

## Next steps (Beta 3 Part 2 candidates)

1. Room admin full loop on device (edit settings, role changes, bans) once
   the Beta 3 migrations are applied in production.
2. Friend-request three-account QA and disposable-account deletion e2e.
3. Chat parity candidates (research in `docs/RESEARCH_NOTES.md`):
   reactions, opt-in seen receipts, first-party sticker pack, room roles
   polish, threads.
4. Chat background themes plan (built-in defaults, then custom for the
   first-1000 cohort) — see `docs/RESEARCH_NOTES.md` §4.
5. iOS/Kotlin Multiplatform readiness — see `docs/IOS_KMP_PLAN.md`.

## Key files

- Nav/app: `android/AVEN/app/.../AppNavigation.kt`, `core/navigation/.../NavigationDestination.kt`
- Chat: `feature/chat/.../ChatScreen.kt`, `ChatViewModel.kt`, `FriendsScreen.kt`
- Social/safety: `core/network/.../SupabaseSafetyDataSource.kt`, `SupabaseSearchDataSource.kt`, `SupabaseFriendDataSource.kt`
- Rooms: `feature/community/.../CommunityScreen.kt`, `RoomInfoScreen.kt`, `core/network/.../SupabaseRoomAdminDataSource.kt`
- Avatar: `core/designsystem/.../AvenAvatar.kt`, `feature/profile/.../ProfileViewModel.kt`
- Settings/notifications: `feature/settings/.../SettingsScreen.kt`, `NotificationsViewModel.kt`, `BlockedUsersSection.kt`, `UpdateViewModel.kt`
- DB: `backend/supabase/migrations/`, `backend/supabase/tests/`
- Site: `docs/index.html`, `docs/logo.svg`
- Plans: `docs/RESEARCH_NOTES.md`, `docs/IOS_KMP_PLAN.md`, `docs/BETA2_RELEASE.md`

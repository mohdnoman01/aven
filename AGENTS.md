# AVEN — Agent & Developer Rules (AGENTS.md)

Permanent rules for any human or AI coding agent working in this repository.
Read this file, `docs/AI_CONTEXT.md`, `docs/PROJECT_STATUS.md`, and
`docs/ROADMAP.md` before starting any task. Do not assume prior conversation
context exists.

## Product

- AVEN is conversation-first: spent time should mean connected time.
  "Spend less time scrolling, more time connecting."
- Three product modules, kept distinct: **Communities** (persistent,
  Reddit-style discussions/posts), **Rooms** (ongoing/live conversation
  spaces, Discord-style), **Messaging** (1:1, group, room chats,
  Instagram-DM-style). Do not merge communities and rooms into one concept.
- **Friends are the primary relationship.** Mutual friendship, not followers.
  Follow infrastructure exists for legacy reasons; do not build new
  follower-centric surfaces.
- No endless feeds, no streaks, no engagement bait. When the user is caught
  up, say so ("You're all caught up.") and stop.

## Hard rules (never violate)

1. **Extend, don't rebuild.** The codebase already has working auth, friends,
   rooms, chat, receipts, reactions, blocks/reports, and push groundwork.
   No duplicate tables, repositories, RPCs, ViewModels, or screens for
   existing features.
2. **Never disable RLS** to make a feature work. Authorization is enforced
   server-side (RLS + SECURITY DEFINER RPCs with membership/ownership/role
   checks). Hidden Android buttons are never the security boundary.
3. **Never** put Supabase service-role keys, Firebase service-account JSON,
   or signing credentials in Android code, migrations used by the client, or
   committed files. Secrets come from CI/environment only.
4. **Never modify an already-applied migration.** Ship a new migration file
   (`YYYYMMDDHHMMSS_name.sql`) under `backend/supabase/migrations/`.
5. **Premium is architecture-only in MVP.** All `premium_*` feature flags are
   `false`. No payment UI, no Play Billing, no free feature made unusable.
   Entitlements are server-authoritative (`user_entitlements`); the client
   never trusts itself. See `docs/PREMIUM_ROADMAP.md`.
6. **Push payloads carry IDs only** — never private message text. The client
   fetches content with the reader's own session. Never fan out a push to
   every member of a large room for every message.
7. **Destructive DB operations require explicit owner approval.** Check
   remote migration state before deploying.

## Stack & structure

- Android: Kotlin + Jetpack Compose + Hilt, modules under `android/AVEN/`
  (`app`, `core/{common,data,database,datastore,designsystem,domain,model,
  navigation,network,ui}`, `feature/{auth,chat,community,discovery,home,
  onboarding,profile,settings}`). Clean-architecture layering:
  feature UI → domain repository interface → data impl → network datasource
  (Supabase postgrest/storage, JsonObject decoding) → Postgres RPCs/RLS.
- Backend: Supabase (Postgres + Auth + Storage + Realtime + Edge Functions),
  migrations in `backend/supabase/migrations/`, pgtap tests in
  `backend/supabase/tests/database/`, Edge Functions in
  `backend/supabase/functions/`.
- Firebase Cloud Messaging is **optional at compile time**: the
  `firebase` source set + plugin apply only when `google-services.json`
  exists locally (never committed). Code must compile and run without it.

## Conventions

- DB: snake_case; `public.` schema; `SECURITY DEFINER` + `SET search_path TO ''`
  for RPCs; revoke from PUBLIC, grant to `authenticated` (and `service_role`
  where the Edge Function calls it); soft-delete via `deleted_at` where
  content history matters; membership helpers `is_room_member`,
  `is_community_member`, `is_blocked_between`.
- Android: repositories return `Resource<T>`; errors surface only mapped,
  friendly messages (never raw server/storage errors — they can contain
  tokens). ViewModels expose a single `uiState`. Reuse design-system
  components in `core/designsystem` before adding new ones.
- Naming gotcha: the feature module `feature/community` currently renders
  the **Rooms** discovery screen. Community *discussions* live in the same
  module but are a separate screen/route — keep the concepts separate.

## Documentation synchronization (mandatory, same task as the code)

After every meaningful implementation task, update in the same change:

1. `docs/DEVLOG.md` — one dated line per work item.
2. `docs/PROJECT_STATUS.md` — phase tracker, checklists, changelog entry.
3. `docs/ROADMAP.md` — when scope/order changes.
4. `docs/ARCHITECTURE.md` — when architecture changes.
5. Feature/database/testing/release docs when those change.
6. Every new migration: filename, purpose, tables/columns/indexes, RLS/RPC
   changes, backward compatibility, test coverage, deployment status.

Status vocabulary — use exactly these, and never conflate them:
`PLANNED`, `IN_PROGRESS`, `IMPLEMENTED`, `VERIFIED`, `BLOCKED`, `DEFERRED`.
IMPLEMENTED = code exists and builds/tests pass. VERIFIED = exercised
against a real backend/device. A screen rendering is not verification.

Significant decisions get an ADR in `docs/adr/` (context, decision,
alternatives, consequences). `docs/AI_CONTEXT.md` is the living context
file for future agents — update it whenever direction changes.

## Verification baseline

```powershell
cd android/AVEN
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain
```

Database changes need a pgtap file in `backend/supabase/tests/database/`
following the existing `act_as`/`make_user` pattern. Migrations are
owner-deployed (`supabase db push`); never claim a migration is applied
unless you checked the remote state.

## Release

Target milestone: **2027-01-10** (target, not a license to cut quality).
Release = signed AAB via `.github/workflows/release.yml` (CI secrets).
Local release builds must never silently fall back to debug signing.

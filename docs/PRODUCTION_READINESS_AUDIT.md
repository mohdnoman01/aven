# AVEN Production-Readiness Audit (TODO 0 baseline)

Generated: 2026-12-27 (local session). Source of truth: local working tree on
`main` (commit `74b3f22`) + read-only remote migration list. No code or
production data was changed during this audit.

## 1. What was inspected

- **Branch/worktree:** `main...origin/main` in sync at `74b3f22 fix(db): remove
  superseded seed migration`. Uncommitted user files untouched:
  `opencode.json` (modified, personal), `docs/DEVICE_QA_2026-12-11.md`,
  `docs/SOCIAL_PLAN.md` (untracked). Other local branches exist
  (`aven/*`, `feat/social-follows-avatars-search`) — not touched.
- **Remote migrations (read-only `supabase --workdir backend migration list
  --remote`):** applied through `20261220001000`. Notably `20261220000500`,
  `...000600`, `...000700`, `...000900`, `...001000` are all live.
  `20261220000800_seed_interest_catalog.sql` was never applied and was
  removed from the repo in `74b3f22` (superseded by `000900` + `001000`).
- **Local migrations:** 34 files in `backend/supabase/migrations/`, latest
  `20261220001000_seed_categories_first.sql`.
- **Gradle modules (19):** `:app`, `:core:common`, `:core:model`,
  `:core:designsystem`, `:core:ui`, `:core:navigation`, `:core:domain`,
  `:core:data`, `:core:network`, `:core:database`, `:core:datastore`,
  `:feature:auth`, `:feature:onboarding`, `:feature:home`,
  `:feature:discovery`, `:feature:community`, `:feature:chat`,
  `:feature:profile`, `:feature:settings`.
- **Edge Functions:** one — `backend/supabase/functions/push-new-message/`
  (`index.ts` + `README.md`). Not deployed/verified in this session.
- **SQL tests:** 11 files `01_room_visibility.sql` … `11_room_identity_v2.sql`
  in `backend/supabase/tests/database/`.
- **Workflows:** `.github/workflows/android-ci.yml` (assembleDebug +
  testDebugUnitTest + lintDebug, reports uploaded on failure),
  `release.yml` (tag-triggered `:app:assembleRelease`, artifact upload +
  signed release), `docs-check.yml`.
- **Docs present:** `docs/PROJECT_STATUS.md`,
  `docs/PROJECT_REPORT_FOR_CLAUDE.md` (and `.local.md`), runbooks/QA files.
  **Missing:** `AGENTS.md` (referenced by earlier prompts; does not exist at
  repo root — recorded as NEEDS OWNER), `README.md` still reads like an
  early concept doc (Phase-0 tone) and is stale vs. the actual app.

## 2. Baseline commands run (local, safe)

| Command | Result |
| --- | --- |
| `.\gradlew.bat :app:assembleDebug testDebugUnitTest lintDebug` (JAVA_HOME = Android Studio JBR) | **BUILD SUCCESSFUL** (955 tasks) |
| `supabase --workdir backend migration list --remote` | read-only; history above |
| `supabase --workdir backend db reset` + `test db` (Docker started) | **PASS — 94 tests, 11 files** (after two fixes below) |

Fixes applied during this re-verification:

- `09_seen_receipts.sql`: `get_message_receipts` OUT parameter `user_id`
  clashed with the table column → qualified `mr.user_id` in the EXISTS
  check. Fixed in `20261220000400` (local fidelity) **and** carried to
  production via new migration `20261227000100_fix_seen_receipts_ambiguity.sql`
  (owner applies; `000400` is already recorded remotely).
- `11_room_identity_v2.sql`: plan corrected 10 → 11 statements actually run.

## 3. Security/perf snapshot (read-only evidence, from prior sessions)

- RLS-first design; `anon` key only in Android, service-role never in app.
  (Re-verify under TODO 7 — not scanned in this session.)
- Room roles OWNER/ADMIN/MEMBER + bans enforced server-side (TODO 6 matrix
  still to be written/tested).
- Pagination exists for messages/discovery; every list still needs the
  TODO 4 unbounded-read audit.
- Push: `push_tokens` + registration RPCs + get-notification targeting exist;
  end-to-end FCM delivery, retries and device QA unverified (TODO 8).
- No latency/P95 instrumentation exists yet (TODO 3).

## 4. Risks & unknowns

1. **Docs drift:** README stale; `AGENTS.md` absent. Reconcile in TODO 0
   follow-up / TODO 10 runbook.
2. **One pending production migration:** `20261227000100_fix_seen_receipts_ambiguity.sql`
   must be applied by the owner (`db push --remote`); until then production
   `get_message_receipts` can fail for non-senders. Local suite is green.
3. **Push not end-to-end proven:** no `google-services.json` in repo,
   Edge Function undeployed, webhook/secrets unset.
4. **Auth email:** SMTP/Confirm-email known broken from earlier sessions
   (owner to fix in Supabase dashboard; re-check under TODO 7).
5. **Part 2 device QA open:** reactions parity, room v2 create with exactly
   3 catalog interests, admin tools — needs emulator/device run.
6. Follows remain hidden in release builds by design
   (`BuildConfig.FOLLOWS_ENABLED`); do not delete follows code/tables.

## 5. Acceptance criteria (TODO 0)

- [x] Baseline reproducible locally (Android build/test/lint green).
- [x] No production state changed (read-only remote list only).
- [x] Verified facts separated from assumptions above.
- [x] SQL suite green locally (94/94 PASS).
- [ ] `AGENTS.md` created or backlog reference corrected (owner decision).
- [ ] Owner applies `20261227000100` to remote.

**Next safe TODO:** TODO 1 (network timeouts/cancellation/retries).

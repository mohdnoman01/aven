# AVEN — Release & Incident Runbook (TODO 10)

## Release gate (automated)

Tag `v*` push → `.github/workflows/release.yml`:

1. **Signing gate:** all 4 secrets must exist (`KEYSTORE_BASE64`,
   `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) or the run FAILS
   before building. Partial config can never produce a debug-signed
   "release" silently.
2. **Test gate:** `testDebugUnitTest lintDebug` run first — a red commit
   cannot ship via tag.
3. Builds `:app:bundleRelease` + `:app:assembleRelease`, uploads both,
   publishes GitHub Release (prerelease if tag contains `-`).

PRs run `android-ci.yml` (secret scan + assemble + unit tests + lint).
Make `"Assemble, test and lint"` a **required check** in GitHub branch
protection (owner action — cannot be set from repo files).

## Staged rollout (manual, owner)

1. Tag a beta (`v1.0.0-beta.N`), watch CI gates pass.
2. Install that exact APK on your own phone; smoke test login, chats,
   discussions, voice note, push (debug logcat `AVEN_OP`).
3. Share beta link to 2–3 testers; watch for 24h.
4. Stable tag only after beta is clean. Bump `versionCode`+`versionName`
   in `app/build.gradle.kts` BEFORE tagging (tags do not rewrite them).
Stop criteria: any crash-on-launch, message loss, or auth failure →
halt rollout, forward-fix (below), re-tag.

## Rollback reality (mobile)

Installed APKs **cannot be silently downgraded**. Options:

- **Halt:** stop sharing the bad link / Play rollout halt.
- **Forward-fix:** ship a hotfix build with a higher versionCode.
- **Backend kill-switch:** `app_settings` flags (e.g. system messages)
  can disable a broken server path without an app update.
Never publish the same versionCode with different contents.

## Database compatibility

Migrations must stay **additive + backward-compatible** while old app
versions are installed (new columns nullable/defaulted, old RPCs kept
until clients update). Owner applies via `supabase db push --remote`;
always dry-run first. New fix migrations only — never edit applied ones.

## Incident playbook

1. **Detect:** tester report / logcat `AVEN_OP` error spike / failing CI.
2. **Triage:** is it app, backend, or config? Check migration list vs
   repo (`migration list --remote`), Edge Function logs (counts only).
3. **Mitigate:** app_settings flag off, or halt rollout, or revert the
   last app behavior server-side if possible.
4. **Communicate:** tell testers what broke + which build to use.
5. **Recover:** forward-fix build with bumped versionCode; re-run full
   local suite (`testDebugUnitTest lintDebug` + `supabase test db`).
6. **Postmortem:** one dated line in `docs/DEVLOG.md` + root cause note
   in `docs/PROJECT_STATUS.md`.

## Secrets rotation (if leaked)

1. Rotate Supabase anon key + service-role key in dashboard (app update
   needed for anon).
2. Re-encode keystore secrets in GitHub.
3. `release.jks` compromised → new keystore = new Play identity problem;
   treat as P0 and tell all testers to reinstall.

## New-version notification (push + in-app popup)

1. Tag push publishes the release, then the workflow calls the
   `notify-new-version` Edge Function with the `RELEASE_NOTIFY_SECRET`
   GitHub secret (skipped with a warning when unset; never fails the
   release).
2. The function sends a data-only FCM `app_update` message to every
   token in `push_tokens`; Android shows a system notification.
3. Opening the app also checks GitHub releases on Home; a newer version
   shows an Update now / Later popup (Later snoozes that exact version).

Owner setup: deploy `notify-new-version`, set `RELEASE_NOTIFY_SECRET` +
`FCM_SERVICE_ACCOUNT_JSON` as Supabase secrets, plus the same
`RELEASE_NOTIFY_SECRET` as a GitHub secret. See
`backend/supabase/functions/notify-new-version/README.md`.

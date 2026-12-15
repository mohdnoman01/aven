# Database tests (local only)

pgTAP tests for the Beta 2 migrations (room visibility, friendships,
follows/stories, storage, message pagination, account deletion).

**Never run these against the hosted project.** They create test users and
rely on `authenticated` role switching; each file wraps itself in a
transaction and rolls back.

## Run (requires Docker running)

```powershell
supabase --workdir backend start
supabase --workdir backend test db
```

`supabase test db` runs every `.sql` file under `tests/database/` against
the **local** stack (127.0.0.1). If Docker is unavailable, the tests are
recorded as NOT RUN — do not point them at production.

## Files

- `01_room_visibility.sql` — strangers cannot list/read DM rooms; members can.
- `02_friendships_profiles_rate_limits.sql` — BLOCKED-row deletion rule,
  avatar_url guard, hourly friend-request limit.
- `03_follows_and_stories.sql` — private follow acceptance rules,
  participant pinning, expired-story unreadability, storage folder denial.
- `04_pagination_and_deletion.sql` — newest-first paging + cursor, legacy
  RPC newest-window behavior, `delete_my_account()` lifecycle.

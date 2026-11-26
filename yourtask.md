# yourtask.md

__Assignee: You. Reason: main session permission rules still deny `git add`, `git commit`, `git switch`, `git push`, and I cannot run the Supabase/device stack from here.__

## 1. Data slice commit

DONE: committed as `953ae59 feat(data): add Supabase rooms and messages slice`.

## 2. Apply and verify the migration

I wrote SQL but did not run it against Supabase.

- Review `backend/supabase/migrations/20261126120000_rooms_and_messages.sql`.
- For local reset: `supabase db reset` from `backend/supabase`.
- For remote: link the project, then `supabase db push`.
- Verify RLS with two real authenticated users, not `service_role`:
  - User A can read rooms/messages only after joining.
  - User B cannot read A's room messages before joining.
  - Neither user can insert a message with someone else's `sender_id`.
  - Neither user can insert a `room_members` row for another `user_id`.
- Add at least one seed room; there is deliberately no client-side room creation yet.

## 3. UI wiring on `aven/ui-foundation`

DONE in working tree, pending commit: `a64a94b` merged `aven/android-foundation` into `aven/ui-foundation`, and Community/Chat now use the real room/message use cases with `Resource.Loading/Success/Error` states.

## 4. Push and branch hygiene

Push was denied and you said to leave it for now, so I did not push.

- After committing, push `aven/android-foundation` first.
- Then push `aven/ui-foundation` with upstream tracking.
- No force push, no `--all`, no `main`.

## 5. Product decisions only you can make

- Final product name for the Moments surface.
- Validate the "Rooms, not feeds" information architecture with users.
- Decide whether audio rooms are needed after text rooms work.
- Decide notification wiring and real profile image behavior.

## Known limits of this slice

- `community_id` is plain text until a real communities table exists.
- `sender_name` and `sender_avatar_url` are denormalized snapshots so no embedded profile join is needed.
- `activeUserCount` stays `0`; no member-count query was added.
- Only Postgrest `select/insert/delete` is used; Realtime subscriptions are not wired.

## Do not commit these local audit files

- `android/AVEN/README.md`
- `android/AVEN/navigation_audit.txt`
- `android/AVEN/project_structure.txt`
- `android/AVEN/source_audit.txt`
- `chatgpt-report.md`
- `source_audit.txt`

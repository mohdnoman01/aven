# Backend

Supabase provides Auth, PostgreSQL, Realtime and Storage. Local development runs the full stack through the Supabase CLI.

## Local stack

Prerequisites: Docker and a recent Supabase CLI.

```powershell
cd backend
supabase start
supabase db reset
supabase status
```

`supabase db reset` applies migrations and `seed.sql`. The local email inbox is at `http://127.0.0.1:54324`; confirmation and recovery codes are delivered there.

## Auth V1

- Email confirmation is required.
- Signup metadata includes `username` and `display_name`.
- `profiles.username` is unique. `handle_new_user` preserves the requested username, raises `invalid_username` for malformed or missing usernames, and raises `username_taken` on a duplicate.
- `is_username_available(text)` lets the client check a username before signup. It is granted to `anon` and `authenticated`.
- Confirmation and recovery templates use `{{ .Token }}` so the app receives a six-digit OTP instead of a deep link.
- OTP length is 6 and password minimum length is 8.

Relevant files:

- `supabase/config.toml`
- `supabase/migrations/20261114120000_auth_v1_profiles.sql`
- `supabase/templates/confirmation.html`
- `supabase/templates/recovery.html`
- `supabase/seed.sql`

## Client configuration

Copy the API URL and anon key from `supabase status` into `android/AVEN/local.properties`:

```properties
SUPABASE_URL=http://10.0.2.2:54321
SUPABASE_ANON_KEY=<local anon key>
```

Use `10.0.2.2` for the Android emulator. For a physical device, use the host machine's LAN address and keep the device on the same network. Never put a service-role key in the client.

## Security baseline

- Keep `local.properties`, service-role keys, database passwords and production exports out of git.
- Enable and test RLS for every exposed table before any shared or production environment.
- Define local, staging and production environments before connecting a hosted Supabase project.
- Replace local email delivery with a production SMTP provider only after rate limits and abuse controls are reviewed.

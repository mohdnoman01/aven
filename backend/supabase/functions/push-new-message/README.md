# push-new-message — owner setup (do not commit secrets)

Source is committed; deployment is owner-run only. Steps:

1. Create/select a Firebase project with Android app `com.aven.app`.
   Download `google-services.json` and place it at
   `android/AVEN/app/google-services.json` locally (gitignored — never commit).
2. In Firebase Console → Project settings → Service accounts → generate a
   new private key (JSON). Keep it outside the repo.
3. Set function secrets (values live only in Supabase env, never in git):
   - `PUSH_WEBHOOK_SECRET` — a long random string you invent
   - `FCM_SERVICE_ACCOUNT_JSON` — the service-account JSON file content
4. Deploy:

   ```powershell
   supabase --workdir backend functions deploy push-new-message
   ```

5. Create the database webhook: Supabase Dashboard → Database → Webhooks →
   new webhook on `public.messages` INSERT → HTTP POST to
   `https://<PROJECT_REF>.supabase.co/functions/v1/push-new-message`
   with header `x-push-secret: <PUSH_WEBHOOK_SECRET>`.
6. Test with two phones: A sends a DM to B with B locked; B should get a
   notification; tapping it opens the thread. Foreground room stays quiet.

Notes: payloads are ids-only by design (the app fetches text with the
reader's own session). Tokens reported UNREGISTERED by FCM are deleted
by the function.

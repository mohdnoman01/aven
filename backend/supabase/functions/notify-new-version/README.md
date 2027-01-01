# notify-new-version

Tells every registered device that a new AVEN version is out. The GitHub
release workflow calls this function after publishing a version tag; it
sends a data-only FCM message (`kind=app_update`, `tag`) to all tokens in
`push_tokens`. Android shows a system notification; opening the app also
surfaces the Home update popup (Update now / Later) via the in-app check.

## Owner setup (one time)

1. In Firebase Console → Project settings → Service accounts → generate a
   new private key (JSON). Keep it outside the repo. (Same key the
   `push-new-message` function uses.)
2. Set function secrets (values live only in Supabase env, never in git):

   - `RELEASE_NOTIFY_SECRET` — a long random string you invent
   - `FCM_SERVICE_ACCOUNT_JSON` — the service-account JSON file content

3. Deploy:

   ```powershell
   supabase --workdir backend functions deploy notify-new-version
   ```

4. In GitHub → Settings → Secrets and variables → Actions, add the SAME
   value as secret `RELEASE_NOTIFY_SECRET`. The release workflow skips
   this step with a warning when the secret is absent, so releases never
   break because of it.

## Notes

- Payloads carry only the version tag — no private content.
- Dead tokens (UNREGISTERED / INVALID_ARGUMENT) are deleted automatically.
- One broadcast per release by design; never call this per message.

# AVEN Beta 1 (Android)

Limited beta build for trusted testers. This is not production-ready.

## What's included

- Email/password auth + OTP verification/reset
- Profile basics (username/bio)
- Community/discovery/rooms (real Supabase data)
- Friend requests + 1:1 DM
- Chat room media groundwork (photo upload path) + basic thread UI
- In-app feedback form (Settings -> Beta feedback)

## Known limits

- No push notifications; notifications screen is placeholder
- Chat media is partial: no camera capture UI, no GIF/sticker, no video, no view-limit picker
- No real 2-device E2E proof for view-once media enforcement in this build
- No moderation/reporting workflow beyond direct feedback
- No Play Store signing/release pipeline yet (release APK is debug-signed for internal beta only)

## Install

1. Download `AVEN-beta1.apk` from the GitHub Release.
2. Enable install from unknown sources for your browser/files app.
3. Install/update the APK.
4. Sign up/login with a real test account.

## Send feedback (direct to team)

In app: `Profile -> Settings -> Beta feedback -> Send feedback`.
Feedback is stored in Supabase `public.app_feedback` (authenticated insert only). Check it in Supabase Dashboard/Table Editor or SQL:

```sql
select created_at, email, app_version, android_version, device, message
from public.app_feedback
order by created_at desc;
```

## Build (maintainer)

From `android/AVEN`:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleRelease
```

APK output: `android/AVEN/app/build/outputs/apk/release/app-release.apk`

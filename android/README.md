# Android client

Kotlin + Jetpack Compose, with Hilt, Navigation Compose and Supabase-kt.

## Modules

- `app`: application shell, session-aware navigation and placeholder home.
- `core/network`: Supabase client and auth data source.
- `core/data`: repository implementations, mappers and error mapping.
- `core/domain`: models, auth validation, repository contracts and use cases.
- `core/designsystem`: colors, typography and shared components.
- `feature/auth`: login, signup, email verification and password reset screens.

The repo root also contains `backend/` (the Supabase local project); it is not an Android module.

## Local setup

Add the local Supabase values to `local.properties` (git-ignored):

```properties
SUPABASE_URL=http://10.0.2.2:54321
SUPABASE_ANON_KEY=<local anon key>
```

The emulator reaches the host through `10.0.2.2`. A physical device needs the host's LAN address. Only use the anon/publishable key.

Debug builds permit cleartext HTTP for the local stack through `app/src/debug/AndroidManifest.xml`. Release builds do not.

## Auth flow

1. Signup collects username, email and password, then checks username availability.
2. Supabase sends a six-digit confirmation code to the local inbox.
3. The app verifies the code with `verifyEmailOtp`; success creates a session.
4. The app observes `SessionStatus` and gates navigation on `AuthState`. Unconfirmed sessions stay on the verification screen, and a restore failure offers retry without discarding the saved session.
5. Password reset verifies the recovery OTP, updates the password and signs out. A failed update clears the temporary recovery session.
6. Logout clears the local session even when the network call fails.

## Build and test

Use Android Studio's bundled JDK 21. System JDK 26 is not compatible with the current Gradle/AGP setup.

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :core:domain:testDebugUnitTest :core:data:testDebugUnitTest
```

Keep secrets out of the client and enforce access through backend policies.

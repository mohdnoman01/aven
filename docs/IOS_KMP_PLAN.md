# AVEN — iOS / Kotlin Multiplatform Plan

Status: research note (not committed code). Date: 2026-12-16.

## Short answer

**Kotlin is already cross-platform at the language level, but this app is not.**
The current build is Android-only (AGP `com.android.application`, Compose for
Android, minSdk 26). Moving to iOS means rebuilding the project as Kotlin
Multiplatform (KMP): shared business logic + networking in Kotlin, a native
SwiftUI shell on iOS, and the existing Android UI kept as-is.

## What can be reused as-is (already platform-agnostic Kotlin)

- `core/model` — plain data classes (User, Room, Message, Friend, PublicProfile…).
- `core/common` — `Resource` / `AppError` results.
- `core/domain` — repository interfaces and use cases (pure Kotlin + coroutines).
- `core/data` — repository implementations and mappers (pure Kotlin, except
  anything touching Android APIs — currently none major).
- Supabase access patterns: supabase-kt is a Kotlin Multiplatform library;
  the data sources already use only coroutines + kotlinx.serialization.

## What must change for iOS (list)

1. **Build setup:** convert the Gradle root to KMP
   (`org.jetbrains.kotlin.multiplatform` + `com.android.library` /
   Kotlin/Native targets `iosArm64`, `iosSimulatorArm64`). Kotlin 1.9.23
   stays (versions are frozen for Beta 2; revisit only with a plan).
2. **Split source sets:** move shared modules to `commonMain`. Anything
   Android-specific (e.g. `android.graphics.Bitmap` decoding in profile
   avatar handling, `android.media.ExifInterface`) needs an abstraction
   (`expect/actual` or a small interface) with an iOS implementation
   (UIImage/CoreImage).
3. **UI:** Compose Multiplatform can share the Compose UI code across
   Android/iOS, but the current screens use Android-only APIs in places
   (photo picker contracts, `Uri`, window insets). Expect either a CMP
   migration of screens or a native SwiftUI shell calling the shared layer.
   CMP is the smaller diff; SwiftUI is the more native feel.
4. **DI:** Hilt is Android-only. KMP needs Koin (or manual DI). This is the
   single biggest restructuring item — plan for a `di` module swap.
5. **Storage/session:** supabase-kt session storage differs per platform;
   the Android SharedPreferences-backed session must map to iOS keychain.
6. **Images:** Coil 2 is Android-only; Coil 3 is multiplatform. Using Coil 3
   is a dependency change that needs its own review (not part of Beta 2).
7. **App entry points:** iOS app lifecycle, entitlements, signing (Apple
   Developer account required), and App Store review are separate tracks.
8. **Push notifications:** APNs setup is separate from FCM (neither exists
   yet) — plan once, implement per platform.

## Suggested order (Beta 3+)

1. Extract shared logic boundaries first (already true) — keep new features
   free of Android APIs in `core/*` modules.
2. Introduce the KMP skeleton with an empty iOS target that only proves the
   build links (no UI migration yet).
3. Replace Hilt with a multiplatform DI in shared modules.
4. Migrate models → data → domain → network to `commonMain` (tests travel).
5. UI last: either CMP screens or SwiftUI shell over the shared view models.

Nothing above is required for Beta 2. The current Android app remains the
shipping target.

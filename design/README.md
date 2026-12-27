# ReelGuard dual-theme test build
Base: Uppala-mahesh/reelguard commit 0154055. All changes are local; no repository push.

Native Jetpack Compose implementation:
- Settings > Appearance: Tracery (forest and brass rose-window dial) or Nocturne (charcoal silver precision dial).
- Both versions: real daily counts, per-app allowances, history, sessions, streak, permissions, export, reset confirmation, native onboarding.
- Vesper overlay: per-app daily stored count, remaining and threshold art; tap to expand, drag/snaps to edge. Mascot toggle retains numeric counter. The existing gesture detector estimates reel counts from scroll events for supported packages; it does not identify exact video content.
- Cooldown: matching themed Vesper pause screen, Leave feed, persisted cooldown and biometric override.
- Existing Room database name/schema/application package preserved. Original debug signing configuration retained for a test APK; Android will only install over an existing package with a compatible signing certificate. Stop if install reports a signing conflict; uninstalling clears local app data.
- Font licensing: embedded SIL OFL notices in app assets. Vesper original generated SVG source and Android transparent PNGs included.

Build using Android SDK 36, build tools 36.0.0, JDK 21, Gradle 9.3.1:
```sh
base64 -d debug.keystore.base64 > debug.keystore
gradle --no-configuration-cache :app:assembleDebug
```
APK: app/build/outputs/apk/debug/app-debug.apk.
No user credentials, signing passwords other than public debug defaults, or live device data are supplied.
Standalone budget/mood test: design/BudgetCheck.kt with app/src/main/java/com/example/data/GuardAppearance.kt, 12,975 actual Kotlin test cases passed. Full Android compilation/device verification is separate.

## Verified build
Gradle 9.3.1 + Temurin JDK 21.0.13.1 + SDK 36/build-tools 36.0.0
:app:assembleDebug succeeded, 38 tasks (37 executed, 1 up-to-date).
APK: ReelGuard-Dual-Theme-Preview.apk, 21,457,546 bytes
SHA-256: 29fe3b878ca1fe38b6bf91fc077bca60c27a8198b02b248110d7ab09f81de8a0
APK Signature Scheme v2 verified. Certificate SHA-256 8c01d92901dbc0f9368627b0ad87cdd2bc3b51bb34aaebafde1ed9bb4f324f89 matches the repository's earlier debug APK.
Application ID com.aistudio.reelguard.kbyxwr, versionCode 1, min SDK 24, target SDK 35.
Ten transparent mascot PNGs were validated; both theme identifiers and native counter classes were present in the packaged DEX.
No emulator/physical Android testing performed. Existing accessibility detector counts gesture events, not exact video content. Test install/update, theme persistence, permission flow, swipes, app switching, pause, numeric-only mode, and limit cooldown on a real device.

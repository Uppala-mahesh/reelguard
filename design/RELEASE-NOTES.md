## Preview 3 — scroll accuracy and idle battery fix

Restricts count estimates to large video pagers, rejects comment and other panels, backward/horizontal movement and duplicate or navigation-restore events. The accessibility listener remains enabled by Android but the foreground overlay service stops on leaving a target app, pausing, screen-off or interruption; it no longer restarts itself or polls for cooldown expiry. Dashboard permission checks update on resume instead of polling and battery exemption is no longer requested. No new permissions or data schema changes. Because third-party apps' accessibility nodes can change, counting remains an estimate; local ReelGuardScroll logcat emits only UI structures, not user content. Re-test actual forward swipes, comments/back navigation, screen lock and returning to the app. Version code 3, same package IDs and signing.

## Preview 2 — Vesper overlay lifecycle hotfix

Fixes the reported Accessibility service malfunction after opening reels: Compose's window recomposer requires the lifecycle, saved-state and ViewModel owners on the actual WindowManager root. Both overlay windows now register the owners before attachment and dispose their composition with the window lifecycle. Adds an owner-inheritance and disposal regression test. Version code 2, same debug signing certificate and package identities as preview 1; install over the existing preview without uninstalling.

The actual Android device crash was diagnosed from the user's stack trace. The targeted regression tests and signed APK builds are required for this prerelease. Physical-device behavior still needs retesting.

## ReelGuard dual-theme test preview

Native Tracery (forest/brass) and Nocturne (charcoal/silver) interfaces, switchable in **Settings → Appearance**. Matching Vesper with five expressions, daily per-app count and remaining allowance; tap to expand, drag to move, or choose numeric-only mode. Native history, allowances, settings, onboarding and cooldown screens.

**Choose the APK:**
- **ReelGuard-Preview-SideBySide.apk** — recommended for testing. Separate package named ReelGuard Preview; installs alongside the original, uses independent data. Pause the existing app's guard before enabling the preview so two services do not count the same scrolls.
- **ReelGuard-Dual-Theme.apk** — same package as original ReelGuard; only updates an older installation with compatible signing certificate and version. Do not uninstall a previous app to force installation without exporting your data first.

The side-by-side package was successfully installed via ADB; the next device test should verify accessibility and Vesper. Both packages are debug-signed test builds, not production releases. SHA-256 checksums attached. Scroll detection uses the existing on-device accessibility gesture tracker and estimates reel counts; real-device behavior has not been independently validated.

Test theme switching and persistence, permissions, tap/drag the counter, switching between supported apps, progress thresholds, cooldown and numeric-only mode. Report the Android version and exact install message if the side-by-side package also fails.

No repository main-branch changes. No new network permission or analytics.

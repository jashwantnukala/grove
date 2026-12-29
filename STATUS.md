# Status

## Verification

- With a temporary Android SDK Platform 35 under `/tmp`, `./gradlew testReleaseUnitTest assembleDebug` passed: **25 unit tests passed**, and Kotlin, Compose, Java, Hilt, and Room/KSP compilation succeeded.
- GitHub Actions on commit `d0d0874` completed successfully: tests and debug APK build passed, and `grove-debug-apk` was uploaded. Release signing was skipped by design.
- The build produced [app-debug.apk](./app/build/outputs/apk/debug/app-debug.apk). It uses the default debug signing key and is only suitable for testing; it is not the persistent-key release build needed for reliable updates.
- The Room v1→v2 migration SQL was smoke-tested against SQLite, but not through Room/KSP.
- The app has not been installed or exercised on a phone. No release APK signed with a confirmed replacement key has been produced.

## Implemented in source; device behavior not yet verified

- **Step 1:** Accessibility-based app detection and blocking overlay; Usage Access plus overlay fallback; in-app protection status and overlay test. The required one-second detection and 30-minute screen-off checks have not been done on a phone.
- **Step 2:** Countdown, Pomodoro, stopwatch, pause allowance, session history, elapsed-time tracking, reboot-gap exclusion, Today/Stats/Focus UI, and widget data. Finished sessions, events, rewards, and trees use Room v2; completion is designed to be idempotent and retried after a persistence failure. Swipe-away/reboot recovery has not been tested on Android.
- **Step 3:** Four built-in profiles with stable IDs and editable names, block/allow lists, three modes, weekday schedules with direct time entry, payment-app allowance, daily app limits, and usage summaries. Limits and usage have Room storage plus synchronous SharedPreferences service caches; this dual-store path remains unverified on Android.
- **Step 4:** Forest, species, scenery, Leaves, streak/rest-day/freeze rules, and achievements. Pure rule tests pass; Room persistence and Android behavior remain unverified.
- **Step 5:** Screen-time summary/history and a home-screen widget. Neither has been compared with Android's own figures.

## Changes in the latest work

- Made session completion persistence recoverable and idempotent; added Room v2 entities and a v1→v2 migration for session events, app limits, and daily usage.
- Added stable profile IDs and profile renaming, exact schedule-time entry, and direct daily-limit entry/removal.
- Persisted app limits and usage summaries in Room while retaining synchronous service caches; usage-event queries now look back up to 24 hours and clip activity to the requested day start.
- Added session-reward and time-entry rules/tests, and a regression test for clipping usage intervals at the day boundary.
- Added Gradle 8.10.2 wrapper files and changed CI to invoke `./gradlew`.
- Tightened protected-app eligibility and session verification; profile saves run off the UI thread and surface persistence failures.
- Improved fallback protection startup, revoked-overlay handling, overlay sizing, session checkpoint cadence, and sideloaded accessibility guidance.
- Applied Nunito to every Material typography style and bundled the font with its license.
- Updated CI to always test/build a debug APK and build a signed release only when both replacement signing secrets are configured.
- Fixed Compose build errors found during SDK-backed validation, including the unsupported typography constructor; the final build now compiles successfully.

## Not complete / external gates

- **Phone validation:** Target models/Android versions are unknown; broad Android compatibility is a goal, not a verified claim. Accessibility blocking, battery survival, Play Protect behavior, and setup steps vary by device.
- **Build/install:** The repository is connected as `origin/main`. An older pre-safeguard Actions run produced a `grove-apk` artifact, but its signer cannot be verified; do not distribute it. A later run showed signing secrets are configured and was cancelled before release signing. Their provenance cannot be confirmed, so replace the previously shared key before any release. CI now requires manual `signed_release` opt-in for release signing. A local debug build needs Android Studio/SDK Platform 35 and JDK 17.
- **Usage accuracy:** Android retains detailed usage events only briefly. The app cannot recreate unavailable history; daily totals and bonus enforcement need on-device validation.
- **No device claims:** Force stop can stop protection until Grove is reopened; background, screen-off, reboot, and blocker latency have not been confirmed.

## Next

1. Use the debug APK only for initial phone testing; verify Step 1 detection and screen-off durability, then session recovery and usage figures on representative Android 10+ devices.
2. Confirm the pushed debug CI run completes and provides its artifact.
3. Generate a replacement persistent signing key using [README.md](./README.md), configure the new secrets, then manually opt into and verify a signed release workflow.

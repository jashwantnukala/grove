# Status

## Verification

- With a temporary Android SDK Platform 35 under `/tmp`, `./gradlew testReleaseUnitTest assembleDebug` passed: **25 unit tests passed**, and Kotlin, Compose, Java, Hilt, and Room/KSP compilation succeeded.
- GitHub Actions on commit `97f9bce` completed successfully: tests and debug APK build passed, and `grove-debug-apk` was uploaded with the updated icon. Release signing was skipped by design.
- GitHub Actions run [52596590288](https://github.com/jashwantnukala/grove/actions/runs/52596590288) on commit `8fb6bfb` passed `testReleaseUnitTest assembleDebug` with the notification and navigation changes; the `grove-debug-apk` artifact was uploaded. Signed release generation was skipped.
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
- Redesigned the launcher icon as a growing tree inside a focus-timer ring, with a monochrome adaptive-icon layer for Android 13+.
- Updated CI to always test/build a debug APK; signed releases require a manual opt-in and both signing secrets.
- Fixed Compose build errors found during SDK-backed validation, including the unsupported typography constructor; the final build now compiles successfully.
- Added session chronometer notifications, Pomodoro/session completion alerts, protection-stopped alerts, and an optional, configurable daily-goal reminder. Android 13+ notification permission is requested contextually; timer/reminder alarms are inexact and may be delayed in idle modes.
- Changed Back behavior so one press from Today keeps the app open; a second press within two seconds exits. Other pages return to Today first.
- Editor diagnostics report no errors in the changed Kotlin files, and the Android manifest parses. After removing an unsupported notification-builder call found by CI, the latest Actions run passed. The local Gradle wrapper could not start because its cached Gradle distribution was missing a runtime JAR; the default local Android SDK is also unavailable.

## Not complete / external gates

- **Phone validation:** The user identified a Vivo V20 and OnePlus 6T running Android 13 and Android 10 (model/version pairing not confirmed). Neither is attached; accessibility blocking, battery survival, reboot recovery, and setup behavior remain unverified.
- **Build/install:** The repository is connected as `origin/main`. An older pre-safeguard Actions run produced a `grove-apk` artifact, but its signer cannot be verified; do not distribute it. A later run showed signing secrets are configured and was cancelled before release signing. Their provenance cannot be confirmed, so replace the previously shared key before any release. CI now requires manual `signed_release` opt-in for release signing. A local debug build needs Android Studio/SDK Platform 35 and JDK 17.
- **Usage accuracy:** Android retains detailed usage events only briefly. The app cannot recreate unavailable history; daily totals and bonus enforcement need on-device validation.
- **No device claims:** Force stop can stop protection until Grove is reopened; background, screen-off, reboot, and blocker latency have not been confirmed.

## Next

1. Install the latest `grove-debug-apk` for initial phone testing on the Vivo V20 and OnePlus 6T.
2. Verify Step 1 detection and screen-off durability, then session recovery and usage figures on both phones.
3. Generate a replacement persistent signing key using [README.md](./README.md), configure the new secrets, then manually opt into and verify a signed release workflow.

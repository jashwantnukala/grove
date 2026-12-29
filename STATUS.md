# Status

## Verification

- Pure Kotlin rules and unit tests were compiled directly with Kotlin 2.0.21/JUnit 4.13.2: **22 tests passed**.
- With a temporary Android SDK Platform 35 under `/tmp`, `./gradlew testReleaseUnitTest assembleDebug` passed: all 22 Gradle unit tests passed, and Kotlin, Compose, Java, Hilt, and Room/KSP compilation succeeded.
- The build produced [app-debug.apk](./app/build/outputs/apk/debug/app-debug.apk). It uses the default debug signing key and is only suitable for testing; it is not the persistent-key release build needed for reliable updates.
- The Room v1→v2 migration SQL was smoke-tested against SQLite, but not through Room/KSP.
- The app has not been installed or exercised on a phone. No persistent-key signed release APK has been produced.

## Implemented in source; device behavior not yet verified

- **Step 1:** Accessibility-based app detection and blocking overlay; Usage Access plus overlay fallback; in-app protection status and overlay test. The required one-second detection and 30-minute screen-off checks have not been done on a phone.
- **Step 2:** Countdown, Pomodoro, stopwatch, pause allowance, session history, elapsed-time tracking, reboot-gap exclusion, Today/Stats/Focus UI, and widget data. Finished sessions, events, rewards, and trees use Room v2; completion is designed to be idempotent and retried after a persistence failure. Swipe-away/reboot recovery has not been tested on Android.
- **Step 3:** Four built-in profiles with stable IDs and editable names, block/allow lists, three modes, weekday schedules with direct time entry, payment-app allowance, daily app limits, and usage summaries. Limits and usage have Room storage plus synchronous SharedPreferences service caches; this dual-store path remains unverified on Android.
- **Step 4:** Forest, species, scenery, Leaves, streak/rest-day/freeze rules, and achievements. Pure rule tests pass; Room persistence and Android behavior remain unverified.
- **Step 6:** Screen-time summary/history and a home-screen widget. Neither has been compared with Android's own figures.

## Changes in the latest work

- Made session completion persistence recoverable and idempotent; added Room v2 entities and a v1→v2 migration for session events, app limits, and daily usage.
- Added stable profile IDs and profile renaming, exact schedule-time entry, and direct daily-limit entry/removal.
- Persisted app limits and usage summaries in Room while retaining synchronous service caches; usage-event queries now look back up to 24 hours and clip activity to the requested day start.
- Added session-reward and time-entry rules/tests, and a regression test for clipping usage intervals at the day boundary.
- Added Gradle 8.10.2 wrapper files and changed CI to invoke `./gradlew`.
- Fixed two Compose build errors discovered by the first SDK-backed build: moved the schedule dialog out of the `LazyColumn` DSL and named the floating-action-button callback argument.

## Not complete / external gates

- **Step 5 (Friends):** Skipped for now at the user's request; no friends UI or backend exists.
- **Phone validation:** Target models/Android versions are unknown; broad Android compatibility is a goal, not a verified claim. Accessibility blocking, battery survival, Play Protect behavior, and setup steps vary by device.
- **Build/install:** No GitHub repository or persistent signing key is set up yet. For CI, create a private repository and configure `KEYSTORE_BASE64` and `KEY_PASSWORD` as described in [README.md](./README.md). A local debug build needs Android Studio/SDK Platform 35 and JDK 17.
- **Usage accuracy:** Android retains detailed usage events only briefly. The app cannot recreate unavailable history; daily totals and bonus enforcement need on-device validation.
- **No device claims:** Force stop can stop protection until Grove is reopened; background, screen-off, reboot, and blocker latency have not been confirmed.

## Next

1. Use the debug APK only for initial phone testing; verify Step 1 detection and screen-off durability, then session recovery and usage figures on representative Android 10+ devices.
2. Set up the private GitHub repository and persistent signing key using [README.md](./README.md), then run the signed release workflow.
3. Keep Friends out of the interface until the user chooses to resume that step.

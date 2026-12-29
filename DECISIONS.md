# Decisions

- Offline-first; Friends is deferred at the user's request.
- Blocking uses accessibility events with a `TYPE_ACCESSIBILITY_OVERLAY` and a UsageStats/overlay fallback. Grove does not set `isAccessibilityTool`.
- Hilt, Room, DataStore, Coroutines, and Flow are used. Profiles, finished sessions, session events, leaves, trees, app limits, and daily usage have Room persistence. Active-session state and synchronous service caches remain in SharedPreferences; goals/welcome use DataStore.
- Room schema version is 2. Version 1→2 migration preserves profile rows while adding stable profile IDs/names and the session-event, app-limit, and daily-usage tables. Any future schema change needs a migration.
- Session completion snapshots pending results before persistence. A Room transaction and unique session-event key make completion/reward writes idempotent; failed saves are surfaced for retry.
- Timing uses elapsed realtime plus boot count. After reboot, a session resumes from the last saved total; unsaved time is lost, never invented.
- Leaves are stored in an append-only Room ledger; trees are stored in Room. Finished sessions are not deleted.
- Pause keeps blocking on; Pomodoro breaks lift it. Pauses total at most five minutes and are unavailable in Locked mode.
- Firm passes last five minutes; early exit waits 60 seconds. Locked mode has no passes and uses an emergency exit for the current window.
- Profiles retain stable IDs when display names change. Schedule times and app-limit minutes are entered directly.
- Daily-limit enforcement and usage-summary lookup use SharedPreferences as synchronous service caches with Room persistence; consistency across process failure still needs device validation.
- Advanced Protection status is read reflectively. If it cannot be read, the UI reports unknown rather than off.
- Exclusions include Grove, the default dialler, Settings, launcher, keyboards, and qualifying accessibility tools.
- A used-up daily limit behaves as Firm (passes only) until the 4:00 a.m. day boundary. Detection may lag by about 15 seconds in the fallback path.
- Streak weeks start Monday; rest days apply automatically before freezes. Species costs are 0/300/1000/2500 Leaves.
- Limit bonuses require usage not to exceed the configured limit; there is no one-minute grace. Firm early-exit waits also apply to stopwatch and Pomodoro sessions.
- Release signing uses one PKCS12 key, alias `grove`, held outside the repository in GitHub secrets. CI requires `KEYSTORE_BASE64` and `KEY_PASSWORD`; no signing key is included.
- The Gradle 8.10.2 wrapper is the project build entry point. SDK-backed `testReleaseUnitTest assembleDebug` passes (22 tests); release signing and device behavior remain unverified.

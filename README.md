<div align="center">

# 🌱 Grove

### Make time for what matters. Grow a forest while you do.

**A private, offline-first focus timer and app blocker for Android.**

[![Build Grove APK](https://github.com/jashwantnukala/grove/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/jashwantnukala/grove/actions/workflows/build.yml)
· Android 10+ · Kotlin · Jetpack Compose

</div>

Grove brings focus sessions, app blocking, screen-time limits, and a growing digital forest together. Start one session and Grove uses that same session to run the timer, apply protection, record focus, and calculate rewards.

Grove is a personal project, not a commercial product. It is designed to work offline and keep personal usage data on the phone.

> **Project status:** The latest published notification/navigation build passed [GitHub Actions](https://github.com/jashwantnukala/grove/actions/runs/52596590288). This checkout also contains local, unpushed phone-integration changes that have **not** yet been built. Real-device behavior has not been validated, and Grove cannot guarantee that Android or a phone manufacturer will keep its protection service running. See [STATUS.md](./STATUS.md) before relying on it.

## Contents

- [What Grove does](#what-grove-does)
- [Focus, forest, and rewards](#focus-forest-and-rewards)
- [Blocking and protection](#blocking-and-protection)
- [Privacy and permissions](#privacy-and-permissions)
- [Download and install](#download-and-install)
- [Build and test](#build-and-test)
- [Create a signed release](#create-a-signed-release)
- [Technology and project layout](#technology-and-project-layout)
- [Known limitations](#known-limitations)

## What Grove does

- **Focus sessions:** countdown, Pomodoro, or stopwatch, with an optional subject.
- **App blocking:** scheduled profiles, daily limits, and three levels of strictness.
- **Forest:** completed focus can earn Leaves and grow trees; streaks and achievements encourage consistency without random rewards.
- **Screen time:** daily and weekly summaries based on Android Usage Access.
- **Notifications:** an ongoing session timer, session and Pomodoro updates, protection status alerts, and an optional daily-goal reminder.
- **Phone integrations:** a focus widget, launcher shortcuts, a Quick Settings quick-start/pause tile, and pause/resume controls in the ongoing session notification.
- **Calm interface:** Today, Forest, Stats, and You tabs, with Nunito typography and light and dark themes.

There are no accounts, ads, chat, analytics, crash-reporting SDKs, or cloud sync in the app. Core features are intended to work offline.

### Quick access from Android

- Add the **Grove** widget from your launcher's widget picker. It shows today's goal progress and streak, reflects the current session, and opens the session setup or active session.
- Long-press the Grove launcher icon for **Focus** and **Forest** shortcuts.
- Add the **Grove focus** tile from Quick Settings' edit screen. When idle, one tap starts a countdown using your last-used profile and duration (25 minutes and Study by default); during an eligible session, it pauses or resumes. Locked sessions cannot be paused from the tile.
- The ongoing session notification offers **Pause** and **Resume** when the session's selected mode allows pausing and pause time remains. Locked sessions do not show a pause action.

The widget and launcher shortcuts open Grove's normal screens. The tile's direct quick-start is an explicit user action; if first-run setup or the contextual notification explanation is still needed, it opens Grove instead. It never bypasses the app's session or Locked-mode pause rules.

## Focus, forest, and rewards

### Sessions

- **Countdown** for a chosen focus period.
- **Pomodoro:** 25 minutes of focus, short breaks, and a 15-minute break after four focus rounds.
- **Stopwatch** for open-ended focus.
- Optional subject labels and a five-minute total pause allowance. Pausing is unavailable in Locked mode.
- Session history, daily goal progress, and focus statistics.
- Active session state is checkpointed. After a reboot, Grove resumes from saved time and excludes the unknown downtime rather than inventing focus minutes.

The default daily focus goal is 60 minutes. A changed goal applies from the next day, so today's target cannot be rewritten retroactively. Grove's day boundary is 4:00 a.m. local time.

### Forest and Leaves

- A completed session of at least 10 minutes earns one Leaf per focus minute, up to a daily cap of 480 Leaves.
- Short sessions still contribute to the daily focus goal but do not earn Leaves or grow a tree.
- Abandoned sessions contribute their recorded minutes to statistics and the goal, earn no session reward, and leave a wilted sapling.
- Leaves unlock tree species and scenery. Trees and earned Leaves are stored locally.
- Streaks use the user's focus goal, allow up to two rest days per week, and can earn a limited number of streak freezes.
- Keeping eligible app limits with protection confirmed all day can earn a 20-Leaf daily bonus.

The detailed reward and streak rules live in the pure Kotlin rules engine under `app/src/main/java/app/grove/rules/`.

## Blocking and protection

Grove includes four editable profiles: **Study**, **Work**, **Sleep**, and **Digital Detox**. Each profile can use a blocklist or allowlist, a strictness mode, and a weekday schedule. Overlapping profiles combine, using the strictest active mode. In allowlist mode, recognized payment apps are kept available.

| Mode | What happens when you open a blocked app |
| --- | --- |
| **Gentle** | Pause, choose a reason, then take a 5-, 10-, or 15-minute pass. |
| **Firm** | A 60-second wait before ending early; up to three timed passes per day. |
| **Locked** | No passes. Emergency exit becomes available after two minutes and exits only the current window. |

Daily app limits also apply outside focus sessions. When a limit is reached, Grove applies Firm behavior until the 4:00 a.m. local day boundary.

### How protection works

1. **Accessibility service:** detects the foreground app and displays Grove's block screen. Grove does not declare itself an accessibility tool.
2. **Backup blocker:** Usage Access plus permission to display over other apps lets Grove detect the foreground app more slowly when accessibility blocking is unavailable.
3. **Protection status:** Grove shows whether blocking is connected and provides a test overlay. It does not promise protection when Android has not confirmed it.

Grove does not block emergency calling, Settings, the launcher, keyboards, Grove itself, or uninstalling the app. Locked mode can still be switched off from Android Settings; it is not a device lock.

## Privacy and permissions

Grove does not request the Android Internet permission. Sessions, profiles, screen-time summaries, limits, and rewards are stored locally; Android app backup is disabled. Uninstalling Grove can therefore remove its local data.

Permissions are requested when a feature needs them:

| Permission or setting | Used for |
| --- | --- |
| **Accessibility** | Detecting the foreground app for fast blocking. Grove uses this service for app protection, not as an accessibility tool. |
| **Usage Access** | Backup app detection, screen-time summaries, and daily limits. |
| **Display over other apps** | Showing the backup block screen. |
| **Notifications** | Session/protection alerts and the optional daily reminder. Android 13+ asks contextually; reminders are off by default. |
| **Battery/background settings** | Helping some manufacturers keep Grove available in the background. This is device-specific and cannot be guaranteed. |

Android may delay notification alarms while the phone is idle. Force-stopping Grove stops its services and alarms until the app is opened again. On Android 17, Advanced Protection may prevent accessibility blocking for apps that are not accessibility tools. Some sideloaded installs also require **App info → Allow restricted settings** before accessibility can be enabled.

## Download and install

### Get a test APK

1. Open [Actions → Build Grove APK](https://github.com/jashwantnukala/grove/actions/workflows/build.yml).
2. Select the latest successful run on `main`.
3. Under **Artifacts**, download `grove-debug-apk` and extract `app-debug.apk`.

This is a **debug build for testing**, not a release APK. CI debug signing is not intended to provide a stable update key. Do not rely on it to update an existing installation while preserving data.

### Install and enable protection

1. Transfer the APK to the Android phone, open it, and approve installation from that source if Android asks.
2. Open Grove. You can continue straight to the focus timer; blocking is optional.
3. To enable blocking, choose **Review and set up blocking**, read and accept Grove's in-app disclosure, then enable Grove in Android's Accessibility settings.
4. Return to Grove and choose apps in a blocking profile. Use **You → Test blocking** to check that the overlay appears.
5. The optional backup blocker and screen-time features need Usage Access; the backup blocker also needs **Display over other apps**. Grove explains these separate Android settings before you enable the backup.
6. Notification access is requested when you start a session if it is not already allowed. You can start without notifications; the daily reminder is off by default.
7. If your phone stops Grove in the background, use the manufacturer-specific battery guidance under **You**.
8. For faster access, add the Grove home-screen widget, add the Grove focus tile in Quick Settings, or long-press Grove's launcher icon for shortcuts.

Sideloading and accessibility behavior varies by Android release and manufacturer. Do not disable Play Protect globally or bypass a protection warning. If Android refuses the install, stop and verify the APK source instead.

## Build and test

### Requirements

- JDK 17
- Android SDK Platform 35
- The included Gradle wrapper (Gradle 8.10.2)

Build and run the JVM unit tests:

```sh
./gradlew testReleaseUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Unit tests cover the pure rules engine; they do not replace testing on a real phone.

GitHub Actions runs this command on pushes to `main` and uploads the `grove-debug-apk` artifact. Signed release builds are a separate, manual opt-in; see [Create a signed release](#create-a-signed-release).

## Create a signed release

> **Signing-key warning:** A keystore and password previously shared in chat must be treated as compromised. Do not reuse them. Generate a replacement key before producing a release. Never commit a keystore, password, or base64 keystore value to this repository.

1. On a trusted computer with Java `keytool`, create a PKCS12 key **outside the repository**:

   ```sh
   keytool -genkeypair -v -storetype PKCS12 \
     -keystore "$HOME/grove-signing-v2.p12" \
     -alias grove -keyalg RSA -keysize 2048 -validity 10000
   ```

   Keep a secure backup. Use one strong password for the store and key; losing the key means future APKs cannot update installations signed with it.

2. In GitHub, open **Settings → Secrets and variables → Actions → New repository secret** and add:
   - `KEYSTORE_BASE64`: the one-line base64 encoding of the new PKCS12 file. On macOS:

     ```sh
     base64 < "$HOME/grove-signing-v2.p12" | tr -d '\n' | pbcopy
     ```

   - `KEY_PASSWORD`: the password for the new keystore and key.

3. Verify that both secrets use the replacement key. Then open [Actions → Build Grove APK](https://github.com/jashwantnukala/grove/actions/workflows/build.yml), choose **Run workflow**, and enable `signed_release`.

4. Download the `grove-release-apk` artifact and extract `app-release.apk`. Keep using the **same replacement key** for every release update.

The workflow always builds and uploads a debug APK. It only builds a release APK after the manual opt-in and validates the configured keystore and alias. A signed release has not yet been produced or device-tested.

## Technology and project layout

| Area | Implementation |
| --- | --- |
| Language and UI | Kotlin, Jetpack Compose, Material 3 |
| Async and dependency injection | Coroutines, Flow, Hilt |
| Persistence | Room, DataStore, SharedPreferences |
| Android | Minimum API 29 (Android 10); compile/target SDK 35 |
| Tests | JUnit 4 tests for session, blocking-window, usage, reward, and forest rules |

```text
app/src/main/java/app/grove/        Android app, UI, blocking, and data
app/src/main/java/app/grove/rules/  Platform-independent rules engine
app/src/test/java/app/grove/        JVM unit tests
app/src/main/res/                   Launcher icon, blocker service, and widget resources
.github/workflows/build.yml         Test, debug APK, and opt-in release workflow
STATUS.md                           Verification, progress, and remaining device checks
DECISIONS.md                        Architecture and product-rule decisions
```

Room stores profiles, finished sessions and events, Leaves, trees, app limits, and daily usage summaries. Active-session checkpoints and synchronous service caches use SharedPreferences; the daily goal and welcome state use DataStore. Schema changes require a Room migration.

## Known limitations

- The app has not yet been exercised on the Vivo V20 or OnePlus 6T identified for testing. Accessibility reliability, blocker latency, reboot recovery, and screen-off behavior remain unverified.
- Android and manufacturer battery policies can stop background services. Force stop always requires reopening Grove before protection resumes.
- Usage access provides limited historical event detail. Grove stores summaries and does not invent unavailable history; screen-time totals still need comparison against Android's own figures.
- Timer and daily-reminder alarms are inexact and may be delayed by Doze or manufacturer power management.
- The latest verified build is a debug APK. A production-style signed release requires a newly generated, safely backed-up signing key.

For the current verification record and next device checks, see [STATUS.md](./STATUS.md). For implementation choices, see [DECISIONS.md](./DECISIONS.md).

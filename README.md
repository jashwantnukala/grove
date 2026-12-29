# Grove

Grove is an offline-first Android focus and app-blocking app (Android 10+, API 29+). The Android unit tests and debug build pass, but the app has not been installed or tested on a phone, and no persistent-key release has been produced; see [STATUS.md](./STATUS.md) for verification details.

## Build a signed APK with GitHub Actions

The workflow in `.github/workflows/build.yml` runs the unit tests and always uploads a debug APK. A signed release is an explicit manual opt-in and requires both repository signing secrets. Never commit the key or its password.

The keystore and password previously pasted in chat must be treated as compromised. Do not reuse them; generate a replacement before the first release.

The project includes the Gradle wrapper, so CI and local builds use the same Gradle version. To build locally, install Android Studio with Android SDK Platform 35 and use JDK 17, then run `./gradlew testReleaseUnitTest assembleDebug` from the project folder. The signed release workflow remains the recommended way to produce an updateable APK.

1. Create a private GitHub repository and upload this project, including `.github/workflows/build.yml`.
2. On a trusted computer with Java `keytool`, create the key outside the project directory:

   ```sh
   keytool -genkeypair -v -storetype PKCS12 -keystore "$HOME/grove-signing-v2.p12" \
     -alias grove -keyalg RSA -keysize 2048 -validity 10000
   ```

   Keep a secure backup of this file. Use one password for the store and key (press Enter at the key-password prompt to reuse the store password). Losing the key means future APKs cannot update installations signed with it.
3. In the repository, open **Settings → Secrets and variables → Actions → New repository secret**. Add:
   - `KEYSTORE_BASE64`: the one-line base64 encoding of `grove-signing-v2.p12` (on macOS, `base64 < "$HOME/grove-signing-v2.p12" | tr -d '\n' | pbcopy`, then paste into GitHub).
   - `KEY_PASSWORD`: the password used for the PKCS12 store and key.
4. Push a change or open **Actions → Build Grove APK → Run workflow**. Every successful run uploads `grove-debug-apk` for testing. Only after confirming the replacement key is configured, manually run the workflow with `signed_release` enabled to also build and upload `grove-release-apk`; download and unzip it to get the updateable `app-release.apk`.

The workflow deliberately fails if signing secrets are missing. Never put the signing key, its password, or a service-role key in the repository.

## Install and enable blocking

Only install an APK produced by a workflow you trust. Transfer it to the phone, open it, and approve installation from that source if Android asks. The exact Settings labels vary by manufacturer.

1. Open Grove and read the accessibility disclosure.
2. Tap **Turn on protection** and enable Grove under Accessibility / Installed apps. Some sideloaded installs require **App info → menu → Allow restricted settings** first.
3. Select apps in a Grove blocking profile. Use **You → Test blocking** to check that Grove can show its overlay.
4. Usage access and “display over other apps” are needed only for the slower backup blocker and screen-time/daily-limit features.

Do not disable Play Protect globally. Sideloaded accessibility apps may be warned about or blocked; only continue if Android offers an install option and you have verified that the APK came from your own successful workflow. If the device refuses installation, stop rather than trying to bypass its protection. Play Protect and accessibility behavior differ across Android versions and manufacturers.

Force-stopping Grove stops protection until Grove is opened again. Device-specific background and screen-off reliability has not been tested.

## Notifications and navigation

Grove can show an ongoing focus timer, Pomodoro phase/session completion alerts, and a protection-stopped alert. On Android 13+, the Start screen offers notification permission before a session, and enabling the daily reminder requests it if needed; it is not requested on first launch. The optional daily-goal reminder is off by default and can be timed under **You**. Android may delay timer and reminder alarms while the phone is idle.

From a page other than Today, Back returns to Today. On Today, press Back twice within two seconds to exit; a single press keeps Grove open.

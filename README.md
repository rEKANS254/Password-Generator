# rEKANS Password Generator

A small Android application that generates random passwords locally on the device.
The whole interface is built in Kotlin in `MainActivity.kt`; there are no XML layout files.

## Features

Verified from `app/src/main/kotlin/com/rekans/passwordgenerator/MainActivity.kt`:

- Launch splash screen followed by a welcome screen with a **GET STARTED** button.
- Password length selector using a `SeekBar`. The value shown is `progress + 4`, so the
  available range is **4 to 128 characters**. The initial display is 16.
- Four optional character groups:
  - Uppercase letters `A–Z`
  - Lowercase letters `a–z`
  - Numbers `0–9`
  - Symbols `!@#$%^&*()-_=+[]{}?`
- All groups start unchecked. At least one group must be selected; otherwise the app
  shows a toast reading "Select at least one character type".
- Generation uses `java.security.SecureRandom`. When a group is selected, at least one
  character from that group is added, the remaining characters are filled from the
  combined pool, and the result is shuffled.
- A strength checker scores the generated password from its length and character-pool
  size (bits of entropy), then shows **Weak / Medium / Strong** with a matching colour,
  a progress bar and a dynamic badge. Passwords that use only one character group are
  never rated **Strong**.
- **Exclude similar characters** removes `O 0 I l 1` from the generated pools.
- **Check a password** screen scores a password the user types: it estimates the
  alphabet size, computes bits of entropy, downgrades repeated or digit-padded input,
  and shows **Very weak / Weak / Fair / Good / Strong** together with a 4-segment
  meter, estimated crack time at 10 billion guesses per second, and a "what to
  improve" checklist. Nothing is saved, logged or sent.
- **Show / Hide** masks or reveals the password with bullet characters.
- **Copy** places the password on the Android clipboard and confirms with a toast.
- Overflow menu with **About**, **Developer**, **Contact developer** and **Privacy** entries.
- Dark interface with a red accent, implemented programmatically.

The manifest declares no `INTERNET`, storage or location permissions, and sets
`android:allowBackup="false"`. `app/build.gradle` declares `androidx.biometric:biometric`,
but the current `MainActivity.kt` does not call any biometric API; this README does not
claim a biometric lock.

## Requirements

- Android device or emulator running **API 23 (Android 6.0) or newer**.
- Android SDK platform **36** and matching build tools (`compileSdk 36`, `targetSdk 36`).
- A JDK compatible with Android Gradle Plugin **9.0.0** (JDK 17 or newer).
- Gradle **9.x** installed locally, or Android Studio. This repository does not include a
  Gradle wrapper.

`gradle.properties` contains a Termux-specific line:

```properties
android.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2
```

On a normal desktop Android Studio installation, remove that line or replace the path with
your own `aapt2` binary before building.

## Installation

```sh
git clone https://github.com/rEKANS254/Password-Generator.git
cd Password-Generator
gradle assembleDebug
```

Alternatively, open the repository folder in Android Studio and let it sync the Gradle
project, then run the `app` configuration on a device.

The debug APK is produced at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Usage

1. Install and open the app.
2. Wait for the splash screen, then tap **GET STARTED**.
3. Move the length slider to choose a length between 4 and 128 characters.
4. Tick one or more character groups.
5. Tap **GENERATE PASSWORD**.
6. Use **Show / Hide** to check the result, then tap **Copy** to copy it to the clipboard.

Example of the output format (illustrative only — real output is random):

```text
Length: 16
Groups: uppercase, lowercase, numbers, symbols
Example: aT7#kQ2!pL9@rX4z
```

## Security and privacy

- Passwords are generated **on the device** with `SecureRandom`; no network permission is
  requested and no generated password is sent anywhere by this app.
- The password is kept in the activity's in-memory `password` field and copied as plain
  text through `ClipboardManager`. Other apps with clipboard access may be able to read it,
  so clear the clipboard after use on shared devices.
- App backups are disabled in the manifest (`android:allowBackup="false"`).
- No account, sync service, analytics SDK or ad SDK is declared in the source or build files.
- There is no password vault, history or restore feature. Generated passwords are not saved.

`update_rekans.py` is a local maintenance helper used during development. It expects a
separate `MainActivity-working.java` backup file that is not tracked in this repository;
it is not needed to build or use the app.

## Project structure

```text
Password-Generator/
├── .gitignore
├── README.md
├── build.gradle              # Root Gradle build; AGP 9.0.0 declared, not applied
├── gradle.properties         # Includes the Termux aapt2 override
├── settings.gradle           # Repositories, root project name, :app module
├── update_rekans.py          # Local source-update helper (not needed for builds)
└── app/
    ├── build.gradle          # App + Kotlin plugins, SDK levels, app id
    └── src/main/
        ├── AndroidManifest.xml
        ├── kotlin/com/rekans/passwordgenerator/MainActivity.kt
        └── res/drawable-nodpi/
            ├── ic_launcher.png
            └── password_generator_logo.png
```

## License

This repository does not currently contain a `LICENSE` file. No license terms are claimed
here; contact the author before reusing the code.

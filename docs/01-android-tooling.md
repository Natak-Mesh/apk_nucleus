# Step 1 — Android tooling on the build laptop

Status: **done** (2026-12-06).

Host: Ubuntu 24.04 (x86_64), OpenJDK 21 (already installed, used for builds).

The SDK lives **outside this repo** at `~/Android/Sdk` (standard location, too
large for git). This file is the record of how to recreate it.

## Installed

| Component | Version | Used for |
|---|---|---|
| `platform-tools` (`adb`, `fastboot`) | 37.0.3 | Flashing LineageOS (step 2), installing the APK |
| `platforms/android-37.0` | API 37 (Android 17) | Compiling the app; matches LineageOS 24.0 on the Pixel 4 XL |
| `build-tools/37.0.0` | 37.0.0 | Building the APK |
| `cmdline-tools/latest` | Android CLI 1.1.17123800 | Provides `android` (and deprecated `sdkmanager`) |
| udev rules (`android-sdk-platform-tools-common`) | 28.0.2+9 (Ubuntu) | USB access to the phone without root |

Not installed on purpose:

- **Android Studio** — builds run from the terminal.
- **Ubuntu's `adb` package** — older than Google's; would shadow the SDK copy.
- **Standalone Gradle** — the app project will ship its own Gradle wrapper.
- **`android init`** — only installs AI-agent "skills"/instruction files; not
  needed for flashing or building.

## Commands to reproduce

### 1. USB rules (only step needing sudo)

Installs `/usr/lib/udev/rules.d/51-android.rules` (includes Google `18d1`).
The user must be in the `plugdev` group (`natak` already is).

```bash
sudo apt update
sudo apt install -y android-sdk-platform-tools-common
sudo udevadm control --reload-rules && sudo udevadm trigger
```

### 2. Command-line tools

```bash
mkdir -p ~/Android/Sdk/cmdline-tools
cd /tmp
wget https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip
unzip -q commandlinetools-linux-17093898_latest.zip -d /tmp/clt
mv /tmp/clt/cmdline-tools ~/Android/Sdk/cmdline-tools/latest
rm -rf /tmp/clt /tmp/commandlinetools-linux-17093898_latest.zip
```

### 3. PATH (`~/.bashrc`)

```bash
# Android SDK (apk_nucleus)
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
```

### 4. Disable Android CLI metrics

The Android CLI collects usage metrics by default. Flags in `~/.androidrc`
are applied to every `android` invocation, so this turns it off permanently:

```bash
echo '--no-metrics' > ~/.androidrc
```

### 5. SDK packages

`sdkmanager` is deprecated; it now forwards to the Android CLI. Use
`android sdk` directly (package names use `/` instead of `;`). Licence
acceptance is handled by the CLI — `sdkmanager --licenses` is no longer needed.

```bash
android sdk install platform-tools platforms/android-37.0 build-tools/37.0.0
```

Equivalent deprecated form (what was originally run):

```bash
sdkmanager "platform-tools" "platforms;android-37.0" "build-tools;37.0.0"
```

## Verify

```bash
which adb fastboot android   # all under ~/Android/Sdk/...
adb version                  # Version 37.0.3-...
fastboot --version           # fastboot version 37.0.3-...
android info                 # sdk: /home/natak/Android/Sdk
android sdk list             # shows the four packages above
java -version                # 21.x
```

Output on 2026-12-06:

```
Installed packages:
  build-tools/37.0.0      37.0.0             Android SDK Build-Tools 37
  cmdline-tools/latest    unknown -> 24.0.0  Android SDK Command-line Tools (latest)
  platform-tools          37.0.3             Android SDK Platform-Tools
  platforms/android-37.0  2.0.0              Android SDK Platform 37.0
```

## Notes

- `cmdline-tools/latest` shows an available update (`-> 24.0.0`). Not
  required; update later with `android sdk update` if wanted.
- Phone detection (`adb devices` / `fastboot devices`) is checked at the
  start of step 2 once the Pixel 4 XL is connected.

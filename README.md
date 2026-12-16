# Codex Reserve

Two independent local widgets in one project: the Android app in `app/`
and the Plasma 6 desktop and optional lock-screen packages in `kubuntu/`.
Each uses its own signed-in Codex data. The two devices do not talk to each
other, and there is no shared account proxy.

Both rings have a fixed green-to-amber-to-red colour scale. The filled arc
starts at twelve o’clock. If there are banked resets, the centre reads
`+N` and the clockwise arc alone shows the current usage. It does not
use the Codex reset schedule as a count or spend a reset automatically.
An unavailable reset count does not produce an invented balance.

- **Kubuntu:** see [installation and lock-screen setup](kubuntu/KUBUNTU.md).
  Use `kubuntu/package.sh` to produce the bundled installer ZIP.
- **Android:** use Java 17 and Android SDK 36. Existing installations need
  the same signing key for an in-place APK update. See the app notes below.

## Rebuild or reinstall

- **Kubuntu Plasma 6:** install the `zip` and `unzip` utilities if needed, then run `bash kubuntu/package.sh` from this checkout. Unpack `release-artifacts/Codex-Reserve-Kubuntu.zip` and run `./install.sh` as your normal user. Enable the lock-screen wallpaper in Screen Locking → Appearance if wanted. The current Kubuntu build is **1.0.4** and includes the borderless widget backdrop and the photo-picker fix.
- **Android:** on Linux, install JDK 17 and Android SDK 36, configure the SDK, then run `./gradlew testDebugUnitTest assembleDebug`. For an update over an existing signed release, use its original Android signing key from a separate secure backup. This repo contains no signing key or account data.

[Back to Wallaby Suite](https://bluesilent9.github.io/wallaby-suite/)

## Android app

An unofficial Android companion for tracking OpenAI Codex usage limits.

## Features

- remaining percentage for the primary Codex usage limit;
- date and local time of the next reset;
- GPT-5.3-Codex-Spark daily and weekly windows, always shown as remaining percentage;
- available banked reset count and a confirmed manual reset action;
- Quick Settings tile with tap-to-refresh;
- compact 2×2 Home screen widget with Codex/Spark usage, reset count, manual reset, and tap-to-refresh;
- periodic background monitoring and a persistent usage notification that resume after a device restart;
- readable remaining percentage in the notification, Quick Settings tile, and Home screen widget;
- Android 16+ status-bar percentage chip after enabling promoted notifications in the app;
- automatic refresh when the app opens, the phone unlocks, or connectivity returns;
- notifications when the remaining limit changes;
- fixed 15-minute background checks and 1% change notifications;
- native light and dark themes that follow the device setting;
- secure ChatGPT device login without an API key or copied browser cookies.

Defaults: check every 15 minutes and notify on a `±1%` change.

## Sign-in and security

The app uses the Codex device-authorization flow and retrieves data from the
same ChatGPT endpoint used by Codex CLI:

`GET https://chatgpt.com/backend-api/wham/usage`

Banked resets use the Codex reset-credit endpoint after an explicit confirmation.
Each request ID is persisted before sending so an uncertain network result can be
retried without spending a second reset.

OAuth tokens are encrypted locally with a key stored in Android Keystore.
Application backup is disabled. Browser cookies and OpenAI API keys are not used.

This endpoint is part of an internal ChatGPT/Codex contract and may change.
This app is not an official OpenAI product.

## Build

Requirements: JDK 17+ and Android SDK 36.

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
.\gradlew.bat test assembleDebug
```

Release signing configuration is read only from environment variables:

- `CODEX_USAGE_KEYSTORE_PATH`
- `CODEX_USAGE_KEYSTORE_PASSWORD`
- `CODEX_USAGE_KEY_ALIAS`
- `CODEX_USAGE_KEY_PASSWORD`

GitHub Actions uses the corresponding repository secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

## Android limitations

Android may delay periodic background checks to save battery. On Android 16+, use
the `Enable % in status bar` button once to allow the readable percentage chip.
The device manufacturer may also force-stop the app or restrict network access.
The Quick Settings tile, Home screen widget refresh button, and the `Refresh now`
button always perform a manual check. Change notifications show the actual
difference between two successful checks.

## License

MIT

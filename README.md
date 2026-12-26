# Flowbar

A small Android app that keeps your live internet speed in the status bar.

<p align="center">
  <img src="docs/screenshots/status-bar.png" width="70%" alt="The speed shown to the left of the Wi-Fi, signal and battery icons, in light and dark">
</p>
<p align="center">
  <img src="docs/screenshots/main.png" width="30%" alt="Main screen in light mode, with the speed beside the Wi-Fi icon">
  <img src="docs/screenshots/main-dark.png" width="30%" alt="Main screen in dark mode">
  <img src="docs/screenshots/usage-log.png" width="30%" alt="Usage log listing data used per day, split by Wi-Fi and mobile">
</p>
<p align="center"><sub>Captured on an emulated Android 14 phone; the usage history is sample data.</sub></p>

## What it does

- **Speed beside the Wi-Fi icon.** Looks like one of Android's own icons, takes their colour, and needs no notification.
- **Or as a notification icon.** Without the permission below, the speed shows on the left as a notification icon.
- **Your choice of speed.** Download by default, such as `660K`. You can switch it to upload or both.
- **Wi-Fi strength.** Shown as a percentage in the app.
- **Usage log.** Data used per day, split by Wi-Fi and mobile, kept for 90 days.
- **Light on the phone.** Takes no readings while the screen is off, and uses no third-party libraries.
- **Private.** Flowbar has no internet permission, so nothing leaves the phone.

VPN traffic is meant to be counted once, not twice.

## Install

Flowbar needs Android 12 or newer. Download the APK from [Releases](https://github.com/skltn-ez/flowbar/releases), open it on your phone, and allow installs from that source when Android asks.

### Show the speed beside the Wi-Fi icon

1. In Flowbar, turn on **Beside the Wi-Fi icon**. Android's accessibility settings open.
2. Turn on Flowbar there. On Samsung phones it is under **Installed apps**.
3. If Android says the setting is restricted, open Flowbar's app info, tap the ⋮ menu, choose **Allow restricted settings**, and try again.

Flowbar uses the accessibility permission to find where the status bar icons are and what colour they have. It reads only the status bar, never your apps. Some banking apps warn about any app that has this permission.

## Build

You need JDK 21 and the Android SDK (platform 36, build tools 36.0.0).

```
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Release builds are signed when `signing/release.keystore` and `signing/signing.properties` (with a `password=` line) exist. Both are ignored by git.

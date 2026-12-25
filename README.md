# Flowbar

A small Android app that keeps your live internet speed in the status bar.

<p align="center">
  <img src="docs/screenshots/main.png" width="24%" alt="Main screen in light mode: download 600 KB/s, upload 266 KB/s, Wi-Fi strength 100%">
  <img src="docs/screenshots/notification.png" width="24%" alt="Notification shade showing download, upload and Wi-Fi strength">
  <img src="docs/screenshots/usage-log.png" width="24%" alt="Usage log listing data used per day, split by Wi-Fi and mobile">
  <img src="docs/screenshots/floating-meter.png" width="24%" alt="Main screen in dark mode with the floating meter turned on, shown at the top of the screen">
</p>
<p align="center"><sub>Main screen, notification, usage log, and floating meter in dark mode. Captured from version 0.3.1 on an emulated Android 14 phone; the usage history is sample data.</sub></p>

## What it does

- **Speed in the status bar.** Shows download by default, such as `660K`. You can switch it to upload or both.
- **Wi-Fi strength.** Shown as a percentage in the app and in the notification.
- **Usage log.** Data used per day, split by Wi-Fi and mobile, kept for 90 days.
- **Floating meter (optional).** A small readout over the status bar, so you can turn the notification off and keep the speed.
- **Light on the phone.** Takes no readings while the screen is off, and uses no third-party libraries.
- **Private.** Flowbar has no internet permission, so nothing leaves the phone.

VPN traffic is meant to be counted once, not twice.

## Install

Flowbar needs Android 12 or newer. Download the APK from [Releases](https://github.com/skltn-ez/flowbar/releases), open it on your phone, and allow installs from that source when Android asks.

## Build

You need JDK 21 and the Android SDK (platform 36, build tools 36.0.0).

```
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Release builds are signed when `signing/release.keystore` and `signing/signing.properties` (with a `password=` line) exist. Both are ignored by git.

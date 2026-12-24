# Flowbar

A small native Android app that keeps live download and upload speed in the status bar, with Wi-Fi signal strength in its notification.

- Android 12 and newer, written in Kotlin with no third-party runtime libraries
- No internet permission: it reads Android's own traffic counters and sends nothing
- A daily usage log, split by Wi-Fi and mobile, kept on the phone for 90 days
- An optional floating meter over the status bar, for use with notifications turned off
- Takes no readings while the screen is off
- Traffic through a VPN is meant to be counted once, on the network that carries it

## Build

You need JDK 21 and the Android SDK (platform 36, build tools 36.0.0).

```
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Release builds are signed when `signing/release.keystore` and `signing/signing.properties` (with a `password=` line) exist. Both are ignored by git.

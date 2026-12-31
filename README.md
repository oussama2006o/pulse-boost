# Pulse Boost

An Android volume booster with a 100–200% gain slider, presets, a background stop control and a local audio player.

[Download the signed APK](https://github.com/oussama2006o/pulse-boost/releases/latest/download/Pulse-Boost.apk) · Android 8.0+ · ARM64 and x86-64

## Using Pulse Boost

1. Lower your media volume before starting playback. The app starts at 100% (no boost).
2. Tap **Enable device boost** and raise the gain gradually. Allow notifications for quick access to the stop control.
3. If another app bypasses the effect, choose **Open audio file**, select a track, then press **Play**.
4. Tap **Stop & reset** to release the effect.

At 200% the app requests +6.02 dB. Android may compress peaks, and actual loudness varies by device and audio source. High volume can damage hearing. Device-wide effects depend on Android's audio routing and may be unavailable.

## How it works

[Blood](https://github.com/anomalyco/blood) computes the target gain in millibels. The build extracts the pure gain function and its exported wrapper from Blood's LLVM IR, then compiles them into an Android shared library with Clang. Java calls it through JNI and applies the result using Android's LoudnessEnhancer. The app requires no internet permission.

## Build on Linux x86-64

Use Blood 0.0.28, Clang 21, Rust with its bundled LLD, JDK 17, Python 3, zip, Android SDK platform 35 and Build Tools 36.0.0. Set ANDROID_HOME if the SDK is outside ~/Android/Sdk. The IR extraction depends on Blood's compiler output, which may change between versions.

Run `bash build.sh`. The script tests the gain calculation, builds both architectures, signs Pulse-Boost.apk and verifies its signature. On first build, choose a password for the local signing key in ~/.android/pulse-boost.jks. Keep this key private and back it up for future updates.

Tested on an Android 15 emulator. Physical speaker output has not been measured.

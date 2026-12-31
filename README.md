# Pulse Boost

Adjust media volume and request up to 200% gain while another Android app plays audio.

[Download the signed APK](https://github.com/oussama2006o/pulse-boost/releases/latest/download/Pulse-Boost.apk) · Android 8.0+ · ARM64 and x86-64

## Using Pulse Boost

1. Lower your media volume and start playback in your preferred app.
2. Open Pulse Boost. The lower slider controls Android media volume. The top slider adds gain above 100%.
3. If switching apps pauses playback, tap **Show notification controls** before returning to your player. Allow notifications and expand the Pulse Boost notification to adjust gain in 10% steps.
4. If you hear no change, tap **Mode** to switch between Dynamics and Loudness on Android 9 or later. Some devices and Bluetooth routes bypass both.
5. Tap **Stop & reset boost** to remove the effect. This leaves Android media volume unchanged.

At 200% the app requests +6.02 dB. Android may compress peaks, and actual loudness varies by device and audio source. High volume can damage hearing. Device-wide effects depend on Android's audio routing and may be unavailable.

## How it works

[Blood](https://github.com/anomalyco/blood) computes the target gain in millibels. The build extracts the pure gain function and its exported wrapper from Blood's LLVM IR, then compiles them into an Android shared library with Clang. Java calls it through JNI and applies the result using Android’s DynamicsProcessing or LoudnessEnhancer. Pulse listens for audio sessions announced by other apps while the service runs. When no session is attached, it requests an effect on the shared output mix. The app requires no internet permission.

## Build on Linux x86-64

Use Blood 0.0.28, Clang 21, Rust with its bundled LLD, JDK 17, Python 3, zip, Android SDK platform 35 and Build Tools 36.0.0. Set ANDROID_HOME if the SDK is outside ~/Android/Sdk. The IR extraction depends on Blood's compiler output, which may change between versions.

Run `bash build.sh`. The script tests the gain calculation, builds both architectures, signs Pulse-Boost.apk and verifies its signature. On first build, choose a password for the local signing key in ~/.android/pulse-boost.jks. Keep this key private and back it up for future updates.

On an Android 15 emulator, a separate test player measured about +6 dB at 200% with a direct session attachment. Gain on the shared mix, physical speakers and Bluetooth remains unverified.

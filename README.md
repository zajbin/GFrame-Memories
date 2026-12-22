**English** · [Tiếng Việt](README_VI.md)

[![GFrame Memories — Turn a spare tablet into a family photo frame.](assets/en.jpg)](https://raw.githubusercontent.com/zajbin/GFrame-Memories/main/assets/demo-en.mp4)

[![Download APK](https://img.shields.io/badge/DOWNLOAD_APK-v2.15-60EACF?style=for-the-badge&labelColor=063239)](https://github.com/zajbin/GFrame-Memories/releases/download/v2.15/GFrame-Memories-2.15.apk) [![Watch video](https://img.shields.io/badge/ENGLISH_VIDEO-24s-FFAE59?style=for-the-badge&labelColor=063239)](https://raw.githubusercontent.com/zajbin/GFrame-Memories/main/assets/demo-en.mp4)

[GWatch Memories v1.29 · APK](https://github.com/zajbin/GFrame-Memories/releases/download/wear-v1.29/GWatch-Memories-1.29.apk) · [Wear OS](wear/README.md)

**GitHub updates** — Install the OTA-enabled APK once. Long press a photo on Android or open GWatch Memories, then choose **Check for updates**. Automatic checks contact GitHub at Android startup or during watch Wi-Fi refills, with a day between successful checks. Installation requires confirmation. Some watches may block APK installation.

# GFrame Memories

Put a spare tablet on the shelf and rediscover a family photo each time you walk by. GFrame Memories works on Android phones and tablets running Android 6.0 or later. It’s free, with no ads or Google sign-in.

[Releases](https://github.com/zajbin/GFrame-Memories/releases) · [Feedback and bug reports](https://github.com/zajbin/GFrame-Memories/issues) · [Vector logo](assets/GFrame.svg)

## Get started in three steps

1. Download the APK above and install it on your Android device.
2. Open your Google Photos album, tap **Share**, then create or copy its link.
3. Paste the link into GFrame Memories and tap **Shuffle photos**. Press and hold a photo to switch albums.

> The video uses AI-generated illustrations and shortened transitions. In the app, each photo plays for about 30 seconds.

## Watching photos

Each photo stays on screen for about 30 seconds. The view pans across the image and back. When the detected faces fit, the final seconds show a close-up. Detection runs on the device and can miss faces. Dates and places appear when available.

| Gesture | Action |
| --- | --- |
| Tap or swipe left | Next photo |
| Double-tap or swipe right | Previous photo |
| Press and hold | Change album, forget it, or switch between English and Vietnamese |

The screen stays awake while the app is visible. The app reads album pages progressively. Older photos enter the shuffle as their pages arrive. At 10 seconds it starts loading the next image. If the connection drops, it can replay up to 10 recent cached photos.

## Privacy and limitations

Anyone with a sharing link may be able to view the album. Keep it out of public issues and screenshots. The link is stored in private app preferences. The private cache includes image bytes, URLs and dates. Forgetting or changing the album clears its cache. Android can evict it earlier.

The app uses the Internet and may request permission to install updates. It contacts Google Photos using an unofficial web interface that may change. When the resized copy lacks GPS, the app reads up to 64 KiB from the original. If a photo contains GPS metadata, Android's geocoder may send rounded photo coordinates to a location provider. No device location permission is requested. This independent project is unaffiliated with Google.

## Build and test

On Linux x86-64, install Java 21, curl, Android SDK Platform 34 and Build Tools 34.0.0. Set ANDROID_HOME to the SDK directory. Run `bash build.sh`. The script downloads and verifies Eclipse ECJ 3.38.0, runs framing and disk cache tests, and produces `build/GFrame-Memories-debug.apk`. Local and CI builds use disposable test keys. Keep release signing keys private.

© 2026 Terry. All rights reserved.

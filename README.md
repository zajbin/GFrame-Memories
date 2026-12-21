# GFrame Memories
**An Android photo frame by Terry** · [Tiếng Việt](README_VI.md)
[Download APK · v2.10](https://github.com/zajbin/GFrame-Memories/releases/download/v2.10/GFrame-Memories-2.10.apk)

Turn a spare phone or tablet into a full-screen photo frame. Paste a shared Google Photos album link and tap **Shuffle photos**. No Google sign-in is required. Use Android 6.0 or later.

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

The app requests Internet access. It contacts Google Photos using an unofficial web interface that may change. If a photo contains GPS metadata, Android's geocoder may send rounded photo coordinates to a location provider. No device location permission is requested. This independent project is unaffiliated with Google.

## Build and test

On Linux x86-64, install Java 21, curl, Android SDK Platform 34 and Build Tools 34.0.0. Set ANDROID_HOME to the SDK directory. Run `bash build.sh`. The script downloads and verifies Eclipse ECJ 3.38.0, runs framing and disk cache tests, and produces `build/GFrame-Memories-debug.apk`. Local and CI builds use disposable test keys. Keep release signing keys private.

© 2026 Terry

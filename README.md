**English** · [Tiếng Việt](README_VI.md)

[![GFrame Memories & GWatch Memories](assets/banner-3apps.webp)](https://zajbin.github.io/GFrame-Memories/?lang=en)

| Device | App and download |
|:---:|:---|
| <img src="assets/device-0.png" width="170" alt="Android"> | **GFrame Memories**<br>Android 6.0+ phones and tablets<br>[![Download APK Android 3.55](https://img.shields.io/badge/DOWNLOAD_APK_Android-3.55-aeff62?style=for-the-badge&labelColor=152126)](https://github.com/zajbin/GFrame-Memories/releases/download/v3.55/GFrame-Memories-3.55.apk) |
| <img src="assets/device-1.png" width="170" alt="Wear OS"> | **GWatch Memories**<br>Wear OS watches · Independent Wi-Fi downloads<br>[![Download APK Wear OS 3.26](https://img.shields.io/badge/DOWNLOAD_APK_Wear_OS-3.26-00f4ff?style=for-the-badge&labelColor=152126)](https://github.com/zajbin/GFrame-Memories/releases/download/wear-v3.26/GWatch-Memories-3.26.apk) |
| <img src="assets/device-0.png" width="170" alt="Android TV"> | **GFrameTV Memories**<br>Android TV launcher & screensaver<br>[![Download APK Android TV 3.54](https://img.shields.io/badge/DOWNLOAD_APK_Android_TV-3.54-f59e0b?style=for-the-badge&labelColor=152126)](https://github.com/zajbin/GFrame-Memories/releases/download/gframetv-v3.54/GFrameTV-Memories-3.54.apk) |
| <img src="assets/device-0.png" width="170" alt="Web"> | **GWeb Memories**<br>Any device with a browser · old iPads and low-end tablets included, no install<br>[![Open GWeb 2.03](https://img.shields.io/badge/OPEN_GWeb-2.03-22c55e?style=for-the-badge&labelColor=152126)](https://zajbin.github.io/GFrame-Memories/web/) |

[Website](https://zajbin.github.io/GFrame-Memories/?lang=en) · [Ko-fi](https://ko-fi.com/zajbin) · [VietQR](https://zajbin.github.io/GFrame-Memories/?lang=en#donate)

## 📱 GFrame Memories · Android phones and tablets

Turn an older phone or tablet, even a low-powered one, into a **digital photo frame** for your desk, bookshelf or living room. GFrame Memories runs on **Android 6.0 or later**. It’s free, with no ads or Google sign-in.



[![Download Android APK v3.55](https://img.shields.io/badge/DOWNLOAD_Android_APK-v3.55-aeff62?style=for-the-badge&labelColor=063239)](https://github.com/zajbin/GFrame-Memories/releases/download/v3.55/GFrame-Memories-3.55.apk) · [Watch the Android demo · 24 seconds](https://raw.githubusercontent.com/zajbin/GFrame-Memories/main/assets/demo-en.mp4)

### Get started in three steps

1. Download the APK above and install it on your Android device.
2. Open your Google Photos album, tap **Share**, then create or copy its link.
3. Paste your album link, choose a mode and tap **Play**. Press and hold to change settings.

Videos from newly loaded pages join the current shuffle immediately.

**Mixed playback** · At least 10 photos play before each clip. Photos and videos download in parallel with priority given to photos. If the clip is still downloading, photos continue until it is ready.

**Playback modes** · Photos only (default), shuffle photos and videos, or videos only. The app caches up to three muted clips and plays completed downloads. Videos up to 40 seconds play in full, those up to a minute split into two parts, and longer videos supply 2–6 excerpts of about 30 seconds. A later part is scheduled six turns after the previous part, counting photos too. Small video-only albums may repeat earlier. All transitions use a 1,100 ms crossfade.

**Slow connections** · Videos only cycles through local clips while the next download finishes. After a full replay cycle without a new clip, subsequent downloads switch to 360p. Two consecutive fresh clips restore normal quality selection. Mixed playback falls back to photos.

**Nearby places** · Android address lookup has a two-second time limit. Help and cache retains the last completed lookup status. If Android cannot supply details, GFrame requests a zoom 14 map tile for the area. This reveals the approximate area to the tile provider. The app compares distances locally and labels nearby points under 20 m or roads under 35 m as “Near”. The result is approximate. [OpenFreeMap](https://openfreemap.org/) © [OpenMapTiles](https://openmaptiles.org/) © [OpenStreetMap contributors (ODbL)](https://www.openstreetmap.org/copyright).

**Photo and video captions** · Capture time and date appear in neon green and the location in cyan. Both fade to white after ten seconds. When available, place and street names appear above the ward and province if the full address needs two lines. Short locations stay on one line.

**Video location** · Press and hold, then open **Help and cache** to check the GPS status of the last video. Location requires readable coordinates and a successful address lookup.

> The video uses AI-generated illustrations and shortened transitions. In the app, each photo plays for about 30 seconds.

<details>
<summary>Android gestures, slideshow and cache</summary>

Each photo stays on screen for about 30 seconds. The view pans across the image and back. When the detected faces fit, the final seconds show a close-up. Detection runs on the device and can miss faces. Dates and places appear when available.

| Gesture | Action |
| --- | --- |
| Tap or swipe left | Next photo |
| Double-tap or swipe right | Previous photo |
| Press and hold | Change album, forget it, or switch between English and Vietnamese |

The screen stays awake while the app is visible. The app reads album pages progressively. Older photos enter the shuffle as their pages arrive. At 10 seconds it starts loading the next image. If the connection drops, it can replay up to 10 recent cached photos.

</details>

**OTA updates** · Press and hold a photo in GFrame Memories → **Check for updates**, then confirm installation.

---

## ⌚ GWatch Memories · Wear OS smartwatches

Wear a favorite memory on your wrist every day. **The watch downloads photos directly over Wi-Fi** and can fetch and display them without a Bluetooth connection to your phone.

- **Compatibility** · A Wear OS watch running Android API 33 or later that allows APK installation.
- **Away from Wi-Fi** · The watch rotates through saved photos. It downloads up to 100 photos per batch and starts the next batch over Wi-Fi when 10 remain.
- **Styles** · Each mode has six styles. Pick a fixed style, shuffle within one mode or choose **Shuffle · 12 styles** to mix Analog and Digital. Tap the photo to advance immediately.
- **Photo captions** · One line follows the top curve for five seconds. The date is neon green. Place names are cyan when embedded in downloaded images. No extra map requests. Older cached photos can keep their saved captions.

**From 1.38** · Update in Settings. Open **Photo album → Connect by QR**, scan with a phone on the same trusted Wi-Fi and submit your shared Google Photos link. The local page uses HTTP without encryption. The watch shows a countdown. Scan a fresh QR after updating. The QR expires after five minutes, one successful submission or closing the dialog. If Wi-Fi client isolation blocks the connection, enter the album code manually.

**Moving from 1.37 or earlier** · Save your album link and settings. Uninstall only the GWatch companion app and install 1.42 manually once because the signing key changed. This clears local photos and settings. You may keep the old dial. Select GWatch Memories for the new digits. Future updates use the new OTA feed.
- **When you check the time** · Automatic style and photo changes require at least 60 seconds of continuous screen-off time. Tap a photo to advance manually. Wear OS controls screen timeout.

[![Download Wear OS APK v3.26](https://img.shields.io/badge/DOWNLOAD_Wear_OS_APK-v3.26-00f4ff?style=for-the-badge&labelColor=063239)](https://github.com/zajbin/GFrame-Memories/releases/download/wear-v3.26/GWatch-Memories-3.26.apk)

### Set up your watch

1. Install the **GWatch Memories** APK on the watch and connect the watch to Wi-Fi.
2. Open the app, install the bundled watch face and select **GWatch Memories** as your watch face.
3. Open **Photo album**, enter the Google Photos album link or code and tap **Start album**.

**OTA updates** · Open GWatch Memories → **Settings → Check for updates**. GWatch Neon updates in place as **GWatch Memories**. Choose **Remove old** for the legacy v1.36 face or **Later**. Open GWatch if notifications are off.

[Wear OS guide](wear/README.md)

---

## 📺 GFrameTV Memories · Android TV

Turn your Android TV into a **living photo frame and home screen**. GFrameTV Memories shuffles your shared Google Photos album as a **launcher and screensaver**, so family memories are always on the biggest screen in the house. It's free, with no ads or Google sign-in, and stays light enough for **weak, older TVs**.

[![Download Android TV APK v3.54](https://img.shields.io/badge/DOWNLOAD_Android_TV_APK-v3.55-f59e0b?style=for-the-badge&labelColor=063239)](https://github.com/zajbin/GFrame-Memories/releases/download/gframetv-v3.54/GFrameTV-Memories-3.54.apk) · [All releases](https://github.com/zajbin/GFrame-Memories/releases)

### Get started in three steps

1. Download the APK above and install it on your Android TV.
2. Open your Google Photos album, tap **Share**, then create or copy its link.
3. Paste your album link in GFrameTV Memories, set it as your **launcher** or **screensaver**, and press **Home** — your memories take over the screen.

**Launcher & screensaver** · Use GFrameTV Memories as the TV home screen, as the idle screensaver, or both. Photos shuffle full-screen with the clock and weather overlaid.

**App row** · Your favourite apps sit in a row over the photos, so Netflix, YouTube and everything else stay one click away with the remote.

**Clock & weather** · A large, easy-to-read clock with local weather keeps the TV useful even when nobody is watching.

**Kids mode** · A gentle English-learning mode for children, with vocabulary by **CEFR level** shown over family photos.

**Light on weak TVs** · Built to stay smooth on low-powered Android TV boxes and older TVs, with offline playback from the local cache.

**Over-the-air updates** · GFrameTV Memories checks for new versions and can update itself in place, no computer needed.

<details>
<summary>About the GFrameTV Memories name</summary>

GFrameTV Memories is the Android TV member of the **GFrame Memories** family, alongside GFrame Memories for phones and tablets and GWatch Memories for Wear OS. It is an independent project and is not affiliated with Google; Android and Android TV are trademarks of Google LLC.

</details>

---

---

## 🌐 GWeb Memories · Web version 2.03

**[Open GWeb Memories](https://zajbin.github.io/GFrame-Memories/web/)** — the same family photo frame in any browser, made for old iPads (even iPad 2 / iOS 9) and low-end tablets that cannot install the apps. No APK, no sign-in: open the page, add your shared Google Photos album link, and it plays.

- **Install as a web app** · Use your browser's "Add to Home Screen" so it opens full-screen like an app.
- **Relay** · By default GWeb uses a public relay, so you only need your album link. GWeb collects no data, but with the public relay your album link passes through a public worker and could leak — for sensitive photos, create your own free personal Cloudflare Worker and choose the backup/personal relay in Settings.
- **Old iOS note** · On very old iOS, open your personal Worker address as the GWeb address and tap Continue once on the certificate warning.
- **Controls** · Tap for next photo, double-tap for previous, long-press (or tap the clock) for Settings. Caption toggles, slide interval 30 seconds to 1 day, and night eco mode are built in.


The apps check GitHub for updates at Android startup or during watch Wi-Fi refills, with at least a day between successful automatic checks.

[Releases](https://github.com/zajbin/GFrame-Memories/releases) · [Feedback and bug reports](https://github.com/zajbin/GFrame-Memories/issues) · [Vector logo](assets/GFrame.svg)

## Android privacy and limitations

Anyone with a sharing link may be able to view the album. Keep it out of public issues and screenshots. The link is stored in private app preferences. The private cache includes image bytes, URLs and dates. Forgetting or changing the album clears its cache. Android can evict it earlier.

The app uses the Internet and may request permission to install updates. It contacts Google Photos using an unofficial web interface that may change. When the resized copy lacks GPS, the app reads up to 64 KiB from the original. Video captions use the album date. When the cached clip lacks GPS, the app requests up to 512 KiB of metadata ranges from the original video. If a photo or video contains GPS metadata, Android's geocoder may send rounded photo coordinates to a location provider. No device location permission is requested. This independent project is unaffiliated with Google.

## Build and test the Android app

The APK contains no map. For Vietnamese photos, the app requests an index and selected [ward boundary data](android/MAPS.txt) from GitHub. The requested ranges may reveal the approximate area. Labels depend on coverage and may lag administrative changes.

On Linux x86-64, install Java 21, curl, Android SDK Platform 34 and Build Tools 34.0.0. Set ANDROID_HOME to the SDK directory. Run `cd android && bash build.sh`. The script downloads and verifies Eclipse ECJ 3.38.0, runs framing and disk cache tests, and produces `android/build/GFrame-Memories-debug.apk`. Local and CI builds use disposable test keys. Keep release signing keys private.

© 2026 Terry. All rights reserved.

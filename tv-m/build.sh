#!/usr/bin/env bash
# GFrameTV Memories build (ECJ + d8 + aapt, same toolchain as GFrame)
set -euo pipefail
cd "$(dirname "$0")"
export PATH="$HOME/jdk17/bin:$PATH"
sdk="${ANDROID_HOME:-$HOME/Android/Sdk}"
B="${B:-$sdk/build-tools/34.0.0}"
J="${J:-$sdk/platforms/android-34/android.jar}"
mkdir -p build/classes build/res/drawable build/res/xml
cp icon.png mode*.xml row_*.xml build/res/drawable/
cp screensaver.xml idle_service.xml build/res/xml/
echo "97c566b120009c203a2fc8b291f4a9adbc171cf1ccb70f06f6b4e1828c00ce8e  ecj.jar" | sha256sum -c -
java -jar ecj.jar -8 -nowarn -encoding UTF-8 -cp "$J" -d build/classes Ota.java ApkProvider.java Album.java Disk.java Main.java Movie.java VideoGps.java VideoLayout.java Sequence.java VideoStream.java Highlights.java LocalClip.java ClipCache.java Vietnam.java Nearby.java Pan.java PhotoData.java Screensaver.java ClockCluster.java IdleSlideshow.java IdleService.java IdleActivity.java Kids.java KidsQuiz.java KidsEnglish.java EnglishData.java IqEqData.java AiEnglish.java AiQuiz.java KidsCountdown.java KidsBlock.java KidsAlarmReceiver.java PinCircle.java PairServerTv.java IdleWatcherService.java BootReceiver.java WakeHome.java LocalAdbM.java adblib/AdbBase64.java adblib/AdbConnection.java adblib/AdbCrypto.java adblib/AdbProtocol.java adblib/AdbStream.java qrcodegen/QrCode.java qrcodegen/QrSegment.java qrcodegen/BitBuffer.java qrcodegen/DataTooLongException.java
java -jar ecj.jar -8 -nowarn -encoding UTF-8 -cp "build/classes:$J" -d build/tests Close.java Check.java
for test in Close Check; do java -cp "build/classes:build/tests:$J" io.github.terry.gframetv.m.$test; done
"$B/d8" --min-api 23 --lib "$J" --output build build/classes/io/github/terry/gframetv/m/*.class build/classes/io/nayuki/qrcodegen/*.class build/classes/com/cgutman/adblib/*.class
"$B/aapt" package -f -M AndroidManifest.xml -S build/res -I "$J" -F build/base.apk
(cd build && "$B/aapt" add base.apk classes.dex)
"$B/zipalign" -f 4 build/base.apk build/aligned.apk
echo "aligned: build/aligned.apk"

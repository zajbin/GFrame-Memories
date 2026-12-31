#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-$HOME/Android/Sdk}"
B="${B:-$sdk/build-tools/34.0.0}"
J="${J:-$sdk/platforms/android-34/android.jar}"
mkdir -p build/classes build/res/drawable
rm -f build/res/drawable/icon.xml
cp icon.png mode*.xml build/res/drawable/
ECJ="${ECJ:-build/ecj.jar}"
if [ ! -f "$ECJ" ]; then
 curl -fLsS https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.38.0/ecj-3.38.0.jar -o "$ECJ"
fi
echo "97c566b120009c203a2fc8b291f4a9adbc171cf1ccb70f06f6b4e1828c00ce8e  $ECJ" | sha256sum -c -
java -jar "$ECJ" -8 -nowarn -encoding UTF-8 -cp "$J" -d build/classes Ota.java Album.java Disk.java Main.java ClockCluster.java SlideLock.java Movie.java VideoGps.java VideoLayout.java Sequence.java VideoStream.java Highlights.java LocalClip.java ClipCache.java Vietnam.java Nearby.java Pan.java PhotoData.java
java -jar "$ECJ" -8 -nowarn -encoding UTF-8 -cp "build/classes:$J" -d build/tests Close.java Check.java
for test in Close Check; do java -cp "build/classes:build/tests:$J" io.github.terry.gframe.$test; done
"$B/d8" --min-api 23 --lib "$J" --output build build/classes/io/github/terry/gframe/*.class
"$B/aapt" package -f -M AndroidManifest.xml -S build/res -I "$J" -F build/base.apk
(cd build && "$B/aapt" add base.apk classes.dex)
"$B/zipalign" -f 4 build/base.apk build/aligned.apk
if [ ! -f build/debug.jks ]; then
 keytool -genkeypair -keystore build/debug.jks -alias debug -keyalg RSA -validity 10000 -storepass android -keypass android -dname CN=LocalDebug
fi
"$B/apksigner" sign --ks build/debug.jks --ks-pass pass:android --out build/GFrame-Memories-debug.apk build/aligned.apk
"$B/apksigner" verify build/GFrame-Memories-debug.apk

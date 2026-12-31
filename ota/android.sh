#!/usr/bin/env bash
set -euo pipefail
export B="$ANDROID_HOME/build-tools/34.0.0"
export J="$ANDROID_HOME/platforms/android-34/android.jar"
if [[ ! -f "$J" || ! -x "$B/d8" ]]; then "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "platforms;android-34" "build-tools;34.0.0"; fi
cd android
bash build.sh
curl -fsSL https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar -o build/json.jar
java -jar build/ecj.jar -8 -nowarn -encoding UTF-8 -cp "build/classes:build/tests:$J" -d build/tests *Test.java
for t in CaptionToneTest BoundedLookupTest NearbyTest PlaceTest MixedTest ShuffleTest ReplayTest GeoBoxTest VideoGpsTest SequenceTest LayoutTest FallbackTest ReserveTest VideoTest ClipCacheTest AlbumHistoryTest; do
  java -cp "build/classes:build/tests:build/json.jar:$J" io.github.terry.gframe.$t
done
python3 - <<'PY'
s=open('Movie.java').read()
assert s.index('layer.addView(backdrop') < s.index('layer.addView(view') < s.index('layer.addView(labels')
assert 'clip.start(local,labels)' in open('Main.java').read()
PY
sha256sum build/aligned.apk

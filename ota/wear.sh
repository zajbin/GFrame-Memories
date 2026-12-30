#!/usr/bin/env bash
set -euo pipefail
cd wear
B=$ANDROID_HOME/build-tools/35.0.0
J=$ANDROID_HOME/platforms/android-34/android.jar
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platforms;android-34' 'build-tools;35.0.0'
mkdir -p sync/assets classes tests
unzip -o ../dist/GWatch-Memories-1.36.apk 'assets/*' -d sync
echo '34fa9e4b94bf663f4f59643f96f6c4ce74950822c6850ac0e75c2892e51a3cb0  sync/assets/dial.apk' | sha256sum -c -
sha256sum -c - <<'EOF'
891aeace37f61af1536861ee66bdcc1584a1ea6a866118ae4218e2ef375aa2a4  sync/assets/art/arm2h.png
19c8209659fcb9bc92c668970ae64c055f7da7b29bbe6e5f594e87eb8e9fca18  sync/assets/art/arm2m.png
eeace0d1ef05ac5423cdae456cc4094abf20c9ce139b693005a04d85c29b31de  sync/assets/art/arm3h.png
c2150788e2d046b14c274083a4088e0612b77d3ee424007ca617075cc6826b60  sync/assets/art/arm3m.png
d7739a1f82fc9d90c448d62c0a0e480b0269c383625b4ec95df39e2f64d8936f  sync/assets/art/arm4h.png
5f9d5d9cc3410dfa5d7428f60daa8491d057a7538ead9f0d4f0f1b1a75f5eec5  sync/assets/art/arm4m.png
5c96e59315235f5d130b48f7d864a047660fb83b7f1b316addf614817799b8a6  sync/assets/art/arm5h.png
0beeb3271108c81f1edad04d03c3c92537697308a96a2ef7c347a29fe9027127  sync/assets/art/arm5m.png
5841a18626af9e72d96407ba2394ee1b066e5d714dff6fada0a02d9731414f5e  sync/assets/art/arm6h.png
d4e99f35b90a16260198de211b7fe0a8d8ac4f1e2ad2c42b5184b3a930647bce  sync/assets/art/arm6m.png
1ff1dda2de55954c536addc05aefddf214e9d2e19983cda5c947f1bd905319bc  sync/assets/art/num2.png
3e20b0279aeb70b80e6b6677830771c613b86e08f9d21d387a014bdbfefaa01c  sync/assets/art/num3.png
2855f328a73fdea5df67f32844d27a8b6b4a69674216f907cf33c20837cd1c00  sync/assets/art/num4.png
4da965d6bc29dbc8826bab9e95623a92e8cd5e80602a44503b1d60784c598583  sync/assets/art/num5.png
75c25847edfe31b8ebf54e57496283d9bf76f626f37db1184c14fc438a273d52  sync/assets/art/num6.png
533885441a304c60fade1680f6254509714b00903197b68bb7048165fd86ef24  PairTest.java
724cd159292d3d487dfcda56af6153d304b5613399f3384e122e2595f3ab5183  sync/assets/QR-LICENSE.txt
EOF
for v in 2.9.0 2.8.1 2.8.0 2.7.0; do
  curl -fsSL "https://dl.google.com/dl/android/maven2/com/google/android/support/wearable/$v/wearable-$v.aar" -o wear.aar || continue
  unzip -p wear.aar classes.jar > wear.jar
  echo '9413de84ac591a6b0841f51b281deffaadfd5f23e02b5a7568fe7d28eebda41f  wear.jar' | sha256sum -c - && break
done
echo '9413de84ac591a6b0841f51b281deffaadfd5f23e02b5a7568fe7d28eebda41f  wear.jar' | sha256sum -c -
curl -fsSL --retry 3 https://repo.maven.apache.org/maven2/io/nayuki/qrcodegen/1.8.0/qrcodegen-1.8.0.jar -o qr.jar
echo '1d1aef3caea19387e7dd8034835054bab83db57a02b69cfc6dbc849746f0be21  qr.jar' | sha256sum -c -
javac -source 8 -target 8 -cp "$J:wear.jar:qr.jar" -d classes sync/*.java
javac -source 8 -target 8 -cp "classes:$J:wear.jar:qr.jar" -d tests *Test.java
for t in Test NeonTest WakeTest CaptionTest CacheTest StylesTest RotationTest PowerTest ToneTest PairTest LocationTest LegacyTest HybridTest FramingTest HistoryTest; do java -ea -cp "tests:classes:$J:wear.jar:qr.jar" io.github.terry.gframe.$t; done
jar cf app.jar -C classes .
"$B/d8" --min-api 26 --lib "$J" --output . app.jar wear.jar qr.jar
"$B/aapt2" compile --dir sync/res -o compiled.zip
mkdir -p neon/res/xml
unzip -q sync/assets/dial.apk 'res/drawable*/*' 'res/raw/*' -d neon
cp face/watch_face_info.xml neon/res/xml/
java Brighten.java sync/assets/art/num[345].png neon/res/drawable*/cy[345]*png
mkdir -p sync/assets/art
cp neon/res/drawable*/cy*.png sync/assets/art/
python3 layout.py neon/res/raw/watchface.xml
"$B/aapt2" compile --dir neon/res -o face.zip
"$B/aapt2" link --manifest face/AndroidManifest.xml -I "$J" -o face.apk face.zip
"$B/zipalign" -f 4 face.apk face-aligned.apk

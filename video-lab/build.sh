set -euo pipefail
B=$ANDROID_HOME/build-tools/35.0.0
J=$ANDROID_HOME/platforms/android-34/android.jar
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" 'platforms;android-34' 'build-tools;35.0.0'
if ! command -v ffmpeg;then sudo apt-get update -qq && sudo apt-get install -y --no-install-recommends ffmpeg;fi
mkdir -p frames app/assets face/res/drawable-nodpi app/res/drawable-nodpi classes out
java Orbit.java
cp frames/000.png face/res/drawable-nodpi/preview.png
cp frames/000.png app/res/drawable-nodpi/preview.png
ffmpeg -loglevel error -framerate 12 -i frames/%03d.png -c:v libx264 -g 1 -crf 21 -pix_fmt yuv420p -an app/assets/sample.mp4
test "$(ffprobe -v error -show_entries stream=nb_frames -of csv=p=0 app/assets/sample.mp4)" = 120
for v in 2.9.0 2.8.1 2.8.0 2.7.0; do
 curl -fsSL "https://dl.google.com/dl/android/maven2/com/google/android/support/wearable/$v/wearable-$v.aar" -o wear.aar || continue
 unzip -p wear.aar classes.jar > wear.jar
 echo '9413de84ac591a6b0841f51b281deffaadfd5f23e02b5a7568fe7d28eebda41f  wear.jar' | sha256sum -c - && break
done
echo '9413de84ac591a6b0841f51b281deffaadfd5f23e02b5a7568fe7d28eebda41f  wear.jar' | sha256sum -c -
javac -source 8 -target 8 -cp "$J:wear.jar" -d classes app/*.java
jar cf app.jar -C classes .
"$B/d8" --min-api 33 --lib "$J" --output . app.jar wear.jar
keytool -genkeypair -keystore test.jks -alias lab -keyalg RSA -validity 3650 -storepass android -keypass android -dname CN=VideoLab
pack(){
 "$B/zipalign" -f 4 "$1" aligned.apk
 "$B/apksigner" sign --ks test.jks --ks-pass pass:android --out "$2" aligned.apk
 "$B/apksigner" verify --print-certs "$2"
 "$B/aapt" dump badging "$2" | grep '^package:'
}
"$B/aapt2" compile --dir face/res -o face.zip
"$B/aapt2" link --manifest face/AndroidManifest.xml -I "$J" -o face.apk face.zip
pack face.apk app/assets/dial.apk
rm -f app/assets/dial.apk.idsig
"$B/aapt2" compile --dir app/res -o app.zip
"$B/aapt2" link --manifest app/AndroidManifest.xml -I "$J" -A app/assets -0 mp4 -o app.apk app.zip
zip -q app.apk classes.dex
pack app.apk out/GWatch-Video-A-0.1.apk
rm -f out/*.idsig
sha256sum out/*.apk

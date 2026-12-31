#!/usr/bin/env bash
set -euo pipefail
B="$ANDROID_HOME/build-tools/35.0.0"
J="$ANDROID_HOME/platforms/android-34/android.jar"
case "$APP" in
 android) feed=updates/android.json; base=GFrame-Memories; prefix=v; pkg=io.github.terry.gframe; manifest=android/AndroidManifest.xml
 cert=63d945d97469b948908f970ecb7d678c7a0696dcae2b57936bfce7ea49f8d09f ;;
 wear) feed=updates/wear-2026.json; base=GWatch-Memories; prefix=wear-v; pkg=io.github.terry.gframe.sync; manifest=wear/sync/AndroidManifest.xml
 cert=5a6e595c8e3a6797eba722e2fc96804bd87293d4e9a3ca0bb5ba02ab97af46ea ;;
 *) exit 1;;
esac
old=$(jq -er .versionName "$feed")
prev=$(jq -er .versionCode "$feed")
read -r v code < <(python3 - "$manifest" <<'PY'
import sys,xml.etree.ElementTree as E
m=E.parse(sys.argv[1]).getroot()
print(*(m.attrib['{http://schemas.android.com/apk/res/android}version'+x] for x in ('Name','Code')))
PY
)
[[ "$v" =~ ^[0-9]{1,5}\.[0-9]{1,5}$ && "$code" =~ ^[1-9][0-9]*$ ]]
apk="$base-$v.apk"; tag="$prefix$v"
verify(){
 local info
 info=$("$B/aapt" dump badging "$1")
 [[ "$info" == "package: name='$2' versionCode='$3' versionName='$4'"* ]]
 "$B/apksigner" verify --print-certs "$1" > "$RUNNER_TEMP/certs"
 grep -Fx "Signer #1 certificate SHA-256 digest: $cert" "$RUNNER_TEMP/certs"
 ! grep -q 'Signer #2 ' "$RUNNER_TEMP/certs" || exit 1
}
if [[ "$MODE" == publish ]]; then
 [[ "$GITHUB_REF" == refs/heads/main && "$GITHUB_EVENT_NAME" == workflow_dispatch && "$CONFIRM" == "$tag" && "$v" != "$old" ]]
 (( code > prev ))
 [[ "$(printf '%s\n%s\n' "$old" "$v" | sort -V | tail -1)" == "$v" ]]
fi
gh release download "$prefix$old" -p "$base-$old.apk" -D "$RUNNER_TEMP"
prior="$RUNNER_TEMP/$base-$old.apk"
echo "$(jq -er .sha256 "$feed")  $prior" | sha256sum -c -
verify "$prior" "$pkg" "$prev" "$old"
if [[ "$APP" == wear ]]; then
 unzip -p "$prior" assets/dial.apk > "$RUNNER_TEMP/prior-face.apk"
 verify "$RUNNER_TEMP/prior-face.apk" io.github.terry.gframe.face "$prev" "$old"
fi
if [[ -z "$STORE" || -z "$STORE_PASS" ]]; then
 echo "::warning::$APP missing signing configuration. Build only. OTA blocked."
 [[ "$MODE" == check ]] && exit 0
 exit 1
fi
umask 077
key=$(mktemp); trap 'rm -f "$key"' EXIT
printf '%s' "$STORE" | base64 -d > "$key"
unset STORE
sign(){
 "$B/apksigner" sign --ks "$key" --ks-pass env:STORE_PASS --key-pass env:STORE_PASS --out "$2" "$1"
}
if [[ "$APP" == wear ]]; then
 sign wear/face-aligned.apk wear/sync/assets/dial.apk
 rm -f wear/sync/assets/dial.apk.idsig
 verify wear/sync/assets/dial.apk io.github.terry.gframe.face "$code" "$v"
 "$B/aapt2" link --manifest "$manifest" -I "$J" -A wear/sync/assets -o wear/pkg.apk wear/compiled.zip
 (cd wear && zip -q pkg.apk classes.dex)
 "$B/zipalign" -f 4 wear/pkg.apk wear/aligned.apk
 sign wear/aligned.apk "$apk"
 unzip -p "$apk" assets/dial.apk | cmp - wear/sync/assets/dial.apk
else
 sign build/aligned.apk "$apk"
fi
unset STORE_PASS
rm -f "$key"
verify "$apk" "$pkg" "$code" "$v"
sum=$(sha256sum "$apk" | cut -d' ' -f1)
echo "Verified $apk $sum"
[[ "$MODE" == publish ]] || exit 0
head_sha(){ gh api "repos/$GITHUB_REPOSITORY/commits/main" --jq .sha; }
[[ "$(head_sha)" == "$GITHUB_SHA" ]]
gh release create "$tag" "$apk" --target "$GITHUB_SHA" --latest=false --title "$base v$v" --notes "$NOTES"
gh release download "$tag" -p "$apk" -D "$RUNNER_TEMP/download"
cmp "$apk" "$RUNNER_TEMP/download/$apk"
[[ "$(head_sha)" == "$GITHUB_SHA" ]]
jq -n --arg v "$v" --argjson c "$code" --arg s "$sum" '{versionName:$v,versionCode:$c,sha256:$s}' > "$feed"
git add -- "$feed"
git -c user.name='github-actions[bot]' -c user.email='41898282+github-actions[bot]@users.noreply.github.com' commit -m "Enable $tag OTA" -- "$feed"
gh auth setup-git
git push origin HEAD:refs/heads/main
[[ "$(gh api "repos/$GITHUB_REPOSITORY/contents/$feed?ref=main" --jq .sha)" == "$(git hash-object "$feed")" ]]

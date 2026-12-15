#!/usr/bin/env bash
# Builds android/build/sticky-fingers-pico.apk with the plain Android SDK (no Gradle).
# Needs: JDK 17+, ANDROID_HOME with platforms;android-34 and build-tools;34.0.0
set -euo pipefail
cd "$(dirname "$0")"; ROOT=..; SDK=${ANDROID_HOME:?set ANDROID_HOME}; BT=$SDK/build-tools/34.0.0; JAR=$SDK/platforms/android-34/android.jar
rm -rf build && mkdir -p build/{assets-root/www,res/mipmap,obj,classes,dex}
# 1. bundle the game (web files only; android/, tools/, git and host config stay out)
(cd $ROOT && tar cf - --exclude=./android --exclude=./.git --exclude=./tools --exclude=./_headers --exclude=./_redirects --exclude='*.md' --exclude=./LICENSE --exclude=./.gitignore .) | tar xf - -C build/assets-root/www
cp $ROOT/favicon.png build/res/mipmap/icon.png
# 2. resources + manifest
$BT/aapt2 compile --dir res -o build/obj/values.zip
$BT/aapt2 compile build/res/mipmap/icon.png -o build/obj/
$BT/aapt2 link -o build/base.apk -I $JAR --manifest AndroidManifest.xml --java build/gen -A build/assets-root -0 mp3 -0 ogg -0 glb -0 jpg -0 png -0 woff2 build/obj/*.flat build/obj/values.zip
# 3. code
javac -source 11 -target 11 -nowarn -cp $JAR -d build/classes $(find src build/gen -name '*.java') 2>&1 | grep -v "^warning" || true
$BT/d8 --min-api 29 --lib $JAR --output build/dex $(find build/classes -name '*.class')
cp build/base.apk build/unsigned.apk && (cd build/dex && zip -q ../unsigned.apk classes.dex)
# 4. align + sign (debug key, auto-created once; set KEYSTORE/KS_PASS for a release key)
KS=${KEYSTORE:-$HOME/.android/sf-debug.jks}; PASS=${KS_PASS:-android}
[ -f "$KS" ] || { mkdir -p "$(dirname "$KS")"; keytool -genkeypair -keystore "$KS" -storepass "$PASS" -keypass "$PASS" -alias sf -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=NXT/WebXR, O=Morten Haulik, C=DK" >/dev/null; }
$BT/zipalign -f -p 4 build/unsigned.apk build/aligned.apk
$BT/apksigner sign --ks "$KS" --ks-pass pass:$PASS --ks-key-alias sf --out build/sticky-fingers-pico.apk build/aligned.apk
echo "APK: $(pwd)/build/sticky-fingers-pico.apk ($(du -h build/sticky-fingers-pico.apk | cut -f1))"

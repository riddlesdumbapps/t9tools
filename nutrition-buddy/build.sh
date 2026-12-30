#!/bin/bash
# Needs (Ubuntu/Debian): apt install default-jdk aapt apksigner zipalign dalvik-exchange libandroid-23-java
set -e; cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}; KEY=$KEYSTORE; PASS=$KEYPASS
# Signing: set KEYSTORE and KEYPASS to your own key (alias "app"). Never commit either one. Without them a throwaway test key is made.
rm -rf out/apk; mkdir -p out/apk/cls
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -cp libs/zxing-core.jar -d out/apk/cls core/com/t9tools/nutrition/*.java android/com/t9tools/nutrition/*.java
dalvik-exchange --dex --min-sdk-version=24 --output=out/apk/classes.dex out/apk/cls libs/zxing-core.jar
aapt package -f -M AndroidManifest.xml -S res -A assets -I "$JAR" -0 arsc -0 ca.pack -F out/apk/raw.apk
(cd out/apk && aapt add raw.apk classes.dex >/dev/null)
if [ -z "$KEY" ]; then KEY=out/test.keystore; PASS=testing123; [ -f "$KEY" ] || keytool -genkeypair -keystore "$KEY" -storepass "$PASS" -keypass "$PASS" -alias app -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Test"; fi
zipalign -f 4 out/apk/raw.apk out/apk/aligned.apk
apksigner sign --ks "$KEY" --ks-pass "pass:$PASS" --min-sdk-version 24 --out Nutrition-Buddy-4.0.apk out/apk/aligned.apk
rm -f Nutrition-Buddy-4.0.apk.idsig; echo "Built Nutrition-Buddy-4.0.apk"

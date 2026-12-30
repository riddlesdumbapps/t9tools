#!/bin/bash
# Needs (Ubuntu/Debian): apt install default-jdk aapt apksigner zipalign dalvik-exchange libandroid-23-java
set -e; cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}; KEY=$KEYSTORE; PASS=$KEYPASS
# Signing: set KEYSTORE and KEYPASS to your own key (alias "app"). Never commit either one. Without them a throwaway test key is made.
rm -rf out/apk; mkdir -p out/apk/cls out/apk/stubs
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -d out/apk/stubs stubs/android/webkit/*.java   # a newer Android class, only needed to compile
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -cp out/apk/stubs -d out/apk/cls core/com/t9tools/pocketbook/*.java android/com/t9tools/pocketbook/*.java
dalvik-exchange --dex --min-sdk-version=24 --output=out/apk/classes.dex out/apk/cls
aapt package -f -M AndroidManifest.xml -S res -A assets -I "$JAR" -0 arsc -F out/apk/raw.apk
(cd out/apk && aapt add raw.apk classes.dex >/dev/null)
if [ -z "$KEY" ]; then KEY=out/test.keystore; PASS=testing123; [ -f "$KEY" ] || keytool -genkeypair -keystore "$KEY" -storepass "$PASS" -keypass "$PASS" -alias app -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Test"; fi
zipalign -f 4 out/apk/raw.apk out/apk/aligned.apk
apksigner sign --ks "$KEY" --ks-pass "pass:$PASS" --min-sdk-version 24 --out Pocketbook-2.0.apk out/apk/aligned.apk
rm -f Pocketbook-2.0.apk.idsig; echo "Built Pocketbook-2.0.apk"

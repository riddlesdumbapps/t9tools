#!/bin/sh
# Builds Launchpad.apk without Gradle or the Android SDK.
# Ubuntu: apt install default-jdk aapt apksigner zipalign curl
# The first run downloads the Android 14 class library and the D8 compiler into .tools/
set -e
cd "$(dirname "$0")"
T=${TOOLS:-.tools}; mkdir -p "$T"
A="$T/android-all.jar"; D="$T/r8.jar"
[ -f "$A" ] || curl -fLo "$A" https://repo1.maven.org/maven2/org/robolectric/android-all/14-robolectric-10818077/android-all-14-robolectric-10818077.jar
[ -f "$D" ] || curl -fLo "$D" https://storage.googleapis.com/r8-releases/raw/8.9.35/r8.jar
rm -rf out; mkdir -p out/gen out/cls out/dex
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -A assets -I "$A" -F out/a.apk -0 arsc
javac -nowarn -Xlint:-options -source 11 -target 11 -cp "$A" -d out/cls $(find src out/gen -name '*.java')
java -cp "$D" com.android.tools.r8.D8 --release --min-api 26 --lib "$A" --output out/dex $(find out/cls -name '*.class')
(cd out/dex && aapt add ../a.apk classes.dex >/dev/null)
zipalign -f -p 4 out/a.apk out/b.apk
# Signing: set KEYSTORE and KS_PASS to your own key (alias "launchpad"). Never commit either one.
# An update only installs over an older copy signed with the same key.
if [ -z "$KEYSTORE" ]; then
  KEYSTORE=out/test.keystore; KS_PASS=testing123; export KS_PASS
  keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KS_PASS" -alias launchpad -keyalg RSA -keysize 2048 -validity 20000 -dname "CN=Test"
fi
export KS_PASS
apksigner sign --ks "$KEYSTORE" --ks-key-alias launchpad --ks-pass env:KS_PASS --out Launchpad.apk out/b.apk
apksigner verify Launchpad.apk && ls -l Launchpad.apk

#!/bin/sh
# Builds T9Tools-<version>.apk without Gradle or the Android SDK.
# Ubuntu: apt install default-jdk aapt apksigner zipalign curl. The first run downloads the Android 14 class library and the D8 compiler into .tools/
# Signing: KEYSTORE=<path to your keystore> KEYPASS=<password>. Without a key it only makes an unsigned test file, never a signed one.
set -e
cd "$(dirname "$0")"
T=${TOOLS:-.tools}; mkdir -p "$T"; A="$T/android-all.jar"; D="$T/r8.jar"
[ -f "$A" ] || curl -fLo "$A" https://repo1.maven.org/maven2/org/robolectric/android-all/14-robolectric-10818077/android-all-14-robolectric-10818077.jar
[ -f "$D" ] || curl -fLo "$D" https://storage.googleapis.com/r8-releases/raw/8.9.35/r8.jar
V=$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml)
rm -rf out/gen out/cls out/dex; mkdir -p out/gen out/cls out/dex
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -A assets -I "$A" -F out/a.apk -0 arsc
javac -nowarn -Xlint:-options -Xlint:-deprecation -source 11 -target 11 -cp "$A" -d out/cls $(find core android out/gen -name '*.java')
java -cp "$D" com.android.tools.r8.D8 --release --min-api 26 --lib "$A" --output out/dex $(find out/cls -name '*.class')
(cd out/dex && aapt add ../a.apk classes.dex >/dev/null)
zipalign -f -p 4 out/a.apk out/b.apk
[ -n "$KEYSTORE" ] || { echo "No KEYSTORE: built out/b.apk, unsigned"; exit 0; }
export KEYPASS
apksigner sign --ks "$KEYSTORE" --ks-key-alias app --ks-pass env:KEYPASS --out "T9Tools-$V.apk" out/b.apk
rm -f "T9Tools-$V.apk.idsig"; apksigner verify --print-certs "T9Tools-$V.apk" | grep SHA-256; ls -l "T9Tools-$V.apk"

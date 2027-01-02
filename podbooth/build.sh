#!/bin/sh
# Builds Podbooth-<version>.apk without Gradle or the Android SDK. Ubuntu: apt install default-jdk aapt apksigner zipalign maven
# TOOLS = folder for the Android 14 class library and R8 (fetched when missing). libs/ holds Media3 1.4.1 and Guava, see README.md.
# Signing: KEYSTORE=<t9tools.keystore> KEYPASS=<password>. Without a key it only makes an unsigned test file, never a new key.
set -e
cd "$(dirname "$0")"
T=${TOOLS:-.tools}; mkdir -p "$T"; A="$T/android-all.jar"; D="$T/r8.jar"
[ -f "$A" ] || curl -fLo "$A" https://repo1.maven.org/maven2/org/robolectric/android-all/14-robolectric-10818077/android-all-14-robolectric-10818077.jar
[ -f "$D" ] || curl -fLo "$D" https://storage.googleapis.com/r8-releases/raw/8.9.35/r8.jar
V=$(sed -n 's/.*versionName="\([^"]*\)".*/\1/p' AndroidManifest.xml); L=$(ls libs/*.jar | tr '\n' ':')
rm -rf out/gen out/cls out/dex; mkdir -p out/gen out/cls out/dex
aapt package -f -m -J out/gen -M AndroidManifest.xml -S res -A assets -I "$A" -F out/a.apk -0 arsc -0 webp
javac -nowarn -Xlint:-options -Xlint:-deprecation -source 11 -target 11 -cp "$L$A" -d out/cls $(find src out/gen -name '*.java') 2>&1 | grep -v -e Picked -e '^Note' -e 'warning: unknown enum' -e 'reason: class file' -e 'warning: Cannot find annotation' -e '^[0-9]* warning' || true
[ -f out/cls/com/t9tools/podbooth/MainActivity.class ]
# The Android library from Robolectric has no java.* classes. R8 must get them from the JDK, or it drops methods such as Runnable.run and the app stops at the start.
J=$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")
java -Xmx3g -cp "$D" com.android.tools.r8.R8 --release --min-api 26 --lib "$A" --lib "$J" --pg-conf keep.pro --output out/dex $(find out/cls -name '*.class') libs/*.jar 2>&1 > out/r8.log || true; grep -i -e error -e "Missing class java" out/r8.log && exit 1
(cd out/dex && aapt add ../a.apk classes.dex >/dev/null)
zipalign -f -p 4 out/a.apk out/b.apk
[ -n "$KEYSTORE" ] || { echo "No KEYSTORE: built out/b.apk, unsigned"; ls -l out/b.apk; exit 0; }
export KEYPASS
apksigner sign --ks "$KEYSTORE" --ks-key-alias app --ks-pass env:KEYPASS --out "Podbooth-$V.apk" out/b.apk
rm -f "Podbooth-$V.apk.idsig"; apksigner verify --print-certs "Podbooth-$V.apk" | grep SHA-256; ls -l "Podbooth-$V.apk"

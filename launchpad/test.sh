#!/bin/sh
# Runs the tests on a simulated Android 14 phone (Robolectric). Screenshots go to out/shots.
# RL = folder with lib/*.jar (Robolectric 4.16.1 and dependencies) and mon/ (androidx.test monitor classes).
set -e
cd "$(dirname "$0")"
A="$(realpath "${TOOLS:-.tools}/android-all.jar")"; : "${RL:?set RL}"
rm -rf out/tcls out/tres; mkdir -p out/tcls out/tres/com/android/tools out/sdk
ln -sf "$A" out/sdk/android-all-14-robolectric-10818077.jar
P=$(pwd)
printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_merged_assets=%s\nandroid_custom_package=com.t9tools.launchpad\n' "$P/out/b.apk" "$P/AndroidManifest.xml" "$P/assets" > out/tres/com/android/tools/test_config.properties
CP="out/tcls:out/tres:out/cls:$RL/mon:$(ls $RL/lib/*.jar | tr '\n' ':')"
javac -nowarn -proc:none -d out/tcls -cp "$CP$A" $(find test -name '*.java')
O=""; for m in java.lang java.lang.reflect java.util java.io java.net java.text jdk.internal.access jdk.internal.util.random; do O="$O --add-opens=java.base/$m=ALL-UNNAMED"; done
t() { java $O -Drobolectric.offline=true -Drobolectric.dependency.dir="$P/out/sdk" -Drobolectric.usePreinstrumentedJars=false $JOPTS -cp "$CP$A" com.t9tools.launchpad.Part "$1"; }
# ./test.sh name,name runs only those tests. Without names all of them run, in two halves side by side.
if [ -n "$1" ]; then t "$1"; exit; fi
R=0
t 0/2 > out/part0.log 2>&1 & A0=$!
t 1/2 > out/part1.log 2>&1 & A1=$!
wait $A0 || R=1
wait $A1 || R=1
cat out/part0.log out/part1.log
exit $R

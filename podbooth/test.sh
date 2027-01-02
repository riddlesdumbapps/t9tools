#!/bin/sh
# Runs the real app on a simulated Android 14 phone (Robolectric). Pictures go to out/shots. Build first.
# TOOLS = folder with android-all.jar and rl/lib/*.jar (Robolectric 4.16.1 and what it needs, without androidx.test).
# ./test.sh name,name runs only those tests; names given apart (./test.sh one two) run side by side.
set -e
cd "$(dirname "$0")"; P=$(pwd); T=$(realpath "${TOOLS:-.tools}"); A="$T/android-all.jar"
mkdir -p out/tcls out/tres/com/android/tools out/sdk out/shots out/gen; ln -sf "$A" out/sdk/android-all-14-robolectric-10818077.jar
printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_merged_assets=%s\nandroid_custom_package=com.t9tools.podbooth\n' "$P/out/b.apk" "$P/AndroidManifest.xml" "$P/assets" > out/tres/com/android/tools/test_config.properties
LIB=$(ls "$T"/rl/lib/*.jar | grep -v -e guava -e failureaccess | tr '\n' ':'):$(ls "$T"/rl/lib/guava*.jar "$T"/rl/lib/failureaccess*.jar libs/media3*.jar libs/collection*.jar | tr '\n' ':')
rm -rf out/tcls/*; javac -nowarn -proc:none -Xlint:-options -d out/tcls -cp "$LIB$A" $(find src out/gen test -name '*.java') 2>&1 | grep -A3 error || true
O=""; for m in java.lang java.lang.reflect java.util java.io java.net java.text jdk.internal.access jdk.internal.util.random; do O="$O --add-opens=java.base/$m=ALL-UNNAMED"; done
t() { java $O -Drobolectric.offline=true -Drobolectric.dependency.dir="$P/out/sdk" -Drobolectric.usePreinstrumentedJars=false -cp "out/tcls:out/tres:$LIB$A" com.t9tools.podbooth.Part "$1" 2>&1 | grep -v Picked; }
[ -n "$1" ] || set -- firstStart,playing endAndQueue,downloads,voices freshOnes,menus searching,charts,feeds
i=0; for x in "$@"; do i=$((i+1)); t "$x" > out/p$i.log & done; wait; i=0; for x in "$@"; do i=$((i+1)); cat out/p$i.log; done

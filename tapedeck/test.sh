#!/bin/sh
# Runs the real app on a simulated Android 14 phone (Robolectric), with the 3D picture drawn by the computer's OpenGL ES (Mesa). Pictures go to out/shots.
# TOOLS = folder with android-all.jar, the lwjgl jars and rl/lib/*.jar (Robolectric 4.16.1 and what it needs, without androidx.test).
# ./test.sh name,name runs only those tests; names given apart (./test.sh one two) run side by side.
set -e
cd "$(dirname "$0")"; P=$(pwd); T=$(realpath "${TOOLS:-.tools}"); A="$T/android-all.jar"
mkdir -p out/tcls out/tres/com/android/tools out/sdk out/shots out/gen; ln -sf "$A" out/sdk/android-all-14-robolectric-10818077.jar
printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_merged_assets=%s\nandroid_custom_package=com.t9tools.tapedeck\n' "$P/out/b.apk" "$P/AndroidManifest.xml" "$P/assets" > out/tres/com/android/tools/test_config.properties
printf 'doNotAcquirePackages=org.lwjgl\n' > out/tres/x.properties
LIB=$(ls "$T"/rl/lib/*.jar "$T"/lwjgl*.jar | tr '\n' ':')
rm -rf out/tcls/*; javac -nowarn -proc:none -Xlint:-options -d out/tcls -cp "$LIB$A" $(find src out/gen test -name '*.java') 2>&1 | grep -v -e Picked -e '^Note' || true
O=""; for m in java.lang java.lang.reflect java.util java.io java.net java.text jdk.internal.access jdk.internal.util.random; do O="$O --add-opens=java.base/$m=ALL-UNNAMED"; done
t() { EGL_PLATFORM=surfaceless LP_NUM_THREADS=2 java $O -Drobolectric.offline=true -Drobolectric.dependency.dir="$P/out/sdk" -Drobolectric.usePreinstrumentedJars=false -cp "out/tcls:out/tres:$LIB$A" com.t9tools.tapedeck.Part "$1" 2>&1 | grep -v Picked; }
if [ -n "$1" ]; then i=0; for x in "$@"; do i=$((i+1)); t "$x" > out/p$i.log & done; wait; i=0; for x in "$@"; do i=$((i+1)); cat out/p$i.log; done; exit; fi
# everything, in four parts side by side
t firstStart,library,empty,sound,typing,menuPages,anotherTapeOpensOnce,quietWhenPaused,mixHifi > out/1.log & t browse,playing,covers,mixDaylight > out/2.log & t sidesTurnByThemselves,shells,hifi > out/3.log & t manyTapes,mixtapes,mixMidnight,daylight > out/4.log & wait
cat out/1.log out/2.log out/3.log out/4.log

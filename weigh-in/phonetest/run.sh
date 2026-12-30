#!/bin/bash
# Needs: RL = a folder with lib/ (Robolectric 4.16.1, JUnit 4.13.2 and what they depend on, from Maven Central),
# sdk/ (android-all-14-robolectric-10818077.jar, from Maven Central) and mon/ (compiled androidx.test monitor classes).
# Run build.sh first. Runs the three sets side by side.
cd "$(dirname "$0")/.."; R="${RL:?set RL}"; A=$R/sdk/android-all-14-robolectric-10818077.jar
rm -rf out/tc out/tr; mkdir -p out/tc out/tr/com/android/tools
apk=$(ls $PWD/*.apk|head -1)
printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_merged_assets=%s\nandroid_custom_package=com.t9tools.%s\n' $apk $PWD/AndroidManifest.xml $PWD/assets weighin > out/tr/com/android/tools/test_config.properties
CP="out/tc:out/tr:$R/mon:$(ls $R/lib/*.jar libs/*.jar 2>/dev/null|tr '\n' ':')$A"
J=$(find /usr/lib/android-sdk/platforms/android-23 /usr/share/java -name 'android.jar' -o -name 'com.android.android-23*.jar' | head -1)
[ -d stubs ] && cp -r out/apk/stubs/. out/tc/; javac -nowarn -proc:none -d out/tc -cp "$(ls libs/*.jar 2>/dev/null|tr '\n' ':')out/tc:$J" $(find core android gen out/gen -name '*.java' 2>/dev/null) 2>&1 | grep -A3 error
javac -nowarn -proc:none -d out/tc -cp "$CP" phonetest/*.java 2>&1 | grep -A3 error
O=""; for m in java.lang java.lang.reflect java.util java.io java.net java.text jdk.internal.access jdk.internal.util.random; do O="$O --add-opens=java.base/$m=ALL-UNNAMED"; done
for t in ${@:-CoachTap PhoneVet ShareVet}; do { timeout 300 java $O -Drobolectric.offline=true -Drobolectric.dependency.dir=$R/sdk -Drobolectric.usePreinstrumentedJars=false -cp "$CP" org.junit.runner.JUnitCore com.t9tools.weighin.$t 2>&1 | grep -v "Picked up\|^WARN" | head -40 > out/$t.txt; } & done; wait; cat out/CoachTap.txt out/PhoneVet.txt out/ShareVet.txt

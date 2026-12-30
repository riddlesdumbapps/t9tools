#!/bin/bash
# Runs the real app, as built, on a simulated Android 14 (Robolectric): alarms, notifications, permission, keys. Needs Maven and internet the first time.
# Run ../build.sh first. The jars go in work/ and are big (350 MB).
set -e; cd "$(dirname "$0")"; mkdir -p work/deps work/cls/com/android/tools; W=$PWD/work; SDK=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
if [ ! -f $W/cp.txt ]; then
  mvn -q dependency:build-classpath -Dmdep.outputFile=$W/raw.txt; N=""; i=0
  for f in $(tr ':' '\n' < $W/raw.txt); do case $f in *android-all*) cp $f $W/deps/;; *.aar) i=$((i+1)); mkdir -p $W/aar/$i; unzip -qo $f classes.jar -d $W/aar/$i; N=$N:$W/aar/$i/classes.jar;; *) N=$N:$f;; esac; done; echo ${N#:} > $W/cp.txt
fi
J=android-all-instrumented-15-robolectric-12650502-i7; [ -f $W/deps/$J.jar ] || curl -f --retry 5 -o $W/deps/$J.jar https://repo1.maven.org/maven2/org/robolectric/android-all-instrumented/15-robolectric-12650502-i7/$J.jar
cp -r ../out/apk/cls/. $W/cls/; CP=$(cat $W/cp.txt)
printf 'android_resource_apk=%s\nandroid_merged_manifest=%s\nandroid_merged_assets=\nandroid_custom_package=com.t9tools.todo\n' "$(ls $PWD/../To-Do-*.apk | tail -1)" "$PWD/../AndroidManifest.xml" > $W/cls/com/android/tools/test_config.properties
javac -nowarn --release 17 -cp "$(ls $W/deps/*-14-*.jar):$W/cls:$CP" -d $W/cls src/*.java
cd $W; java -Drobolectric.offline=true -Drobolectric.dependency.dir=$W/deps -cp "cls:$CP:$SDK" org.junit.runner.JUnitCore com.t9tools.todo.PhoneTest

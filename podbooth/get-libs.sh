#!/bin/sh
# Fetches the libraries build.sh needs into libs/: Media3 and AndroidX from Google, Guava from Maven Central. All Apache 2.0.
set -e
cd "$(dirname "$0")"; mkdir -p libs; G=https://dl.google.com/dl/android/maven2/androidx; M=https://repo1.maven.org/maven2/com/google/guava; T=$(mktemp -d)
for m in common container database datasource decoder exoplayer extractor; do
    curl --retry 5 -fsSLo "$T/a.aar" $G/media3/media3-$m/1.4.1/media3-$m-1.4.1.aar; unzip -qop "$T/a.aar" classes.jar > libs/media3-$m-1.4.1.jar
done
curl --retry 5 -fsSLo libs/annotation-1.3.0.jar $G/annotation/annotation/1.3.0/annotation-1.3.0.jar
curl --retry 5 -fsSLo libs/collection-1.2.0.jar $G/collection/collection/1.2.0/collection-1.2.0.jar
curl --retry 5 -fsSLo libs/guava-33.0.0-android.jar $M/guava/33.0.0-android/guava-33.0.0-android.jar
curl --retry 5 -fsSLo libs/failureaccess-1.0.2.jar $M/failureaccess/1.0.2/failureaccess-1.0.2.jar
rm -rf "$T"; ls libs

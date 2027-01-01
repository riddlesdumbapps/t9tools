#!/bin/bash
# bash build.sh arm64|x64   (run from the CoMaps folder; arm64 is for the phone, x64 for the emulator)
cd android && SKIP_MAP_DOWNLOAD=1 SKIP_GENERATE_SYMBOLS=1 SKIP_GENERATE_DRULES=1 \
  ./gradlew "-P$1" -x executeConfigureScript --console=plain :atlas:assembleRelease && ls atlas/build/outputs/apk/release/

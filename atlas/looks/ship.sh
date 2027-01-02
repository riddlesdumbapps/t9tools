#!/bin/bash
# COMAPS=/path/to/comaps bash ship.sh : makes every look and puts them in Atlas' assets. Needs Python with protobuf, numpy and Pillow.
cd "$(dirname "$0")"; A=${1:-$COMAPS/android/atlas/src/main/assets}; mkdir -p "$A"; rm -rf "$A/looks" "$A/symbols" "$A"/drules*
python3 looks.py >/dev/null; python3 icons.py
for n in clean night; do k=$([ $n = night ] && echo dark || echo light); cp w/$n/data/drules_proto_default_$k.bin "$A/"; (cd w/$n/out && cp -r --parents symbols/hdpi/$k symbols/xhdpi/$k "$A/"); done
for p in fresh:bright bold:contrast paper:paper; do o="$A/looks/${p#*:}"; mkdir -p "$o"; cp w/${p%:*}/data/drules_proto_default_light.bin "$o/"; cp -r w/${p%:*}/out/symbols "$o/"; done; du -sh "$A"/*

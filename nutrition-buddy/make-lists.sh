#!/bin/bash
# Rebuilds assets/ca.pack and assets/us.pack from the newest CodeJetNet/food-data release. Needs curl, unzip, python3, java.
set -e; cd "$(dirname "$0")"; mkdir -p out/cls out/lists assets; U=https://github.com/CodeJetNet/food-data/releases/latest/download
DAY=$(( $(date -u -d "$(curl -sSL $U/manifest.json | python3 -c 'import json,sys;print(json.load(sys.stdin)["builtAt"][:10])')" +%s) / 86400 ))
javac -nowarn --release 8 -d out/cls core/com/t9tools/nutrition/{Food,Pack}.java desktop/MakePack.java
for c in CA:ca:generic US:us:plain; do IFS=: read C f k <<< "$c"; curl -sSL -o out/lists/$f.zip $U/foods-$C.zip; unzip -qo out/lists/$f.zip -d out/lists; python3 desktop/dump.py out/lists/foods-$C.db $k | java -cp out/cls com.t9tools.nutrition.MakePack assets/$f.pack $DAY; done

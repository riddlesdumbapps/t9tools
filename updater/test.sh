#!/bin/bash
# Runs the checks on a computer, and leaves pictures of every screen in out/shots. Needs a JDK (11 or newer) and Python with Pillow.
cd "$(dirname "$0")"; rm -rf out/cls-pc out/shots; mkdir -p out/cls-pc out/shots out/pics
python3 - <<'P' || exit 1
import glob, os
from PIL import Image
for f in glob.glob("store/*.webp") + ["assets/lid.webp"]:
    o = "out/pics/" + os.path.basename(f).replace(".webp", "") + ".png"
    if not os.path.exists(o) or os.path.getmtime(o) < os.path.getmtime(f): Image.open(f).convert("RGBA").save(o, compress_level=1)
P
javac -nowarn --release 11 -d out/cls-pc core/com/t9tools/updater/*.java desktop/*.java 2>&1 | grep -A3 "error" && exit 1
for p in 0 1 2; do java -Djava.awt.headless=true -cp out/cls-pc com.t9tools.updater.Checks out/shots ../updates.txt out/pics $p > out/check$p.txt 2>&1 & done; wait      # two screen sizes, and the rest
cat out/check?.txt | grep -v "^Picked up" | sort | uniq -c | sort -rn | head -40

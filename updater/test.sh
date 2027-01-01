#!/bin/bash
# Runs the checks on a computer, and leaves pictures of every screen in out/shots. Needs a JDK (11 or newer) and the Roboto font (apt install fonts-roboto-unhinted).
# Optional: a folder of icons named <package>.png for the pictures.
cd "$(dirname "$0")"; rm -rf out/cls-pc out/shots; mkdir -p out/cls-pc out/shots out/icons
javac -nowarn --release 11 -d out/cls-pc core/com/t9tools/updater/*.java desktop/*.java 2>&1 | grep -A3 "error" && exit 1
java -Djava.awt.headless=true -cp out/cls-pc com.t9tools.updater.Checks out/shots ../updates.txt out/icons 2>&1 | grep -v "^Picked up" | sort | uniq -c | sort -rn | head -40

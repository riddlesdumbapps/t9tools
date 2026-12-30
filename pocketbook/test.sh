#!/bin/bash
# Runs the checks on a computer. Needs only a JDK (17 or newer).
cd "$(dirname "$0")"; P=com.t9tools.pocketbook; D=${P//.//}; CP=out/cls
rm -rf out/cls out/shots; mkdir -p out/cls out/shots
javac -nowarn --release 8 -cp "$CP" -d out/cls core/$D/*.java desktop/*.java 2>&1 | grep -A2 "error" && exit 1
for t in Checks New Talk Days Vet; do ( r=$(java -Djava.awt.headless=true -cp "$CP" $P.$t out/shots 2>&1 | grep "FAIL\|OVERFLOW\|failures\|Exception" | sort | uniq -c | sort -rn | head -20); echo "$r" ) & done; wait      # side by side; each says "failures: 0"

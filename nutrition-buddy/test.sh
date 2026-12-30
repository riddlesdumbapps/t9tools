#!/bin/bash
# Runs the checks on a computer, all sets side by side. Needs only a JDK (17 or newer). Give names to run only those, like: bash test.sh Four Days
cd "$(dirname "$0")"; P=com.t9tools.nutrition; D=${P//.//}; CP=out/cls:libs/zxing-core.jar; SETS=${*:-Checks New Photo Talk Days Vet Answers Weeks Cheers Four}
rm -rf out/cls; mkdir -p out/cls out/shots
javac -nowarn --release 8 -cp "$CP" -d out/cls core/$D/*.java desktop/*.java 2>&1 | grep -A2 "error" && exit 1
for t in $SETS; do { java -Xmx1g -Djava.awt.headless=true -cp "$CP" $P.$t out/shots > out/$t.log 2>&1; date +%T >> out/$t.log; grep "FAIL\|OVERFLOW\|failures\|Exception" out/$t.log | sort | uniq -c | sort -rn | head -20 > out/$t.txt; } & done; wait
for t in $SETS; do echo "$t:"; cat out/$t.txt; done

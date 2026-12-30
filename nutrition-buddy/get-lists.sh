#!/bin/bash
# Copies the food lists out of the finished app, so they don't need to be downloaded and rebuilt.
set -e; cd "$(dirname "$0")"; unzip -o "${1:-Nutrition-Buddy-4.0.apk}" "assets/*.pack"; ls -la assets

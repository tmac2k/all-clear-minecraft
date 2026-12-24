#!/bin/sh
# Plays the whole story line through the real quest book, headless (no game window). Run from anywhere.
#   sh tools/playthrough.sh <folder with the FTB jars: an installed pack's mods folder, only read>
set -e
root=$(cd "$(dirname "$0")/.." && pwd)
from=$1
[ -d "$from" ] || { echo "Give the mods folder of an installed All Clear pack."; exit 1; }
run="$root/mod/build/playthrough"
rm -rf "$run/mods" "$run/config/ftbquests" "$run/world"
mkdir -p "$run/mods" "$run/config/ftbquests"
for j in architectury ftb-library ftb-teams ftb-quests; do cp "$from/$j"-*.jar "$run/mods/"; done
cp -r "$root/pack/config/ftbquests/quests" "$run/config/ftbquests/"
cd "$root/mod" && ./gradlew runPlaythrough

#!/bin/sh
# Are the drawers in our stations visible, and are old worlds' put right? With the real Functional Storage, no game window.
#   sh tools/drawer-check.sh <an installed pack's mods folder, only read>
set -e
root=$(cd "$(dirname "$0")/.." && pwd)
from=$1
[ -d "$from" ] || { echo "Give the mods folder of an installed All Clear pack."; exit 1; }
run="$root/mod/build/drawers"
rm -rf "$run/mods" "$run/world"
mkdir -p "$run/mods"
for j in functionalstorage-1.21.1 titanium; do cp "$from/$j"-*.jar "$run/mods/"; done
cd "$root/mod" && ./gradlew runDrawerCheck

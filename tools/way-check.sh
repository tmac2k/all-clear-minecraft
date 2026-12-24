#!/bin/sh
# Do the objective cards' arrows find real places? Makes a normal world with the pack's structure mods, headless (no
# game window), looks for each place from two spots and prints what it found. Run from anywhere.
#   sh tools/way-check.sh <an installed pack's mods folder, only read> [seed]
set -e
root=$(cd "$(dirname "$0")/.." && pwd)
from=$1
[ -d "$from" ] || { echo "Give the mods folder of an installed All Clear pack."; exit 1; }
run="$root/mod/build/waycheck"
rm -rf "$run/mods" "$run/world"
mkdir -p "$run/mods"
for j in DungeonsArise YungsApi YungsBetterStrongholds appliedenergistics2 guideme; do cp "$from/$j"-*.jar "$run/mods/"; done
echo "eula=true" > "$run/eula.txt"
printf 'online-mode=false\nserver-port=25599\nserver-ip=127.0.0.1\nlevel-seed=%s\n' "${2:-20261224}" > "$run/server.properties"
cd "$root/mod" && ./gradlew runWayCheck > "$run/out.log" 2>&1 || true
grep -h "\[WAYCHECK\]" "$run/out.log" || { echo "No answer: see $run/out.log"; exit 1; }
! grep -q "\[WAYCHECK\] WRONG\|\[WAYCHECK\].*NONE" "$run/out.log"

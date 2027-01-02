#!/bin/sh
# Can the machines on the Porchlight and CANOPY be taken, and the hull, doors and controls not? With the real mods' wrenches and machines, no game window.
#   sh tools/wrench-check.sh <an installed pack's mods folder, only read>
set -e
root=$(cd "$(dirname "$0")/.." && pwd)
from=$1
[ -d "$from" ] || { echo "Give the mods folder of an installed All Clear pack."; exit 1; }
run="$root/mod/build/wrench"
rm -rf "$run/mods" "$run/world"
mkdir -p "$run/mods"
for j in create-1.21.1 Mekanism-1.21.1 MekanismGenerators-1.21.1 Powah appliedenergistics2 refinedstorage-neoforge guideme cloth-config; do cp "$from/$j"-*.jar "$run/mods/"; done
cd "$root/mod" && ./gradlew runWrenchCheck

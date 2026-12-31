#!/bin/sh
# Runs the CRADLE-01 lab checks on a real server with ALL the pack's mods: no game window, nothing downloaded.
# The mods are copied from an installed All Clear pack, which is only read.
#   sh tools/cradle-check.sh <installed pack's mods folder> <checks, comma separated> [flat|normal] [seed] [keep]
# "keep" goes on with the world the last run left (for "does it survive a restart").
# One at a time: it uses up to 8 GB of memory.
set -e
root=$(cd "$(dirname "$0")/.." && pwd)
from=$1; checks=$2; kind=${3:-flat}; seed=${4:-20261231}
[ -d "$from" ] && [ -n "$checks" ] || { sed -n '2,7p' "$0"; exit 1; }
run="$root/mod/build/cradle"
rm -f "$run/ask.txt" "$run/out.log"
mkdir -p "$run/mods"
[ "$5" = keep ] || rm -rf "$run/world"
# An old save to try things in: CRADLE_WORLD=<its folder>. A copy; the save itself is only read.
[ -z "$CRADLE_WORLD" ] || { rm -rf "$run/world"; cp -r "$CRADLE_WORLD" "$run/world"; rm -f "$run/world/session.lock"; }
want="$run/want.txt"; : > "$want"
for t in "$root"/pack/mods/*.pw.toml; do
    n=$(basename "$t" .pw.toml)
    side=$(sed -n "s/^side = [\"']\([a-z]*\).*/\1/p" "$t" | head -1)
    file=$(sed -n "s/^filename = [\"']\(.*\)[\"']\$/\1/p" "$t" | tr -d '\r' | head -1)
    [ "$side" = client ] && continue
    # The same three the server pack leaves out; and what the dev setup already brings itself.
    case "$n" in no-chat-reports|no-chat-restrictions|not-enough-animations) continue;; esac
    # Formations (someone else's ruins) asks for a client class in a dev setup and stops the server; the lab uses none of it.
    case "$n" in formations*) continue;; esac
    case "$file" in allclear-*|geckolib-*|immersive_aircraft-*|jei-*) continue;; *.jar) ;; *) continue;; esac
    [ -f "$from/$file" ] || { echo "Not in $from: $file"; exit 1; }
    echo "$file" >> "$want"
    [ -f "$run/mods/$file" ] || cp "$from/$file" "$run/mods/"
done
for j in "$run"/mods/*.jar; do grep -qxF "$(basename "$j")" "$want" || rm "$j"; done
rm -rf "$run/config" "$run/kubejs" "$run/defaultconfigs"
cp -r "$root/pack/config" "$root/pack/kubejs" "$root/pack/defaultconfigs" "$run/"
echo "eula=true" > "$run/eula.txt"
{ printf 'online-mode=false\nserver-port=25598\nserver-ip=127.0.0.1\nlevel-seed=%s\nmax-tick-time=-1\nview-distance=8\nspawn-protection=0\n' "$seed"
  [ "$kind" = flat ] && printf 'level-type=minecraft\\:flat\ngenerate-structures=false\n' || true; } > "$run/server.properties"
echo "$(wc -l < "$want") mods; checks: $checks; $kind world"
cd "$root/mod" && ./gradlew runCradleCheck -Pcradle="$checks" > "$run/out.log" 2>&1 || true
grep -aq "\[CRADLE\]" "$run/out.log" || { echo "No answer: see $run/out.log"; grep -aE "error:|Caused by|Failed to start" "$run/out.log" | sort -u | head -5; exit 1; }
grep -ah "\[CRADLE\]" "$run/out.log" | sed 's/.*\[CRADLE\]/[CRADLE]/'
grep -aq "\[CRADLE\] DONE" "$run/out.log" || { echo "Did not finish: see $run/out.log"; exit 1; }
! grep -aq "\[CRADLE\] FAIL" "$run/out.log"

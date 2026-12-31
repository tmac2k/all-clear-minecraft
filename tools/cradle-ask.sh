#!/bin/sh
# Asks a lab server left up by "cradle-check.sh <mods> serve" to run some checks, compiled afresh. "stop" ends it.
#   sh tools/cradle-ask.sh <checks> [seconds to wait for the answer] [lines of an error to show]
# Several people may ask at once: each waits its turn, up to five minutes.
root=$(cd "$(dirname "$0")/.." && pwd); run="$root/mod/build/cradle"; log="$run/out.log"; turn="$run/turn"
[ "$1" = stop ] && { echo stop > "$run/ask.txt"; exit; }
i=0
until mkdir "$turn" 2>/dev/null; do
    # A turn nobody ended: its owner was cut off.
    [ -n "$(find "$turn" -maxdepth 0 -mmin +12 2>/dev/null)" ] && rmdir "$turn" 2>/dev/null
    i=$((i + 1)); [ $i -gt 300 ] && { echo "Somebody else's check is still running; try again"; exit 1; }
    sleep 1
done
trap 'rmdir "$turn" 2>/dev/null' EXIT
trap 'exit 1' INT TERM HUP
out=$(cd "$root/mod" && ./gradlew compileJava -q 2>&1) || { echo "$out" | grep -A2 error: ; exit 1; }
[ -f "$run/ask.txt" ] && { echo "Still busy, or not up"; exit 1; }
from=$(wc -c < "$log"); echo "$1" > "$run/ask.txt.new"; mv "$run/ask.txt.new" "$run/ask.txt"
i=0
until tail -c +$((from + 1)) "$log" | grep -aq "\[CRADLE\] LOT\|\[CRADLE\] FAIL asking"; do
    i=$((i + 1)); [ $i -gt ${2:-90} ] && { echo "No answer in ${2:-90} s"; break; }
    sleep 1
done
tail -c +$((from + 1)) "$log" | grep -a "\[CRADLE\]" | sed 's/.*\[CRADLE\]/[CRADLE]/'
tail -c +$((from + 1)) "$log" | grep -a -A8 "Lab check .* broke" | cut -c1-220 | head -${3:-20}
exit 0

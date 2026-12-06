#!/bin/sh
# Regenerates the quest book into pack/config/ftbquests/quests. Run from anywhere.
set -e
here=$(cd "$(dirname "$0")" && pwd)
tmp=$(mktemp -d)
javac -d "$tmp" "$here"/*.java
java -cp "$tmp" BuildQuests "$here/../pack/config/ftbquests/quests"
rm -rf "$tmp"
# Story events the mod awards in code but no quest listens for still need their advancement, or the
# award silently fails. Write any that are missing (test-only names excluded).
adv="$here/../mod/src/main/resources/data/allclear/advancement/story"
grep -rhoE 'award\((player|p|breaker), "[a-z_0-9]+"\)' "$here/../mod/src/main/java/com/tmac2k/allclear/story" "$here/../mod/src/main/java/com/tmac2k/allclear/block" \
  | grep -oE '"[a-z_0-9]+"' | tr -d '"' | sort -u | while read e; do
  [ -f "$adv/$e.json" ] || { printf '{\n  "criteria": { "done": { "trigger": "minecraft:impossible" } },\n  "requirements": [["done"]]\n}\n' > "$adv/$e.json"; echo "Added code-only story event $e"; }
done

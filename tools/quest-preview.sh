#!/bin/sh
# Pictures of every quest page and a layout lint, without the game. Writes PNGs to the folder given
# (default: tools/shots/quest-preview). Run from anywhere.
set -e
here=$(cd "$(dirname "$0")/../quests" && pwd)
out=${1:-"$here/../tools/shots/quest-preview"}
tmp=$(mktemp -d)
javac -d "$tmp" "$here"/*.java
BOOK_CHECKS=warn java -cp "$tmp" Preview "$out"
rm -rf "$tmp"

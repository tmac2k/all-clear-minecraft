#!/bin/sh
# Pictures of a check, twelve to a sheet: picture-sheet.sh <prefix> <ending> <name> [columns] [width] [per sheet]
#   sh tools/picture-sheet.sh prop_ 7-cutaway props
root=$(cd "$(dirname "$0")/.." && pwd); cd "$root/mod/build/cradle/views" || exit 1; mkdir -p ../sheets
i=0; for l in $(ls "$1"*-"$2".png | xargs -n "${6:-12}" | tr ' ' ','); do i=$((i + 1))
    powershell -NoProfile -ExecutionPolicy Bypass -File "$(cygpath -w "$root/tools/picture-sheet.ps1")" -Out "$(cygpath -w "$root/mod/build/cradle/sheets/$3-$i.png")" -Columns "${4:-3}" -Width "${5:-620}" $(echo "$l" | tr ',' ' ') < /dev/null &
done; wait; ls "$root/mod/build/cradle/sheets/$3"-*

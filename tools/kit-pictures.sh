#!/bin/sh
# The kit page's pictures, from the last run of kit-shells, kit-parts and kit-props:
#   sh tools/kit-pictures.sh <folder for the .jpg files> <the kit page, which says which set is of which kind>
root=$(cd "$(dirname "$0")/.." && pwd); root=$(cygpath -m "$root"); out=$(cygpath -m "$1"); page=$(cygpath -m "$2")
tmp="$root/mod/build/cradle/sheets/kit"; mkdir -p "$tmp"
cd "$root/mod/build/cradle/views" || exit 1
sheet() { # name columns width files
    n=$1; c=$2; w=$3; shift 3
    powershell -NoProfile -ExecutionPolicy Bypass -File "$root/tools/picture-sheet.ps1" -Out "$tmp/$n.png" -Columns "$c" -Width "$w" "$@" </dev/null
    powershell -NoProfile -Command "Add-Type -AssemblyName System.Drawing; \$b = [Drawing.Image]::FromFile('$tmp/$n.png'); \$p = [Drawing.Imaging.EncoderParameters]::new(1); \$p.Param[0] = [Drawing.Imaging.EncoderParameter]::new([Drawing.Imaging.Encoder]::Quality, [long]85); \$b.Save('$out/$n.jpg', ([Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | ? MimeType -eq 'image/jpeg'), \$p); \$b.Dispose()" </dev/null
}
sheet bays 3 620 part_bay_*-7-cutaway.png &
sheet ceilings 3 620 shell_*-7-cutaway.png &
sheet floors 3 520 part_floor_*-7-cutaway.png &
wait
sheet doors-lights-works 2 900 part_door_*-7-cutaway.png part_light_*-7-cutaway.png part_sign_*-7-cutaway.png part_work_*-7-cutaway.png &
i=1
for kind in $(sed -n 's/^### .*(`\([a-z]*\)`, .*/\1/p' "$page"); do
    files=$(tr -d '\r' < "$page" | awk -v k="$kind" '/^## /{on = 0} /^### /{on = index($0, "`" k "`")} on && /^\| `/{split($0, a, "`"); gsub("-", "_", a[2]); print "prop_" a[2] "-7-cutaway.png"}')
    sheet "props-$kind" 3 560 $files &
    i=$((i + 1)); [ $((i % 4)) = 0 ] && wait
done
wait

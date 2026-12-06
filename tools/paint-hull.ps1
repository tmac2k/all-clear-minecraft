# Paints the Pilgrim hull textures (16x16) and their LabPBR specular maps.
#   powershell -ExecutionPolicy Bypass -File tools\paint-hull.ps1
#
# One panel per block, defined only by a soft bevel (light top/left edge, dark bottom/right edge): no
# mid-line and no rust specks, so a wall of them reads as panelled metal, not brick. Separate top, side
# and bottom values give every block the target's light-roof / mid-flank / dark-belly structure.
# Variants (vent, streak, inset) are picked at random by the blockstate. Torn plate is opaque, its tear
# touching the top edge so a run of torn blocks along a rim joins into one jagged edge.
Add-Type -AssemblyName System.Drawing
$out = Join-Path (Split-Path $PSScriptRoot -Parent) 'mod\src\main\resources\assets\allclear\textures\block'

function C([string]$hex) { [System.Drawing.ColorTranslator]::FromHtml($hex) }
function Shade($c, [int]$d) {
    [System.Drawing.Color]::FromArgb(255, [Math]::Max(0, [Math]::Min(255, $c.R + $d)), [Math]::Max(0, [Math]::Min(255, $c.G + $d)), [Math]::Max(0, [Math]::Min(255, $c.B + $d)))
}

# A bevelled panel: base with +-3 value noise in 2x2 clumps, highlight top row / left column, shadow
# bottom row / right column. Returns a 16x16 array of colours and a parallel roughness mask.
function New-Panel($base, $hi, $sh, [int]$seed) {
    $r = New-Object System.Random $seed
    $px = New-Object "object[]" 256
    $edge = New-Object "bool[]" 256
    $clump = @{}
    for ($y = 0; $y -lt 16; $y++) {
        for ($x = 0; $x -lt 16; $x++) {
            $k = "$([int]($x / 2)),$([int]($y / 2))"
            if (-not $clump.ContainsKey($k)) { $clump[$k] = $r.Next(-3, 4) }
            $c = Shade $base $clump[$k]
            if ($y -eq 0 -or $x -eq 0) { $c = $hi; $edge[$x + 16 * $y] = $true }
            if ($y -eq 15 -or $x -eq 15) { $c = $sh; $edge[$x + 16 * $y] = $true }
            $px[$x + 16 * $y] = $c
        }
    }
    return @{ px = $px; edge = $edge }
}

function Save-Panel($p, [string]$name, [int]$smooth = 140) {
    $bmp = New-Object System.Drawing.Bitmap 16, 16
    $spec = New-Object System.Drawing.Bitmap 16, 16
    for ($y = 0; $y -lt 16; $y++) {
        for ($x = 0; $x -lt 16; $x++) {
            $bmp.SetPixel($x, $y, $p.px[($x) + 16 * ($y)])
            $s = if ($p.edge[($x) + 16 * ($y)]) { 60 } else { $smooth }
            $spec.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $s, 25, 0))
        }
    }
    $bmp.Save((Join-Path $out "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $spec.Save((Join-Path $out "${name}_s.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose(); $spec.Dispose()
}

function Set-Px($p, [int]$x, [int]$y, $c) { $p.px[$x + 16 * $y] = $c }
function Add-Rivets($p, $c) { $p.px[(2) + 16 * (13)] = $c; $p.px[(13) + 16 * (13)] = $c }

# ---- white plate: flank about 60 L* under a roof about 80. Only a soft bottom/right seam, no highlight
# line, and a seamless "field" variant so neighbouring plates merge into 2-4 block panels.
$side = @{ base = C '#A9A49A'; hi = C '#A9A49A'; sh = C '#98938A' }
$p = New-Panel $side.base $side.base $side.base 13; Save-Panel $p 'hull_plate_field'
$p = New-Panel $side.base $side.hi $side.sh 1; Add-Rivets $p (C '#9A958C'); Save-Panel $p 'hull_plate'
$p = New-Panel $side.base $side.hi $side.sh 2; Add-Rivets $p (C '#9A958C')
for ($y = 10; $y -le 12; $y++) { for ($x = 7; $x -le 12; $x += 2) { Set-Px $p $x $y (C '#7E7970'); $p.edge[$x + 16 * $y] = $true } }
Save-Panel $p 'hull_plate_vent'
$p = New-Panel $side.base $side.hi $side.sh 3
foreach ($s in @(@(3, 11), @(9, 7), @(12, 9))) { for ($y = 0; $y -le $s[1]; $y++) { foreach ($dx in 0, 1, 2) { Set-Px $p ($s[0] + $dx) $y (C '#9C978D') } } }
Save-Panel $p 'hull_plate_streak'
$p = New-Panel $side.base $side.hi $side.sh 4
for ($i = 3; $i -le 12; $i++) { foreach ($c in @(@($i, 3), @($i, 12), @(3, $i), @(12, $i))) { Set-Px $p $c[0] $c[1] (C '#9A958B') } }
Save-Panel $p 'hull_plate_inset'
$p = New-Panel (C '#D3CEC3') (C '#E0DBD1') (C '#A9A49B') 5; Save-Panel $p 'hull_plate_top' 150
$p = New-Panel (C '#6A665F') (C '#6A665F') (C '#55524C') 6; Save-Panel $p 'hull_plate_bottom' 90
# Worn top for walked-on plate (the ramp): a step darker than the roof, scuffed along the walking line.
$p = New-Panel (C '#9E998F') (C '#9E998F') (C '#8A857C') 14
for ($y = 0; $y -le 15; $y++) { foreach ($x in 6, 7, 9) { if (($y + $x) % 3 -ne 0) { Set-Px $p $x $y (C '#8F8A81') } } }
Save-Panel $p 'hull_plate_worn' 100


# ---- grimy and scorched plate
# Grimy: a soft bottom-up gradient so the low flank reads as one dirty band, not another tile.
$p = New-Panel (C '#98938A') (C '#98938A') (C '#8B867D') 7
for ($y = 0; $y -le 15; $y++) { for ($x = 0; $x -le 15; $x++) { Set-Px $p $x $y (Shade $p.px[$x + 16 * $y] ([int](-14 * $y / 15.0))) } }
foreach ($s in @(@(5, 7), @(11, 4))) { for ($y = 15 - $s[1]; $y -le 15; $y++) { Set-Px $p $s[0] $y (C '#7C776E') } }   # one or two drips of uneven length
Save-Panel $p 'hull_plate_grimy' 110
$p = New-Panel (C '#6D6861') (C '#8C877E') (C '#4E4943') 8
for ($y = 1; $y -le 14; $y++) {
    $t = $y / 15.0
    for ($x = 1; $x -le 14; $x++) {
        $c = $p.px[($x) + 16 * ($y)]
        $p.px[($x) + 16 * ($y)] = Shade $c ([int](16 - 32 * $t))
    }
}
# A soft diagonal soot falloff and a few scattered specks (no clusters: in a grid those read as dice).
for ($y = 0; $y -le 15; $y++) { for ($x = 0; $x -le 15; $x++) { Set-Px $p $x $y (Shade $p.px[$x + 16 * $y] ([int](-($x + $y) * 0.8 + 8))) } }
foreach ($s in @(@(3, 9), @(12, 5), @(8, 13))) { Set-Px $p $s[0] $s[1] (C '#3A3631') }
Save-Panel $p 'hull_plate_scorched' 70

# ---- dark hull plate: belly, couplings, struts and housings (metal, not stone)
$p = New-Panel (C '#3C3F44') (C '#3C3F44') (C '#2B2D31') 15; Save-Panel $p 'hull_plate_dark' 120

# ---- helmet visor: dark glass reflecting the dusk sky, with a glint
$p = New-Panel (C '#15171C') (C '#15171C') (C '#15171C') 16
for ($y = 0; $y -le 15; $y++) { for ($x = 0; $x -le 15; $x++) {
    $t = $y / 15.0   # a smooth blend from night-blue to dusk-brown: curved glass reflecting the sky
    $c = [System.Drawing.Color]::FromArgb(255, [int](0x1B + (0x3D - 0x1B) * $t), [int](0x24 + (0x34 - 0x24) * $t), [int](0x33 + (0x30 - 0x33) * $t))
    Set-Px $p $x $y $c } }
foreach ($g in @(@(3, 2), @(4, 3), @(5, 4), @(6, 5), @(4, 2), @(5, 3), @(6, 4))) { Set-Px $p $g[0] $g[1] (C '#8FA3B8') }   # a diagonal glint
Save-Panel $p 'helmet_visor' 200

# ---- orange plate, desaturated to the painting's burnt orange
$p = New-Panel (C '#CF6A2C') (C '#DE8247') (C '#A8521F') 9; Add-Rivets $p (C '#B65A24'); Save-Panel $p 'hull_plate_orange'
$p = New-Panel (C '#DA7A3E') (C '#E38A52') (C '#B06030') 10; Save-Panel $p 'hull_plate_orange_top' 150


# ---- torn plate: the tear runs edge to edge across the top 4-7 px with a jagged lower profile, so a run of
# torn blocks along a rim joins into one ragged line. No bright lip (that outline made a "face"): a dark
# rim, a fading heat tint, soot below. Variants differ in the profile; "_d" is torn along the bottom.
function Add-Tear($p, [int]$seed, [bool]$bottom) {
    $r = New-Object System.Random $seed
    $depth = 4 + $r.Next(0, 3)
    for ($x = 0; $x -le 15; $x++) {
        $depth = [Math]::Max(3, [Math]::Min(7, $depth + $r.Next(-1, 2)))
        for ($k = 0; $k -le 15; $k++) {
            $y = if ($bottom) { 15 - $k } else { $k }
            $c = $p.px[$x + 16 * $y]
            if ($k -lt $depth) { $c = C '#1D1B19'; $p.edge[$x + 16 * $y] = $true }
            elseif ($k -eq $depth) { $c = C '#4A3B2E' }
            elseif ($k -le $depth + 2 -and $r.NextDouble() -lt 0.7) { $c = C '#8C5030' }
            elseif ($k -le $depth + 6) { $c = Shade $c ([int](-24 + 3 * ($k - $depth))) }   # soot fading down
            Set-Px $p $x $y $c
        }
    }
}
$i = 0
foreach ($v in @(@('', 21, $false), @('_b', 23, $false), @('_c', 25, $false), @('_d', 27, $true))) {
    $p = New-Panel $side.base $side.hi $side.sh (30 + $i); Add-Tear $p $v[1] $v[2]; Save-Panel $p "torn_hull_plate$($v[0])"
    $p = New-Panel (C '#CF6A2C') (C '#CF6A2C') (C '#A8521F') (40 + $i); Add-Tear $p ($v[1] + 1) $v[2]; Save-Panel $p "torn_hull_plate_orange$($v[0])"
    $i++
}
Write-Host "Painted hull textures in $out"

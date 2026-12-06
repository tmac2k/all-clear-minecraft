# Builds the survey flyer (docs/survey-flyer-spec.md): its Immersive Aircraft model, texture atlas and item icon.
#   powershell -ExecutionPolicy Bypass -File tools\build-flyer.ps1
#
# The part table below (spec 6.2) is the source of truth. The script mirrors the left half, drops faces that
# are fully buried inside another part, packs one atlas rectangle per drawn face (1 texel per model unit),
# paints them by the rules in spec 7.2 and writes:
#   mod/src/main/resources/assets/allclear/objects/survey_flyer.bbmodel
#   mod/src/main/resources/assets/allclear/textures/entity/survey_flyer.png
#   mod/src/main/resources/assets/allclear/textures/item/survey_flyer.png
# Output is deterministic. Do not hand-edit the generated files: change this script and rerun.
#
# Model axes (Immersive Aircraft): 16 units = 1 block, +Z nose, +Y up, y 0 = ground, +X = the pilot's left.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$repo = Split-Path $PSScriptRoot -Parent
$res = Join-Path $repo 'mod\src\main\resources\assets\allclear'
$ATLAS = 256
$inv = [Globalization.CultureInfo]::InvariantCulture

# ------------------------------------------------------------------------------------------------ bones
# anim: moves at run time (never occludes, never occluded). rot: a fixed bone rotation (same).
$bones = [ordered]@{
    nose     = @{ pivot = @(0, 16, 36) }
    fan      = @{ pivot = @(0, 16, 44); anim = $true }
    fuselage = @{ pivot = @(0, 14, 0) }
    cockpit  = @{ pivot = @(0, 18, -2) }
    wings    = @{ pivot = @(0, 16, 13) }
    pod_l    = @{ pivot = @(41, 17, 13); anim = $true }
    tail     = @{ pivot = @(0, 20, -36) }
    # Top leans outward (+x for the left fin): -12 about Z, right-handed. CHECK in game.
    fin_l    = @{ pivot = @(12, 21, -36); rot = @(0, 0, -12); parent = 'tail' }
    elevator = @{ pivot = @(0, 20, -42); anim = $true }
    gear     = @{ pivot = @(0, 4, 0) }
    glow     = @{ pivot = @(0, 16, 0) }
}
# Ride height: everything but the gear sits LIFT px above the spec table (first shots: belly on the grass,
# lower wing and gear hidden; the concept stands on tall legs). The legs below are lengthened to match.
$LIFT = 6
foreach ($k in @($bones.Keys)) { if ($k -ne 'gear') { $bones[$k].pivot = @($bones[$k].pivot[0], ($bones[$k].pivot[1] + $LIFT), $bones[$k].pivot[2]) } }
# Mirror the _l bones.
foreach ($k in @($bones.Keys)) {
    if ($k -like '*_l') {
        $b = $bones[$k]; $m = @{}
        foreach ($kk in $b.Keys) { $m[$kk] = $b[$kk] }
        $m.pivot = @((0.0 - $b.pivot[0]), $b.pivot[1], $b.pivot[2])
        if ($b.rot) { $m.rot = @($b.rot[0], (0.0 - $b.rot[1]), (0.0 - $b.rot[2])) }
        $bones[($k -replace '_l$', '_r')] = $m
    }
}

# ------------------------------------------------------------------------------------------------ parts
# Materials: W white armour, G grey armour, D graphite, O orange, S smoked glass, A amber glow.
# fm: per-face material. skip: faces never drawn. rot/piv: element rotation (degrees) about piv.
# mark: per-pixel marking rule (see Get-Mat). Only the left half (+x) of mirrored parts is listed (_l).
$parts = New-Object System.Collections.ArrayList
function P([string]$n, [string]$b, $f, $t, [string]$m, $opt = @{}) {
    $p = @{ n = $n; b = $b; f = @($f | ForEach-Object { [double]$_ }); t = @($t | ForEach-Object { [double]$_ }); m = $m
            fm = @{}; skip = @(); rot = @(0.0, 0.0, 0.0); piv = $null; mark = ''; mirrorOf = $null }
    foreach ($k in $opt.Keys) { $p[$k] = $opt[$k] }
    if ($b -ne 'gear') {
        $p.f[1] += $LIFT; $p.t[1] += $LIFT
        if ($p.piv) { $p.piv = @($p.piv[0], ($p.piv[1] + $LIFT), $p.piv[2]) }
    }
    [void]$parts.Add($p)
}

# Nose
P nose_core_v nose @(-8, 7, 28) @(8, 25, 44) W @{ fm = @{ south = 'D' }; skip = @('south') }   # h's front face shows; no coplanar pair
P nose_core_h nose @(-10, 9, 28.05) @(10, 23, 44) W @{ fm = @{ south = 'D' }; mark = 'noseFront' }
P nose_lip_top nose @(-8, 23, 44) @(8, 25, 46) W
P nose_lip_bottom nose @(-8, 7, 44) @(8, 9, 46) W
P nose_lip_l nose @(8, 9, 44) @(10, 23, 46) W
P nose_chin nose @(-6, 5, 30) @(6, 7, 42) D
# Fan
P fan_disc fan @(-7, 9, 44.5) @(7, 23, 45) D @{ skip = @('east', 'west', 'up', 'down'); mark = 'fan' }
P fan_hub fan @(-2, 14, 44.5) @(2, 18, 46) G
# Fuselage
P cowl fuselage @(-9, 8, 10) @(9, 22, 28) W @{ mark = 'stripe' }
P tub_floor fuselage @(-9, 8, -10) @(9, 13, 10) W @{ fm = @{ up = 'D' } }
P coaming_l fuselage @(7, 13, -10) @(9, 24, 10) W @{ fm = @{ west = 'D' } }
P belly fuselage @(-7, 6, -12) @(7, 8, 30) D
P hump fuselage @(-8, 9, -24) @(8, 24, -10) W
P hump_vent fuselage @(-3, 24, -22) @(3, 25, -12) D
P boom fuselage @(-6, 10, -38) @(6, 22, -24) G
P nozzle_v fuselage @(-4, 10, -44) @(4, 22, -38) D
P nozzle_h fuselage @(-5, 11, -44) @(5, 20.95, -38) D @{ skip = @('north') }   # v's rear face shows (the glow covers the middle)
# Cockpit
P seat_back cockpit @(-6, 13, -12) @(6, 34, -9) W @{ fm = @{ south = 'D' } }
P headrest cockpit @(-4, 29, -9) @(4, 34, -8) D
P seat_pad cockpit @(-5, 13, -9) @(5, 15, 2) D
P console cockpit @(-6, 16, 9) @(6, 21, 10) D @{ mark = 'console' }
# Rear edge rises to about y 29: +35 about X, right-handed. CHECK in game.
P windscreen cockpit @(-7, 22, 8) @(7, 23.5, 20) S @{ rot = @(35.0, 0.0, 0.0); piv = @(0.0, 22.0, 20.0) }
P screen_post_l cockpit @(7, 24, 9) @(8, 29, 10) D   # starts on top of the coaming (spec: y 22, coplanar with it)
# Wings
P wing_root_l wings @(9, 18, 2) @(34, 21, 24) W @{ fm = @{ down = 'G' } }
P wing_tip_l wings @(34, 18, 5) @(46, 21, 21) W @{ mark = 'band' }
P wing_low_l wings @(9, 12, 6) @(40, 13.5, 20) G @{ fm = @{ down = 'D' } }
P strut_a_l wings @(20, 13.5, 8) @(21.5, 18, 10) D
P strut_b_l wings @(20, 13.5, 16) @(21.5, 18, 18) D
P strut_c_l wings @(34, 13.5, 8) @(35.5, 18, 10) D
P strut_d_l wings @(34, 13.5, 16) @(35.5, 18, 18) D
# Thruster pods
P pod_body_l pod_l @(37, 11, 8) @(45, 18, 18) W @{ mark = 'podSkirt' }
P pod_nozzle_l pod_l @(38.5, 8, 9.5) @(43.5, 11, 16.5) D
P glow_pod_l pod_l @(39.5, 7.6, 10.5) @(42.5, 8, 15.5) A
# Tail
P tailplane tail @(-20, 19, -42) @(20, 21, -30) W
P fin_low_l fin_l @(11, 21, -42) @(13, 29, -29) W
P fin_high_l fin_l @(11, 29, -44) @(13, 36, -33) W @{ mark = 'finTip' }
# Elevators
P elevator_l elevator @(6, 19.5, -46) @(20, 20.5, -42) G
# Landing gear
P leg_nose gear @(-1.5, 3, 31) @(1.5, 14, 34) G   # spec: top y 8, +LIFT
P foot_nose gear @(-3, 0, 28) @(3, 3, 37) D
# Lower end swings outward: +20 about Z, right-handed. CHECK in game.
P leg_main_l gear @(10, 2, -4) @(13, 16, 0) G @{ rot = @(0.0, 0.0, 20.0); piv = @(11.5, 16.0, -2.0) }   # spec: top y 10, +LIFT
P foot_main_l gear @(13, 0, -7) @(19, 3, 3) D
# Glow (drawn full-bright by SurveyFlyerRenderer: every part named glow_*)
P glow_nose_side_l glow @(10, 13, 31) @(10.4, 15, 41) A
P glow_nose_front_l glow @(8.2, 11, 46) @(9.8, 21, 46.4) A
P glow_wing_l glow @(14, 19, 24) @(30, 20, 24.4) A
P glow_nozzle glow @(-3, 13, -44.4) @(3, 19, -44) A

$FACES = @('north', 'east', 'south', 'west', 'up', 'down')
function Swap-EW([string]$f) { if ($f -eq 'east') { 'west' } elseif ($f -eq 'west') { 'east' } else { $f } }

# Mirror every _l part into _r (x negated, east/west swapped, Y and Z rotations negated).
foreach ($p in @($parts)) {
    if ($p.n -notlike '*_l') { continue }
    $q = @{}; foreach ($k in $p.Keys) { $q[$k] = $p[$k] }
    $q.n = $p.n -replace '_l$', '_r'
    if ($p.b -like '*_l') { $q.b = $p.b -replace '_l$', '_r' }
    $q.f = @((0.0 - $p.t[0]), $p.f[1], $p.f[2]); $q.t = @((0.0 - $p.f[0]), $p.t[1], $p.t[2])
    $q.rot = @($p.rot[0], (0.0 - $p.rot[1]), (0.0 - $p.rot[2]))
    if ($p.piv) { $q.piv = @((0.0 - $p.piv[0]), $p.piv[1], $p.piv[2]) }
    $q.fm = @{}; foreach ($k in $p.fm.Keys) { $q.fm[(Swap-EW $k)] = $p.fm[$k] }
    $q.skip = @($p.skip | ForEach-Object { Swap-EW $_ })
    $q.mirrorOf = $p
    [void]$parts.Add($q)
}

# ------------------------------------------------------------------------------------------------ geometry helpers
function Test-Static($p) {
    $b = $bones[$p.b]
    if ($b.anim -or $b.rot) { return $false }
    if ($b.parent -and ($bones[$b.parent].anim -or $bones[$b.parent].rot)) { return $false }
    return ($p.rot[0] -eq 0 -and $p.rot[1] -eq 0 -and $p.rot[2] -eq 0)
}
foreach ($p in $parts) {
    $p.static = Test-Static $p
    $p.occluder = $p.static -and ($p.n -notlike 'glow_*')
}
# Face plane: axis (0 x, 1 y, 2 z), coordinate, outward sign, and the two in-plane axes.
function Get-Plane($p, [string]$face) {
    switch ($face) {
        'north' { return @{ a = 2; c = $p.f[2]; s = -1; u = 0; v = 1 } }
        'south' { return @{ a = 2; c = $p.t[2]; s = 1; u = 0; v = 1 } }
        'west'  { return @{ a = 0; c = $p.f[0]; s = -1; u = 2; v = 1 } }
        'east'  { return @{ a = 0; c = $p.t[0]; s = 1; u = 2; v = 1 } }
        'down'  { return @{ a = 1; c = $p.f[1]; s = -1; u = 0; v = 2 } }
        'up'    { return @{ a = 1; c = $p.t[1]; s = 1; u = 0; v = 2 } }
    }
}
# Face size in model units: [width, height] as laid out in the atlas (Blockbench face orientation).
function Get-FaceSize($p, [string]$face) {
    $pl = Get-Plane $p $face
    return , @(($p.t[$pl.u] - $p.f[$pl.u]), ($p.t[$pl.v] - $p.f[$pl.v]))
}
# A face is hidden when one static part covers the whole face and occupies the space just outside it.
function Test-Hidden($p, [string]$face) {
    if (-not $p.static) { return $false }
    $pl = Get-Plane $p $face
    foreach ($o in $parts) {
        if ($o -eq $p -or -not $o.occluder) { continue }
        $a = $pl.a; $c = $pl.c
        if ($pl.s -gt 0) { if (-not ($o.f[$a] -le $c -and $o.t[$a] -gt $c)) { continue } }
        else { if (-not ($o.f[$a] -lt $c -and $o.t[$a] -ge $c)) { continue } }
        $ok = $true
        foreach ($k in @($pl.u, $pl.v)) { if ($o.f[$k] -gt $p.f[$k] -or $o.t[$k] -lt $p.t[$k]) { $ok = $false; break } }
        if ($ok) { return $true }
    }
    return $false
}
# Model point at the centre of texel (i, j) of a face (Blockbench UV orientation, row 0 at the top).
function Get-Point($p, [string]$face, [double]$u, [double]$v) {
    $f = $p.f; $t = $p.t
    switch ($face) {
        'north' { return , @(($t[0] - $u), ($t[1] - $v), $f[2]) }
        'south' { return , @(($f[0] + $u), ($t[1] - $v), $t[2]) }
        'east'  { return , @($t[0], ($t[1] - $v), ($t[2] - $u)) }
        'west'  { return , @($f[0], ($t[1] - $v), ($f[2] + $u)) }
        'up'    { return , @(($f[0] + $u), $t[1], ($f[2] + $v)) }
        'down'  { return , @(($f[0] + $u), $f[1], ($t[2] - $v)) }
    }
}

# Decide drawn faces. Mirrored parts copy their left part's decisions.
foreach ($p in $parts) {
    $p.drawn = @{}
    if ($p.mirrorOf) { continue }
    foreach ($face in $FACES) {
        $sz = Get-FaceSize $p $face
        $p.drawn[$face] = ($p.skip -notcontains $face) -and ($sz[0] -gt 0.001) -and ($sz[1] -gt 0.001) -and -not (Test-Hidden $p $face)
    }
}
foreach ($p in $parts) { if ($p.mirrorOf) { foreach ($face in $FACES) { $p.drawn[(Swap-EW $face)] = $p.mirrorOf.drawn[$face] } } }

# Warn about coplanar faces facing the same way that overlap (they would z-fight).
$warn = 0
for ($i = 0; $i -lt $parts.Count; $i++) {
    for ($j = $i + 1; $j -lt $parts.Count; $j++) {
        $p = $parts[$i]; $q = $parts[$j]
        if (-not ($p.static -and $q.static)) { continue }
        foreach ($face in $FACES) {
            if (-not ($p.drawn[$face] -and $q.drawn[$face])) { continue }
            $a = Get-Plane $p $face; $b = Get-Plane $q $face
            if ([Math]::Abs($a.c - $b.c) -gt 0.001) { continue }
            $ov = $true
            foreach ($k in @($a.u, $a.v)) { if ([Math]::Min($p.t[$k], $q.t[$k]) - [Math]::Max($p.f[$k], $q.f[$k]) -le 0.001) { $ov = $false } }
            if ($ov) { Write-Warning "coplanar $face faces overlap: $($p.n) / $($q.n)"; $warn++ }
        }
    }
}

# ------------------------------------------------------------------------------------------------ atlas packing
$rects = New-Object System.Collections.ArrayList
foreach ($p in $parts) {
    $p.uv = @{}
    if ($p.mirrorOf) { continue }
    foreach ($face in $FACES) {
        if (-not $p.drawn[$face]) { continue }
        $sz = Get-FaceSize $p $face
        [void]$rects.Add(@{ p = $p; face = $face; uw = $sz[0]; uh = $sz[1]
                            w = [int][Math]::Ceiling($sz[0] - 0.001); h = [int][Math]::Ceiling($sz[1] - 0.001) })
    }
}
$sorted = $rects | Sort-Object -Property @{ Expression = { $_.h }; Descending = $true }, @{ Expression = { $_.w }; Descending = $true }, @{ Expression = { $_.p.n } }, @{ Expression = { $_.face } }
$x = 0; $y = 0; $rowH = 0; $GAP = 1
foreach ($r in $sorted) {
    if ($x + $r.w -gt $ATLAS) { $x = 0; $y += $rowH + $GAP; $rowH = 0 }
    $r.x = $x; $r.y = $y
    $x += $r.w + $GAP; if ($r.h -gt $rowH) { $rowH = $r.h }
    if ($y + $r.h -gt $ATLAS) { throw "atlas overflow at $($r.p.n) $($r.face)" }
    $r.p.uv[$r.face] = $r
}
$used = ($rects | ForEach-Object { $_.w * $_.h } | Measure-Object -Sum).Sum

# ------------------------------------------------------------------------------------------------ painting
function Rgb([string]$hex) { $c = [System.Drawing.ColorTranslator]::FromHtml($hex); return , @([int]$c.R, [int]$c.G, [int]$c.B) }
$PAL = @{
    W = @((Rgb '#D3D4CF'), (Rgb '#C4C5BF'), (Rgb '#A9AAA4'))
    G = @((Rgb '#B9BAB5'), (Rgb '#A8A9A4'), (Rgb '#8E8F8A'))
    D = @((Rgb '#3A4047'), (Rgb '#30353B'), (Rgb '#24282D'))
    O = @((Rgb '#AB582B'), (Rgb '#9C4F26'), (Rgb '#84421F'))
    S = @((Rgb '#202B34'), (Rgb '#202B34'), (Rgb '#202B34'))
    A = @((Rgb '#FF8A2A'), (Rgb '#FF8A2A'), (Rgb '#FF8A2A'))   # spec #FFAA56 washed to pale yellow under the shader
}
$GRIME = Rgb '#5E4E3C'; $CHIP = Rgb '#6F706B'; $RING = Rgb '#55595E'; $BLADE = Rgb '#2A2E33'
$GLASS_HI = Rgb '#3A4A57'; $AMBER_HI = Rgb '#FFB765'; $AMBER = Rgb '#FF8A2A'

$px = New-Object 'int[]' ($ATLAS * $ATLAS)   # ARGB, 0 = transparent
function Get-Seed([string]$s) {
    $h = [System.Security.Cryptography.MD5]::Create().ComputeHash([Text.Encoding]::UTF8.GetBytes($s))
    return [BitConverter]::ToInt32($h, 0) -band 0x7FFFFFFF
}
function Clamp([double]$v) { [int][Math]::Max(0, [Math]::Min(255, [Math]::Round($v))) }

# Material at a model point after markings.
function Get-Mat($p, [string]$face, $pt, [string]$mat) {
    switch ($p.mark) {
        'stripe'   { if ($face -ne 'down' -and $face -ne 'north' -and $face -ne 'south' -and $pt[2] -ge 20 -and $pt[2] -le 25) { return 'O' } }
        'band'     { $ax = [Math]::Abs($pt[0]); if ($ax -ge 36 -and $ax -le 39) { return 'D' } }
        'podSkirt' { if ($face -ne 'up' -and $face -ne 'down' -and $pt[1] -lt 14) { return 'D' } }
        'finTip'   { if ($pt[1] -ge 32) { return 'O' } }
    }
    return $mat
}
# Split a length into panels about 8 px, none narrower than 5. Returns the panel start offsets.
function Get-Panels([int]$len) {
    $n = [Math]::Max(1, [int][Math]::Round($len / 8.0))
    while ($n -gt 1 -and [Math]::Floor($len / $n) -lt 5) { $n-- }
    $s = @(); for ($k = 0; $k -lt $n; $k++) { $s += [int][Math]::Round($k * $len / $n) }
    return , $s
}
function Blend($c, $o, [double]$a) { return , @(($c[0] * (1 - $a) + $o[0] * $a), ($c[1] * (1 - $a) + $o[1] * $a), ($c[2] * (1 - $a) + $o[2] * $a)) }

$chipParts = @('wing_root_l', 'wing_tip_l', 'wing_low_l', 'nose_core_h', 'nose_lip_top', 'seat_back')
$chipRng = New-Object System.Random 7171
$chipPlan = @{}
for ($k = 0; $k -lt 9; $k++) { $n = $chipParts[$chipRng.Next($chipParts.Count)]; $chipPlan[$n] = 1 + [int]$chipPlan[$n] }

foreach ($r in $rects) {
    $p = $r.p; $face = $r.face; $w = $r.w; $h = $r.h
    $tier = if ($face -eq 'up') { 0 } elseif ($face -eq 'down') { 2 } else { 1 }
    $baseMat = if ($p.fm.ContainsKey($face)) { $p.fm[$face] } else { $p.m }
    $rng = New-Object System.Random (Get-Seed "$($p.n)/$face")
    $col = New-Object 'object[]' ($w * $h); $mats = New-Object 'string[]' ($w * $h); $alpha = New-Object 'int[]' ($w * $h)
    $clump = @{}
    $pu = Get-Panels $w; $pv = Get-Panels $h
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $pt = Get-Point $p $face ([Math]::Min($i + 0.5, $r.uw)) ([Math]::Min($j + 0.5, $r.uh))
            $mat = Get-Mat $p $face $pt $baseMat
            $c = $PAL[$mat][$tier]
            $a = 255
            # 2 noise
            $ck = "$([Math]::Floor($i / 2)),$([Math]::Floor($j / 2))"
            if (-not $clump.ContainsKey($ck)) { $clump[$ck] = $rng.Next(-3, 4) }
            $d = if ($mat -eq 'A' -or $mat -eq 'S') { 0 } else { $clump[$ck] }
            # 3 panels (W, G)
            if ($mat -eq 'W' -or $mat -eq 'G') {
                if ($w -ge 4 -and ($pu -contains $i)) { $d += 14 }
                if ($h -ge 4 -and ($pv -contains $j)) { $d += 14 }
                if ($w -ge 4 -and (($pu -contains ($i + 1)) -or $i -eq $w - 1)) { $d -= 22 }
                if ($h -ge 4 -and (($pv -contains ($j + 1)) -or $j -eq $h - 1)) { $d -= 22 }
            }
            # 4 edge shadow
            if ($mat -ne 'A' -and $mat -ne 'S' -and ($i -eq 0 -or $j -eq 0 -or $i -eq $w - 1 -or $j -eq $h - 1)) { $d -= 10 }
            $c = @(($c[0] + $d), ($c[1] + $d), ($c[2] + $d))
            # Glass: highlight along the top edge. Amber: brighter centre line.
            if ($mat -eq 'S' -and $j -eq 0) { $c = $GLASS_HI }
            if ($mat -eq 'A') {
                if (($w -ge $h -and $j -eq [Math]::Floor($h / 2)) -or ($w -lt $h -and $i -eq [Math]::Floor($w / 2))) { $c = $AMBER_HI }
            }
            # 9 nose front: graphite, ring 1 px in from the edge
            if ($p.mark -eq 'noseFront' -and $face -eq 'south' -and ((($i -eq 1 -or $i -eq $w - 2) -and $j -ge 1 -and $j -le $h - 2) -or (($j -eq 1 -or $j -eq $h - 2) -and $i -ge 1 -and $i -le $w - 2))) { $c = $RING }
            # 8 fan disc: 8 blades on transparent, hub ring
            if ($p.mark -eq 'fan') {
                $dx = $i + 0.5 - $w / 2.0; $dy = $j + 0.5 - $h / 2.0; $rr = [Math]::Sqrt($dx * $dx + $dy * $dy)
                $ang = ([Math]::Atan2($dy, $dx) + [Math]::PI) / (2 * [Math]::PI) * 8
                $frac = $ang - [Math]::Floor($ang)
                if ($rr -gt $w / 2.0) { $a = 0 }
                elseif ($rr -le 3.2 -and $rr -gt 2.0) { $c = $RING }
                elseif ($rr -le 2.0) { $c = $BLADE }
                elseif ($frac -lt 0.55) { $c = $BLADE }
                else { $a = 0 }
            }
            $k = $i + $w * $j
            $col[$k] = $c; $mats[$k] = $mat; $alpha[$k] = $a
        }
    }
    # Console: a few amber instrument pixels on the face toward the pilot (north).
    if ($p.mark -eq 'console' -and $face -eq 'north') {
        foreach ($ij in @(@(2, 1), @(3, 1), @(5, 2), @(8, 1), @(9, 3), @(6, 3))) { if ($ij[0] -lt $w -and $ij[1] -lt $h) { $col[$ij[0] + $w * $ij[1]] = $AMBER } }
    }
    # 6 grime on W/G: blotches, denser low on side faces, around the gear and behind the nose lip.
    if ($baseMat -eq 'W' -or $baseMat -eq 'G') {
        $per = if ($tier -eq 0) { 160.0 } else { 55.0 }   # denser than first pass: the concept is filthy
        $mult = if ($p.b -eq 'gear') { 2.0 } elseif ($p.b -eq 'nose') { 1.5 } else { 1.0 }
        $count = [int][Math]::Round($w * $h / $per * $mult)
        for ($b = 0; $b -lt $count; $b++) {
            $cx = $rng.NextDouble() * $w
            $cy = if ($tier -eq 1) { $h * (1 - [Math]::Pow($rng.NextDouble(), 2.2)) } else { $rng.NextDouble() * $h }
            $rad = (3 + $rng.Next(7)) / 2.0; $op = 0.20 + $rng.NextDouble() * 0.15
            for ($j = [Math]::Max(0, [int]($cy - $rad)); $j -lt [Math]::Min($h, [int]($cy + $rad) + 1); $j++) {
                for ($i = [Math]::Max(0, [int]($cx - $rad)); $i -lt [Math]::Min($w, [int]($cx + $rad) + 1); $i++) {
                    $dd = [Math]::Sqrt(($i + 0.5 - $cx) * ($i + 0.5 - $cx) + ($j + 0.5 - $cy) * ($j + 0.5 - $cy))
                    if ($dd -lt $rad * (0.6 + 0.4 * $rng.NextDouble())) {
                        $k = $i + $w * $j
                        if ($mats[$k] -eq 'W' -or $mats[$k] -eq 'G') { $col[$k] = Blend $col[$k] $GRIME $op }
                    }
                }
            }
        }
        # Streaks below panel seams on big side faces.
        if ($tier -eq 1 -and $w -ge 16 -and $h -ge 10) {
            $ns = 2 + $rng.Next(3)
            for ($s = 0; $s -lt $ns; $s++) {
                $sx = if ($pu.Count -gt 1) { $pu[1 + $rng.Next($pu.Count - 1)] - 1 + $rng.Next(3) } else { 2 + $rng.Next($w - 4) }
                $sy = if ($pv.Count -gt 1) { $pv[$rng.Next($pv.Count)] + 1 } else { 1 }
                $len = 4 + $rng.Next(5)
                for ($j = $sy; $j -lt [Math]::Min($h - 1, $sy + $len); $j++) {
                    $k = $sx + $w * $j
                    if ($sx -ge 0 -and $sx -lt $w -and ($mats[$k] -eq 'W' -or $mats[$k] -eq 'G')) { $col[$k] = Blend $col[$k] $GRIME (0.35 * (1 - ($j - $sy) / [double]$len) + 0.1) }
                }
            }
        }
    }
    # 7 chips: single dark pixels on the edges of top faces.
    if ($face -eq 'up' -and $chipPlan.ContainsKey($p.n)) {
        for ($c2 = 0; $c2 -lt $chipPlan[$p.n]; $c2++) {
            $edge = $rng.Next(2)
            $i = if ($edge -eq 0) { 1 + $rng.Next([Math]::Max(1, $w - 2)) } else { $w - 1 }
            $j = if ($edge -eq 0) { $h - 1 } else { 1 + $rng.Next([Math]::Max(1, $h - 2)) }
            $col[$i + $w * $j] = $CHIP
        }
    }
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $k = $i + $w * $j; $c = $col[$k]
            $px[($r.x + $i) + $ATLAS * ($r.y + $j)] = ($alpha[$k] -shl 24) -bor ((Clamp $c[0]) -shl 16) -bor ((Clamp $c[1]) -shl 8) -bor (Clamp $c[2])
        }
    }
}

function Save-Png([int[]]$data, [int]$size, [string]$path) {
    $bmp = New-Object System.Drawing.Bitmap $size, $size, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $lock = $bmp.LockBits((New-Object System.Drawing.Rectangle 0, 0, $size, $size), [System.Drawing.Imaging.ImageLockMode]::WriteOnly, $bmp.PixelFormat)
    [System.Runtime.InteropServices.Marshal]::Copy($data, 0, $lock.Scan0, $data.Length)
    $bmp.UnlockBits($lock)
    New-Item -ItemType Directory -Force (Split-Path $path) | Out-Null
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
}
$texPath = Join-Path $res 'textures\entity\survey_flyer.png'
Save-Png $px $ATLAS $texPath

# ------------------------------------------------------------------------------------------------ item icon
# Top-down silhouette, nose up: each 16x16 pixel takes the top colour of the highest part over it.
$icon = New-Object 'int[]' 256; $top = New-Object 'double[]' 256
for ($k = 0; $k -lt 256; $k++) { $top[$k] = -1 }
function To-Argb($c) { return (255 -shl 24) -bor ((Clamp $c[0]) -shl 16) -bor ((Clamp $c[1]) -shl 8) -bor (Clamp $c[2]) }
foreach ($p in $parts) {
    if ($p.n -like 'glow_*' -and $p.n -notlike 'glow_pod*') { continue }
    $mat = if ($p.fm.ContainsKey('up')) { $p.fm['up'] } else { $p.m }
    if ($p.n -like 'wing_tip*') { $mat = 'W' }
    $ytop = if ($p.n -like 'glow_pod*') { 99 } else { $p.t[1] }
    for ($iy = 0; $iy -lt 16; $iy++) {
        for ($ix = 0; $ix -lt 16; $ix++) {
            $mx = -48 + ($ix + 0.5) * 6; $mz = 48 - ($iy + 0.5) * 6
            if ($mx -ge $p.f[0] -and $mx -le $p.t[0] -and $mz -ge $p.f[2] -and $mz -le $p.t[2] -and $ytop -gt $top[$ix + 16 * $iy]) {
                $top[$ix + 16 * $iy] = $ytop; $icon[$ix + 16 * $iy] = To-Argb $PAL[$mat][0]
            }
        }
    }
}
# Dark outline so it reads on the inventory slot.
$outlined = $icon.Clone()
for ($iy = 0; $iy -lt 16; $iy++) {
    for ($ix = 0; $ix -lt 16; $ix++) {
        if ($icon[$ix + 16 * $iy] -ne 0) { continue }
        foreach ($d in @(@(1, 0), @(-1, 0), @(0, 1), @(0, -1))) {
            $nx = $ix + $d[0]; $ny = $iy + $d[1]
            if ($nx -ge 0 -and $nx -lt 16 -and $ny -ge 0 -and $ny -lt 16 -and $icon[$nx + 16 * $ny] -ne 0) { $outlined[$ix + 16 * $iy] = To-Argb $PAL.D[2]; break }
        }
    }
}
Save-Png $outlined 16 (Join-Path $res 'textures\item\survey_flyer.png')

# ------------------------------------------------------------------------------------------------ bbmodel
function Get-Uuid([string]$s) {
    $h = [System.Security.Cryptography.MD5]::Create().ComputeHash([Text.Encoding]::UTF8.GetBytes("survey_flyer:$s"))
    $x = -join ($h | ForEach-Object { $_.ToString('x2') })
    return "$($x.Substring(0,8))-$($x.Substring(8,4))-$($x.Substring(12,4))-$($x.Substring(16,4))-$($x.Substring(20,12))"
}
function N([double]$v) { return [Math]::Round($v + 0.0, 4) }
function Vec($a) { return , @((N $a[0]), (N $a[1]), (N $a[2])) }

$elements = New-Object System.Collections.ArrayList
foreach ($p in $parts) {
    $fdict = [ordered]@{}
    foreach ($face in $FACES) {
        if (-not $p.drawn[$face]) { $fdict[$face] = [ordered]@{ uv = @(0, 0, 0, 0); texture = $null }; continue }
        if ($p.mirrorOf) {
            $r = $p.mirrorOf.uv[(Swap-EW $face)]
            $uv = @((N ($r.x + $r.uw)), $r.y, $r.x, (N ($r.y + $r.uh)))
        } else {
            $r = $p.uv[$face]
            $uv = @($r.x, $r.y, (N ($r.x + $r.uw)), (N ($r.y + $r.uh)))
        }
        $fdict[$face] = [ordered]@{ uv = $uv; texture = 0 }
    }
    $origin = if ($p.piv) { $p.piv } else { @((($p.f[0] + $p.t[0]) / 2), (($p.f[1] + $p.t[1]) / 2), (($p.f[2] + $p.t[2]) / 2)) }
    $p.uuid = Get-Uuid $p.n
    [void]$elements.Add([ordered]@{
        name = $p.n; box_uv = $false; rescale = $false; locked = $false; render_order = 'default'; allow_mirror_modeling = $true
        from = (Vec $p.f); to = (Vec $p.t); autouv = 0; color = 0; origin = (Vec $origin); rotation = (Vec $p.rot)
        faces = $fdict; type = 'cube'; uuid = $p.uuid
    })
}
function Get-Bone([string]$name) {
    $b = $bones[$name]
    $children = New-Object System.Collections.ArrayList
    foreach ($p in $parts) { if ($p.b -eq $name) { [void]$children.Add($p.uuid) } }
    foreach ($k in $bones.Keys) { if ($bones[$k].parent -eq $name) { [void]$children.Add((Get-Bone $k)) } }
    $o = [ordered]@{ name = $name; origin = (Vec $b.pivot) }
    if ($b.rot) { $o.rotation = (Vec $b.rot) }
    $o.color = 0; $o.uuid = (Get-Uuid "bone/$name"); $o.export = $true; $o.mirror_uv = $false; $o.isOpen = $true
    $o.locked = $false; $o.visibility = $true; $o.autouv = 0; $o.children = $children.ToArray()
    return $o
}
$outliner = @($bones.Keys | Where-Object { -not $bones[$_].parent } | ForEach-Object { Get-Bone $_ })

function Key([string]$bone, $x, $y, $z) {
    return [ordered]@{ name = $bone; type = 'bone'; keyframes = @([ordered]@{
        channel = 'rotation'; data_points = @([ordered]@{ x = $x; y = $y; z = $z }); uuid = (Get-Uuid "key/$bone"); time = 0
        color = -1; interpolation = 'linear'; bezier_linked = $true; bezier_left_time = @(-0.1, -0.1, -0.1); bezier_left_value = @(0, 0, 0)
        bezier_right_time = @(0.1, 0.1, 0.1); bezier_right_value = @(0, 0, 0) }) }
}
# Pods: nose-down tilt in forward flight should point the nozzles backward. CHECK the sign in game.
$podX = 'variable.pressing_interpolated_z * 20'; $podZ = 'variable.pressing_interpolated_x * 10'
$animators = [ordered]@{}
$animators[[string](Get-Uuid 'bone/fan')] = Key 'fan' '0' '0' 'variable.engine_rotation * 100'
$animators[[string](Get-Uuid 'bone/elevator')] = Key 'elevator' '-variable.pressing_interpolated_z * 15' '0' '0'
$animators[[string](Get-Uuid 'bone/pod_l')] = Key 'pod_l' $podX '0' $podZ
$animators[[string](Get-Uuid 'bone/pod_r')] = Key 'pod_r' $podX '0' $podZ

$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($texPath))
$model = [ordered]@{
    meta = [ordered]@{ format_version = '4.9'; model_format = 'free'; box_uv = $false }
    name = 'survey_flyer'; model_identifier = ''; visible_box = @(1, 1, 0)
    variable_placeholders = "variable.engine_rotation=1`nvariable.pressing_interpolated_x=0`nvariable.pressing_interpolated_z=0`n"
    variable_placeholder_buttons = @(); timeline_setups = @(); unhandled_root_fields = [ordered]@{}
    resolution = [ordered]@{ width = $ATLAS; height = $ATLAS }
    elements = $elements.ToArray()
    outliner = $outliner
    textures = @([ordered]@{
        path = ''; name = 'survey_flyer.png'; folder = ''; namespace = ''; id = '0'; width = $ATLAS; height = $ATLAS
        uv_width = $ATLAS; uv_height = $ATLAS; particle = $false; layers_enabled = $false; sync_to_project = ''; render_mode = 'default'
        render_sides = 'auto'; frame_time = 1; frame_order_type = 'loop'; frame_order = ''; frame_interpolate = $false; visible = $true
        internal = $true; saved = $true; uuid = (Get-Uuid 'texture'); relative_path = '../textures/entity/survey_flyer.png'
        source = "data:image/png;base64,$b64" })
    animations = @([ordered]@{
        uuid = (Get-Uuid 'animation'); name = 'animation'; loop = 'loop'; override = $false; length = 0; snapping = 24; selected = $false
        anim_time_update = ''; blend_weight = ''; start_delay = ''; loop_delay = ''; animators = $animators })
}
$json = $model | ConvertTo-Json -Depth 40 -Compress
$objDir = Join-Path $res 'objects'; New-Item -ItemType Directory -Force $objDir | Out-Null
[IO.File]::WriteAllText((Join-Path $objDir 'survey_flyer.bbmodel'), $json, (New-Object Text.UTF8Encoding $false))

$drawnFaces = ($parts | ForEach-Object { $p = $_; ($FACES | Where-Object { $p.drawn[$_] }).Count } | Measure-Object -Sum).Sum
Write-Host ("survey flyer: {0} parts, {1} faces drawn, {2} atlas rects, {3} px used ({4:P0} of the atlas), {5} warnings" -f $parts.Count, $drawnFaces, $rects.Count, $used, ($used / ($ATLAS * $ATLAS)), $warn)

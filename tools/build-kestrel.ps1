# Builds the M-01 Kestrel (docs/kestrel-plan.md): its Immersive Aircraft model, texture atlas and item icon.
#   powershell -ExecutionPolicy Bypass -File tools\build-kestrel.ps1
#
# Started as a copy of tools/build-flyer.ps1 (same engine: mirroring, buried-face culling, atlas packing,
# painting, bbmodel writer); only the bones, part table, markings and palette differ. The part table is the
# spec's Rev 1.1 construction schedule (pages 8 and 9). It writes:
#   mod/src/main/resources/assets/allclear/objects/kestrel.bbmodel
#   mod/src/main/resources/assets/allclear/textures/entity/kestrel.png
#   mod/src/main/resources/assets/allclear/textures/item/kestrel.png
# Output is deterministic. Do not hand-edit the generated files: change this script and rerun.
#
# Model axes (Immersive Aircraft): 16 units = 1 block, +Z nose, +Y up, y 0 = ground, +X = the pilot's left.
# The airframe is symmetric, so the spec's +X-right convention only matters for asymmetric parts (none yet).
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$repo = Split-Path $PSScriptRoot -Parent
$res = Join-Path $repo 'mod\src\main\resources\assets\allclear'
$ATLAS = 256
$inv = [Globalization.CultureInfo]::InvariantCulture

# ------------------------------------------------------------------------------------------------ bones
# Nothing moves at run time: the spec's baseline has no canopy animation and no propeller.
$bones = [ordered]@{
    hull     = @{ pivot = @(0, 8, 0) }
    nose     = @{ pivot = @(0, 8, 32) }
    wings    = @{ pivot = @(0, 10, -14) }
    engine_l = @{ pivot = @(14, 12, -30) }
    fin_l    = @{ pivot = @(13.5, 20, -30); parent = 'engine_l' }
    skids    = @{ pivot = @(0, 2, 0) }
    cockpit  = @{ pivot = @(0, 10, 4) }
    canopy   = @{ pivot = @(0, 20, 4) }
    glow     = @{ pivot = @(0, 10, 0) }
}
$LIFT = 0
# Mirror the _l bones.
foreach ($k in @($bones.Keys)) {
    if ($k -like '*_l') {
        $b = $bones[$k]; $m = @{}
        foreach ($kk in $b.Keys) { $m[$kk] = $b[$kk] }
        $m.pivot = @((0.0 - $b.pivot[0]), $b.pivot[1], $b.pivot[2])
        if ($b.rot) { $m.rot = @($b.rot[0], (0.0 - $b.rot[1]), (0.0 - $b.rot[2])) }
        if ($b.parent -like '*_l') { $m.parent = $b.parent -replace '_l$', '_r' }
        $bones[($k -replace '_l$', '_r')] = $m
    }
}

# ------------------------------------------------------------------------------------------------ parts
# Materials: W ceramic armour, D graphite, O survey orange, S canopy glass (translucent), A amber glow,
# K dark seat. fm: per-face material. skip: faces never drawn. rot/piv: element rotation (degrees) about piv.
# mark: per-pixel marking rule (see Get-Mat). Only the left half (+x) of mirrored parts is listed (_l).
# Parts named glass_* are drawn translucent and glow_* full-bright by KestrelRenderer.
$parts = New-Object System.Collections.ArrayList
function P([string]$n, [string]$b, $f, $t, [string]$m, $opt = @{}) {
    $p = @{ n = $n; b = $b; f = @($f | ForEach-Object { [double]$_ }); t = @($t | ForEach-Object { [double]$_ }); m = $m
            fm = @{}; skip = @(); rot = @(0.0, 0.0, 0.0); piv = $null; mark = ''; mirrorOf = $null }
    foreach ($k in $opt.Keys) { $p[$k] = $opt[$k] }
    [void]$parts.Add($p)
}

# Rebuilt Dec 4 from the orthographic turnaround concept (docs/img/kestrel/) and
# review r1 (build/reviews/kestrel-r1.md): long wedge prongs that run back beside the canopy, a raked
# windshield, tall pods tucked against the hull, raked fins, swept wings. Overall 88 x 80 x 34 (spec bound).
# Centre hull between the sponsons (x -8..8): graphite belly, white deck and a hump behind the canopy.
P belly hull @(-8, 4, -40) @(8, 8, 14) D
P deck hull @(-8, 8, -40) @(8, 14, -10) W
P hump hull @(-8, 14, -22) @(8, 22, -10) W
P tail hull @(-8, 5, -44) @(8, 16, -40) D
# Nose: a keel between the prongs, then each prong steps down to a thin tip (side view: a wedge).
P bridge hull @(-3, 4, 14) @(3, 12, 22) W @{ fm = @{ down = 'D' } }
P sponson_l hull @(8, 4, -18) @(20, 16, 14) W @{ fm = @{ down = 'D' }; mark = 'prongStripe' }
P prong_l nose @(3, 4, 14) @(18, 15, 28) W @{ fm = @{ down = 'D' }; mark = 'prongStripe' }
P prong_mid_l nose @(3, 6, 28) @(16, 13, 37) W @{ fm = @{ down = 'D' }; mark = 'prongStripe' }
P prong_tip_l nose @(3, 8, 37) @(13, 11, 44) W @{ fm = @{ down = 'D' }; mark = 'prongTip' }
# Swept wings off the pods and sponsons, three steps, orange band near the tip.
P wing_a_l wings @(20, 9, -28) @(30, 12, -10) W @{ fm = @{ down = 'D' }; skip = @('west') }
P wing_b_l wings @(30, 9, -28) @(36, 12, -14) W @{ fm = @{ down = 'D' } }
P wing_c_l wings @(36, 9, -28) @(40, 12, -18) W @{ fm = @{ down = 'D' }; mark = 'tipBand' }
# Engine pods: graphite, white top and upper sides, orange collar; the nozzle sits in a graphite rim.
P pod_l engine_l @(8, 4, -42) @(20, 20, -18) D @{ mark = 'pod' }
P nozzle_rim_l engine_l @(9, 5, -44) @(19, 19, -42) D
P glow_nozzle_l engine_l @(10, 7, -44.4) @(18, 17, -44) A
# Fins on the pods, raked back in three steps; orange band through the middle, orange outer top panel.
P fin_low_l fin_l @(12, 20, -40) @(15, 24, -20) W
P fin_mid_l fin_l @(12, 24, -40) @(15, 29, -26) W @{ mark = 'finStripe' }
P fin_high_l fin_l @(12, 29, -40) @(15, 34, -32) W @{ mark = 'finPanel' }
# Landing skids under the sponsons: graphite, two supports each, flat contact plane at y 0.
P skid_l skids @(11, 0, -30) @(15, 2, 10) D
P skid_post_a_l skids @(11, 2, -26) @(15, 4, -22) D
P skid_post_b_l skids @(11, 2, 4) @(15, 4, 8) D
# Seat and console in the cabin (floor y 8). Seat surface y 10.
P seat_pad cockpit @(-5, 8, -4) @(5, 10, 6) K
P seat_back cockpit @(-5, 10, -8) @(5, 22, -6) K
P console cockpit @(-6, 8, 13) @(6, 14, 17) W @{ fm = @{ north = 'D'; up = 'D' }; mark = 'console' }
# Canopy frame (graphite): roof rails and spine, rear and front posts, windshield posts along the slope.
P rail_high_l canopy @(6, 29, -10) @(8, 31, 6) D
P post_rear_l canopy @(6, 16, -10) @(8, 29, -9) D
P post_mid_l canopy @(6, 16, 5) @(8, 29, 6) D
P roof_rail_rear canopy @(-6, 29, -10) @(6, 31, -9) D
P roof_spine canopy @(-1, 31, -9) @(1, 32, 6) D
P post_front_l canopy @(6, 16, 19) @(8, 35.8, 20) D @{ rot = @(-45.0, 0.0, 0.0); piv = @(0.0, 16.0, 20.0) }
# Canopy glass, one pane each. Side panes step down under the windshield.
P glass_side_l canopy @(7, 16, -9) @(8, 29, 5) S
P glass_side_a_l canopy @(7, 16, 6) @(8, 26, 10) S
P glass_side_b_l canopy @(7, 16, 10) @(8, 22, 14) S
P glass_side_c_l canopy @(7, 16, 14) @(8, 18, 18) S
P glass_rear canopy @(-6, 22, -10) @(6, 29, -9) S
P glass_roof canopy @(-6, 30, -9) @(6, 31, 5) S
# Windshield leaned back 45 degrees about its lower edge (y 16, z 20): top edge at y 30, z 6.
P glass_front canopy @(-6, 16, 19) @(6, 35.8, 20) S @{ rot = @(-45.0, 0.0, 0.0); piv = @(0.0, 16.0, 20.0) }
# Lights (amber, full-bright), 0.4 off the surface: sponson and prong sides, wing trailing edges.
P glow_hull_l glow @(20, 8, -6) @(20.4, 10, 6) A
P glow_prong_l glow @(18, 7, 17) @(18.4, 9, 26) A
P glow_wing_l glow @(28, 9.5, -28.4) @(36, 11.5, -28) A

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
    $p.occluder = $p.static -and ($p.n -notlike 'glow_*') -and ($p.n -notlike 'glass_*')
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
    # Marian design system (spec p.2): ceramic #DEDCD2, survey orange #E8742A, graphite #30343A,
    # canopy #748993, amber #FFB84D. Tiers: top faces, sides, undersides.
    W = @((Rgb '#E2DCCB'), (Rgb '#D2CCBB'), (Rgb '#B6B0A1'))
    D = @((Rgb '#3A3E45'), (Rgb '#30343A'), (Rgb '#25282D'))
    O = @((Rgb '#E8742A'), (Rgb '#D86A25'), (Rgb '#B8591F'))
    S = @((Rgb '#8A9EA8'), (Rgb '#748993'), (Rgb '#748993'))
    A = @((Rgb '#FFB84D'), (Rgb '#FFB84D'), (Rgb '#FFB84D'))
    K = @((Rgb '#2A2D32'), (Rgb '#24272B'), (Rgb '#1E2024'))
}
$GLASS_ALPHA = 150   # about 60% opaque: at 35% the canopy read as an open cage under shaders (r2)
$GRIME = Rgb '#7A7468'; $CHIP = Rgb '#8E8C85'; $VENT = Rgb '#181A1D'
$GLASS_HI = Rgb '#A9BCC4'; $AMBER_HI = Rgb '#FFD9A0'; $AMBER = Rgb '#FFB84D'

$px = New-Object 'int[]' ($ATLAS * $ATLAS)   # ARGB, 0 = transparent
function Get-Seed([string]$s) {
    $h = [System.Security.Cryptography.MD5]::Create().ComputeHash([Text.Encoding]::UTF8.GetBytes($s))
    return [BitConverter]::ToInt32($h, 0) -band 0x7FFFFFFF
}
function Clamp([double]$v) { [int][Math]::Max(0, [Math]::Min(255, [Math]::Round($v))) }

# Material at a model point after markings.
function Get-Mat($p, [string]$face, $pt, [string]$mat) {
    switch ($p.mark) {
        # Nose stripes: orange on the prong and sponson tops at x 8..12, running beside the canopy; graphite below y 7 on the sides.
        'prongStripe' { $ax = [Math]::Abs($pt[0]); if ($face -eq 'up' -and $ax -ge 8 -and $ax -le 12) { return 'O' }; if ($face -ne 'up' -and $face -ne 'down' -and $pt[1] -lt 7) { return 'D' } }
        # Prong tips: an orange cap across the whole top.
        'prongTip'    { if ($face -eq 'up') { return 'O' }; if ($face -ne 'down' -and $pt[1] -lt 9) { return 'D' } }
        # Wing-tip band, x 36..40.
        'tipBand'     { if ($face -ne 'down' -and [Math]::Abs($pt[0]) -ge 36) { return 'O' } }
        # Engine pod: white top and upper sides over graphite, orange collar band at z -37..-34.
        'pod'         { if ($face -ne 'north' -and $face -ne 'south' -and $face -ne 'down') { if ($pt[2] -ge -37 -and $pt[2] -le -34) { return 'O' }; if ($face -eq 'up' -or $pt[1] -ge 15) { return 'W' } } }
        # Orange band through the middle fin step.
        'finStripe'   { if ($face -ne 'up' -and $face -ne 'down' -and $pt[1] -ge 26) { return 'O' } }
        # Outer upper fin panel.
        'finPanel'    { if ($face -eq 'east' -or $face -eq 'up') { return 'O' } }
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

$chipParts = @('wing_root_l', 'wing_tip_l', 'prong_l', 'deck', 'fin_high_l', 'sill_l')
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
            $a = if ($mat -eq 'S') { $GLASS_ALPHA } else { 255 }
            # 2 noise
            $ck = "$([Math]::Floor($i / 2)),$([Math]::Floor($j / 2))"
            if (-not $clump.ContainsKey($ck)) { $clump[$ck] = $rng.Next(-5, 6) }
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
            # Engine vents: dark 1-px slots on the outer face (behind the collar), every other row.
            if ($p.mark -eq 'pod' -and $face -eq 'east' -and $pt[2] -ge -31 -and $pt[2] -le -24 -and $pt[1] -ge 7 -and $pt[1] -le 13 -and ([int][Math]::Floor($pt[1]) % 2) -eq 0) { $c = $VENT }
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
        $per = if ($tier -eq 0) { 300.0 } else { 200.0 }   # review r1: about three times the first pass
        $mult = if ($p.b -eq 'skids') { 2.0 } else { 1.0 }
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
        if ($tier -eq 1 -and $w -ge 6 -and $h -ge 6) {   # side faces big enough for a streak (review r1)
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
$texPath = Join-Path $res 'textures\entity\kestrel.png'
Save-Png $px $ATLAS $texPath

# ------------------------------------------------------------------------------------------------ item icon
# Top-down silhouette, nose up: each 16x16 pixel takes the top colour of the highest part over it.
$icon = New-Object 'int[]' 256; $top = New-Object 'double[]' 256
for ($k = 0; $k -lt 256; $k++) { $top[$k] = -1 }
function To-Argb($c) { return (255 -shl 24) -bor ((Clamp $c[0]) -shl 16) -bor ((Clamp $c[1]) -shl 8) -bor (Clamp $c[2]) }
foreach ($p in $parts) {
    if ($p.n -like 'glow_*' -or $p.n -like 'seat_*' -or $p.n -eq 'console') { continue }
    $mat = if ($p.fm.ContainsKey('up')) { $p.fm['up'] } else { $p.m }
    if ($p.n -like 'wing_tip*' -or $p.n -like 'fin_high*') { $mat = 'O' }
    $ytop = $p.t[1]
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
Save-Png $outlined 16 (Join-Path $res 'textures\item\kestrel.png')

# ------------------------------------------------------------------------------------------------ bbmodel
function Get-Uuid([string]$s) {
    $h = [System.Security.Cryptography.MD5]::Create().ComputeHash([Text.Encoding]::UTF8.GetBytes("kestrel:$s"))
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
$animators = [ordered]@{}

$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($texPath))
$model = [ordered]@{
    meta = [ordered]@{ format_version = '4.9'; model_format = 'free'; box_uv = $false }
    name = 'kestrel'; model_identifier = ''; visible_box = @(1, 1, 0)
    variable_placeholders = "variable.engine_rotation=1`nvariable.pressing_interpolated_x=0`nvariable.pressing_interpolated_z=0`n"
    variable_placeholder_buttons = @(); timeline_setups = @(); unhandled_root_fields = [ordered]@{}
    resolution = [ordered]@{ width = $ATLAS; height = $ATLAS }
    elements = $elements.ToArray()
    outliner = $outliner
    textures = @([ordered]@{
        path = ''; name = 'kestrel.png'; folder = ''; namespace = ''; id = '0'; width = $ATLAS; height = $ATLAS
        uv_width = $ATLAS; uv_height = $ATLAS; particle = $false; layers_enabled = $false; sync_to_project = ''; render_mode = 'default'
        render_sides = 'auto'; frame_time = 1; frame_order_type = 'loop'; frame_order = ''; frame_interpolate = $false; visible = $true
        internal = $true; saved = $true; uuid = (Get-Uuid 'texture'); relative_path = '../textures/entity/kestrel.png'
        source = "data:image/png;base64,$b64" })
    animations = @([ordered]@{
        uuid = (Get-Uuid 'animation'); name = 'animation'; loop = 'loop'; override = $false; length = 0; snapping = 24; selected = $false
        anim_time_update = ''; blend_weight = ''; start_delay = ''; loop_delay = ''; animators = $animators })
}
$json = $model | ConvertTo-Json -Depth 40 -Compress
$objDir = Join-Path $res 'objects'; New-Item -ItemType Directory -Force $objDir | Out-Null
[IO.File]::WriteAllText((Join-Path $objDir 'kestrel.bbmodel'), $json, (New-Object Text.UTF8Encoding $false))

$drawnFaces = ($parts | ForEach-Object { $p = $_; ($FACES | Where-Object { $p.drawn[$_] }).Count } | Measure-Object -Sum).Sum
Write-Host ("kestrel: {0} parts, {1} faces drawn, {2} atlas rects, {3} px used ({4:P0} of the atlas), {5} warnings" -f $parts.Count, $drawnFaces, $rects.Count, $used, ($used / ($ATLAS * $ATLAS)), $warn)

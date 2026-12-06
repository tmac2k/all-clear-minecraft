# Paints Lifeboat Field's textures: the unlit and red light strips, the five arrivals-room fittings,
# the port transponder and Noor's suit (the crew texture with the Pilgrim orange turned port grey-blue).
#   powershell -ExecutionPolicy Bypass -File tools\paint-port.ps1
Add-Type -AssemblyName System.Drawing
$assets = Join-Path (Split-Path $PSScriptRoot -Parent) 'mod\src\main\resources\assets\allclear\textures'
$block = Join-Path $assets 'block'; $item = Join-Path $assets 'item'; $entity = Join-Path $assets 'entity'

function C([string]$hex) { [System.Drawing.ColorTranslator]::FromHtml($hex) }
function New-Bmp([string]$fill) {
    $b = New-Object System.Drawing.Bitmap 16, 16
    for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $b.SetPixel($x, $y, (C $fill)) } }
    return ,$b
}
function Rect($b, [int]$x0, [int]$y0, [int]$x1, [int]$y1, [string]$hex) {
    for ($y = $y0; $y -le $y1; $y++) { for ($x = $x0; $x -le $x1; $x++) { $b.SetPixel($x, $y, (C $hex)) } }
}
function Bevel($b, [string]$hi, [string]$sh) {
    for ($i = 0; $i -lt 16; $i++) { $b.SetPixel($i, 0, (C $hi)); $b.SetPixel(0, $i, (C $hi)) }
    for ($i = 0; $i -lt 16; $i++) { $b.SetPixel($i, 15, (C $sh)); $b.SetPixel(15, $i, (C $sh)) }
}
function Save($b, [string]$dir, [string]$name) { $b.Save((Join-Path $dir "$name.png"), [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose() }

# Recolours an existing texture: every pixel keeps its brightness, takes the new hue. $keep: pixels to leave alone.
function Recolour([string]$src, [string]$dst, [scriptblock]$map) {
    $in = [System.Drawing.Bitmap]::FromFile($src)
    $out = New-Object System.Drawing.Bitmap $in.Width, $in.Height
    for ($y = 0; $y -lt $in.Height; $y++) {
        for ($x = 0; $x -lt $in.Width; $x++) {
            $p = $in.GetPixel($x, $y)
            $out.SetPixel($x, $y, (& $map $p))
        }
    }
    $in.Dispose()
    $out.Save($dst, [System.Drawing.Imaging.ImageFormat]::Png); $out.Dispose()
}
function Tint($p, [double]$r, [double]$g, [double]$b) {
    $l = ($p.R * 0.3 + $p.G * 0.59 + $p.B * 0.11)
    [System.Drawing.Color]::FromArgb($p.A, [int][Math]::Min(255, $l * $r), [int][Math]::Min(255, $l * $g), [int][Math]::Min(255, $l * $b))
}

# ---- light strips: unlit (a dull grey lens) and the dim red marker
foreach ($dir in @($block, $item)) {
    Recolour (Join-Path $dir 'light_strip_orange.png') (Join-Path $dir 'light_strip_dark.png') { param($p) if ($p.A -eq 0) { $p } else { Tint $p 0.30 0.31 0.34 } }
    Recolour (Join-Path $dir 'light_strip_orange.png') (Join-Path $dir 'light_strip_red.png') { param($p) if ($p.A -eq 0) { $p } else { Tint $p 0.95 0.16 0.12 } }
}

# ---- Noor: the crew suit, its orange turned to the port's grey-blue
Recolour (Join-Path $entity 'crew_2.png') (Join-Path $entity 'noor.png') {
    param($p)
    if ($p.A -eq 0) { return $p }
    # Pilgrim orange: strong red, middling green, little blue.
    if ($p.R -gt 150 -and $p.G -gt 60 -and $p.G -lt 170 -and $p.B -lt 90 -and ($p.R - $p.B) -gt 90) { return (Tint $p 0.50 0.72 1.00) }
    return $p
}

# ---- fittings: a shared dark side, and five fronts
$side = New-Bmp '#3A3F47'; Bevel $side '#4A505A' '#2A2E35'; Rect $side 3 3 12 3 '#333840'; Rect $side 3 12 12 12 '#333840'; Save $side $block 'port_fixture_side'
$top = New-Bmp '#40454D'; Bevel $top '#525862' '#2E3239'; Rect $top 6 6 9 9 '#33373E'; Save $top $block 'port_fixture_top'

# Intercom: grille above, an orange talk bar, a green lamp.
$b = New-Bmp '#3A3F47'; Bevel $b '#4A505A' '#2A2E35'
Rect $b 3 2 12 8 '#22252B'
for ($y = 3; $y -le 7; $y += 2) { for ($x = 4; $x -le 11; $x += 2) { $b.SetPixel($x, $y, (C '#5C6470')) } }
Rect $b 4 10 11 12 '#E8742A'; Rect $b 4 10 11 10 '#F59A55'
$b.SetPixel(13, 2, (C '#6BE38A')); Save $b $block 'port_intercom_front'

# Board: a dark screen, an orange header, amber lines of unequal length.
$b = New-Bmp '#2B2F36'; Bevel $b '#4A505A' '#1E2126'
Rect $b 1 1 14 14 '#14171B'; Rect $b 2 2 13 3 '#E8742A'
$len = @(10, 7, 11, 5, 9)
for ($i = 0; $i -lt 5; $i++) { Rect $b 2 (5 + 2 * $i) (1 + $len[$i]) (5 + 2 * $i) '#F2C36B'; $b.SetPixel(13, 5 + 2 * $i, (C '#7FD08A')) }
Save $b $block 'port_board_front'

# Hatch: a steel drawer with a seam, a handle and hazard stripes along the sill.
$b = New-Bmp '#8E949C'; Bevel $b '#B4BAC2' '#5F646B'
Rect $b 2 2 13 10 '#A3A9B1'; Rect $b 2 6 13 6 '#6E737A'; Rect $b 6 8 9 8 '#3A3F47'; Rect $b 6 4 9 4 '#3A3F47'
for ($x = 1; $x -le 14; $x++) { $col = if ((($x - 1) % 4) -lt 2) { '#E8B02A' } else { '#2A2E35' }; Rect $b $x 12 $x 13 $col }
Save $b $block 'port_hatch_front'

# Locker: a white door, three vent slits, an orange band, a handle.
$b = New-Bmp '#E6E4DE'; Bevel $b '#F7F6F2' '#B9B6AE'
Rect $b 3 2 10 2 '#9A978F'; Rect $b 3 4 10 4 '#9A978F'; Rect $b 3 6 10 6 '#9A978F'
Rect $b 1 9 14 10 '#E8742A'; Rect $b 12 4 12 7 '#5F646B'; Rect $b 4 12 8 12 '#C9C6BE'
Save $b $block 'port_locker_front'

# Manifest: a sheet under glass, six names, one line in orange (yours).
$b = New-Bmp '#3A3F47'; Bevel $b '#4A505A' '#2A2E35'
Rect $b 2 1 13 14 '#EFE9D8'; Rect $b 2 1 13 1 '#D8D1BC'; Rect $b 3 2 9 2 '#4B4B4B'
$len = @(8, 9, 7, 9, 6, 8)
for ($i = 0; $i -lt 6; $i++) { $col = if ($i -eq 0) { '#E8742A' } else { '#6B6B6B' }; Rect $b 3 (4 + 2 * $i - ($i -eq 5)) (2 + $len[$i]) (4 + 2 * $i - ($i -eq 5)) $col; $b.SetPixel(12, (4 + 2 * $i - ($i -eq 5)), (C '#7FA86B')) }
Save $b $block 'port_manifest_front'

# ---- the transponder: a small white unit, orange cap, a lit lamp
$b = New-Object System.Drawing.Bitmap 16, 16
Rect $b 5 4 10 13 '#E6E4DE'; Rect $b 5 4 10 4 '#F7F6F2'; Rect $b 10 5 10 13 '#B9B6AE'; Rect $b 5 13 10 13 '#9A978F'
Rect $b 5 4 10 6 '#E8742A'; Rect $b 6 8 9 10 '#22252B'; $b.SetPixel(7, 9, (C '#6BE38A')); $b.SetPixel(8, 9, (C '#3E8F55'))
Rect $b 7 1 7 3 '#5F646B'; $b.SetPixel(7, 0, (C '#FF5A3C'))
Save $b $item 'port_transponder'
Write-Host 'Port textures painted.'

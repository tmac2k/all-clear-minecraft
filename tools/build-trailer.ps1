# All Clear: cut the trailer from its clips (docs/trailer.md).
#
#   .\tools\build-trailer.ps1 [-Edit tools\trailer-edit.txt] [-Out build\trailer\all-clear-trailer.mp4]
#
# Reads the edit list, cuts each clip from build/shots/trailer_*/<clip>.mp4 to its exact length (frame-accurate,
# 60 fps), joins them, draws the title cards (Bahnschrift, the store banner's type) and lays them over with fades,
# then muxes the trailer cue (mod/build/trailer/trailer.wav; render it with gradlew renderTrailer).
# Needs ffmpeg (winget install Gyan.FFmpeg).
param(
    [string] $Edit = (Join-Path $PSScriptRoot 'trailer-edit.txt'),
    [string] $Out = (Join-Path (Split-Path $PSScriptRoot -Parent) 'build\trailer\all-clear-trailer.mp4')
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$ffmpeg = (Get-Command ffmpeg -ErrorAction SilentlyContinue).Source
if (-not $ffmpeg) { $ffmpeg = (Get-ChildItem "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Gyan.FFmpeg*\*\bin\ffmpeg.exe" -ErrorAction SilentlyContinue | Select-Object -First 1).FullName }
if (-not $ffmpeg) { throw 'ffmpeg not found (winget install Gyan.FFmpeg)' }
$music = Join-Path $repo 'mod\build\trailer\trailer.wav'
if (-not (Test-Path $music)) { throw "No ${music}: run gradlew renderTrailer first" }
$work = Join-Path $repo 'build\trailer\work'
Remove-Item $work -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $work | Out-Null
$inv = [Globalization.CultureInfo]::InvariantCulture

function Find-Clip([string] $name) {
    $hit = Get-ChildItem (Join-Path $repo 'build\shots') -Recurse -Filter "$name.mp4" -ErrorAction SilentlyContinue |
        Where-Object { $_.Directory.Name -like 'trailer_*' } | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $hit) { throw "Clip $name not found under build\shots\trailer_*" }
    $hit.FullName
}

# ---- parse
$cuts = @(); $texts = @()
foreach ($line in Get-Content $Edit -Encoding UTF8) {
    $l = $line.Trim()
    if ($l -eq '' -or $l.StartsWith('#')) { continue }
    $p = $l -split '\s+'
    if ($p[0] -eq 'cut') {
        $c = [pscustomobject]@{ len = [double]::Parse($p[1], $inv); clip = $p[2]; in = [double]::Parse($p[3], $inv); fi = 0.0; fo = 0.0; speed = 1.0 }
        foreach ($opt in $p[4..($p.Length)]) {
            if ($opt -match '^fi=(.+)$') { $c.fi = [double]::Parse($Matches[1], $inv) }
            if ($opt -match '^fo=(.+)$') { $c.fo = [double]::Parse($Matches[1], $inv) }
            if ($opt -match '^speed=(.+)$') { $c.speed = [double]::Parse($Matches[1], $inv) }
        }
        $cuts += $c
    } elseif ($p[0] -eq 'text') {
        $m = [regex]::Match($l, '^text\s+(\S+)\s+(\S+)\s+(\S+)\s+(.+)$')
        $texts += [pscustomobject]@{ from = [double]::Parse($m.Groups[1].Value, $inv); to = [double]::Parse($m.Groups[2].Value, $inv); style = $m.Groups[3].Value; text = $m.Groups[4].Value }
    }
}
$total = ($cuts | Measure-Object -Property len -Sum).Sum
Write-Host ("{0} cuts, {1:0.00} s; {2} title cards" -f $cuts.Count, $total, $texts.Count)

# ---- cut each segment to its exact frame count
$list = @()
for ($i = 0; $i -lt $cuts.Count; $i++) {
    $c = $cuts[$i]
    $seg = Join-Path $work ('seg_{0:000}.mp4' -f $i)
    $frames = [int][math]::Round($c.len * 60)
    $vf = 'fps=60,scale=1920:1080:flags=lanczos,setsar=1,format=yuv420p'
    if ($c.fi -gt 0) { $vf += ",fade=t=in:st=0:d=$($c.fi.ToString($inv))" }
    if ($c.fo -gt 0) { $vf += ",fade=t=out:st=$(($c.len - $c.fo).ToString($inv)):d=$($c.fo.ToString($inv))" }
    if ($c.clip -eq 'black') {
        & $ffmpeg -hide_banner -loglevel error -y -f lavfi -i "color=c=black:s=1920x1080:r=60" -frames:v $frames -vf $vf -c:v libx264 -crf 12 -preset fast $seg
    } else {
        $src = Find-Clip $c.clip
        # tpad clones the last frame if a clip runs short, so the edit never drifts off the music.
        & $ffmpeg -hide_banner -loglevel error -y -ss $c.in.ToString($inv) -i $src -an -frames:v $frames -vf "tpad=stop_mode=clone:stop_duration=60,setpts=PTS/$($c.speed.ToString($inv)),$vf" -c:v libx264 -crf 12 -preset fast $seg
    }
    if ($LASTEXITCODE -ne 0) { throw "ffmpeg failed on cut $i ($($c.clip))" }
    $list += "file '$($seg -replace '\\','/')'"
}
$listFile = Join-Path $work 'list.txt'
[IO.File]::WriteAllLines($listFile, $list)
$video = Join-Path $work 'video.mp4'
& $ffmpeg -hide_banner -loglevel error -y -f concat -safe 0 -i $listFile -c copy $video
if ($LASTEXITCODE -ne 0) { throw 'ffmpeg concat failed' }

# ---- title cards: transparent 1920x1080 PNGs in the banner's type
Add-Type -AssemblyName System.Drawing
$orange = [System.Drawing.Color]::FromArgb(255, 242, 140, 40)
$white = [System.Drawing.Color]::FromArgb(255, 236, 232, 224)
function Measure-Tracked($g, [string] $text, $font, [float] $track) {
    $fmt = [System.Drawing.StringFormat]::GenericTypographic; $w = 0
    foreach ($ch in $text.ToCharArray()) { $s = [string]$ch; $w += $(if ($s -eq " ") { $font.Size * 0.3 } else { $g.MeasureString($s, $font, 2000, $fmt).Width }) + $track }
    $w - $track
}
function Draw-Centered($g, [string] $text, $font, $color, [float] $cy, [float] $track, [bool] $shadow) {
    $fmt = [System.Drawing.StringFormat]::GenericTypographic
    $x = (1920 - (Measure-Tracked $g $text $font $track)) / 2
    $y = $cy - $font.Size / 2
    $brush = New-Object System.Drawing.SolidBrush $color
    $shade = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(150, 0, 0, 0))
    foreach ($ch in $text.ToCharArray()) {
        $s = [string]$ch
        if ($shadow) { $g.DrawString($s, $font, $shade, $x + 3, $y + 3, $fmt) }
        $g.DrawString($s, $font, $brush, $x, $y, $fmt)
        $x += $(if ($s -eq " ") { $font.Size * 0.3 } else { $g.MeasureString($s, $font, 2000, $fmt).Width }) + $track
    }
}
function Font($name, [float] $px) { New-Object System.Drawing.Font $name, $px, ([System.Drawing.FontStyle]::Regular), ([System.Drawing.GraphicsUnit]::Pixel) }
$cards = @()
for ($i = 0; $i -lt $texts.Count; $i++) {
    $t = $texts[$i]
    $bmp = New-Object System.Drawing.Bitmap 1920, 1080, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAlias'
    $lines = $t.text -split '\|'
    switch ($t.style) {
        'caption' { Draw-Centered $g $lines[0] (Font 'Bahnschrift Light SemiCondensed' 60) $white 860 6 $true }
        'logo' {
            Draw-Centered $g $lines[0] (Font 'Bahnschrift SemiBold Condensed' 210) $orange 500 20 $false
            if ($lines.Count -gt 1) { Draw-Centered $g $lines[1] (Font 'Bahnschrift Light SemiCondensed' 50) $white 660 3 $false }
        }
        'button' {
            Draw-Centered $g $lines[0] (Font 'Bahnschrift SemiBold Condensed' 64) $white 500 6 $false
            if ($lines.Count -gt 1) { Draw-Centered $g $lines[1] (Font 'Bahnschrift Light SemiCondensed' 42) $orange 590 4 $false }
        }
    }
    $png = Join-Path $work ('card_{0:00}.png' -f $i)
    $bmp.Save($png, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $bmp.Dispose()
    $cards += [pscustomobject]@{ png = $png; from = $t.from; to = $t.to }
}

# ---- overlay the cards with fades, add the music
$fargs = @('-hide_banner', '-loglevel', 'error', '-y', '-i', $video, '-i', $music)
$filter = @(); $last = '[0:v]'
for ($i = 0; $i -lt $cards.Count; $i++) {
    $c = $cards[$i]; $dur = $c.to - $c.from; $fd = [math]::Min(0.5, $dur / 4)
    $fargs += @('-loop', '1', '-framerate', '60', '-t', $dur.ToString($inv), '-i', $c.png)
    $n = $i + 2
    $filter += "[${n}:v]format=rgba,fade=t=in:st=0:d=$($fd.ToString($inv)):alpha=1,fade=t=out:st=$(($dur - $fd).ToString($inv)):d=$($fd.ToString($inv)):alpha=1,setpts=PTS-STARTPTS+$($c.from.ToString($inv))/TB[c$i]"
    $filter += "${last}[c$i]overlay=eof_action=pass:enable='between(t,$($c.from.ToString($inv)),$($c.to.ToString($inv)))'[v$i]"
    $last = "[v$i]"
}
$filterFile = Join-Path $work 'filter.txt'
[IO.File]::WriteAllText($filterFile, ($filter -join ";`n"))
New-Item -ItemType Directory -Force (Split-Path $Out -Parent) | Out-Null
$fargs += @('-/filter_complex', $filterFile, '-map', $last, '-map', '1:a', '-t', $total.ToString($inv),
    '-c:v', 'libx264', '-crf', '16', '-preset', 'slow', '-pix_fmt', 'yuv420p', '-r', '60',
    '-c:a', 'aac', '-b:a', '320k', '-movflags', '+faststart', $Out)
& $ffmpeg @fargs
if ($LASTEXITCODE -ne 0) { throw 'ffmpeg final pass failed' }
Write-Host "Trailer: $Out ($([math]::Round((Get-Item $Out).Length / 1MB, 1)) MB)"

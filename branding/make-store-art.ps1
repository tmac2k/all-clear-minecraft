# Store-page art from in-game screenshots only (Modrinth bans AI-made images on project pages).
# No drawing: crops of real screenshots plus type set in Bahnschrift (ships with Windows).
#   .\branding\make-store-art.ps1 -Banner build\shots\marketing_crash2\mk_10a_keyart_dawn_rain.png
#   .\branding\make-store-art.ps1 -Icon build\shots\store_icon\icon_02_quarter_night.png -IconCx 900 -IconCy 720 -IconSize 720   (the chosen icon)
param(
    [string] $Banner,          # 1920x1080 source for the 1920x640 banner
    [int] $BannerTop = 250,    # first source row of the banner crop
    [string] $Icon,            # source for the 512x512 icon
    [int] $IconCx = 960, [int] $IconCy = 540, [int] $IconSize = 640,
    [string] $OutDir = (Join-Path $PSScriptRoot 'store')
)
Add-Type -AssemblyName System.Drawing
New-Item -ItemType Directory -Force $OutDir | Out-Null

function Save-Png($bmp, $path) { $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png); Write-Output $path }

# Draws text with extra letter spacing (GDI+ has no tracking), left-aligned at (x, y). Returns the width.
function Draw-Tracked($g, [string] $text, $font, $brush, [float] $x, [float] $y, [float] $track) {
    $fmt = [System.Drawing.StringFormat]::GenericTypographic
    foreach ($ch in $text.ToCharArray()) {
        $s = [string]$ch
        $g.DrawString($s, $font, $brush, $x, $y, $fmt)
        $w = if ($s -eq ' ') { $font.Size * 0.3 } else { $g.MeasureString($s, $font, 1000, $fmt).Width }
        $x += $w + $track
    }
    return $x
}

if ($Banner) {
    $src = [System.Drawing.Image]::FromFile((Resolve-Path $Banner))
    $bmp = New-Object System.Drawing.Bitmap 1920, 640
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = 'HighQualityBicubic'; $g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'
    $g.DrawImage($src, (New-Object System.Drawing.Rectangle 0, 0, 1920, 640), (New-Object System.Drawing.Rectangle 0, $BannerTop, 1920, 640), 'Pixel')
    # Darken the left side so the type reads.
    $grad = New-Object System.Drawing.Drawing2D.LinearGradientBrush (New-Object System.Drawing.Point 0, 0), (New-Object System.Drawing.Point 1100, 0),
        ([System.Drawing.Color]::FromArgb(215, 8, 8, 10)), ([System.Drawing.Color]::FromArgb(0, 8, 8, 10))
    $g.FillRectangle($grad, 0, 0, 1100, 640)
    $orange = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 242, 140, 40))
    $white = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(235, 236, 232, 224))
    $title = New-Object System.Drawing.Font 'Bahnschrift SemiBold Condensed', 150, ([System.Drawing.FontStyle]::Regular), ([System.Drawing.GraphicsUnit]::Pixel)
    $tag = New-Object System.Drawing.Font 'Bahnschrift Light SemiCondensed', 40, ([System.Drawing.FontStyle]::Regular), ([System.Drawing.GraphicsUnit]::Pixel)
    $end = Draw-Tracked $g 'ALL CLEAR' $title $orange 96 205 14
    $g.FillRectangle($orange, 100, 378, 120, 4)
    Draw-Tracked $g 'Earth is safe. Time to come home.' $tag $white 100 400 2 | Out-Null
    Save-Png $bmp (Join-Path $OutDir 'banner-1920x640.png')
    $g.Dispose(); $bmp.Dispose(); $src.Dispose()
}

if ($Icon) {
    $src = [System.Drawing.Image]::FromFile((Resolve-Path $Icon))
    $bmp = New-Object System.Drawing.Bitmap 512, 512
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.InterpolationMode = 'HighQualityBicubic'
    $half = [int]($IconSize / 2)
    $g.DrawImage($src, (New-Object System.Drawing.Rectangle 0, 0, 512, 512), (New-Object System.Drawing.Rectangle ($IconCx - $half), ($IconCy - $half), $IconSize, $IconSize), 'Pixel')
    Save-Png $bmp (Join-Path $OutDir 'icon-512.png')
    # How it reads at the sizes the sites actually show it.
    $small = New-Object System.Drawing.Bitmap 64, 64
    $gs = [System.Drawing.Graphics]::FromImage($small); $gs.InterpolationMode = 'HighQualityBicubic'
    $gs.DrawImage($bmp, 0, 0, 64, 64)
    Save-Png $small (Join-Path $OutDir 'icon-64-preview.png')
    $gs.Dispose(); $small.Dispose(); $g.Dispose(); $bmp.Dispose(); $src.Dispose()
}

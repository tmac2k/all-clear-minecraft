# Packs a folder of screenshots into one labelled JPEG contact sheet (for the structure review loop).
#   .\tools\contact-sheet.ps1 -Dir build\shots\crash_site -Out build\shots\crash_site_sheet.jpg
param(
    [Parameter(Mandatory)] [string] $Dir,
    [Parameter(Mandatory)] [string] $Out,
    [int] $Cols = 3,
    [int] $CellW = 640,
    [int] $Quality = 55,
    [switch] $Base64
)
Add-Type -AssemblyName System.Drawing
$files = Get-ChildItem $Dir -Filter '*.png' | Sort-Object Name
$cellH = [int]($CellW * 9 / 16)
$rows = [math]::Ceiling($files.Count / $Cols)
$sheet = New-Object System.Drawing.Bitmap ($Cols * $CellW), ($rows * $cellH)
$g = [System.Drawing.Graphics]::FromImage($sheet)
$g.InterpolationMode = 'HighQualityBicubic'
$g.Clear([System.Drawing.Color]::Black)
$font = New-Object System.Drawing.Font 'Segoe UI', 13, ([System.Drawing.FontStyle]::Bold)
$i = 0
foreach ($f in $files) {
    $img = [System.Drawing.Image]::FromFile($f.FullName)
    $x = ($i % $Cols) * $CellW; $y = [math]::Floor($i / $Cols) * $cellH
    $g.DrawImage($img, $x, $y, $CellW - 2, $cellH - 2)
    $label = "$($i + 1). " + ($f.BaseName -replace '^[a-z]+_\d+_', '' -replace '_', ' ')
    $g.FillRectangle((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(170, 0, 0, 0))), $x, $y, 260, 26)
    $g.DrawString($label, $font, [System.Drawing.Brushes]::White, $x + 4, $y + 2)
    $img.Dispose(); $i++
}
$enc = [System.Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object MimeType -eq 'image/jpeg'
$p = New-Object System.Drawing.Imaging.EncoderParameters 1
$p.Param[0] = New-Object System.Drawing.Imaging.EncoderParameter ([System.Drawing.Imaging.Encoder]::Quality), ([long]$Quality)
$sheet.Save($Out, $enc, $p)
$g.Dispose(); $sheet.Dispose()
"{0} ({1:N0} KB)" -f $Out, ((Get-Item $Out).Length / 1KB)

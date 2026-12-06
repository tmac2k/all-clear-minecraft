# Builds every derived All Clear icon from the master art in branding/.
#   powershell -File tools\make-icons.ps1
# Uses Windows' built-in WIC decoder (reads WebP on Windows 10/11), no extra tools needed.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName PresentationCore
$root = Split-Path $PSScriptRoot
$src  = Join-Path $root 'branding\all-clear-icon.webp'

$s = [IO.File]::OpenRead($src)
$frame = [Windows.Media.Imaging.BitmapDecoder]::Create($s, 'None', 'OnLoad').Frames[0]
$s.Close()

function Get-PngBytes([int]$size) {
    $scale = $size / $frame.PixelWidth
    $tb = New-Object Windows.Media.Imaging.TransformedBitmap($frame, (New-Object Windows.Media.ScaleTransform($scale, $scale)))
    # Always write 32-bit RGBA. The source has no alpha, and a 24-bit RGB PNG gets misread by
    # FancyMenu's window-icon code (it hands the bytes to GLFW as RGBA): garbled, see-through icon.
    $rgba = New-Object Windows.Media.Imaging.FormatConvertedBitmap($tb, [Windows.Media.PixelFormats]::Bgra32, $null, 0)
    $enc = New-Object Windows.Media.Imaging.PngBitmapEncoder
    $enc.Frames.Add([Windows.Media.Imaging.BitmapFrame]::Create($rgba))
    $ms = New-Object IO.MemoryStream
    $enc.Save($ms)
    return ,$ms.ToArray()
}

function Write-Png([string]$rel, [int]$size) {
    $path = Join-Path $root $rel
    New-Item -ItemType Directory -Force (Split-Path $path) | Out-Null
    [IO.File]::WriteAllBytes($path, (Get-PngBytes $size))
    "$rel ${size}x${size}"
}

# Big-endian helpers for the .icns container
function Get-BE([int]$n) { $b = [BitConverter]::GetBytes($n); [Array]::Reverse($b); return ,$b }

function Write-Icns([string]$rel) {
    # icns = 'icns' + total length, then entries of type + length + PNG data
    $entries = @(@('ic07', 128), @('ic08', 256), @('ic09', 512))
    $body = New-Object IO.MemoryStream
    foreach ($e in $entries) {
        $png = Get-PngBytes $e[1]
        $body.Write([Text.Encoding]::ASCII.GetBytes($e[0]), 0, 4)
        $body.Write((Get-BE ($png.Length + 8)), 0, 4)
        $body.Write($png, 0, $png.Length)
    }
    $out = New-Object IO.MemoryStream
    $out.Write([Text.Encoding]::ASCII.GetBytes('icns'), 0, 4)
    $out.Write((Get-BE ($body.Length + 8)), 0, 4)
    $body.WriteTo($out)
    $path = Join-Path $root $rel
    New-Item -ItemType Directory -Force (Split-Path $path) | Out-Null
    [IO.File]::WriteAllBytes($path, $out.ToArray())
    "$rel (128/256/512)"
}

Write-Png 'branding\all-clear-icon-512.png' 512                      # store page uploads
Write-Png 'mod\src\main\resources\allclear.png' 256                  # All Clear Core logo in the Mods list
Write-Png 'pack\icon.png' 256                                        # Prism / MultiMC instance icon
Write-Png 'pack\config\fancymenu\assets\window_icon\icon_16.png' 16  # game window / taskbar icon
Write-Png 'pack\config\fancymenu\assets\window_icon\icon_32.png' 32
Write-Icns 'pack\config\fancymenu\assets\window_icon\icon.icns'      # macOS dock icon

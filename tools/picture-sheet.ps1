# Lays pictures out on one sheet, black borders cut off: picture-sheet.ps1 -Out sheet.png -Columns 3 -Width 600 a.png b.png ...
[CmdletBinding(PositionalBinding = $false)]
param([string]$Out, [int]$Columns = 3, [int]$Width = 600, [Parameter(ValueFromRemainingArguments)][string[]]$Files)
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing @'
using System; using System.Drawing; using System.Drawing.Imaging; using System.Runtime.InteropServices;
public static class Trim {
  public static Rectangle Box(Bitmap b, int top) {
    var d = b.LockBits(new Rectangle(0, 0, b.Width, b.Height), ImageLockMode.ReadOnly, PixelFormat.Format32bppArgb);
    var p = new int[d.Stride / 4 * b.Height]; Marshal.Copy(d.Scan0, p, 0, p.Length); b.UnlockBits(d);
    int x0 = b.Width, y0 = b.Height, x1 = 0, y1 = 0;
    for (int y = top; y < b.Height; y++) for (int x = 0; x < b.Width; x++) if ((p[y * d.Stride / 4 + x] & 0xFFFFFF) != 0) { x0 = Math.Min(x0, x); x1 = Math.Max(x1, x); y0 = Math.Min(y0, y); y1 = Math.Max(y1, y); }
    return x1 < x0 ? new Rectangle(0, 0, b.Width, b.Height) : Rectangle.FromLTRB(x0, y0, x1 + 1, y1 + 1);
  }
}
'@
$cells = foreach ($f in $Files) { $b = [Drawing.Bitmap]::new((Resolve-Path $f).Path); $r = [Trim]::Box($b, 22); [pscustomobject]@{ B = $b; R = $r; N = ([IO.Path]::GetFileNameWithoutExtension($f) -replace '^prop_|-\d.*$|^shell_', ''); H = [int][Math]::Ceiling($r.Height * [Math]::Min(1.6, $Width / $r.Width)) } }
$rows = @(); for ($i = 0; $i -lt $cells.Count; $i += $Columns) { $rows += , @($cells[$i..([Math]::Min($i + $Columns, $cells.Count) - 1)]) }
$high = 0; $tops = foreach ($r in $rows) { $high; $high += ($r | Measure-Object H -Maximum).Maximum + 26 }
$s = [Drawing.Bitmap]::new($Columns * ($Width + 8), [int]$high); $g = [Drawing.Graphics]::FromImage($s)
$g.Clear([Drawing.ColorTranslator]::FromHtml('#1c1c22')); $g.InterpolationMode = 'HighQualityBicubic'; $font = [Drawing.Font]::new('Segoe UI', [single]11, [Drawing.FontStyle]::Bold)
for ($r = 0; $r -lt $rows.Count; $r++) { for ($c = 0; $c -lt $rows[$r].Count; $c++) { $q = $rows[$r][$c]; $x = $c * ($Width + 8); $y = @($tops)[$r]; $w = [int]($q.R.Width * $q.H / $q.R.Height)
  $g.DrawString($q.N, $font, [Drawing.Brushes]::Orange, $x + 2, $y + 2); $g.DrawImage($q.B, [Drawing.Rectangle]::new($x, $y + 24, $w, $q.H), $q.R, 'Pixel') } }
$g.Dispose(); $s.Save($Out); $cells | ForEach-Object { $_.B.Dispose() }

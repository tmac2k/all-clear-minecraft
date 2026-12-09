<#
.SYNOPSIS
  Folds black box folders (allclear-blackbox/<world>/) from playtesters into one Markdown summary.
.EXAMPLE
  powershell -File tools\blackbox-fold.ps1 C:\tests\ash\allclear-blackbox\World1 C:\tests\bo\allclear-blackbox\World1
#>
param([Parameter(Mandatory = $true, ValueFromRemainingArguments = $true)][string[]]$Folders)

$runs = @()
$deaths = @{}      # "ch|cause" -> count
$stuck = @{}       # objective -> count
$endings = @{}
$shots = 0; $perimeterDeaths = 0

foreach ($folder in $Folders) {
    $chapterTicks = @{}
    $chapter = 1; $lastGt = -1
    foreach ($file in Get-ChildItem -Path $folder -Filter *.jsonl | Sort-Object Name) {
        foreach ($line in Get-Content -Path $file.FullName -Encoding UTF8) {
            try { $o = $line | ConvertFrom-Json } catch { continue }
            $gt = if ($null -ne $o.gt) { [long]$o.gt } else { $lastGt }
            if ($null -ne $o.ch -and $o.type -ne 'chapter') { $chapter = [int]$o.ch }
            $start = $o.type -eq 'session' -and $o.what -eq 'start'
            if ($lastGt -ge 0 -and $gt -ge $lastGt -and -not $start) { $chapterTicks[$chapter] = [long]$chapterTicks[$chapter] + ($gt - $lastGt) }
            $lastGt = $gt
            switch ($o.type) {
                'chapter' { $chapter = [int]$o.to }
                'death' {
                    $cause = if ($o.cause) { ($o.cause -replace '^minecraft:', '') } else { '?' }
                    $deaths["$chapter|$cause"] = [int]$deaths["$chapter|$cause"] + 1
                    if ($cause -like '*perimeter*') { $perimeterDeaths++ }
                }
                'stuck' { $stuck[$o.obj] = [int]$stuck[$o.obj] + 1 }
                'perimeter' { if ($o.what -eq 'shot') { $shots++ } }
                'ending' { $endings[$o.ending] = [int]$endings[$o.ending] + 1 }
            }
        }
    }
    $runs += , $chapterTicks
}

function Median($xs) {
    $s = @($xs | Sort-Object)
    if ($s.Count -eq 0) { return 0 }
    if ($s.Count % 2) { return $s[[int][math]::Floor($s.Count / 2)] }
    return ($s[$s.Count / 2 - 1] + $s[$s.Count / 2]) / 2
}
function Hm($ticks) { $m = [math]::Round($ticks / 1200); '{0}:{1:00}' -f [math]::Floor($m / 60), ($m % 60) }

"## Black box fold: $($Folders.Count) run(s)"
""
"| Ch | Median | Range | Deaths |"
"|---|---|---|---|"
$chapters = $runs | ForEach-Object { $_.Keys } | Sort-Object -Unique
foreach ($ch in $chapters) {
    $xs = @($runs | ForEach-Object { if ($_.ContainsKey($ch)) { $_[$ch] } })
    $d = ($deaths.Keys | Where-Object { $_ -like "$ch|*" } | ForEach-Object { "$($_.Split('|')[1]) $($deaths[$_])" }) -join ', '
    "| $ch | $(Hm (Median $xs)) | $(Hm (($xs | Measure-Object -Minimum).Minimum))-$(Hm (($xs | Measure-Object -Maximum).Maximum)) | $d |"
}
""
"**Stuck, ranked:** " + ((($stuck.GetEnumerator() | Sort-Object Value -Descending | ForEach-Object { "$($_.Key) x$($_.Value)" }) -join ', '))
""
"**Perimeter:** $shots shots, $perimeterDeaths deaths."
""
"**Endings:** " + ((($endings.GetEnumerator() | ForEach-Object { "$($_.Key) $($_.Value)" }) -join ', '))

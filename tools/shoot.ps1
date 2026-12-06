# All Clear: take shader screenshots of a ShotDirector script in the full pack.
#
#   .\tools\shoot.ps1 -Script tools\shots\crash_site.txt [-NoBuild]
#
# Builds All Clear Core, swaps the jar into pack/mods (packwiz refresh), drops the script into the
# Prism dev instance as allclear-shots.txt (ShotDirector runs it once, with Iris + Complementary), launches
# the instance, waits for the "[SHOTS] done" line and copies the screenshots to build/shots/<script name>/.
# Needs .\dev.ps1 running (the pre-launch sync).
param(
    [Parameter(Mandatory)] [string] $Script,
    [switch] $NoBuild,
    [int] $TimeoutMinutes = 20
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$inst = Join-Path $env:APPDATA 'PrismLauncher\instances\All Clear (dev)\minecraft'
$prism = Join-Path $env:LOCALAPPDATA 'Programs\PrismLauncher\prismlauncher.exe'
$packwiz = Join-Path $env:USERPROFILE 'go\bin\packwiz.exe'
$Script = (Resolve-Path $Script).Path
$name = [IO.Path]::GetFileNameWithoutExtension($Script)

if (-not $NoBuild) {
    Push-Location (Join-Path $repo 'mod')
    $ErrorActionPreference = 'Continue'   # javac warnings on stderr aren't failures
    & cmd /c '.\gradlew.bat build -x test --quiet 2>&1'
    $ErrorActionPreference = 'Stop'
    if ($LASTEXITCODE -ne 0) { Pop-Location; throw 'Gradle build failed' }
    Pop-Location
    $ver = (Select-String -Path (Join-Path $repo 'mod\gradle.properties') -Pattern '^mod_version=(.+)$').Matches[0].Groups[1].Value.Trim()
    $jar = Join-Path $repo "mod\build\libs\allclear-$ver.jar"
    Get-ChildItem (Join-Path $repo 'pack\mods') -Filter 'allclear-*.jar' | Remove-Item -Force
    Copy-Item $jar (Join-Path $repo 'pack\mods')
    Push-Location (Join-Path $repo 'pack'); & $packwiz refresh | Out-Null; Pop-Location
}

# Let the previous game finish exiting, or its log (with its own "[SHOTS] done") is read as ours.
$waitUntil = (Get-Date).AddMinutes(2)
while ((Get-Process javaw -ErrorAction SilentlyContinue) -and (Get-Date) -lt $waitUntil) { Start-Sleep -Seconds 2 }
Start-Sleep -Seconds 2
$shots = Join-Path $inst 'screenshots'
New-Item -ItemType Directory -Force $shots | Out-Null
$before = Get-Date
Copy-Item $Script (Join-Path $inst 'allclear-shots.txt') -Force
$log = Join-Path $inst 'logs\latest.log'

& $prism --launch 'All Clear (dev)'
$deadline = (Get-Date).AddMinutes($TimeoutMinutes)
$done = $false
while ((Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 10
    if ((Test-Path $log) -and (Get-Item $log).LastWriteTime -gt $before) {
        if (Select-String -Path $log -Pattern '\[SHOTS\] done' -Quiet) { $done = $true; break }
        if (Select-String -Path $log -Pattern 'Stopping!|---- Minecraft Crash Report' -Quiet) { break }
    }
}
$out = Join-Path $repo "build\shots\$name"
New-Item -ItemType Directory -Force $out | Out-Null
Get-ChildItem $shots -Filter '*.png' | Where-Object { $_.LastWriteTime -gt $before } | Copy-Item -Destination $out -Force
# Trailer clips (ShotCamera "record" steps) land in the game folder's trailer/.
$clips = Join-Path $inst 'trailer'
if (Test-Path $clips) { Get-ChildItem $clips -Filter '*.mp4' | Where-Object { $_.LastWriteTime -gt $before } | Copy-Item -Destination $out -Force }
if (Test-Path $log) { Select-String -Path $log -Pattern '\[SHOTS\]' | ForEach-Object { $_.Line } }
Write-Host "Shots in $out (finished: $done)"

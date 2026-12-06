# All Clear: run a ShotDirector script in the separate "All Clear (story)" Prism instance.
#
#   .\tools\story-run.ps1 -Script tools\shots\load_test.txt [-NoBuild]
#
# Same idea as shoot.ps1, but isolated from the shared dev instance so two sessions never collide:
# the story instance syncs from http://localhost:8081/pack.toml (packwiz serve --port 8081 in this
# checkout's pack/), and this script only watches that instance's own log.
param(
    [Parameter(Mandatory)] [string] $Script,
    [switch] $NoBuild,
    [int] $TimeoutMinutes = 20,
    # Another isolated instance (e.g. "All Clear (scout)", which syncs from port 8082).
    [string] $Instance = 'All Clear (story)'
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$inst = Join-Path $env:APPDATA "PrismLauncher\instances\$Instance\minecraft"
$prism = Join-Path $env:LOCALAPPDATA 'Programs\PrismLauncher\prismlauncher.exe'
$packwiz = Join-Path $env:USERPROFILE 'go\bin\packwiz.exe'
$Script = (Resolve-Path $Script).Path
$name = [IO.Path]::GetFileNameWithoutExtension($Script)

if (-not $NoBuild) {
    Push-Location (Join-Path $repo 'mod')
    $ErrorActionPreference = 'Continue'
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

$log = Join-Path $inst 'logs\latest.log'
# Wait for a previous story-instance game to exit (its log stops changing).
$waitUntil = (Get-Date).AddMinutes(3)
while ((Get-Date) -lt $waitUntil -and (Test-Path $log) -and ((Get-Date) - (Get-Item $log).LastWriteTime).TotalSeconds -lt 15 -and -not (Select-String -Path $log -Pattern 'Stopping!|\[SHOTS\] done' -Quiet)) { Start-Sleep -Seconds 3 }
$shots = Join-Path $inst 'screenshots'
New-Item -ItemType Directory -Force $shots | Out-Null
$before = Get-Date
Copy-Item $Script (Join-Path $inst 'allclear-shots.txt') -Force

& $prism --launch $Instance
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
if (Test-Path $log) { Select-String -Path $log -Pattern '\[SHOTS\]|\[STORY\]' | ForEach-Object { $_.Line } }
Write-Host "Shots in $out (finished: $done)"

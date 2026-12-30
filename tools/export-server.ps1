# Builds the server zip: configs, scripts and a start script that downloads NeoForge and the mods.
#   .\tools\export-server.ps1            -> build\server\AllClear-Server-<version>.zip
# No one else's jars are in it, only All Clear Core. The start files come from tools/server.
param([string] $OutDir = (Join-Path $PSScriptRoot '..\build\server'))
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
$utf8 = New-Object System.Text.UTF8Encoding $false
$pack = (Resolve-Path (Join-Path $PSScriptRoot '..\pack')).Path

# Marked "both" in the pack, but left off the server. Add a mod here if it stops a server from starting.
$LeaveOut = @{
    'no-chat-reports'       = 'pulled from CurseForge, so it cannot be downloaded'
    'no-chat-restrictions'  = 'pulled from CurseForge, so it cannot be downloaded'
    'not-enough-animations' = 'only draws players; its author blocks automatic downloads'
}
# Pictures, menus and resource packs: nothing a server reads.
$ClientOnly = 'shaderpacks', 'journeymap', 'config\openloader', 'config\fancymenu', 'config\drippyloadingscreen',
    'config\create-client.toml', 'kubejs\assets', 'kubejs\client_scripts'

function Get-Toml([string] $path, [string] $key) {
    $m = Select-String -LiteralPath $path -Pattern "^$key = [`"']?([^`"']+)[`"']?" | Select-Object -First 1
    if ($m) { $m.Matches[0].Groups[1].Value }
}
$version = Get-Toml "$pack\pack.toml" 'version'
$neoforge = Get-Toml "$pack\pack.toml" 'neoforge'
# The server list shows this version to players.
if ((Get-Toml "$pack\config\bcc-common.toml" "\s*modpackVersion") -ne $version) { throw "config\bcc-common.toml: set modpackVersion to $version." }

New-Item -ItemType Directory -Force $OutDir | Out-Null
$OutDir = (Resolve-Path $OutDir).Path
$stage = Join-Path $OutDir 'stage'
if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
New-Item -ItemType Directory "$stage\defaults" | Out-Null

# The pack, without the client's part.
Copy-Item -Recurse $pack "$stage\pack"
foreach ($p in $ClientOnly) {
    if (-not (Test-Path "$stage\pack\$p")) { throw "pack\$p is gone: update `$ClientOnly." }
    Remove-Item -Recurse -Force "$stage\pack\$p"
}
foreach ($name in $LeaveOut.Keys) {
    if (-not (Test-Path "$stage\pack\mods\$name.pw.toml")) { throw "$name isn't in the pack any more: remove it from `$LeaveOut." }
    Remove-Item "$stage\pack\mods\$name.pw.toml"
    Write-Host "Left out ${name}: $($LeaveOut[$name])."
}
Get-ChildItem "$stage\pack\mods" -Filter '*.pw.toml' | Where-Object { (Get-Toml $_.FullName 'side') -eq 'client' } | Remove-Item
Push-Location "$stage\pack"
try { & packwiz refresh | Out-Host; if ($LASTEXITCODE) { throw 'packwiz refresh failed' } }
finally { Pop-Location }

# The start files, with the line endings each system needs.
foreach ($f in Get-ChildItem "$PSScriptRoot\server") {
    $text = [System.IO.File]::ReadAllText($f.FullName).Replace("`r`n", "`n").Replace('@NEOFORGE@', $neoforge).Replace('@VERSION@', $version)
    if ($f.Extension -in '.bat', '.txt') { $text = $text.Replace("`n", "`r`n") }
    $to = if ($f.Name -in 'server.properties', 'user_jvm_args.txt') { "$stage\defaults" } else { $stage }
    [System.IO.File]::WriteAllText((Join-Path $to $f.Name), $text, $utf8)
}
Copy-Item "$PSScriptRoot\packwiz-installer-bootstrap.jar" $stage

# Entry by entry: CreateFromDirectory writes backslashes in Windows PowerShell, which break unzipping on Linux.
$zipPath = Join-Path $OutDir "AllClear-Server-$version.zip"
if (Test-Path $zipPath) { Remove-Item $zipPath }
$zip = [System.IO.Compression.ZipFile]::Open($zipPath, 'Create')
try {
    foreach ($f in Get-ChildItem -Recurse -File $stage) {
        $name = $f.FullName.Substring($stage.Length + 1).Replace('\', '/')
        [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $f.FullName, $name)
    }
}
finally { $zip.Dispose() }
Remove-Item -Recurse -Force $stage
$mb = [math]::Round((Get-Item $zipPath).Length / 1MB, 1)
Write-Host "Server pack: $zipPath ($mb MB)"

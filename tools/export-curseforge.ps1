# Builds the CurseForge modpack zip (docs/store-page.md, "Modrinth can't download most of the pack").
#   .\tools\export-curseforge.ps1            -> build\curseforge\AllClear-<version>.zip
#
# On top of `packwiz curseforge export` it does what Craftoria does for OpenLoader packs:
#  1. Every resource pack in config/openloader/packs is bundled in overrides under its numbered name, so the
#     CurseForge app puts it where OpenLoader loads it, in load order. The CurseForge-hosted ones also stay in
#     the manifest (they land unused in resourcepacks/, and their authors get the download).
#  2. Mods packwiz pulls from Modrinth only because CurseForge blocks third-party launchers for them go into the
#     manifest by CurseForge ID instead of being bundled ($CfOnlyForCurseForgeApp).
# The pack files come from the dev instance (installed and hash-checked by packwiz-installer); each one is
# checked against its .pw.toml hash again here. Launch the dev instance once after pack changes.
param(
    [string] $Instance = "$env:APPDATA\PrismLauncher\instances\All Clear (dev)\minecraft",
    [string] $OutDir = (Join-Path $PSScriptRoot '..\build\curseforge')
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
$pack = Resolve-Path (Join-Path $PSScriptRoot '..\pack')

# Modrinth-sourced in packwiz (CurseForge blocks launchers), but the CurseForge app can install them.
$CfOnlyForCurseForgeApp = @{
    'Structory_26.2_v1.3.7.jar'         = @{ projectID = 636540; fileID = 8396883 }
    'Structory_Towers_26.1_v1.0.16.jar' = @{ projectID = 783522; fileID = 7842394 }
    'baubley-heart-canisters-1.21.1-1.4.2.jar' = @{ projectID = 282947; fileID = 8905900 }
}

# CurseForge pulled these projects (rejected, files not downloadable since Nov 2026), so a pack manifest can't
# reference them. They stay in the dev pack; the CurseForge zip leaves them out.
$DroppedFromCurseForge = @{
    634062  = 'No Chat Reports'
    1442925 = 'No Chat Restrictions'
}

# Our own mod, All Clear Core (CurseForge project 1856529). The dev pack keeps the built jar in pack/mods (the
# project isn't approved yet, so packwiz-installer can't fetch it); the CurseForge zip points at the uploaded
# file instead. Upload each new allclear-<ver>.jar to the project first, then add its file ID here.
$AllClearCoreProject = 1856529
$AllClearCoreFiles = @{
    '0.0.149' = 10092522
    '0.0.151' = 10110421
    '0.0.155' = 10146942
    '0.0.170' = 10213962
    '0.0.173' = 10220258
    '0.0.176' = 10273519
    '0.0.177' = 10274835
    '0.0.181' = 10407606
    '0.0.186' = 10499592
    '0.1.0'   = 10529000
    '0.2.0'   = 10605800
    '0.3.0'   = 10738809
    '0.4.0'   = 10815948
    '0.5.0'   = 10832027
}

function Get-Toml([string] $path, [string] $key) {
    $m = Select-String -Path $path -Pattern "^$key = `"?([^`"]+)`"?" | Select-Object -First 1
    if ($m) { $m.Matches[0].Groups[1].Value }
}

$version = Get-Toml (Join-Path $pack 'pack.toml') 'version'
# The server list shows this version to players.
if ((Get-Toml (Join-Path $pack "config\bcc-common.toml") "\s*modpackVersion") -ne $version) { throw "config\bcc-common.toml: set modpackVersion to $version." }
$coreJar = Get-ChildItem (Join-Path $pack 'mods') -Filter 'allclear-*.jar' | Select-Object -First 1
if (-not $coreJar) { throw "No allclear-<ver>.jar in pack/mods." }
$coreVersion = $coreJar.BaseName -replace '^allclear-', ''
if (-not $AllClearCoreFiles.ContainsKey($coreVersion)) {
    throw "$($coreJar.Name) isn't on CurseForge yet: upload it to project $AllClearCoreProject, then add its file ID to `$AllClearCoreFiles."
}
$CfOnlyForCurseForgeApp[$coreJar.Name] = @{ projectID = $AllClearCoreProject; fileID = $AllClearCoreFiles[$coreVersion] }
New-Item -ItemType Directory -Force $OutDir | Out-Null
$zipPath = Join-Path (Resolve-Path $OutDir) "AllClear-$version.zip"
if (Test-Path $zipPath) { Remove-Item $zipPath }

Push-Location $pack
try { & packwiz curseforge export -o $zipPath | Out-Host; if ($LASTEXITCODE) { throw "packwiz export failed" } }
finally { Pop-Location }

$zip = [System.IO.Compression.ZipFile]::Open($zipPath, 'Update')
try {
    $entry = $zip.GetEntry('manifest.json')
    $reader = New-Object System.IO.StreamReader($entry.Open()); $manifest = $reader.ReadToEnd() | ConvertFrom-Json; $reader.Close()
    $files = [System.Collections.ArrayList]@($manifest.files)

    # 1. Bundle every OpenLoader pack under its numbered name.
    $bundled = 0
    foreach ($meta in Get-ChildItem (Join-Path $pack 'config\openloader\packs') -Filter '*.pw.toml') {
        $name = Get-Toml $meta.FullName 'filename'
        $fmt = Get-Toml $meta.FullName 'hash-format'; $want = Get-Toml $meta.FullName 'hash'
        $src = Join-Path $Instance "config\openloader\packs\$name"
        if (-not (Test-Path -LiteralPath $src)) { throw "Missing $src - launch the dev instance once so packwiz-installer fetches it." }
        $got = (Get-FileHash -LiteralPath $src -Algorithm $fmt.ToUpper()).Hash.ToLower()
        if ($got -ne $want) { throw "Hash mismatch for $name in the dev instance - launch it once to refresh." }
        $target = "overrides/config/openloader/packs/$name"
        if (-not $zip.GetEntry($target)) {
            [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, $src, $target) | Out-Null
            $bundled++
        }
    }
    Write-Host "Bundled $bundled OpenLoader packs in overrides (the rest packwiz had already added)."

    # Drop mods whose CurseForge projects were pulled.
    foreach ($projId in @($DroppedFromCurseForge.Keys)) {
        $hit = @($files | Where-Object { $_.projectID -eq $projId })
        foreach ($f in $hit) { $files.Remove($f) }
        if ($hit) { Write-Host "Left out $($DroppedFromCurseForge[$projId]) (project $projId): pulled from CurseForge." }
    }

    # 2. Launcher-blocked CurseForge mods: manifest entry instead of a bundled jar.
    foreach ($jar in $CfOnlyForCurseForgeApp.Keys) {
        $e = $zip.GetEntry("overrides/mods/$jar")
        if ($e) { $e.Delete() }
        $id = $CfOnlyForCurseForgeApp[$jar]
        if (-not ($files | Where-Object { $_.projectID -eq $id.projectID })) {
            [void]$files.Add([pscustomobject]@{ projectID = $id.projectID; fileID = $id.fileID; required = $true })
        }
    }

    $manifest.files = $files
    # 3. The CurseForge app's "recommended by author" RAM (MB): 8 GB. The manifest has no maximum; the store
    #    page asks for 8-12 GB.
    $manifest.minecraft | Add-Member -NotePropertyName recommendedRam -NotePropertyValue 8192 -Force
    $entry.Delete()
    $w = New-Object System.IO.StreamWriter($zip.CreateEntry('manifest.json').Open())
    $w.Write(($manifest | ConvertTo-Json -Depth 6)); $w.Close()

    # Anything still bundled in mods/ must be on CurseForge's approved non-CurseForge list or be our own project.
    $left = $zip.Entries | Where-Object { $_.FullName -like 'overrides/mods/*.jar' } | ForEach-Object { $_.Name }
    if ($left) { Write-Warning ("Jars still bundled (need CurseForge approval or their own project): " + ($left -join ', ')) }
}
finally { $zip.Dispose() }
Write-Host "CurseForge pack: $zipPath"
# All Clear is in beta (owner, Dec 13): versions carry no -beta suffix, and every upload is marked Beta on CurseForge.
Write-Host "Upload it with Release Type: Beta (the All Clear Core jar too)." -ForegroundColor Yellow

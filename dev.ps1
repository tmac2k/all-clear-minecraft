# All Clear dev server.
# Serves pack/ at http://localhost:8080/pack.toml so the "All Clear (dev)" Prism
# instance syncs mods, configs and scripts each time it launches.
# Leave this running while you play-test. Ctrl+C to stop.

$packwiz = Join-Path $env:USERPROFILE 'go\bin\packwiz.exe'
if (-not (Test-Path $packwiz)) {
    Write-Error "packwiz not found at $packwiz. Install it with: go install github.com/packwiz/packwiz@latest"
    exit 1
}

Set-Location (Join-Path $PSScriptRoot 'pack')
Write-Host 'Serving All Clear at http://localhost:8080/pack.toml (Ctrl+C to stop)'
& $packwiz serve

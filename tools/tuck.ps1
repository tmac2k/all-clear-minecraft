# Keeps a dev Minecraft window started after this script out of the way without minimizing it
# (a minimized window stops drawing, and the shots need frames): sends it to the bottom of the
# window stack, without activating it, for the length of the run.
param([int]$Seconds = 420)
Add-Type @"
using System;
using System.Runtime.InteropServices;
public static class Tuck {
    [DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int cx, int cy, uint flags);
}
"@
$started = Get-Date
$bottom = [IntPtr]1
# SWP_NOSIZE | SWP_NOMOVE | SWP_NOACTIVATE
$flags = 0x0001 -bor 0x0002 -bor 0x0010
while (((Get-Date) - $started).TotalSeconds -lt $Seconds) {
    Get-Process java, javaw -ErrorAction SilentlyContinue |
        Where-Object { $_.StartTime -gt $started -and $_.MainWindowHandle -ne 0 -and $_.MainWindowTitle -like 'Minecraft*' } |
        ForEach-Object { [void][Tuck]::SetWindowPos($_.MainWindowHandle, $bottom, 0, 0, 0, 0, $flags) }
    Start-Sleep -Milliseconds 500
}

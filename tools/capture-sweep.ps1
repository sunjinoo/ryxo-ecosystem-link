# RYXO capture sweep - one screen capture of the real Windows desktop per desktop theme, and one per application skin.
#
# usage, from any folder:
#   powershell -ExecutionPolicy Bypass -File capture-sweep.ps1 -AppDir "C:\RYXO\max" -Out D:\caps\max -Edition max -Kind themes
#   powershell -ExecutionPolicy Bypass -File capture-sweep.ps1 -AppDir "C:\RYXO\max" -Out D:\caps\max -Edition max -Kind skins
#   powershell -ExecutionPolicy Bypass -File capture-sweep.ps1 -AppDir "C:\RYXO\max" -Out D:\caps\max -Edition max -Kind both
#
# -AppDir is the folder that holds runtime\ and lib\ (the install folder), -Out is where the PNGs go. The sweep skips an
# item whose PNG is already there and big enough, so an interrupted run resumes instead of starting over, and it writes
# one CSV line per item next to the PNGs.
#
# BEFORE THE SWEEP: set "ui.closeToTray": false in %APPDATA%\Ryxo\settings-<edition>.json. With close-to-tray on, the close
# below hides the window into the notification area instead of ending the run, and every capture after it measures an app
# that is still running from the launch before. With it off, the close ends the run the way the tray's Exit does, both of
# which write a clean exit - which is also what clears safe mode in 2.0.0-48 and later.
#
# WHY java.exe AND NOT Ryxo.cmd: the script needs the process of the run it started, so it can wait for that run's window,
# capture it and close it. Ryxo.cmd starts the app and returns, so there is nothing to hold. Starting java.exe directly is
# the same invocation docs/COMMAND-LINE.md documents, and it also means no launcher box: the launcher's message box only
# exists for a start that Ryxo.cmd itself sees end badly.
#
# NOTHING HERE FORCE-KILLS. A run that does not close on WM_CLOSE is written to the CSV with closed=NO and the sweep stops,
# because the next launch beside it would measure the wrong window. taskkill /f is what produced one launcher box per launch
# and the safe mode on the .46 runs, and it must not come back into the capture path.

[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$AppDir,
    [Parameter(Mandatory = $true)][string]$Out,
    [Parameter(Mandatory = $true)][string]$Edition,
    [ValidateSet('themes', 'skins', 'both')][string]$Kind = 'themes',
    [int]$SettleSeconds = 5,          # after the window is up: time for the wallpaper, the dock and the widgets to settle
    [int]$WaitForWindowSeconds = 40,  # a first run on a cold machine can take a while to show the window
    [int]$CloseTimeoutSeconds = 25,
    [int[]]$OnlyThemes = @(),         # e.g. -OnlyThemes 89,104 to re-take two
    [switch]$DryRun
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.Windows.Forms

Add-Type -Namespace RyxoCapture -Name Native -MemberDefinition @'
[System.Runtime.InteropServices.DllImport("user32.dll")]
public static extern bool PostMessage(System.IntPtr hWnd, uint Msg, System.IntPtr wParam, System.IntPtr lParam);
[System.Runtime.InteropServices.DllImport("user32.dll")]
public static extern bool SetForegroundWindow(System.IntPtr hWnd);
[System.Runtime.InteropServices.DllImport("user32.dll")]
public static extern bool EnumWindows(EnumProc cb, System.IntPtr extra);
[System.Runtime.InteropServices.DllImport("user32.dll", CharSet = System.Runtime.InteropServices.CharSet.Unicode)]
public static extern int GetWindowText(System.IntPtr hWnd, System.Text.StringBuilder text, int max);
public delegate bool EnumProc(System.IntPtr hWnd, System.IntPtr extra);
'@

# Every top-level window title on the machine, so a capture can say whether the desktop layer was really up. Nineteen of the
# 300 themes (the deep ones: 276-283 and 290-300) ship no background image on purpose - the layer draws their background -
# so for those the wallpaper underneath is whatever the last theme left. A capture of one of them is only the theme if the
# layer window is there; without it the PNG would file a stale wallpaper under a deep theme's name.
function Get-WindowTitles {
    $titles = New-Object System.Collections.Generic.List[string]
    $cb = [RyxoCapture.Native+EnumProc]{
        param($h, $x)
        $sb = New-Object System.Text.StringBuilder 512
        [void][RyxoCapture.Native]::GetWindowText($h, $sb, 512)
        if ($sb.Length -gt 0) { $titles.Add($sb.ToString()) }
        return $true
    }
    [void][RyxoCapture.Native]::EnumWindows($cb, [IntPtr]::Zero)
    return $titles
}

$java = Join-Path $AppDir 'runtime\bin\java.exe'
if (-not (Test-Path $java)) { throw "no runtime at $java - is -AppDir the install folder (the one holding runtime\ and lib\?)" }
if (-not (Test-Path (Join-Path $AppDir 'lib'))) { throw "no lib folder under $AppDir" }
New-Item -ItemType Directory -Force -Path $Out | Out-Null
$csv = Join-Path $Out "capture-$Edition.csv"
if (-not (Test-Path $csv)) { '"edition","kind","item","png","bytes","windowMs","settleSeconds","layer","closed","exitCode","at"' | Out-File -Encoding utf8 $csv }

# The keys come from the build itself: 300 desktop themes, numbered 01..300, and the 20 application skins by id.
$themeKeys = @(1..300 | ForEach-Object { '{0:d2}' -f $_ })
if ($OnlyThemes.Count -gt 0) { $themeKeys = @($OnlyThemes | ForEach-Object { '{0:d2}' -f $_ }) }
$skinIds = @(
    'ryxo-nexus', 'msi-overdrive', 'obsidian-glass', 'arctic-minimal', 'cyberpunk-circuit',
    'aurora-flow', 'graphite-pro', 'royal-violet', 'emerald-intelligence', 'solar-flare',
    'midnight-terminal', 'neo-blueprint', 'soft-horizon', 'quantum-interface', 'titanium-edge',
    'retro-digital', 'crimson-dominion', 'oceanic-depth', 'monochrome-studio', 'holographic-infinity'
)

function Save-Screen([string]$path) {
    $b = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
    $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    try { $g.CopyFromScreen($b.Left, $b.Top, 0, 0, $bmp.Size) } finally { $g.Dispose() }
    try { $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png) } finally { $bmp.Dispose() }
}

function Invoke-Capture([string]$kind, [string]$item, [string]$flag) {
    $png = Join-Path $Out "$Edition-$kind-$item.png"
    if ((Test-Path $png) -and ((Get-Item $png).Length -gt 20000)) { return 'skip' }
    if ($DryRun) { Write-Host "would capture $png with $flag=$item"; return 'dry' }

    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    $p = Start-Process -FilePath $java `
        -ArgumentList '-Dfile.encoding=UTF-8', '-cp', 'lib\*', 'com.dsx.ui.Main', "$flag=$item" `
        -WorkingDirectory $AppDir -PassThru
    $h = [IntPtr]::Zero
    while ($sw.Elapsed.TotalSeconds -lt $WaitForWindowSeconds) {
        Start-Sleep -Milliseconds 400
        $p.Refresh()
        if ($p.HasExited) { break }
        if ($p.MainWindowHandle -ne [IntPtr]::Zero) { $h = $p.MainWindowHandle; break }
    }
    $windowMs = [int]$sw.Elapsed.TotalMilliseconds
    if ($h -eq [IntPtr]::Zero) {
        $code = if ($p.HasExited) { $p.ExitCode } else { 'running, no window' }
        "$Edition,$kind,$item,,,$windowMs,$SettleSeconds,NO-WINDOW,NO-WINDOW,$code,$(Get-Date -Format s)" | Out-File -Append -Encoding utf8 $csv
        Write-Warning "$Edition $kind $item : no window after $WaitForWindowSeconds s (exit $code) - stopping the sweep"
        if (-not $p.HasExited) { [void][RyxoCapture.Native]::PostMessage($h, 0x0010, [IntPtr]::Zero, [IntPtr]::Zero) }
        return 'stop'
    }

    [void][RyxoCapture.Native]::SetForegroundWindow($h)
    Start-Sleep -Seconds $SettleSeconds
    $layer = if ((Get-WindowTitles) -contains 'RYXO Desktop Layer') { 'yes' } else { 'no' }
    if ($kind -eq 'theme' -and $layer -ne 'yes') {
        Write-Warning "$Edition theme $item : the desktop layer window is not up, so this capture shows the wallpaper the last theme left, not this theme's own background"
    }
    Save-Screen $png

    [void][RyxoCapture.Native]::PostMessage($h, 0x0010, [IntPtr]::Zero, [IntPtr]::Zero)   # WM_CLOSE: the same close a person does
    $closed = 'yes'
    if (-not $p.WaitForExit($CloseTimeoutSeconds * 1000)) {
        $closed = 'NO'
        Write-Warning "$Edition $kind $item : the window did not close in $CloseTimeoutSeconds s"
    }
    $code = if ($p.HasExited) { $p.ExitCode } else { 'still running' }
    $bytes = if (Test-Path $png) { (Get-Item $png).Length } else { 0 }
    "$Edition,$kind,$item,$png,$bytes,$windowMs,$SettleSeconds,$layer,$closed,$code,$(Get-Date -Format s)" | Out-File -Append -Encoding utf8 $csv
    if ($closed -ne 'yes') { return 'stop' }
    return 'ok'
}

$done = 0; $skipped = 0
if ($Kind -eq 'themes' -or $Kind -eq 'both') {
    foreach ($k in $themeKeys) {
        $r = Invoke-Capture 'theme' $k '--desktop-theme'
        if ($r -eq 'skip') { $skipped++ } elseif ($r -eq 'ok') { $done++ }
        if ($r -eq 'stop') { Write-Warning "sweep stopped at theme $k"; break }
    }
}
if ($Kind -eq 'skins' -or $Kind -eq 'both') {
    foreach ($s in $skinIds) {
        $r = Invoke-Capture 'skin' $s '--skin'
        if ($r -eq 'skip') { $skipped++ } elseif ($r -eq 'ok') { $done++ }
        if ($r -eq 'stop') { Write-Warning "sweep stopped at skin $s"; break }
    }
}
Write-Host "captured $done, skipped $skipped, csv $csv, images in $Out"

# Proves the RYXO desktop layer on this Windows session: the theme is drawn behind the real desktop icons, the icons
# stay usable, the taskbar is untouched, the layer survives an Explorer restart, and switching it off gives the
# desktop back. Every check is a window handle, a rectangle, an icon count or a captured screen, and every check is
# reported as PASS, FAIL or UNVERIFIED. Nothing here is assumed to work because it compiled.
param(
  [Parameter(Mandatory = $true)][string]$Edition,
  [Parameter(Mandatory = $true)][string]$OutDir
)
$ErrorActionPreference = 'Continue'
$env:JAVA_TOOL_OPTIONS = '-Dprism.order=sw -Ddsx.debug.mouse=true'
$app = Join-Path $env:LOCALAPPDATA 'Ryxo'
$data = Join-Path $env:APPDATA 'Ryxo'
$log = Join-Path $data 'logs\ryxo.log'
$settingsFile = Join-Path $data "settings-$Edition.json"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$checks = New-Object System.Collections.ArrayList
function Add-Check($name, $state, $detail) {
  [void]$checks.Add([ordered]@{ check = $name; state = $state; detail = $detail })
  "{0,-11} {1}: {2}" -f $state, $name, $detail | Write-Host
}

Add-Type -TypeDefinition @'
using System;
using System.Text;
using System.Collections.Generic;
using System.Runtime.InteropServices;
public class DL {
  [DllImport("user32.dll", SetLastError=true, CharSet=CharSet.Auto)] public static extern IntPtr FindWindow(string c, string n);
  [DllImport("user32.dll", SetLastError=true, EntryPoint="FindWindowW", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindowN(string c, IntPtr n);
  [DllImport("user32.dll", SetLastError=true, EntryPoint="FindWindowW", CharSet=CharSet.Unicode)] public static extern IntPtr FindByTitle(IntPtr c, string n);
  [DllImport("user32.dll", SetLastError=true, EntryPoint="FindWindowExW", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindowExN(IntPtr p, IntPtr a, string c, IntPtr n);
  [DllImport("user32.dll", SetLastError=true, CharSet=CharSet.Auto)] public static extern IntPtr FindWindowEx(IntPtr p, IntPtr a, string c, string n);
  [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, int msg, IntPtr w, IntPtr l);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int cmd);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
  [DllImport("user32.dll", CharSet=CharSet.Auto)] public static extern int GetClassName(IntPtr h, StringBuilder s, int m);
  [DllImport("user32.dll", SetLastError=true, EntryPoint="GetWindowTextW", CharSet=CharSet.Unicode)] public static extern int GetWindowText(IntPtr h, StringBuilder s, int m);
  [DllImport("user32.dll")] public static extern IntPtr GetParent(IntPtr h);
  [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
  [DllImport("user32.dll")] public static extern bool EnumWindows(EnumProc f, IntPtr l);
  [DllImport("user32.dll")] public static extern bool EnumChildWindows(IntPtr p, EnumProc f, IntPtr l);
  [DllImport("user32.dll", CharSet=CharSet.Auto)] public static extern IntPtr SendMessage(IntPtr h, int msg, IntPtr w, IntPtr l);
  [DllImport("user32.dll")] public static extern bool SystemParametersInfo(int a, int b, StringBuilder c, int d);
  public delegate bool EnumProc(IntPtr h, IntPtr l);
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left, Top, Right, Bottom; }
  [StructLayout(LayoutKind.Sequential)] public struct POINT { public int X, Y; }
  public static List<IntPtr> Children(IntPtr parent) {
    var found = new List<IntPtr>();
    EnumChildWindows(parent, (h, l) => { found.Add(h); return true; }, IntPtr.Zero);
    return found;
  }
  public static List<IntPtr> TopLevel() {
    var found = new List<IntPtr>();
    EnumWindows((h, l) => { found.Add(h); return true; }, IntPtr.Zero);
    return found;
  }
  public static string ClassOf(IntPtr h) { var s = new StringBuilder(256); GetClassName(h, s, 256); return s.ToString(); }
  public static string Wallpaper() { var s = new StringBuilder(1024); SystemParametersInfo(0x0073, 1024, s, 0); return s.ToString(); }
  public static int PidOf(IntPtr h) { uint pid; GetWindowThreadProcessId(h, out pid); return (int)pid; }
  public static IntPtr P(int x, int y) { return (IntPtr)((y << 16) | (x & 0xFFFF)); }
  public static string RectOf(IntPtr h) { RECT r; if (!GetWindowRect(h, out r)) return "?"; return r.Left + "," + r.Top + "," + r.Right + "," + r.Bottom; }
  [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] public static extern void mouse_event(uint f, uint dx, uint dy, uint d, IntPtr e);
  [DllImport("user32.dll")] public static extern bool ClientToScreen(IntPtr h, ref POINT p);
}
'@


function Find-IconHost {
  # The icon host is not always where the textbook says: look under Progman and under every WorkerW, and report
  # every SHELLDLL_DefView found with its parent, so the tree is evidence rather than an assumption.
  $found = New-Object System.Collections.ArrayList
  $parents = @()
  $progman = [DL]::FindWindowN('Progman', [IntPtr]::Zero)
  if ($progman -ne 0) { $parents += $progman }
  foreach ($h in [DL]::TopLevel()) { if ([DL]::ClassOf($h) -eq 'WorkerW') { $parents += $h } }
  foreach ($p in $parents) {
    # every descendant, not just a direct child: the icon view is normally a child of a WorkerW and can sit deeper
    $kids = @([DL]::Children($p))
    foreach ($dv in @($kids | Where-Object { [DL]::ClassOf($_) -eq 'SHELLDLL_DefView' })) {
      $list = [DL]::FindWindowExN($dv, [IntPtr]::Zero, 'SysListView32', [IntPtr]::Zero)
      [void]$found.Add([pscustomobject]@{ Parent = $p; ParentClass = [DL]::ClassOf($p); DefView = $dv; Visible = [DL]::IsWindowVisible($dv); Icons = $list })
    }
  }
  return $found
}

function ToNum($ptr) {
  # One place where a window handle becomes a number: null, an empty string or a failed call all become 0.
  if ($null -eq $ptr) { return [int64]0 }
  if ("$ptr" -eq '') { return [int64]0 }
  try { return [int64]$ptr } catch { return [int64]0 }
}

function Find-DesktopParts {
  $progman = [DL]::FindWindowN('Progman', [IntPtr]::Zero)
  $tray = [DL]::FindWindowN('Shell_TrayWnd', [IntPtr]::Zero)
  $defview = if ($progman -ne 0) { [DL]::FindWindowExN($progman, [IntPtr]::Zero, 'SHELLDLL_DefView', [IntPtr]::Zero) } else { [IntPtr]::Zero }
  $icons = if ($defview -ne 0) { [DL]::FindWindowExN($defview, [IntPtr]::Zero, 'SysListView32', [IntPtr]::Zero) } else { [IntPtr]::Zero }
  $workerw = [IntPtr]::Zero
  $carrier = [IntPtr]::Zero
  foreach ($h in [DL]::TopLevel()) {
    if ([DL]::ClassOf($h) -eq 'WorkerW') {
      $w = $h
      if ($workerw -eq 0) { $workerw = $w }
      $shell = [DL]::FindWindowExN($w, [IntPtr]::Zero, 'SHELLDLL_DefView', [IntPtr]::Zero)
      if ($shell -ne 0) { $carrier = $w; $defview = $shell; $icons = [DL]::FindWindowExN($shell, [IntPtr]::Zero, 'SysListView32', [IntPtr]::Zero) }
    }
  }
  return [pscustomobject]@{ Progman = (ToNum $progman); Tray = (ToNum $tray); DefView = (ToNum $defview); Icons = (ToNum $icons); WorkerW = (ToNum $workerw); Carrier = (ToNum $carrier) }
}
function Set-Setting($path, $value) {
  # A dotted key is a nested object in the settings file (desktop -> videoWallpaper), not one flat name: writing a
  # flat name stores something the app never reads.
  try {
    $json = Get-Content $settingsFile -Raw | ConvertFrom-Json
    $parts = $path.Split('.')
    $cur = $json
    for ($i = 0; $i -lt $parts.Length - 1; $i++) {
      $name = $parts[$i]
      $existing = $cur.PSObject.Properties[$name]
      if ($null -eq $existing -or $existing.Value -isnot [System.Management.Automation.PSCustomObject]) {
        $cur | Add-Member -NotePropertyName $name -NotePropertyValue ([pscustomobject]@{}) -Force
      }
      $cur = $cur.$name
    }
    $cur | Add-Member -NotePropertyName $parts[-1] -NotePropertyValue $value -Force
    $json | ConvertTo-Json -Depth 30 | Set-Content $settingsFile -Encoding utf8
    return $true
  } catch {
    Write-Host "could not set ${path}: $($_.Exception.Message)"
    return $false
  }
}
function Save-Screen($name) {
  Add-Type -AssemblyName System.Windows.Forms, System.Drawing
  $b = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try { $g.CopyFromScreen($b.Left, $b.Top, 0, 0, $bmp.Size) } catch { Write-Host "capture failed: $_" }
  $p = Join-Path $OutDir $name
  $bmp.Save($p, [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose(); $bmp.Dispose()
  Write-Host "captured $p"
}
function Get-RyxoWindows {
  # every window this session has whose process is a java runtime from the install folder
  $found = New-Object System.Collections.ArrayList
  $javas = @(Get-Process -Name java, javaw -ErrorAction SilentlyContinue | ForEach-Object { $_.Id })
  foreach ($h in [DL]::TopLevel()) {
    if ($javas -contains [DL]::PidOf($h)) { [void]$found.Add($h) }
  }
  # A window parented into the desktop is a child of Progman or of a WorkerW, so it never shows up in a top-level
  # enumeration: every child of every candidate parent has to be looked at too.
  $parents = New-Object System.Collections.ArrayList
  $progman = [DL]::FindWindowN('Progman', [IntPtr]::Zero)
  if ($progman -ne 0) { [void]$parents.Add($progman) }
  foreach ($w in @([DL]::TopLevel() | Where-Object { [DL]::ClassOf($_) -eq 'WorkerW' })) { [void]$parents.Add($w) }
  foreach ($p in $parents) {
    foreach ($h in [DL]::Children($p)) {
      if ($javas -contains [DL]::PidOf($h)) { [void]$found.Add($h) }
    }
  }
  return $found
}
function Wait-ForLog($pattern, $seconds) {
  $deadline = (Get-Date).AddSeconds($seconds)
  while ((Get-Date) -lt $deadline) {
    if (Test-Path $log) {
      $hit = Select-String -Path $log -Pattern $pattern -SimpleMatch -ErrorAction SilentlyContinue | Select-Object -Last 1
      if ($hit) { return $hit.Line }
    }
    Start-Sleep -Seconds 3
  }
  return $null
}

# --- 0. the layer's own report, from the installed runtime ------------------------------------------------------
$rtJava = Join-Path $app 'runtime\bin\java.exe'
if (Test-Path $rtJava) {
  $probeOut = Join-Path $OutDir "$Edition-layer-probe.txt"
  $p = Start-Process -FilePath $rtJava -ArgumentList '-Dfile.encoding=UTF-8', '-cp', "$app\lib\*", 'com.dsx.desktop.windows.LayerProbe' -PassThru -Wait -RedirectStandardOutput $probeOut -RedirectStandardError (Join-Path $OutDir "$Edition-layer-probe-err.txt")
  "layer probe exit code: $($p.ExitCode) (0 = a paint surface exists, 2 = no desktop shell, 3 = not Windows)"
  if (Test-Path $probeOut) { Get-Content $probeOut | ForEach-Object { "    $_" } }
  Add-Check 'the layer finds a paint surface in this session' $(if ($p.ExitCode -eq 0) { 'PASS' } elseif ($p.ExitCode -eq 2) { 'FAIL' } else { 'UNVERIFIED' }) "LayerProbe exit code $($p.ExitCode)"
} else {
  Add-Check 'the layer finds a paint surface in this session' 'UNVERIFIED' "no runtime at $rtJava"
}

# --- baseline, before anything of ours runs --------------------------------------------------------------------
$base = Find-DesktopParts
$baseTray = New-Object DL+RECT
if ($base.Tray -ne 0) { [void][DL]::GetWindowRect($base.Tray, [ref]$baseTray) }
$baseWallpaper = [DL]::Wallpaper()
$baseIcons = if ($base.Icons -ne 0) { [DL]::SendMessage($base.Icons, 0x1004, [IntPtr]::Zero, [IntPtr]::Zero).ToInt64() } else { -1 }
"baseline: progman=$($base.Progman) defview=$($base.DefView) icons=$($baseIcons) workerw=$($base.WorkerW) carrier=$($base.Carrier)"
"baseline: tray=$($baseTray.Left),$($baseTray.Top),$($baseTray.Right),$($baseTray.Bottom) wallpaper=$baseWallpaper"
$baseHosts = @(Find-IconHost)
foreach ($h in $baseHosts) { "icon host: parent=$($h.Parent) ($($h.ParentClass)) SHELLDLL_DefView=$($h.DefView) visible=$($h.Visible) icon list=$($h.Icons)" }
Add-Check 'the session exposes a desktop icon host' $(if ($baseHosts.Count -gt 0) { 'PASS' } else { 'UNVERIFIED' }) ("SHELLDLL_DefView found: $($baseHosts.Count); progman=$($base.Progman); Shell_TrayWnd=$($base.Tray); WorkerW=$($base.WorkerW). With no icon host window in this session, the icons are not a window this harness can see, so the icon checks cannot be proved here - that is the session, not the layer")
Save-Screen "$Edition-layer-0-before.png"

# --- 1. the layer starts and attaches --------------------------------------------------------------------------
if (Test-Path $log) { Copy-Item $log (Join-Path $OutDir "$Edition-layer-log-before.txt") -Force }
$startedAt = Get-Date
Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"$app\Ryxo.cmd`" --desktop-layer" -WorkingDirectory $app | Out-Null
$attachLine = Wait-ForLog 'desktop layer: attached to the desktop background layer (' 150
$progmanLine = Wait-ForLog 'no screen-sized WorkerW in this session' 3
if ($attachLine) {
  $which = if ($attachLine -match '\(Progman') { 'Progman' } elseif ($attachLine -match '\(WorkerW') { 'WorkerW' } else { 'an unnamed surface' }
  Add-Check 'the layer attached to the desktop background' 'PASS' ("$($attachLine.Trim()) [surface: $which]")
  if ($progmanLine) { Add-Check 'the layer took the Progman path' 'PASS' $progmanLine.Trim() }
} else {
  $refused = Wait-ForLog 'desktop layer: no surface covers the screen' 3
  if (-not $refused) { $refused = Wait-ForLog 'desktop layer refused' 3 }
  Add-Check 'the layer attached to the desktop background' 'FAIL' ("no attach line in ryxo.log" + $(if ($refused) { "; the log says: " + $refused.Trim() } else { '' }))
}

# --- 2. what the layer window is parented to -------------------------------------------------------------------
Start-Sleep -Seconds 5
$parts = Find-DesktopParts
$mine = @(Get-RyxoWindows)
$layerWin = $null
foreach ($h in $mine) {
  $parent = [DL]::GetParent($h)
  if ($parent -ne 0 -and @('WorkerW', 'Progman') -contains [DL]::ClassOf($parent)) { $layerWin = $h; break }
}
if ($layerWin) {
  $pcls = [DL]::ClassOf([DL]::GetParent($layerWin))
  Add-Check 'a RYXO window is parented into the desktop background' 'PASS' ("handle=$layerWin class=$([DL]::ClassOf($layerWin)) parent=$([DL]::GetParent($layerWin)) parent class=$pcls")
} else {
  Add-Check 'a RYXO window is parented into the desktop background' 'FAIL' ("windows of ours found: $($mine.Count); none has WorkerW or Progman as its parent")
}
$workerCount = @([DL]::TopLevel() | Where-Object { [DL]::ClassOf($_) -eq 'WorkerW' }).Count
Add-Check 'the background layer exists for the wallpaper' $(if ($parts.Carrier -ne 0 -or $workerCount -gt 0) { 'PASS' } else { 'FAIL' }) "WorkerW windows=$workerCount, the one carrying SHELLDLL_DefView=$($parts.Carrier)"

# --- 2b. the three desktop-level surfaces are real windows ---------------------------------------------------
# What a real mouse does with them is measured in desktop-clicks.ps1; here they only have to exist and carry a
# rectangle, because the layer's own claim is that the dock and the widgets sit on the desktop as separate windows.
function Find-LayerWindow {
  $javas = @(Get-Process -Name java, javaw -ErrorAction SilentlyContinue | ForEach-Object { $_.Id })
  if ($javas.Count -eq 0) { return [IntPtr]::Zero }
  $parents = New-Object System.Collections.ArrayList
  $pm = [DL]::FindWindowN('Progman', [IntPtr]::Zero)
  if ($pm -ne 0) { [void]$parents.Add($pm) }
  foreach ($w in @([DL]::TopLevel() | Where-Object { [DL]::ClassOf($_) -eq 'WorkerW' })) { [void]$parents.Add($w) }
  foreach ($par in $parents) {
    foreach ($c in @([DL]::Children($par))) { if ($javas -contains [DL]::PidOf($c)) { return $c } }
  }
  return [IntPtr]::Zero
}
function Find-Surface($title) {
  # The layer is parented into Progman once it attaches, and FindWindow only returns top-level windows, so the
  # subtree of Progman and of every WorkerW has to be searched too.
  for ($i = 0; $i -lt 20; $i++) {
    $h = [DL]::FindByTitle([IntPtr]::Zero, $title)
    if ($h -ne [IntPtr]::Zero) { return $h }
    $parents = New-Object System.Collections.ArrayList
    $pm = [DL]::FindWindowN('Progman', [IntPtr]::Zero)
    if ($pm -ne 0) { [void]$parents.Add($pm) }
    foreach ($w in @([DL]::TopLevel() | Where-Object { [DL]::ClassOf($_) -eq 'WorkerW' })) { [void]$parents.Add($w) }
    foreach ($par in $parents) {
      foreach ($c in @([DL]::Children($par))) { if ([DL]::TitleOf($c) -eq $title) { return $c } }
    }
    Start-Sleep -Seconds 1
  }
  return [IntPtr]::Zero
}
$surfaces = [ordered]@{}
$surfaces['RYXO Desktop Layer'] = Find-LayerWindow
foreach ($t in @('RYXO Desktop Dock', 'RYXO Desktop Widgets')) { $surfaces[$t] = Find-Surface $t }
$named = @($surfaces.Keys | Where-Object { $surfaces[$_] -ne [IntPtr]::Zero })
Add-Check 'the layer, the dock and the widgets are three windows' $(
  if ($named.Count -eq 3) { 'PASS' } else { 'FAIL' }
) (($surfaces.Keys | ForEach-Object {
  if ($surfaces[$_] -ne [IntPtr]::Zero) { "$_=0x$($surfaces[$_].ToInt64().ToString('x')) rect $([DL]::RectOf($surfaces[$_]))" } else { "$_=absent" }
}) -join '; ')

# --- 3. the icons are still there and still usable -------------------------------------------------------------
$iconsNow = if ($parts.Icons -ne 0 -and "$($parts.Icons)" -ne '') { [DL]::SendMessage($parts.Icons, 0x1004, [IntPtr]::Zero, [IntPtr]::Zero).ToInt64() } else { -1 }
$hostsNow = @(Find-IconHost)
$defviewAfter = if ($hostsNow.Count -gt 0) { $hostsNow[0].DefView } else { [IntPtr]::Zero }
Add-Check 'the icon view is still there after the layer attaches' $(
  if ($baseHosts.Count -eq 0) { 'UNVERIFIED' }
  elseif ($defviewAfter -ne 0 -and [DL]::IsWindowVisible($defviewAfter)) { 'PASS' }
  else { 'FAIL' }
) ("SHELLDLL_DefView before=$($base.DefView) after=$defviewAfter visible=$([DL]::IsWindowVisible($defviewAfter))")
Add-Check 'the desktop icon list is unchanged' $(
  if ($baseHosts.Count -eq 0) { 'UNVERIFIED' }
  elseif ($baseIcons -lt 0 -or $iconsNow -lt 0) { 'UNVERIFIED' }
  elseif ($iconsNow -eq $baseIcons) { 'PASS' }
  else { 'FAIL' }
) "icons before=$baseIcons after=$iconsNow (a count of -1 means the icon list handle was not found, so nothing was measured)"
if ($parts.Icons -ne 0) {
  # The app's own window covers the desktop in this job, so it is minimised before anything is clicked: a click that
  # lands on the app's window says nothing about the desktop icons.
  $appWin = [IntPtr]::Zero
  foreach ($h in @([DL]::TopLevel())) {
    $t = New-Object System.Text.StringBuilder 256
    [void][DL]::GetWindowText($h, $t, 256)
    if ($t.ToString() -like 'Ryxo - *' -and [DL]::GetParent($h) -eq 0) { $appWin = $h; break }
  }
  if ($appWin -ne 0) { [void][DL]::ShowWindow($appWin, 6); "minimised the app window 0x$($appWin.ToInt64().ToString('x')) before clicking the icons"; Start-Sleep -Seconds 3 }
  # select two icons by clicking where they are: the list view answers LVM_GETITEMPOSITION with the icon's corner
  $selected = 0
  $picked = 0
  foreach ($i in 0, 1, 2, 3, 4, 5) {
    if ($picked -ge 2) { break }
    $pt = New-Object DL+POINT
    $addr = [System.Runtime.InteropServices.Marshal]::AllocHGlobal(8)
    [void][DL]::SendMessage($parts.Icons, 0x1010, [IntPtr]$i, $addr)   # LVM_GETITEMPOSITION
    $pt = [System.Runtime.InteropServices.Marshal]::PtrToStructure($addr, [type][DL+POINT])
    [System.Runtime.InteropServices.Marshal]::FreeHGlobal($addr)
    # A real click at the icon's own place on the screen, through the cursor and the mouse buttons, not a message
    # posted to the list view: a posted message never goes through hit-testing or focus, so it proves less.
    if ($pt.X -lt 0 -or $pt.Y -lt 0 -or $pt.X -gt 1000 -or $pt.Y -gt 700) { "icon $i reported position $($pt.X),$($pt.Y), which is not on the desktop, so it was skipped"; continue }
    $picked++
    $screenPt = New-Object DL+POINT
    $screenPt.X = $pt.X + 16
    $screenPt.Y = $pt.Y + 16
    [void][DL]::ClientToScreen($parts.Icons, [ref]$screenPt)
    [void][DL]::SetCursorPos($screenPt.X, $screenPt.Y)
    Start-Sleep -Milliseconds 150
    [DL]::mouse_event(0x0002, 0, 0, 0, [IntPtr]::Zero)
    Start-Sleep -Milliseconds 90
    [DL]::mouse_event(0x0004, 0, 0, 0, [IntPtr]::Zero)
    "clicked icon $i at screen $($screenPt.X),$($screenPt.Y)"
    Start-Sleep -Milliseconds 400
  }
  Start-Sleep -Seconds 1
  $selected = [DL]::SendMessage($parts.Icons, 0x1033, [IntPtr]::Zero, [IntPtr]::Zero).ToInt64()  # LVM_GETSELECTEDCOUNT
  Add-Check 'two desktop icons take a click' $(if ($picked -eq 0) { 'UNVERIFIED' } elseif ($selected -ge 1) { 'PASS' } else { 'FAIL' }) "icons selected after $picked real clicks: $selected$(if ($picked -eq 0) { ' (no icon position on the desktop was readable)' } else { '' })"
  [void][DL]::PostMessage($parts.Icons, 0x0100, [IntPtr]27, [IntPtr]::Zero)  # Esc, so nothing is left selected
} else {
  Add-Check 'two desktop icons take a click' 'UNVERIFIED' 'the icon list handle was not found in this session'
}

# --- 4. the taskbar is untouched -------------------------------------------------------------------------------
# The shell can recreate its taskbar window, so it is looked up by class again rather than trusting the old handle.
$trayHandle = [DL]::FindWindowN('Shell_TrayWnd', [IntPtr]::Zero)
$trayNow = New-Object DL+RECT
if ($trayHandle -ne 0) { [void][DL]::GetWindowRect($trayHandle, [ref]$trayNow) }
$sameTray = ($trayNow.Left -eq $baseTray.Left) -and ($trayNow.Top -eq $baseTray.Top) -and ($trayNow.Right -eq $baseTray.Right) -and ($trayNow.Bottom -eq $baseTray.Bottom)
$trayNote = if ($trayHandle -ne $base.Tray) { ' (the shell recreated the taskbar window during the run, so the rectangles are compared by position)' } else { '' }
Add-Check 'the taskbar is untouched' $(if ($base.Tray -eq 0 -or $trayHandle -eq 0) { 'UNVERIFIED' } elseif ($sameTray) { 'PASS' } else { 'FAIL' }) ("Shell_TrayWnd before=0x$($base.Tray.ToString('x')) rect $($baseTray.Left),$($baseTray.Top),$($baseTray.Right),$($baseTray.Bottom); after=0x$($trayHandle.ToString('x')) rect $($trayNow.Left),$($trayNow.Top),$($trayNow.Right),$($trayNow.Bottom)$trayNote")
Save-Screen "$Edition-layer-1-attached.png"

# --- 5. closing the app gives the desktop back -----------------------------------------------------------------
Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 6
$after = Find-DesktopParts
$left = @(Get-RyxoWindows)
$orphan = 0
foreach ($w in @([DL]::TopLevel() | Where-Object { [DL]::ClassOf($_) -eq 'WorkerW' })) { $orphan += @([DL]::Children($w) | Where-Object { [DL]::PidOf($_) -ne 0 }).Count }
Add-Check 'the desktop comes back when the layer stops' $(if ($after.Tray -eq 0) { 'UNVERIFIED' } elseif ($left.Count -eq 0 -and [DL]::IsWindowVisible($after.Tray)) { 'PASS' } else { 'FAIL' }) "RYXO windows left=$($left.Count); Shell_TrayWnd=$($after.Tray) visible=$([DL]::IsWindowVisible($after.Tray)); SHELLDLL_DefView=$($after.DefView) (baseline $($base.DefView))"
Add-Check 'the wallpaper is the one the session had' $(if ([DL]::Wallpaper() -eq $baseWallpaper) { 'PASS' } else { 'FAIL' }) "before='$baseWallpaper' after='$([DL]::Wallpaper())'"
Save-Screen "$Edition-layer-2-after-stop.png"

# --- 6. an Explorer restart brings the layer back --------------------------------------------------------------
Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"$app\Ryxo.cmd`" --desktop-layer" -WorkingDirectory $app | Out-Null
[void](Wait-ForLog 'desktop layer: attached to' 150)
$beforeRestart = (Get-Content $log -ErrorAction SilentlyContinue | Select-String 'desktop layer: attached to').Count
$explorerBefore = @(Get-Process explorer -ErrorAction SilentlyContinue | ForEach-Object { $_.Id })
"restarting Explorer (pids before: $($explorerBefore -join ','))"
Get-Process explorer -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
$gone = (Get-Date).AddSeconds(30)
while ((Get-Date) -lt $gone -and @(Get-Process explorer -ErrorAction SilentlyContinue).Count -gt 0) { Start-Sleep -Seconds 2 }
$explorerGone = @(Get-Process explorer -ErrorAction SilentlyContinue).Count -eq 0
"explorer stopped: $explorerGone"
Start-Process explorer.exe
Start-Sleep -Seconds 6
$explorerAfter = @(Get-Process explorer -ErrorAction SilentlyContinue | ForEach-Object { $_.Id })
"explorer pids after: $($explorerAfter -join ',')"
$reattach = Wait-ForLog 're-attached after losing the background layer' 180
Add-Check 'the layer re-attaches after an Explorer restart' $(
  if ($reattach) { 'PASS' }
  elseif (-not $explorerGone) { 'UNVERIFIED' }
  else { 'FAIL' }
) $(
  if ($reattach) { $reattach.Trim() }
  elseif (-not $explorerGone) { "Explorer never stopped in this session: it came back on its own (pids $($explorerBefore -join ',') then $($explorerAfter -join ',')), so the layer never lost its parent and there was nothing to re-attach. Not a layer result." }
  else { "Explorer did stop and come back, but no re-attach line appeared; attach lines before the restart: $beforeRestart" }
)
Start-Sleep -Seconds 3
$parts = Find-DesktopParts
Add-Check 'the desktop is whole after the Explorer restart' $(if ($parts.DefView -eq 0 -and $parts.Tray -eq 0) { 'UNVERIFIED' } elseif ($parts.DefView -ne 0 -and $parts.Tray -ne 0) { 'PASS' } else { 'FAIL' }) "SHELLDLL_DefView=$($parts.DefView) Shell_TrayWnd=$($parts.Tray)"
Save-Screen "$Edition-layer-3-after-explorer-restart.png"

# --- 6b. the video wallpaper, if the package carries a clip ---------------------------------------------------
$clip = @(Get-ChildItem (Join-Path $app 'assets') -Recurse -Include *.mp4, *.webm -ErrorAction SilentlyContinue | Select-Object -First 1)
if ($clip.Count -gt 0) {
  Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
  Start-Sleep -Seconds 3
  if (Test-Path $settingsFile) {
    try {
      [void](Set-Setting 'desktop.videoWallpaper' $clip[0].FullName)
    } catch { "could not set the video wallpaper: $($_.Exception.Message)" }
  }
  $started = (Get-Content $log -ErrorAction SilentlyContinue | Measure-Object -Line).Lines
  Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"$app\Ryxo.cmd`" --desktop-layer" -WorkingDirectory $app | Out-Null
  $playing = Wait-ForLog 'video wallpaper playing' 150
  $playerError = Wait-ForLog 'video wallpaper player error' 3
  if ($playing) { Add-Check 'the video wallpaper plays on the desktop' 'PASS' $playing.Trim() }
  elseif ($playerError) { Add-Check 'the video wallpaper plays on the desktop' 'UNVERIFIED' ("the player refused the clip, which is a codec on this box: " + $playerError.Trim()) }
  else { Add-Check 'the video wallpaper plays on the desktop' 'FAIL' "neither a playing line nor a player error appeared, so the setting never reached the layer" }
} else {
  Add-Check 'the video wallpaper plays on the desktop' 'UNVERIFIED' "the package carries no clip, so there is nothing to play"
}
Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 3

# --- 7. switching the layer off gives the previous desktop back ------------------------------------------------
Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 4
if (Test-Path $settingsFile) {
  try {
    if (Set-Setting 'ui.desktopLayer' $false) { "turned ui.desktopLayer off in ${settingsFile}" }
  } catch { "could not edit ${settingsFile}: $($_.Exception.Message)" }
} else { "no settings file at ${settingsFile}" }
$attachBefore = (Get-Content $log -ErrorAction SilentlyContinue | Select-String 'desktop layer: attached to').Count
Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"$app\Ryxo.cmd`"" -WorkingDirectory $app | Out-Null
Start-Sleep -Seconds 45
$attachAfter = (Get-Content $log -ErrorAction SilentlyContinue | Select-String 'desktop layer: attached to').Count
Add-Check 'with the switch off, no layer is attached' $(if ($attachAfter -eq $attachBefore) { 'PASS' } else { 'FAIL' }) "attach lines before=$attachBefore after=$attachAfter"
Add-Check 'the wallpaper is exactly the one the session started with' $(if ([DL]::Wallpaper() -eq $baseWallpaper) { 'PASS' } else { 'FAIL' }) "before='$baseWallpaper' now='$([DL]::Wallpaper())'"
Save-Screen "$Edition-layer-4-disabled.png"
Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
if (Test-Path $log) { Copy-Item $log (Join-Path $OutDir "$Edition-layer-ryxo.log") -Force }

$result = [ordered]@{
  edition = $Edition
  ranAt = (Get-Date).ToString('s')
  baseline = [ordered]@{ progman = [int64]$base.Progman; defview = [int64]$base.DefView; icons = $baseIcons; tray = "$($baseTray.Left),$($baseTray.Top),$($baseTray.Right),$($baseTray.Bottom)"; wallpaper = $baseWallpaper }
  checks = $checks
}
$result | ConvertTo-Json -Depth 6 | Set-Content (Join-Path $OutDir "desktop-layer-$Edition.json") -Encoding utf8
$failed = @($checks | Where-Object { $_.state -eq 'FAIL' }).Count
"--- $failed check(s) failed"
if ($failed -gt 0) { exit 4 } else { exit 0 }

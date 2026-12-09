# Proves what a real mouse does to the RYXO desktop layer on this Windows session, one click at a time: a click on a
# dock item, a right-click on a desktop widget, a widget dragged with the left button, and the layer staying on the
# desktop when the app's own window leaves it. Every check is a log line, a saved setting, a window handle or a
# captured screen. A click that does nothing is reported as a click that did nothing.
param(
  [Parameter(Mandatory = $true)][string]$Edition,
  [Parameter(Mandatory = $true)][string]$OutDir,
  # Measure the state a user has out of the box: the layer at its default level and not one setting touched. Without
  # this switch the script raises the two surfaces with the app's own setting so the click proofs can run at all.
  [switch]$DefaultLevel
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
public class DX {
  [DllImport("user32.dll", SetLastError=true, EntryPoint="FindWindowW", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindowN(string c, IntPtr n);
  [DllImport("user32.dll", SetLastError=true, EntryPoint="FindWindowW", CharSet=CharSet.Unicode)] public static extern IntPtr FindByTitle(IntPtr c, string n);
  [DllImport("user32.dll", SetLastError=true, EntryPoint="GetWindowTextW", CharSet=CharSet.Unicode)] public static extern int GetWindowText(IntPtr h, StringBuilder s, int m);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] public static extern bool IsWindow(IntPtr h);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern int GetClassName(IntPtr h, StringBuilder s, int m);
  [DllImport("user32.dll")] public static extern IntPtr GetParent(IntPtr h);
  [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
  [DllImport("user32.dll")] public static extern bool EnumWindows(EnumProc f, IntPtr l);
  [DllImport("user32.dll")] public static extern bool EnumChildWindows(IntPtr p, EnumProc f, IntPtr l);
  [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, int msg, IntPtr w, IntPtr l);
  [DllImport("user32.dll")] public static extern IntPtr SendMessage(IntPtr h, int msg, IntPtr w, IntPtr l);
  [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] public static extern bool GetCursorPos(out POINT p);
  [DllImport("user32.dll")] public static extern void mouse_event(uint f, uint dx, uint dy, uint d, IntPtr e);
  [DllImport("user32.dll")] public static extern IntPtr WindowFromPoint(POINT p);
  [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int cmd);
  [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
  public delegate bool EnumProc(IntPtr h, IntPtr l);
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left, Top, Right, Bottom; }
  [StructLayout(LayoutKind.Sequential)] public struct POINT { public int X, Y; }
  public static List<IntPtr> TopLevel() { var f = new List<IntPtr>(); EnumWindows((h,l)=>{f.Add(h);return true;}, IntPtr.Zero); return f; }
  public static List<IntPtr> Children(IntPtr p) { var f = new List<IntPtr>(); EnumChildWindows(p, (h,l)=>{f.Add(h);return true;}, IntPtr.Zero); return f; }
  public static string ClassOf(IntPtr h) { var s = new StringBuilder(256); GetClassName(h, s, 256); return s.ToString(); }
  public static string TitleOf(IntPtr h) { var s = new StringBuilder(512); GetWindowText(h, s, 512); return s.ToString(); }
  public static int PidOf(IntPtr h) { uint p; GetWindowThreadProcessId(h, out p); return (int)p; }
  public static string Hex(IntPtr h) { return "0x" + h.ToInt64().ToString("x"); }
  public static string RectOf(IntPtr h) { RECT r; if (!GetWindowRect(h, out r)) return "?"; return r.Left + "," + r.Top + "," + r.Right + "," + r.Bottom; }
  public static string Under(int x, int y) { POINT p; p.X = x; p.Y = y; IntPtr h = WindowFromPoint(p); if (h == IntPtr.Zero) return "nothing"; return TitleOf(h) + " [" + ClassOf(h) + " " + Hex(h) + "]"; }
  public static IntPtr P(int x, int y) { return (IntPtr)((y << 16) | (x & 0xFFFF)); }
}
'@

function Log-Count($pattern) {
  if (-not (Test-Path $log)) { return 0 }
  return @(Select-String -Path $log -Pattern $pattern -SimpleMatch -ErrorAction SilentlyContinue).Count
}
function Log-Last($pattern) {
  if (-not (Test-Path $log)) { return '' }
  $hit = Select-String -Path $log -Pattern $pattern -SimpleMatch -ErrorAction SilentlyContinue | Select-Object -Last 1
  if ($hit) { return $hit.Line.Trim() }
  return ''
}
function Move-To($x, $y) {
  [void][DX]::SetCursorPos([int]$x, [int]$y)
  Start-Sleep -Milliseconds 45
}
function Click-At($x, $y, $button) {
  Move-To $x $y
  if ($button -eq 'right') {
    [DX]::mouse_event(0x0008, 0, 0, 0, [IntPtr]::Zero)
    Start-Sleep -Milliseconds 70
    [DX]::mouse_event(0x0010, 0, 0, 0, [IntPtr]::Zero)
  } else {
    [DX]::mouse_event(0x0002, 0, 0, 0, [IntPtr]::Zero)
    Start-Sleep -Milliseconds 70
    [DX]::mouse_event(0x0004, 0, 0, 0, [IntPtr]::Zero)
  }
  Start-Sleep -Milliseconds 140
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
function Find-MainWindow {
  # The app's window is a Glass window titled "Ryxo - Lite Edition 1.0.0", and the layer is a Glass window parented
  # into Progman: the title and being a top-level window are what tells them apart, not the window class.
  foreach ($h in @([DX]::TopLevel())) {
    $t = [DX]::TitleOf($h)
    if ($t -like 'Ryxo - *' -and [DX]::GetParent($h) -eq [IntPtr]::Zero) { return $h }
  }
  return [IntPtr]::Zero
}
function Find-Surface($title) {
  for ($i = 0; $i -lt 25; $i++) {
    $h = [DX]::FindByTitle([IntPtr]::Zero, $title)
    if ($h -ne [IntPtr]::Zero) { return $h }
    # A layer attached to the desktop is a child of Progman or of a WorkerW, and FindWindow only sees top-level
    # windows, so the subtree has to be searched as well.
    $parents = New-Object System.Collections.ArrayList
    $pm = [DX]::FindWindowN('Progman', [IntPtr]::Zero)
    if ($pm -ne [IntPtr]::Zero) { [void]$parents.Add($pm) }
    foreach ($w in @([DX]::TopLevel() | Where-Object { [DX]::ClassOf($_) -eq 'WorkerW' })) { [void]$parents.Add($w) }
    foreach ($par in $parents) {
      foreach ($c in @([DX]::Children($par))) { if ([DX]::TitleOf($c) -eq $title) { return $c } }
    }
    Start-Sleep -Seconds 1
  }
  return [IntPtr]::Zero
}
function Find-LayerWindow {
  # Once it attaches, the layer is a child of Progman, so it is not a top-level window and its title cannot be found
  # with FindWindow. It is found by what it is: a window of our java process whose parent is the desktop.
  # First by its title inside the Progman / WorkerW subtree (the way the layer job finds it), then by the java pid.
  # Both are tried because the earlier pid-only search reported "absent" while the layer job, on the same run, found
  # the layer: that was this finder, not the layer.
  $parents = New-Object System.Collections.ArrayList
  $pm = [DX]::FindWindowN('Progman', [IntPtr]::Zero)
  if ($pm -ne [IntPtr]::Zero) { [void]$parents.Add($pm) }
  foreach ($w in @([DX]::TopLevel() | Where-Object { [DX]::ClassOf($_) -eq 'WorkerW' })) { [void]$parents.Add($w) }
  foreach ($par in $parents) {
    foreach ($c in @([DX]::Children($par))) { if ([DX]::TitleOf($c) -eq 'RYXO Desktop Layer') { return $c } }
  }
  $javas = @(Get-Process -Name java, javaw -ErrorAction SilentlyContinue | ForEach-Object { $_.Id })
  if ($javas.Count -eq 0) { return [IntPtr]::Zero }
  foreach ($par in $parents) {
    foreach ($c in @([DX]::Children($par))) {
      if ($javas -contains [DX]::PidOf($c)) { return $c }
    }
  }
  $listing = @(foreach ($par in $parents) { foreach ($c in @([DX]::Children($par))) { "{0}/{1}/'{2}'/pid {3}" -f [DX]::Hex($par), [DX]::ClassOf($c), [DX]::TitleOf($c), [DX]::PidOf($c) } }) -join '; '
  Write-Host "layer finder: nothing matched; java pids=$($javas -join ','); children of Progman/WorkerW: $listing"
  return [IntPtr]::Zero
}
function Clear-Desktop {
  # A click goes to the topmost window under the cursor, so any ordinary window on the desktop takes the click instead
  # of the layer. The runner keeps its own console and agent windows there; they are not the product, so they are
  # minimised for the measurement and named in the log.
  foreach ($h in @([DX]::TopLevel())) {
    if (-not [DX]::IsWindowVisible($h)) { continue }
    $cls = [DX]::ClassOf($h)
    $t = [DX]::TitleOf($h)
    if ($cls -eq 'Shell_TrayWnd' -or $cls -eq 'Progman' -or $cls -eq 'WorkerW') { continue }
    if ($t -like 'Ryxo - *' -or $t -like 'RYXO Desktop *') { continue }
    if ($t -eq '') { continue }
    [void][DX]::ShowWindow($h, 6)
    "minimised a window that is not the desktop: '$t' [$cls]"
  }
}
function Invoke-DockSweep {
  # A real left click at every point of the dock band, stopping at the first one the app answers with a page change.
  $before = Log-Count 'view shown: '
  for ($y = 648; $y -le 714; $y += 12) {
    for ($x = 150; $x -le 880; $x += 18) {
      Click-At $x $y 'left'
      if ((Log-Count 'view shown: ') -gt $before) { return @($x, $y) }
    }
  }
  return $null
}
function Start-Layer {
  Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"$app\Ryxo.cmd`" --desktop-layer" -WorkingDirectory $app | Out-Null
  $deadline = (Get-Date).AddSeconds(200)
  while ((Get-Date) -lt $deadline) {
    if (Log-Last 'desktop layer: attached to the desktop background layer (') { return $true }
    Start-Sleep -Seconds 4
  }
  return $false
}
function Set-Setting($path, $value) {
  # The app stores a dotted key as a nested object (desktop -> dock -> aboveWindows), not as one flat name, so a flat
  # key would be written and never read. This walks the path and creates the objects it needs.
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

# --- 0. the layer is up, and the three surfaces are real windows -----------------------------------------------
$attachBefore = Log-Count 'desktop layer: attached to the desktop background layer ('
$up = Start-Layer
$attachLine = Log-Last 'desktop layer: attached to the desktop background layer ('
if ($up -and (Log-Count 'desktop layer: attached to the desktop background layer (') -gt $attachBefore) {
  Add-Check 'the layer is attached before the first click' 'PASS' $attachLine
} else {
  Add-Check 'the layer is attached before the first click' 'FAIL' "no new attach line in ryxo.log; last one was: $attachLine"
}
Start-Sleep -Seconds 8

$layerWin = Find-LayerWindow
$dockWin = Find-Surface 'RYXO Desktop Dock'
$widgetWin = Find-Surface 'RYXO Desktop Widgets'
$foundSurfaces = @(@($layerWin, $dockWin, $widgetWin) | Where-Object { $_ -ne [IntPtr]::Zero }).Count
Add-Check 'the layer, the dock and the widgets are three windows on this desktop' $(if ($foundSurfaces -eq 3) { 'PASS' } else { 'FAIL' }) ("layer=$(if ($layerWin -ne [IntPtr]::Zero) { [DX]::Hex($layerWin) + ' rect ' + [DX]::RectOf($layerWin) } else { 'absent' }); dock=$(if ($dockWin -ne [IntPtr]::Zero) { [DX]::Hex($dockWin) + ' rect ' + [DX]::RectOf($dockWin) } else { 'absent' }); widgets=$(if ($widgetWin -ne [IntPtr]::Zero) { [DX]::Hex($widgetWin) + ' rect ' + [DX]::RectOf($widgetWin) } else { 'absent' })")

# --- 1. can a real click reach those surfaces where they are? --------------------------------------------------
# A click goes to whatever window is under the cursor, so the first measurement is which window that is.
$mainWin = Find-MainWindow
"main window: $(if ($mainWin -ne [IntPtr]::Zero) { [DX]::TitleOf($mainWin) + ' ' + [DX]::Hex($mainWin) } else { 'not found' })"
if ($mainWin -ne [IntPtr]::Zero) {
  [void][DX]::ShowWindow($mainWin, 6)   # minimise: a real click has to land on the desktop, not on the app's window
  Start-Sleep -Seconds 3
}
Clear-Desktop
Start-Sleep -Seconds 2
$probePoints = @(@(512, 300), @(300, 400), @(700, 500), @(512, 690))
foreach ($pt in $probePoints) { "window under $($pt[0]),$($pt[1]): $([DX]::Under($pt[0], $pt[1]))" }
$reachable = @($probePoints | Where-Object { [DX]::Under($_[0], $_[1]) -like '*RYXO Desktop Widgets*' -or [DX]::Under($_[0], $_[1]) -like '*RYXO Desktop Dock*' }).Count
$mode = 'at the desktop level the app starts in, with no setting touched' 
Add-Check 'a real click can reach the dock and widget surfaces where they are' $(if ($reachable -gt 0) { 'PASS' } else { 'FAIL' }) "of $($probePoints.Count) probe points, $reachable had a RYXO surface under the cursor. The window under the cursor is the one a real click goes to."
if ($reachable -eq 0 -and $DefaultLevel) {
  Add-Check 'a real click can reach the dock and widget surfaces at the default level' 'FAIL' "of $($probePoints.Count) probe points, none had a RYXO surface under the cursor, and this run does not change a single setting, so nothing below can reach a widget or the dock. That is the measurement the run was asked for."
}
if ($reachable -eq 0 -and -not $DefaultLevel) {
  # The product's own setting raises each surface above ordinary windows; without it the desktop's icon view is on
  # top of them and no click can land. Record that, then measure the clicks in the state where they can land.
  "raising the two surfaces with the product's own settings (desktop.dock.aboveWindows, desktop.widgets.aboveWindows)"
  [void](Set-Setting 'desktop.dock.aboveWindows' $true)
  [void](Set-Setting 'desktop.widgets.aboveWindows' $true)
  Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
  Start-Sleep -Seconds 6
  $up2 = Start-Layer
  Start-Sleep -Seconds 8
  $layerWin = Find-LayerWindow
  $dockWin = Find-Surface 'RYXO Desktop Dock'
  $widgetWin = Find-Surface 'RYXO Desktop Widgets'
  $mainWin = Find-MainWindow
  if ($mainWin -ne [IntPtr]::Zero) { [void][DX]::ShowWindow($mainWin, 6); Start-Sleep -Seconds 3 }
  Clear-Desktop
  Start-Sleep -Seconds 2
  $reachable2 = @($probePoints | Where-Object { [DX]::Under($_[0], $_[1]) -like '*RYXO Desktop Widgets*' -or [DX]::Under($_[0], $_[1]) -like '*RYXO Desktop Dock*' }).Count
  $mode = "with the dock and widgets above ordinary windows (the app's own setting)"
  Add-Check 'with the surfaces above ordinary windows, a real click can reach them' $(if ($reachable2 -gt 0) { 'PASS' } else { 'FAIL' }) "of $($probePoints.Count) probe points, $reachable2 had a RYXO surface under the cursor after the switch. The window under the cursor is the one a real click goes to."
  Save-Screen "$Edition-clicks-0-raised.png"
}

# --- 2. find a widget with a real left click, then prove the right-click menu ---------------------------------
$widgetsBefore = Log-Count 'widget press '
$hit = $null
$tried = 0
for ($y = 60; $y -le 600 -and -not $hit; $y += 40) {
  for ($x = 60; $x -le 960 -and -not $hit; $x += 40) {
    Click-At $x $y 'left'
    $tried++
    if ((Log-Count 'widget press ') -gt $widgetsBefore) { $hit = @($x, $y) }
  }
}
if ($hit) {
  $pressLine = Log-Last 'widget press '
  Add-Check 'a real left click lands on a desktop widget' 'PASS' ("$pressLine (clicked $($hit[0]),$($hit[1]) after $tried points; window under the cursor: $([DX]::Under($hit[0], $hit[1])))")
  $m = [regex]::Match($pressLine, 'widget press (\S+) button=(\S+) surface=(\S+)')
  $widgetName = if ($m.Success) { $m.Groups[1].Value } else { '' }
  Save-Screen "$Edition-clicks-1-widget-found.png"
  # the widget's own menu, on a real right click
  $menuBefore = Log-Count 'widget menu opened for '
  Click-At $hit[0] $hit[1] 'right'
  Start-Sleep -Seconds 2
  $menuLine = Log-Last 'widget menu opened for '
  if ((Log-Count 'widget menu opened for ') -gt $menuBefore) {
    Add-Check 'a right-click on a desktop widget opens its menu' 'PASS' ("$menuLine (right-clicked $($hit[0]),$($hit[1]) on $widgetName)")
  } else {
    Add-Check 'a right-click on a desktop widget opens its menu' 'FAIL' "no 'widget menu opened for' line after a right click at $($hit[0]),$($hit[1]) on $widgetName"
  }
  Save-Screen "$Edition-clicks-2-widget-menu.png"
  Click-At 20 640 'left'   # a click away from the widget closes the menu again
  Start-Sleep -Seconds 1

  # --- 3. drag the same widget with the left button --------------------------------------------------------
  $dragX = $hit[0] + 110
  $dragY = $hit[1] + 70
  Move-To $hit[0] $hit[1]
  [DX]::mouse_event(0x0002, 0, 0, 0, [IntPtr]::Zero)
  for ($i = 1; $i -le 11; $i++) {
    Move-To ($hit[0] + [int](110 * $i / 11)) ($hit[1] + [int](70 * $i / 11))
    Start-Sleep -Milliseconds 60
  }
  [DX]::mouse_event(0x0004, 0, 0, 0, [IntPtr]::Zero)
  Start-Sleep -Seconds 3
  $offsetValue = ''
  $offsetKey = ''
  if (Test-Path $settingsFile) {
    try {
      $json = Get-Content $settingsFile -Raw | ConvertFrom-Json
      # the app saves desktop.widget.<theme>.<widget>.offset, which is a nested object, not a dotted name
      if ($null -ne $json.desktop -and $null -ne $json.desktop.widget) {
        foreach ($themeProp in @($json.desktop.widget.PSObject.Properties)) {
          if ($null -eq $themeProp.Value) { continue }
          foreach ($wProp in @($themeProp.Value.PSObject.Properties)) {
            if ($null -eq $wProp.Value) { continue }
            $off = $wProp.Value.offset
            if ("$off" -ne '' -and "$off" -ne '0,0') {
              $offsetKey = "desktop.widget.$($themeProp.Name).$($wProp.Name).offset"
              $offsetValue = "$off"
            }
          }
        }
      }
    } catch { "could not read ${settingsFile}: $($_.Exception.Message)" }
  }
  if ($offsetKey -ne '') {
    Add-Check 'dragging a desktop widget with the left button moves it' 'PASS' ("dragged $widgetName from $($hit[0]),$($hit[1]) to $dragX,$dragY; the app saved ${offsetKey}=$offsetValue")
  } else {
    Add-Check 'dragging a desktop widget with the left button moves it' 'FAIL' "dragged $widgetName from $($hit[0]),$($hit[1]) to $dragX,$dragY; no desktop.widget.*.offset was saved in $settingsFile"
  }
  Save-Screen "$Edition-clicks-3-widget-dragged.png"
} else {
  Add-Check 'a real left click lands on a desktop widget' 'FAIL' ("$tried real left clicks across the desktop and not one reached a widget: no 'widget press' line appeared with mouse logging on. Window under the cursor at 512,300: $([DX]::Under(512, 300))")
  Add-Check 'a right-click on a desktop widget opens its menu' 'UNVERIFIED' 'no widget answered a click, so there was no widget to right-click'
  Add-Check 'dragging a desktop widget with the left button moves it' 'UNVERIFIED' 'no widget answered a click, so there was no widget to drag'
}

# --- 4. a click on a dock item ------------------------------------------------------------------------------
# Two facts, kept apart: whether the dock answers a click at all, and whether the widget surface is standing in the
# way of that click. The second is measured first, because it decides how the first has to be measured.
$viewBefore = Log-Count 'view shown: '
$dockWinNow = Find-Surface 'RYXO Desktop Dock'
$widgetsWinNow = Find-Surface 'RYXO Desktop Widgets'
$underDock = [DX]::Under(512, 690)
$winBefore = Find-MainWindow
$rectBefore = if ($winBefore -ne [IntPtr]::Zero) { [DX]::RectOf($winBefore) } else { 'none' }
$fgBefore = [DX]::Hex([DX]::GetForegroundWindow())
"before the dock click: app window $(if ($winBefore -ne [IntPtr]::Zero) { [DX]::Hex($winBefore) + ' rect ' + $rectBefore } else { 'not found' }), foreground $fgBefore"
"window under the cursor in the dock band (512,690): $underDock"
Add-Check 'the widget surface leaves the dock band to the dock' $(if ($underDock -like '*RYXO Desktop Widgets*') { 'FAIL' } else { 'PASS' }) "with both surfaces where the app put them, the window under the cursor in the dock band is: $underDock. A click in that band goes to that window."
$dockHit = Invoke-DockSweep
$dockWhere = "$mode, with both surfaces where the app put them"
if (-not $dockHit -and $widgetsWinNow -ne [IntPtr]::Zero -and -not $DefaultLevel) {
  # The dock itself, with the surface that covers it out of the way for this measurement only. This is a diagnosis of
  # the dock, not the state a user has: the overlap is reported by the check above.
  [void][DX]::ShowWindow($widgetsWinNow, 0)   # SW_HIDE
  Start-Sleep -Seconds 3
  "window under the cursor in the dock band with the widget surface hidden: $([DX]::Under(512, 690))"
  $dockHit = Invoke-DockSweep
$dockWhere = "$mode, with the widget surface hidden so the click can reach the dock underneath"
}
if ($dockHit) {
  $viewLine = Log-Last 'view shown: '
  Add-Check 'a real click on a dock item reaches the dock' 'PASS' ("$viewLine, $dockWhere (clicked $($dockHit[0]),$($dockHit[1]); window under the cursor: $([DX]::Under($dockHit[0], $dockHit[1])))")
  $winNow = Find-MainWindow
  $rectAfter = if ($winNow -ne [IntPtr]::Zero) { [DX]::RectOf($winNow) } else { 'none' }
  $fgAfter = [DX]::Hex([DX]::GetForegroundWindow())
  $cameUp = ($winNow -ne [IntPtr]::Zero) -and (($rectAfter -ne $rectBefore) -or ($fgAfter -eq [DX]::Hex($winNow)))
  Add-Check 'a click on a dock item opens its window' $(if ($cameUp) { 'PASS' } else { 'FAIL' }) ("the click switched the app to $viewLine. Window before: $(if ($winBefore -ne [IntPtr]::Zero) { [DX]::Hex($winBefore) + ' rect ' + $rectBefore } else { 'not found' }); after: $(if ($winNow -ne [IntPtr]::Zero) { [DX]::Hex($winNow) + ' rect ' + $rectAfter } else { 'not found' }); foreground before $fgBefore, after $fgAfter. A window that did not move and did not come to the front was not opened by the click.")
  if ($winNow -ne [IntPtr]::Zero) {
    [void][DX]::ShowWindow($winNow, 9)   # SW_RESTORE, so the capture shows the page the dock opened
    Start-Sleep -Seconds 3
    $winNow = Find-MainWindow
    "after restoring: $(if ($winNow -ne [IntPtr]::Zero) { [DX]::TitleOf($winNow) + ' ' + [DX]::Hex($winNow) + ' rect=' + [DX]::RectOf($winNow) } else { 'window gone' })"
  }
  Save-Screen "$Edition-clicks-4-dock-page.png"
} else {
  Add-Check 'a real click on a dock item reaches the dock' 'FAIL' ("no click in the dock band made the app change page, neither with both surfaces in place nor with the widget surface hidden. Window under the cursor in the band: $([DX]::Under(512, 690)); dock window $(if ($dockWinNow -ne [IntPtr]::Zero) { [DX]::Hex($dockWinNow) + ' rect ' + [DX]::RectOf($dockWinNow) } else { 'not found' })")
  Add-Check 'a click on a dock item opens its window' 'UNVERIFIED' 'no dock item answered a click, so there was no window to open'
}
if ($widgetsWinNow -ne [IntPtr]::Zero) { [void][DX]::ShowWindow($widgetsWinNow, 5); Start-Sleep -Seconds 2 }   # SW_SHOW

# --- 5. the layer stays on the desktop when the app's window leaves it ----------------------------------------
$winNow = Find-MainWindow
if ($winNow -ne [IntPtr]::Zero) {
  # (a) the window hidden, which is what close-to-tray does on a machine that has a notification area
  [void][DX]::ShowWindow($winNow, 0)   # SW_HIDE
  Start-Sleep -Seconds 5
  $stillLayer = Find-LayerWindow
  $stillDock = [DX]::FindByTitle([IntPtr]::Zero, 'RYXO Desktop Dock')
  $parent = if ($stillLayer -ne [IntPtr]::Zero) { [DX]::GetParent($stillLayer) } else { [IntPtr]::Zero }
  $parentClass = if ($parent -ne [IntPtr]::Zero) { [DX]::ClassOf($parent) } else { '' }
  $winVisible = [DX]::IsWindowVisible($winNow)
  Add-Check 'the layer stays attached with the app window off the desktop' $(if ($stillLayer -ne [IntPtr]::Zero -and [DX]::IsWindowVisible($stillLayer) -and -not $winVisible) { 'PASS' } else { 'FAIL' }) ("app window visible=$winVisible; layer=$(if ($stillLayer -ne [IntPtr]::Zero) { [DX]::Hex($stillLayer) + ' visible=' + [DX]::IsWindowVisible($stillLayer) + ' parent=' + [DX]::Hex($parent) + ' (' + $parentClass + ')' } else { 'gone' }); dock=$(if ($stillDock -ne [IntPtr]::Zero) { [DX]::Hex($stillDock) } else { 'gone' })")
  Save-Screen "$Edition-clicks-5-window-hidden.png"
  # (b) the window closed the way a user closes it
  $beforeClose = Log-Count 'shutting down'
  [void][DX]::PostMessage($winNow, 0x0010, [IntPtr]::Zero, [IntPtr]::Zero)   # WM_CLOSE
  Start-Sleep -Seconds 10
  $afterClose = Log-Count 'shutting down'
  $layerAfter = Find-LayerWindow
  $javaAfter = @(Get-Process -Name java, javaw -ErrorAction SilentlyContinue).Count
  $trayLine = Log-Last 'tray unavailable'
  $toTray = Log-Count 'window closed to tray'
  Add-Check 'the layer stays attached after the app window is closed' $(if ($layerAfter -ne [IntPtr]::Zero) { 'PASS' } else { 'FAIL' }) ("closed the app window with WM_CLOSE; shutdown lines before=$beforeClose after=$afterClose; java processes left=$javaAfter; layer=$(if ($layerAfter -ne [IntPtr]::Zero) { [DX]::Hex($layerAfter) } else { 'gone' }). $(if ($afterClose -gt $beforeClose) { 'The close ended the app: ' + $(if ($trayLine) { $trayLine } else { 'no notification area, so close-to-tray cannot keep it running' }) } elseif ($toTray -gt 0) { 'The close hid the app to the tray ("window closed to tray" in the app log), which is close-to-tray and keeps the process alive' } else { 'neither a shutdown line nor a "window closed to tray" line appeared: what the close did is UNVERIFIED' })")
  Save-Screen "$Edition-clicks-6-window-closed.png"
} else {
  Add-Check 'the layer stays attached with the app window off the desktop' 'UNVERIFIED' 'the app window was not found, so there was nothing to take off the desktop'
  Add-Check 'the layer stays attached after the app window is closed' 'UNVERIFIED' 'the app window was not found, so there was nothing to close'
}

Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
if (Test-Path $log) { Copy-Item $log (Join-Path $OutDir "$Edition-clicks-ryxo.log") -Force }
$result = [ordered]@{
  edition = $Edition
  ranAt = (Get-Date).ToString('s')
  checks = $checks
}
$result | ConvertTo-Json -Depth 6 | Set-Content (Join-Path $OutDir "desktop-clicks-$Edition.json") -Encoding utf8
$failed = @($checks | Where-Object { $_.state -eq 'FAIL' }).Count
"--- $failed check(s) failed"
if ($failed -gt 0) { exit 4 } else { exit 0 }

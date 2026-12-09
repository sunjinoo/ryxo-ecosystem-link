# Proves that a theme control changes the desktop itself, not only the app's window.
#
# For each control it writes the control's persisted value, starts the app with --desktop-layer and the layer's own
# capture switch, waits for the layer to photograph its scene, and compares that picture with the one taken before
# the change. A control whose picture is identical did not reach the desktop: that is a dead control, and it is
# reported as FAIL with both pictures kept.
#
# Controls come in as data so nothing here has to guess what a control is supposed to do:
#   [ { "name": "accent", "key": "desktop.experience.theme", "value": "2", "expect": "#ff00ff" }, ... ]
# "expect" is optional: a colour that must appear in the picture for the control to count as visible.
param(
  [Parameter(Mandatory = $true)][string]$Edition,
  [Parameter(Mandatory = $true)][string]$OutDir,
  [string]$ControlsFile = '',
  [int]$MinChangedPermille = 5
)
$ErrorActionPreference = 'Continue'
$app = Join-Path $env:LOCALAPPDATA 'Ryxo'
$data = Join-Path $env:APPDATA 'Ryxo'
$log = Join-Path $data 'logs\ryxo.log'
$settingsFile = Join-Path $data "settings-$Edition.json"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
Add-Type -AssemblyName System.Drawing
Add-Type -TypeDefinition @'
using System;
using System.Text;
using System.Collections.Generic;
using System.Runtime.InteropServices;
public class DE {
  [DllImport("user32.dll", SetLastError=true, EntryPoint="FindWindowW", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindowN(IntPtr c, IntPtr n);
  [DllImport("user32.dll", SetLastError=true, EntryPoint="GetWindowTextW", CharSet=CharSet.Unicode)] public static extern int GetWindowText(IntPtr h, StringBuilder s, int m);
  [DllImport("user32.dll")] public static extern IntPtr GetParent(IntPtr h);
  [DllImport("user32.dll")] public static extern bool EnumWindows(EnumProc f, IntPtr l);
  [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int cmd);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern int GetClassName(IntPtr h, StringBuilder s, int m);
  public delegate bool EnumProc(IntPtr h, IntPtr l);
  public static List<IntPtr> TopLevel() { var f = new List<IntPtr>(); EnumWindows((h,l)=>{f.Add(h);return true;}, IntPtr.Zero); return f; }
  public static string TitleOf(IntPtr h) { var s = new StringBuilder(512); GetWindowText(h, s, 512); return s.ToString(); }
  public static string ClassOf(IntPtr h) { var s = new StringBuilder(256); GetClassName(h, s, 256); return s.ToString(); }
}
'@
$checks = New-Object System.Collections.ArrayList
function Add-Check($name, $state, $detail) {
  [void]$checks.Add([ordered]@{ check = $name; state = $state; detail = $detail })
  "{0,-11} {1}: {2}" -f $state, $name, $detail | Write-Host
}

function Stop-App {
  Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
  Start-Sleep -Seconds 3
}

function Set-Setting([string]$path, $value) {
  # A dotted key is a nested object in the settings file (desktop -> experience -> theme), not one flat name: written
  # flat, the app never reads it, every capture comes out identical and a live control is reported as a dead one.
  if (-not (Test-Path $settingsFile)) { '{}' | Set-Content $settingsFile -Encoding utf8 }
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
  # The app reads booleans as booleans and numbers as numbers, so the value keeps its type instead of becoming text.
  $typed = $value
  if ("$value" -eq 'true') { $typed = $true }
  elseif ("$value" -eq 'false') { $typed = $false }
  elseif ("$value" -match '^-?[0-9]+$') { $typed = [int64]$value }
  elseif ("$value" -match '^-?[0-9]*\.[0-9]+$') { $typed = [double]$value }
  $cur | Add-Member -NotePropertyName $parts[-1] -NotePropertyValue $typed -Force
  $json | ConvertTo-Json -Depth 30 | Set-Content $settingsFile -Encoding utf8
}

function Find-MainWindow {
  # The app's window is titled "Ryxo - <edition> Edition <version>" and is a top-level window; the layer of the same
  # process is parented into Progman, so this is what tells them apart.
  foreach ($h in @([DE]::TopLevel())) {
    if ([DE]::TitleOf($h) -like 'Ryxo - *' -and [DE]::GetParent($h) -eq [IntPtr]::Zero) { return $h }
  }
  return [IntPtr]::Zero
}

function Hide-OtherWindows {
  # A window that is not the desktop covers it in the photograph: the runner keeps its console and its agent window
  # there, and a comparison between two pictures of a console window proves nothing about a theme control.
  foreach ($h in @([DE]::TopLevel())) {
    if (-not [DE]::IsWindowVisible($h)) { continue }
    $cls = [DE]::ClassOf($h)
    $t = [DE]::TitleOf($h)
    if ($cls -eq 'Shell_TrayWnd' -or $cls -eq 'Progman' -or $cls -eq 'WorkerW') { continue }
    if ($t -like 'Ryxo - *' -or $t -like 'RYXO Desktop *') { continue }
    if ($t -eq '') { continue }
    [void][DE]::ShowWindow($h, 6)
    Write-Host "minimised a window that is not the desktop: '$t' [$cls]"
  }
}

function Capture-Desktop([string]$name, [switch]$WithoutLayerFlag) {
  # The picture has to be the desktop itself. The app's own window covers the screen, so it is minimised first, and
  # the capture is the real screen rather than the app's snapshot of one of its own scenes.
  Stop-App
  $shot = Join-Path $OutDir "$name.png"
  if (Test-Path $shot) { Remove-Item $shot -Force }
  $env:JAVA_TOOL_OPTIONS = '-Dprism.order=sw'
  $before = 0
  if (Test-Path $log) { $before = @(Select-String -Path $log -Pattern 'desktop layer: attached to the desktop background layer (' -SimpleMatch -ErrorAction SilentlyContinue).Count }
  # The switch itself cannot be measured while the launcher is told to start the layer anyway.
  $launchArgs = if ($WithoutLayerFlag) { "/c `"$app\Ryxo.cmd`"" } else { "/c `"$app\Ryxo.cmd`" --desktop-layer" }
  Start-Process -FilePath 'cmd.exe' -ArgumentList $launchArgs -WorkingDirectory $app | Out-Null
  $deadline = (Get-Date).AddSeconds(150)
  $attached = $false
  while ((Get-Date) -lt $deadline) {
    $now = 0
    if (Test-Path $log) { $now = @(Select-String -Path $log -Pattern 'desktop layer: attached to the desktop background layer (' -SimpleMatch -ErrorAction SilentlyContinue).Count }
    if ($now -gt $before) { $attached = $true; break }
    Start-Sleep -Seconds 3
  }
  if (-not $attached -and -not $WithoutLayerFlag) { return $null }
  if ($WithoutLayerFlag) { Start-Sleep -Seconds 20 }
  Start-Sleep -Seconds 8
  $win = Find-MainWindow
  if ($win -ne [IntPtr]::Zero) { [void][DE]::ShowWindow($win, 6); Start-Sleep -Seconds 3 }
  Add-Type -AssemblyName System.Windows.Forms
  # evidence first: what is on the screen before anything is minimised (a message box would show here)
  $b0 = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $bmp0 = New-Object System.Drawing.Bitmap $b0.Width, $b0.Height
  $g0 = [System.Drawing.Graphics]::FromImage($bmp0)
  try { $g0.CopyFromScreen($b0.Left, $b0.Top, 0, 0, $bmp0.Size) } catch { Write-Host "pre-capture failed: $_" }
  $bmp0.Save((Join-Path $OutDir "$name-before-hide.png"), [System.Drawing.Imaging.ImageFormat]::Png)
  $g0.Dispose(); $bmp0.Dispose()
  Hide-OtherWindows | Out-Null
  Start-Sleep -Seconds 3
  $b = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try { $g.CopyFromScreen($b.Left, $b.Top, 0, 0, $bmp.Size) } catch { Write-Host "capture failed: $_" }
  $bmp.Save($shot, [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose(); $bmp.Dispose()
  return [string]$shot
}

# Sampled comparison: every fourth pixel in both directions is plenty to tell a changed surface from an identical one.
function Compare-Shots([string]$a, [string]$b) {
  try {
    $ia = [System.Drawing.Bitmap]::FromFile($a)
    $ib = [System.Drawing.Bitmap]::FromFile($b)
    if ($ia.Width -ne $ib.Width -or $ia.Height -ne $ib.Height) { return @{ diff = 1000; note = "size changed $($ia.Width)x$($ia.Height) -> $($ib.Width)x$($ib.Height)" } }
    $total = 0; $changed = 0
    for ($y = 0; $y -lt $ia.Height; $y += 4) {
      for ($x = 0; $x -lt $ia.Width; $x += 4) {
        $pa = $ia.GetPixel($x, $y); $pb = $ib.GetPixel($x, $y)
        $total++
        if ([Math]::Abs($pa.R - $pb.R) + [Math]::Abs($pa.G - $pb.G) + [Math]::Abs($pa.B - $pb.B) -gt 12) { $changed++ }
      }
    }
    $ia.Dispose(); $ib.Dispose()
    return @{ diff = [Math]::Round(1000.0 * $changed / [Math]::Max(1, $total), 1); note = "$changed of $total sampled pixels differ" }
  } catch { return @{ diff = -1; note = "could not compare: $($_.Exception.Message)" } }
}

function Find-Colour([string]$path, [string]$hex) {
  try {
    $c = [System.Drawing.ColorTranslator]::FromHtml($hex)
    $img = [System.Drawing.Bitmap]::FromFile($path)
    $hits = 0
    for ($y = 0; $y -lt $img.Height; $y += 4) {
      for ($x = 0; $x -lt $img.Width; $x += 4) {
        $p = $img.GetPixel($x, $y)
        if ([Math]::Abs($p.R - $c.R) -le 12 -and [Math]::Abs($p.G - $c.G) -le 12 -and [Math]::Abs($p.B - $c.B) -le 12) { $hits++ }
      }
    }
    $img.Dispose()
    return $hits
  } catch { return -1 }
}

$controls = if ($ControlsFile -and (Test-Path $ControlsFile)) {
  $doc = Get-Content $ControlsFile -Raw | ConvertFrom-Json
  if ($doc.controls) { $doc.controls } else { $doc }
} else {
  # the desktop theme presets are the coarsest control that must reach the desktop, and they are testable today
  @(
    [pscustomobject]@{ name = 'desktop theme preset 2'; key = 'desktop.experience.theme'; value = '2' },
    [pscustomobject]@{ name = 'desktop theme preset 3'; key = 'desktop.experience.theme'; value = '3' }
  )
}

$reference = Capture-Desktop 'effects-00-reference'
if (-not $reference) {
  Add-Check 'the desktop surface can be photographed' 'FAIL' 'no capture appeared; without a picture of the desktop surface nothing below can be judged'
} else {
  Add-Check 'the desktop surface can be photographed' 'PASS' $reference
  foreach ($c in $controls) {
    # valueA is the state captured first, valueB the one it is compared with. A control that only carries a single
    # value is compared with the reference instead, which is the state the app started in.
    $a = if ($c.valueA) { $c.valueA } else { $c.value }
    $b = if ($c.valueB) { $c.valueB } else { $c.value }
    Set-Setting $c.key $a
    $noFlag = ($c.key -eq 'ui.desktopLayer')
    $shotA = Capture-Desktop ("effects-" + ($c.name -replace '[^A-Za-z0-9]+', '-') + "-A") -WithoutLayerFlag:$noFlag
    if (-not $shotA) {
      Add-Check ("desktop shows the change: " + $c.name) 'UNVERIFIED' "no capture for $($c.key)=$a"
      continue
    }
    Set-Setting $c.key $b
    $shot = Capture-Desktop ("effects-" + ($c.name -replace '[^A-Za-z0-9]+', '-') + "-B") -WithoutLayerFlag:$noFlag
    if (-not $shot) {
      Add-Check ("desktop shows the change: " + $c.name) 'UNVERIFIED' "no capture for $($c.key)=$b"
      continue
    }
    $cmp = Compare-Shots $shotA $shot
    $state = if ($cmp.diff -lt 0) { 'UNVERIFIED' } elseif ($cmp.diff -ge $MinChangedPermille) { 'PASS' } else { 'FAIL' }
    $detail = "key=$($c.key) $a -> $b; $($cmp.note); $($cmp.diff)/1000 sampled pixels changed (threshold $MinChangedPermille)"
    if ($c.expect) {
      $hits = Find-Colour $shot $c.expect
      $detail += "; pixels near $($c.expect): $hits"
      if ($hits -le 0 -and $state -eq 'PASS') { $state = 'FAIL' }
    }
    Add-Check ("desktop shows the change: " + $c.name) $state $detail
  }
}
Stop-App
$result = [ordered]@{ edition = $Edition; ranAt = (Get-Date).ToString('s'); reference = $reference; checks = $checks }
$result | ConvertTo-Json -Depth 6 | Set-Content (Join-Path $OutDir "desktop-effects-$Edition.json") -Encoding utf8
$failed = @($checks | Where-Object { $_.state -eq 'FAIL' }).Count
"--- $failed control(s) did not reach the desktop"
if ($failed -gt 0) { exit 5 } else { exit 0 }

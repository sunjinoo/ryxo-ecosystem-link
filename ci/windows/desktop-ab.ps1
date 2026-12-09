<#
  Does a theme control change the real desktop, or only the app's own panel?

  The earlier metric compared two captures of the whole screen and could not tell a control's effect from the widget
  panel moving or its counters ticking. This script measures the noise first, then the change, with the same method:

    for each control, for each of two values:
      stop the app, write the value into the settings file, start the app, minimise every window that is not the
      desktop, capture the screen, wait six seconds, capture again

    noise   = the two captures of the SAME value, six seconds apart
    change  = the first capture of the two different values

  A control counts as reaching the desktop only when its change is at least three times its own noise and above the
  minimum. The pictures are kept, so the verdict can be checked by eye.
#>
param(
  [Parameter(Mandatory = $true)][string]$Root,
  [Parameter(Mandatory = $true)][string]$OutDir,
  [string]$Edition = 'lite',
  [int]$MinChangedPermille = 5,
  [ValidateSet('off','setting','flag','none')][string]$Layer = 'setting',
  [string]$Tag = 'layer'
)

$ErrorActionPreference = 'Continue'
$env:JAVA_TOOL_OPTIONS = '-Dprism.order=sw'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$data = Join-Path $env:APPDATA 'Ryxo'
$settingsFile = Join-Path $data "settings-$Edition.json"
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
public class DA {
  public delegate bool EnumProc(IntPtr h, IntPtr l);
  [DllImport("user32.dll")] public static extern bool EnumWindows(EnumProc f, IntPtr l);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern int GetWindowText(IntPtr h, StringBuilder s, int m);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern int GetClassName(IntPtr h, StringBuilder s, int m);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] public static extern IntPtr GetParent(IntPtr h);
  [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int cmd);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int L, T, R, B; }
  public static List<IntPtr> TopLevel() { var f = new List<IntPtr>(); EnumWindows((h, l) => { f.Add(h); return true; }, IntPtr.Zero); return f; }
  public static string TitleOf(IntPtr h) { var s = new StringBuilder(512); GetWindowText(h, s, 512); return s.ToString(); }
  public static string ClassOf(IntPtr h) { var s = new StringBuilder(256); GetClassName(h, s, 256); return s.ToString(); }
}
'@

function Stop-App {
  Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
  Start-Sleep -Seconds 4
}

function Find-MainWindow {
  foreach ($h in @([DA]::TopLevel())) {
    if ([DA]::TitleOf($h) -like 'Ryxo - *' -and [DA]::GetParent($h) -eq [IntPtr]::Zero) { return $h }
  }
  return [IntPtr]::Zero
}

function Start-App {
  if ($Layer -eq 'flag') { $p = Start-Process -FilePath (Join-Path $Root 'Ryxo.cmd') -ArgumentList '--desktop-layer' -WorkingDirectory $Root -PassThru }
  else { $p = Start-Process -FilePath (Join-Path $Root 'Ryxo.cmd') -WorkingDirectory $Root -PassThru }
  $dl = (Get-Date).AddSeconds(150)
  while ((Get-Date) -lt $dl) {
    if ((Find-MainWindow) -ne [IntPtr]::Zero) { return $true }
    Start-Sleep -Seconds 2
  }
  return $false
}

function Quiet-Desktop {
  # Anything that is not the desktop covers it in the photograph, and a comparison of two pictures of the runner's
  # console window proves nothing about a theme control. The app's own main window goes too: the question is whether
  # the desktop behind it changed.
  $hid = 0
  foreach ($h in @([DA]::TopLevel())) {
    if (-not [DA]::IsWindowVisible($h)) { continue }
    $cls = [DA]::ClassOf($h)
    $t = [DA]::TitleOf($h)
    if ($cls -eq 'Shell_TrayWnd' -or $cls -eq 'Progman' -or $cls -eq 'WorkerW') { continue }
    if ($t -eq '') { continue }
    if ($t -like 'RYXO Desktop*') { continue }
    [void][DA]::ShowWindow($h, 6)
    $hid++
  }
  Start-Sleep -Seconds 3
  return $hid
}

function Capture([string]$name) {
  $b = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try { $g.CopyFromScreen($b.Left, $b.Top, 0, 0, $bmp.Size) } catch { Write-Host "capture failed: $_" }
  $path = Join-Path $OutDir "$name.png"
  $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose(); $bmp.Dispose()
  return $path
}

function Compare-Shots([string]$a, [string]$b) {
  try {
    $ia = [System.Drawing.Bitmap]::FromFile($a)
    $ib = [System.Drawing.Bitmap]::FromFile($b)
    if ($ia.Width -ne $ib.Width -or $ia.Height -ne $ib.Height) { return @{ permille = 1000.0; note = 'size changed' } }
    $total = 0; $changed = 0
    for ($y = 0; $y -lt [Math]::Min($ia.Height, 675); $y += 3) {
      for ($x = 0; $x -lt $ia.Width; $x += 3) {
        $pa = $ia.GetPixel($x, $y); $pb = $ib.GetPixel($x, $y)
        $total++
        if ([Math]::Abs($pa.R - $pb.R) + [Math]::Abs($pa.G - $pb.G) + [Math]::Abs($pa.B - $pb.B) -gt 12) { $changed++ }
      }
    }
    $ia.Dispose(); $ib.Dispose()
    return @{ permille = [Math]::Round(1000.0 * $changed / [Math]::Max(1, $total), 1); note = "$changed of $total sampled pixels differ" }
  } catch { return @{ permille = -1; note = "could not compare: $($_.Exception.Message)" } }
}

function Set-Setting([string]$path, $value) {
  # a dotted key is a nested object in the settings file, not one flat name
  if (-not (Test-Path $settingsFile)) { '{}' | Set-Content $settingsFile -Encoding utf8 }
  $json = Get-Content $settingsFile -Raw | ConvertFrom-Json
  $parts = $path.Split('.')
  $cur = $json
  for ($i = 0; $i -lt $parts.Length - 1; $i++) {
    $nm = $parts[$i]
    $existing = $cur.PSObject.Properties[$nm]
    if ($null -eq $existing -or $existing.Value -isnot [System.Management.Automation.PSCustomObject]) {
      $cur | Add-Member -NotePropertyName $nm -NotePropertyValue ([pscustomobject]@{}) -Force
    }
    $cur = $cur.$nm
  }
  $typed = $value
  if ("$value" -eq 'true') { $typed = $true }
  elseif ("$value" -eq 'false') { $typed = $false }
  elseif ("$value" -match '^-?[0-9]+$') { $typed = [int64]$value }
  $cur | Add-Member -NotePropertyName $parts[-1] -NotePropertyValue $typed -Force
  $json | ConvertTo-Json -Depth 30 | Set-Content $settingsFile -Encoding utf8
}

Add-Check 'the app is the published portable folder' $(if (Test-Path (Join-Path $Root 'Ryxo.cmd')) { 'PASS' } else { 'FAIL' }) "root $Root; settings file $settingsFile"

$controls = @(
  [ordered]@{ name = 'Desktop-theme'; key = 'desktop.experience.theme'; a = '1'; b = '2' },
  [ordered]@{ name = 'Wallpaper-fit'; key = 'desktop.wallpaper.fit'; a = 'fill'; b = 'fit' },
  [ordered]@{ name = 'Skin-mode'; key = 'ui.skinMode'; a = 'full'; b = 'component' }
)

$summary = @()
foreach ($c in $controls) {
  Write-Host "== $($c.name): $($c.key) $($c.a) -> $($c.b)"
  $shots = @{}
  foreach ($state in @('a', 'b')) {
    $val = if ($state -eq 'a') { $c.a } else { $c.b }
    Stop-App
    Set-Setting $c.key $val
    if ($Layer -eq 'setting') { Set-Setting 'ui.desktopLayer' 'true' } elseif ($Layer -eq 'off') { Set-Setting 'ui.desktopLayer' 'false' }
    $ok = Start-App
    if (-not $ok) { Add-Check "$($c.name) with value $val" 'FAIL' 'the app did not show its main window, so the desktop could not be photographed' }
    if ($Layer -eq 'none') { Start-Sleep -Seconds 20 }
    $hid = Quiet-Desktop
    Write-Host "   value $val : app started $ok; windows minimised $hid"
    $shots["$state-1"] = Capture "$Tag-$($c.name)-$val-1"
    Start-Sleep -Seconds 6
    $shots["$state-2"] = Capture "$Tag-$($c.name)-$val-2"
  }
  $noise = Compare-Shots $shots['a-1'] $shots['a-2']
  $change = Compare-Shots $shots['a-1'] $shots['b-1']
  $need = [Math]::Max(3 * $noise.permille, $MinChangedPermille)
  $state = if ($change.permille -ge $need) { 'PASS' } else { 'FAIL' }
  Add-Check "$($c.name) reaches the real desktop" $state ("change {0}/1000 ({1}); noise floor from two captures of the same value {2}/1000; needed {3}/1000; pictures {4}-{5}-{6}-1.png and {4}-{5}-{7}-1.png; rows at and below y=675 (taskbar, tooltips) are ignored; layer mode {8}" -f $change.permille, $change.note, $noise.permille, $need, $Tag, $c.name, $c.a, $c.b, $Layer)
  $summary += [ordered]@{ control = $c.name; key = $c.key; from = $c.a; to = $c.b; change_permille = $change.permille; noise_permille = $noise.permille; verdict = $state }
}
Stop-App
$result = [ordered]@{ edition = $Edition; root = $Root; controls = $summary; checks = $checks }
$result | ConvertTo-Json -Depth 8 | Set-Content (Join-Path $OutDir "desktop-ab-$Tag-$Edition.json") -Encoding utf8
$failed = @($checks | Where-Object { $_.state -eq 'FAIL' }).Count
Write-Host "wrote desktop-ab-$Tag-$Edition.json; $failed FAILED"
exit $(if ($failed -gt 0) { 1 } else { 0 })

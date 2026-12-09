<#
  Starts the published RYXO folder from one path and reports what happened: whether a visible main window appeared,
  a screenshot at that moment, what the app log said, what Windows Defender did, and whether any security dialog
  (SmartScreen, "Open File - Security Warning", Defender) was on screen.

  It exists for the paths a buyer actually uses: a folder with a space in it, a folder with Arabic characters, and a
  first open of files that carry mark-of-the-web, which is what a browser download leaves behind.
#>
param(
  [Parameter(Mandatory = $true)][string]$Root,
  [Parameter(Mandatory = $true)][string]$Label,
  [Parameter(Mandatory = $true)][string]$OutDir,
  [switch]$MarkOfTheWeb
)

$ErrorActionPreference = 'Continue'
$env:JAVA_TOOL_OPTIONS = '-Dprism.order=sw'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$logDir = Join-Path $env:APPDATA 'Ryxo\logs'
$result = [ordered]@{ label = $Label; root = $Root; mark_of_the_web = [bool]$MarkOfTheWeb; checks = @() }
$failed = 0

function Add-Check([string]$name, [string]$state, [string]$detail) {
  Write-Host ("{0,-11} {1}: {2}" -f $state, $name, $detail)
  $script:result.checks += [ordered]@{ check = $name; state = $state; detail = $detail }
  if ($state -eq 'FAIL') { $script:failed++ }
}

function Save-Screen([string]$name) {
  $b = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try { $g.CopyFromScreen($b.Left, $b.Top, 0, 0, $bmp.Size) } catch { Write-Host "capture failed: $_" }
  $path = Join-Path $OutDir $name
  $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose(); $bmp.Dispose()
  Write-Host "captured $path"
  return $path
}

Add-Type -ErrorAction SilentlyContinue -TypeDefinition @"
using System; using System.Text; using System.Collections.Generic; using System.Runtime.InteropServices;
public static class RW {
  public delegate bool EnumProc(IntPtr h, IntPtr l);
  [DllImport("user32.dll")] static extern bool EnumWindows(EnumProc p, IntPtr l);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern int GetWindowText(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] static extern int GetClassName(IntPtr h, StringBuilder s, int n);
  [DllImport("user32.dll")] static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] static extern bool IsIconic(IntPtr h);
  [DllImport("user32.dll")] static extern bool GetWindowRect(IntPtr h, out RECT r);
  [DllImport("user32.dll")] static extern int GetWindowThreadProcessId(IntPtr h, out uint p);
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int L, T, R, B; }
  public static int PidOf(string hex) { IntPtr h = new IntPtr(Convert.ToInt64(hex, 16)); uint p; GetWindowThreadProcessId(h, out p); return (int)p; }
  public static string[] Windows() {
    var res = new List<string>();
    EnumWindows((h, l) => {
      var t = new StringBuilder(256); GetWindowText(h, t, 256);
      var c = new StringBuilder(256); GetClassName(h, c, 256);
      if (t.ToString().ToLower().StartsWith("ryxo")) {
        RECT r; GetWindowRect(h, out r);
        res.Add(string.Format("{0}|{1}|{2}|{3}|{4}|{5},{6},{7},{8}", h.ToInt64().ToString("x"), t, c, IsWindowVisible(h), IsIconic(h), r.L, r.T, r.R, r.B));
      }
      return true; }, IntPtr.Zero);
    return res.ToArray();
  }
  public static string[] Visible() {
    var res = new List<string>();
    EnumWindows((h, l) => {
      if (IsWindowVisible(h)) {
        var t = new StringBuilder(256); GetWindowText(h, t, 256);
        var c = new StringBuilder(256); GetClassName(h, c, 256);
        if (t.Length > 0) res.Add(t.ToString() + " [" + c.ToString() + "]");
      }
      return true; }, IntPtr.Zero);
    return res.ToArray();
  }
}
"@

function Get-RyxoRow {
  $rows = @([RW]::Windows() | Where-Object { $_ -notmatch '\|#32770\|' })
  if ($rows.Count -eq 0) { return $null }
  return $rows[0]
}

$defBefore = @(Get-MpThreatDetection -ErrorAction SilentlyContinue)
$status = Get-MpComputerStatus -ErrorAction SilentlyContinue
Add-Check 'Defender state on this runner before the start' 'INFO' ("real-time protection {0}; antivirus enabled {1}; engine {2}; detections already recorded {3}" -f $status.RealTimeProtectionEnabled, $status.AntivirusEnabled, $status.AMEngineVersion, $defBefore.Count)

if ($MarkOfTheWeb) {
  $zone = "`r`n[ZoneTransfer]`r`nZoneId=3`r`n"
  $marked = 0
  foreach ($rel in @('Ryxo.cmd', 'bin\ryxo.bat', 'runtime\bin\java.exe')) {
    $p = Join-Path $Root $rel
    if (Test-Path $p) {
      Set-Content -Path $p -Stream 'Zone.Identifier' -Value $zone -ErrorAction SilentlyContinue
      if (Get-Item $p -Stream 'Zone.Identifier' -ErrorAction SilentlyContinue) { $marked++ }
    }
  }
  Add-Check 'mark-of-the-web applied, as a browser download would leave it' $(if ($marked -gt 0) { 'PASS' } else { 'UNVERIFIED' }) "$marked of 3 files carry a Zone.Identifier stream (ZoneId=3)"
}

Get-Process -Name javaw, java -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 3
Remove-Item (Join-Path $logDir 'ryxo.log') -Force -ErrorAction SilentlyContinue

$t0 = Get-Date
$p = Start-Process -FilePath (Join-Path $Root 'Ryxo.cmd') -WorkingDirectory $Root -PassThru
$row = $null
$dl = (Get-Date).AddSeconds(150)
while ((Get-Date) -lt $dl) { $row = Get-RyxoRow; if ($row) { break }; Start-Sleep -Seconds 2 }
$elapsed = ((Get-Date) - $t0).TotalSeconds
Save-Screen "$Label-launch.png" | Out-Null

if ($row) {
  $f = $row.Split('|'); $rc = $f[5].Split(',') | ForEach-Object { [int]$_ }
  $w = $rc[2] - $rc[0]; $h = $rc[3] - $rc[1]
  $parked = ($f[3] -ne 'True') -or ($f[4] -eq 'True') -or ($rc[0] -lt -10000) -or ($w -le 0)
  Add-Check "a normal start from this path shows a visible main window" $(if ($parked) { 'FAIL' } else { 'PASS' }) ("after {0:N1} s: title '{1}' class {2} visible={3} minimised={4} rect {5} ({6} x {7})" -f $elapsed, $f[1], $f[2], $f[3], $f[4], ($rc -join ','), $w, $h)
} else {
  Add-Check 'a normal start from this path shows a visible main window' 'FAIL' ("no window titled Ryxo* appeared in 150 s from {0}" -f $Root)
}

$sec = @([RW]::Visible() | Where-Object { $_ -match 'protected your PC|Security Warning|Windows Security|SmartScreen|Defender|Antivirus|virus' })
Add-Check 'no security dialog was on screen' $(if ($sec.Count -eq 0) { 'PASS' } else { 'FAIL' }) ("dialogs matching a security prompt: {0}; all visible top-level windows: {1}" -f $sec.Count, (([RW]::Visible()) -join ' ; '))

$lines = @()
$lg = @(Get-ChildItem $logDir -Filter 'ryxo*.log' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending)
if ($lg.Count -gt 0) { $lines = @(Get-Content $lg[0].FullName) }
$started = @($lines | Where-Object { $_ -match 'INFO Ryxo \d+\.\d+\.\d+ .*starting on' }).Count
$shown = @($lines | Where-Object { $_ -match 'window shown' }).Count
$exc = @($lines | Where-Object { $_ -match 'Exception|ERROR' })
Add-Check 'the app log agrees that this start happened' $(if ($started -gt 0) { 'PASS' } else { 'FAIL' }) ("'starting on' lines: {0}; 'window shown' lines: {1}; lines with Exception or ERROR: {2}{3}" -f $started, $shown, $exc.Count, $(if ($exc.Count -gt 0) { '; first: ' + ($exc[0].Trim() -replace '\s+', ' ') } else { '' }))
$launcherLog = Join-Path $Root 'launcher.log'
if (Test-Path $launcherLog) {
  $ll = @(Get-Content $launcherLog)
  Add-Check 'the launcher wrote its own record' 'INFO' ("launcher.log {0} lines; last: {1}" -f $ll.Count, (($ll[-1]) -replace '\s+', ' '))
}

$defAfter = @(Get-MpThreatDetection -ErrorAction SilentlyContinue)
$newThreats = @($defAfter | Where-Object { $defBefore.ThreatID -notcontains $_.ThreatID })
Add-Check 'Defender recorded no threat while this copy started' $(if ($newThreats.Count -eq 0) { 'PASS' } else { 'FAIL' }) ("detections before {0}, after {1}; new: {2}" -f $defBefore.Count, $defAfter.Count, (($newThreats | ForEach-Object { "$($_.ThreatID)" }) -join ', '))

Get-Process -Name javaw, java -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
$result.failed = $failed
$json = Join-Path $OutDir "path-$Label.json"
$result | ConvertTo-Json -Depth 6 | Set-Content -Path $json -Encoding UTF8
Write-Host "wrote $json; $failed check(s) FAILED"
exit $(if ($failed -gt 0) { 1 } else { 0 })

<#
  Gates 1 to 4 on the published RYXO download, on exactly the bytes a buyer receives.

  The published package is a portable folder: there is no Setup file, no shortcut, and nothing is installed.
  The normal start is double-clicking Ryxo.cmd in the folder, which is what gate 1 does here.

  Gate 1  a normal start shows a visible main window (Win32: visible, not minimised, rect not parked at -32000)
  Gate 2  that window fits the screen and its title bar is reachable
  Gate 3  a second start comes to the front, with no NullPointerException in the log
  Gate 4  bin\ryxo.bat starts the app, shown two ways that do not share a method

  A screenshot is saved at the moment each gate is judged. The exit code is 1 if any gate FAILs, so a red run
  means a gate failed rather than that the harness could not read something; the artifact is uploaded either way.
#>
param(
  [Parameter(Mandatory = $true)][string]$Edition,
  [Parameter(Mandatory = $true)][string]$Root,
  [Parameter(Mandatory = $true)][string]$OutDir
)

$ErrorActionPreference = 'Continue'
# this runner has no GPU: anything started from here draws with software rendering
$env:JAVA_TOOL_OPTIONS = '-Dprism.order=sw'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$data = Join-Path $env:APPDATA 'Ryxo'
$logDir = Join-Path $data 'logs'
$result = [ordered]@{ edition = $Edition; root = $Root; checks = @() }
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
  [DllImport("user32.dll")] static extern IntPtr GetForegroundWindow();
  [DllImport("user32.dll")] static extern bool SetForegroundWindow(IntPtr h);
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int L, T, R, B; }
  public static int PidOf(string hex) { IntPtr h = new IntPtr(Convert.ToInt64(hex, 16)); uint p; GetWindowThreadProcessId(h, out p); return (int)p; }
  public static bool Bring(string hex) { return SetForegroundWindow(new IntPtr(Convert.ToInt64(hex, 16))); }
  public static int ForegroundPid() { uint p; GetWindowThreadProcessId(GetForegroundWindow(), out p); return (int)p; }
  public static string ForegroundTitle() { var t = new StringBuilder(256); GetWindowText(GetForegroundWindow(), t, 256); return t.ToString(); }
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
}
"@

function Get-RyxoRow {
  # a message box is titled RYXO too; it is never the main window
  $rows = @([RW]::Windows() | Where-Object { $_ -notmatch '\|#32770\|' })
  if ($rows.Count -eq 0) { return $null }
  return $rows[0]
}

function Wait-RyxoWindow([int]$seconds) {
  $dl = (Get-Date).AddSeconds($seconds)
  while ((Get-Date) -lt $dl) {
    $r = Get-RyxoRow
    if ($r) { return $r }
    Start-Sleep -Seconds 2
  }
  return $null
}

function Wait-Visible([int]$seconds) {
  # EnumWindows lists a window from the moment it is created, which is a moment before the app shows it. Measuring
  # there measures a window that is not on screen yet, so the gate waits for the shown state and records how long it took.
  $dl = (Get-Date).AddSeconds($seconds)
  $last = $null
  while ((Get-Date) -lt $dl) {
    $r = Get-RyxoRow
    if ($r) {
      $last = $r
      $f = $r.Split('|'); $rc = $f[5].Split(',') | ForEach-Object { [int]$_ }
      if ($f[3] -eq 'True' -and $f[4] -ne 'True' -and ($rc[2] - $rc[0]) -gt 0 -and $rc[0] -gt -10000) { return $r }
    }
    Start-Sleep -Seconds 1
  }
  return $last
}

function Test-Window([string]$stage) {
  $screen = [System.Windows.Forms.Screen]::PrimaryScreen.WorkingArea
  $row = Get-RyxoRow
  if (-not $row) {
    Add-Check "gate 1 ($stage): a normal start shows a visible main window" 'FAIL' 'no top-level window titled Ryxo* exists at all (Win32 EnumWindows)'
    Add-Check "gate 2 ($stage): the window fits the screen and its title bar is reachable" 'FAIL' 'there is no window to measure'
    return $null
  }
  $f = $row.Split('|'); $rc = $f[5].Split(',') | ForEach-Object { [int]$_ }
  $w = $rc[2] - $rc[0]; $h = $rc[3] - $rc[1]
  $parked = ($f[3] -ne 'True') -or ($f[4] -eq 'True') -or ($rc[0] -lt -10000) -or ($w -le 0)
  Add-Check "gate 1 ($stage): a normal start shows a visible main window" $(if ($parked) { 'FAIL' } else { 'PASS' }) ("title '{0}' class {1} visible={2} minimised={3} rect {4} ({5} x {6})" -f $f[1], $f[2], $f[3], $f[4], ($rc -join ','), $w, $h)
  $fits = (-not $parked) -and $w -le $screen.Width -and $h -le $screen.Height
  $reach = (-not $parked) -and $rc[1] -ge 0 -and $rc[1] -lt ($screen.Bottom - 40) -and $rc[2] -gt 120 -and $rc[0] -lt ($screen.Right - 120)
  Add-Check "gate 2 ($stage): the window fits the screen and its title bar is reachable" $(if ($fits -and $reach) { 'PASS' } else { 'FAIL' }) ("working area {0}x{1}; window {2}x{3}; fits={4}; title bar reachable={5}" -f $screen.Width, $screen.Height, $w, $h, $fits, $reach)
  return $row
}

function Get-StartLines {
  $out = @()
  $lg = @(Get-ChildItem $logDir -Filter 'ryxo*.log' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending)
  if ($lg.Count -gt 0) { $out = @(Get-Content $lg[0].FullName) }
  return $out
}

# --- inventory of the published folder, as unpacked ---------------------------------------------------------------
Write-Host "== published $Edition at $Root"
$files = @(Get-ChildItem $Root -Recurse -File -ErrorAction SilentlyContinue)
Add-Check 'the download is a portable folder with its launcher' $(if ((Test-Path (Join-Path $Root 'Ryxo.cmd')) -and (Test-Path (Join-Path $Root 'bin\ryxo.bat'))) { 'PASS' } else { 'FAIL' }) ("{0} files, {1} bytes under {2}; Ryxo.cmd {3}; bin\ryxo.bat {4}; lib\ryxo.jar {5}; runtime\bin\java.exe {6}; any Setup exe: {7}" -f $files.Count, ($files | Measure-Object Length -Sum).Sum, $Root, (Test-Path (Join-Path $Root 'Ryxo.cmd')), (Test-Path (Join-Path $Root 'bin\ryxo.bat')), (Test-Path (Join-Path $Root 'lib\ryxo.jar')), (Test-Path (Join-Path $Root 'runtime\bin\java.exe')), (@($files | Where-Object { $_.Name -match 'setup|\.msi$' }).Count))
$jar = Join-Path $Root 'lib\ryxo.jar'
if (Test-Path $jar) {
  $z = [System.IO.Compression.ZipFile]::OpenRead($jar)
  try {
    $bg = @($z.Entries | Where-Object { $_.FullName -like 'backgrounds/*' })
    Add-Check 'the wallpapers ship inside the jar' $(if ($bg.Count -gt 0) { 'PASS' } else { 'FAIL' }) ("lib\ryxo.jar {0} bytes; {1} entries under backgrounds\, {2} bytes uncompressed; edition.txt says '{3}'" -f (Get-Item $jar).Length, $bg.Count, (($bg | Measure-Object Length -Sum).Sum), (& { $e = $z.GetEntry('edition.txt'); if ($e) { $r = New-Object System.IO.StreamReader $e.Open(); $t = $r.ReadToEnd().Trim(); $r.Dispose(); $t } else { 'missing' } }))
  } finally { $z.Dispose() }
}

# --- gate 1 and gate 2: the normal start, a double-click on Ryxo.cmd ---------------------------------------------
Get-Process -Name javaw, java -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 3
Remove-Item (Join-Path $logDir 'ryxo.log') -Force -ErrorAction SilentlyContinue
$t0 = Get-Date
$first = Start-Process -FilePath (Join-Path $Root 'Ryxo.cmd') -WorkingDirectory $Root -PassThru
$row = Wait-RyxoWindow 150
$sighted = ((Get-Date) - $t0).TotalSeconds
$row = Wait-Visible 25
$settled = ((Get-Date) - $t0).TotalSeconds
Save-Screen "$Edition-launch-at-first-window.png" | Out-Null
Add-Check 'gate 1 (timing): how long the first window took' 'INFO' ("Ryxo.cmd started at {0}; a Ryxo window existed after {1:N1} s; a shown window was measured after {2:N1} s" -f $t0.ToString('HH:mm:ss'), $sighted, $settled)
$null = Test-Window 'Ryxo.cmd double-click'
# diagnostic, not a gate: raise the window without showing it, so the capture shows what the app draws
$bring = Get-RyxoRow
if ($bring) {
  $raised = [RW]::Bring($bring.Split('|')[0])
  Start-Sleep -Seconds 2
  Save-Screen "$Edition-brought-to-front.png" | Out-Null
  Add-Check 'diagnostic: the window was raised for a look' 'INFO' "SetForegroundWindow returned $raised; $Edition-brought-to-front.png shows what the app draws and is not part of any gate"
}
$lines = Get-StartLines
$shown = @($lines | Where-Object { $_ -match 'window shown' }).Count
$started = @($lines | Where-Object { $_ -match 'INFO Ryxo \d+\.\d+\.\d+ .*starting on' }).Count
Add-Check 'the app log agrees that this start happened' $(if ($started -gt 0 -and $shown -gt 0) { 'PASS' } else { 'FAIL' }) ("'starting on' lines: {0}; 'window shown' lines: {1}; launcher.log present: {2}" -f $started, $shown, (Test-Path (Join-Path $Root 'launcher.log')))

# --- gate 3: a second start comes to the front --------------------------------------------------------------------
$firstPid = 0
if ($row) { $firstPid = [int][RW]::PidOf($row.Split('|')[0]) }
$second = Start-Process -FilePath (Join-Path $Root 'Ryxo.cmd') -WorkingDirectory $Root -PassThru
Start-Sleep -Seconds 20
$null = Wait-Visible 20
$row2 = Test-Window 'second start'
$fg = [RW]::ForegroundPid(); $fgTitle = [RW]::ForegroundTitle()
$appPid = 0
if ($row2) { $appPid = [int][RW]::PidOf($row2.Split('|')[0]) }
$front = ($appPid -gt 0) -and ($fg -eq $appPid)
$lines = Get-StartLines
$npe = @($lines | Where-Object { $_ -match 'NullPointerException' }).Count
$frontLines = @($lines | Where-Object { $_ -match 'brought it to the front' }).Count
Add-Check 'gate 3: a second launch comes to the front with no NullPointerException' $(if ($front -and $npe -eq 0) { 'PASS' } else { 'FAIL' }) ("NullPointerException lines: {0}; 'brought it to the front' lines: {1}; foreground window pid {2} titled '{3}'; app window pid {4} (first start {5}); the app holds the foreground: {6}" -f $npe, $frontLines, $fg, $fgTitle, $appPid, $firstPid, $front)
Save-Screen "$Edition-second-launch.png" | Out-Null

# --- gate 4: bin\ryxo.bat starts the app, with nothing else running -----------------------------------------------
Get-Process -Name javaw, java -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 4
$batPath = Join-Path $Root 'bin\ryxo.bat'
if (Test-Path $batPath) {
  $batOut = Join-Path $OutDir "$Edition-ryxo-bat-out.txt"
  Remove-Item $batOut -Force -ErrorAction SilentlyContinue
  $batStart = Get-Date
  $bp = Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"`"$batPath`" > `"$batOut`" 2>&1 < NUL`"" -PassThru
  $bw = Wait-RyxoWindow 90
  $bw = Wait-Visible 25
  Start-Sleep -Seconds 2
  Save-Screen "$Edition-ryxo-bat-start.png" | Out-Null
  $procs = @(Get-Process -Name java, javaw -ErrorAction SilentlyContinue)
  # witness 2, a different method from the count above: the window must descend from the cmd.exe that ran the bat,
  # and the app log must hold a start written after that moment
  $chain = @(); $descends = $false; $wpid = 0
  $wrows = @([RW]::Windows() | Where-Object { $_ -notmatch '\|#32770\|' })
  if ($wrows.Count -gt 0) { $wpid = [int][RW]::PidOf($wrows[0].Split('|')[0]) }
  if ($wpid -gt 0 -and $bp) {
    $cur = $wpid
    for ($k = 0; $k -lt 8 -and $cur -gt 0; $k++) {
      $chain += $cur
      if ($cur -eq $bp.Id) { $descends = $true; break }
      $pr = Get-CimInstance Win32_Process -Filter "ProcessId=$cur" -ErrorAction SilentlyContinue
      if (-not $pr) { break }
      $cur = [int]$pr.ParentProcessId
    }
  }
  $fresh = 0
  $lines = Get-StartLines
  foreach ($ln in $lines) {
    if ($ln -match '^(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d) INFO Ryxo \d+\.\d+\.\d+ .*starting on') {
      $when = [datetime]::ParseExact($Matches[1], 'yyyy-MM-dd HH:mm:ss', $null)
      if ($when -ge $batStart.ToUniversalTime().AddSeconds(-2)) { $fresh++ }
    }
  }
  Add-Check 'gate 4 (witness 2): the window belongs to the process tree bin\ryxo.bat started, and the log has a start from that launch' $(if ($descends -and $fresh -gt 0) { 'PASS' } else { 'FAIL' }) ("window pid {0} (Win32 EnumWindows); chain {1}; cmd.exe pid {2}; descends={3}; 'starting on' log lines since the launch: {4}" -f $wpid, ($chain -join ' <- '), $(if ($bp) { $bp.Id } else { 'none' }), $descends, $fresh)
  $txt = if (Test-Path $batOut) { (Get-Content $batOut -Raw) } else { '' }
  $pathErr = $txt -match 'cannot find the path'
  Add-Check 'gate 4: bin\ryxo.bat starts the app' $(if ($procs.Count -gt 0 -and -not $pathErr -and $bw) { 'PASS' } else { 'FAIL' }) ("java processes running: {0}; a Ryxo window exists: {1}; 'cannot find the path' in its output: {2}; output: {3}" -f $procs.Count, [bool]$bw, $pathErr, ($txt.Trim() -replace '\s+', ' '))
  Get-Process -Name javaw, java -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
} else { Add-Check 'gate 4: bin\ryxo.bat starts the app' 'FAIL' "no $batPath in the download" }

$tail = Get-StartLines
if ($tail.Count -gt 0) { $tail | Select-Object -Last 25 | Set-Content -Path (Join-Path $OutDir "$Edition-app-log-tail.txt") -Encoding UTF8 }
$result.failed = $failed
$json = Join-Path $OutDir "verification-$Edition.json"
$result | ConvertTo-Json -Depth 6 | Set-Content -Path $json -Encoding UTF8
Write-Host "wrote $json; $failed gate(s) FAILED"
exit $(if ($failed -gt 0) { 1 } else { 0 })

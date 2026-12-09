param([Parameter(Mandatory = $true)][string]$Root, [Parameter(Mandatory = $true)][string]$OutDir)
$ErrorActionPreference = 'Continue'
$env:JAVA_TOOL_OPTIONS = '-Dprism.order=sw'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$data = Join-Path $env:APPDATA 'Ryxo'
$logDir = Join-Path $data 'logs'
Add-Type -TypeDefinition @'
using System; using System.Text; using System.Collections.Generic; using System.Runtime.InteropServices;
public class DF {
  public delegate bool EnumProc(IntPtr h, IntPtr l);
  [DllImport("user32.dll")] public static extern bool EnumWindows(EnumProc f, IntPtr l);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern int GetWindowText(IntPtr h, StringBuilder s, int m);
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern int GetClassName(IntPtr h, StringBuilder s, int m);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] public static extern IntPtr GetParent(IntPtr h);
  [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int c);
  public static List<IntPtr> Top() { var f = new List<IntPtr>(); EnumWindows((h, l) => { f.Add(h); return true; }, IntPtr.Zero); return f; }
  public static string T(IntPtr h) { var s = new StringBuilder(512); GetWindowText(h, s, 512); return s.ToString(); }
  public static string C(IntPtr h) { var s = new StringBuilder(256); GetClassName(h, s, 256); return s.ToString(); }
}
'@
function Shot([string]$n) {
  $b = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try { $g.CopyFromScreen($b.Left, $b.Top, 0, 0, $bmp.Size) } catch { }
  $bmp.Save((Join-Path $OutDir "$n.png"), [System.Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()
}
function Quiet {
  foreach ($h in @([DF]::Top())) {
    if (-not [DF]::IsWindowVisible($h)) { continue }
    $c = [DF]::C($h); $t = [DF]::T($h)
    if ($c -in 'Shell_TrayWnd','Progman','WorkerW' -or $t -eq '' -or $t -like 'RYXO Desktop*') { continue }
    [void][DF]::ShowWindow($h, 6)
  }
}
Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Remove-Item (Join-Path $data 'settings-*.json') -Force -ErrorAction SilentlyContinue
Remove-Item (Join-Path $logDir '*.log') -Force -ErrorAction SilentlyContinue
$t0 = Get-Date
Start-Process -FilePath (Join-Path $Root 'Ryxo.cmd') -WorkingDirectory $Root | Out-Null
$seen = $false
while (((Get-Date) - $t0).TotalSeconds -lt 150) {
  foreach ($h in @([DF]::Top())) { if ([DF]::T($h) -like 'Ryxo - *' -and [DF]::GetParent($h) -eq [IntPtr]::Zero) { $seen = $true } }
  if ($seen) { break }; Start-Sleep -Seconds 2
}
Write-Host ("main window seen: {0} after {1:N1} s" -f $seen, ((Get-Date) - $t0).TotalSeconds)
Quiet
foreach ($sec in 5, 15, 30, 60) {
  Start-Sleep -Seconds $(if ($sec -eq 5) { 5 } else { 0 })
  while (((Get-Date) - $t0).TotalSeconds -lt $sec + 8) { Start-Sleep -Seconds 1 }
  Shot "fresh-start-t$($sec)"
  Write-Host ("captured fresh-start-t{0} at {1:N0} s" -f $sec, ((Get-Date) - $t0).TotalSeconds)
}
$lg = @(Get-ChildItem $logDir -Filter 'ryxo*.log' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending)
if ($lg.Count -gt 0) {
  $lines = @(Get-Content $lg[0].FullName)
  $lines | Set-Content (Join-Path $OutDir 'fresh-app-log.txt') -Encoding UTF8
  Write-Host ("log lines: {0}; with 'layer': {1}" -f $lines.Count, @($lines | Where-Object { $_ -match '(?i)layer' }).Count)
  $lines | Where-Object { $_ -match '(?i)layer|metrics sample failed|window shown|Exception' } | Select-Object -First 30 | ForEach-Object { Write-Host "   $_" }
  $i = ($lines | Select-String 'metrics sample failed' | Select-Object -First 1)
  if ($i) { $lines[($i.LineNumber - 1)..([Math]::Min($lines.Count - 1, $i.LineNumber + 18))] | Set-Content (Join-Path $OutDir 'metrics-stacktrace.txt') -Encoding UTF8; Write-Host 'metrics sample failed found; stack saved' }
  else { Write-Host 'no metrics sample failed line in the app log' }
} else { Write-Host 'no app log' }
Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
exit 0

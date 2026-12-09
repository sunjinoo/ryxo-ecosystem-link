# Answers one question with what this session actually shows: is there an interactive desktop with the Windows shell
# running, the kind a desktop layer needs? A theme behind the icons can only be proved where Progman, the icon view
# and the taskbar exist. Nothing here is assumed; every answer is a window handle, a process or a captured screen.
$ErrorActionPreference = 'Continue'
$out = $PSScriptRoot
$result = [ordered]@{}

"whoami: $(& whoami 2>&1)"
"session id of this process: $((Get-Process -Id $PID).SessionId)"
$result.processSession = (Get-Process -Id $PID).SessionId
"--- query session"
(& cmd.exe /c 'query session' 2>&1) | ForEach-Object { "    $_" }
"--- query user"
(& cmd.exe /c 'query user' 2>&1) | ForEach-Object { "    $_" }
"--- logon sessions (WTS)"
$wts = @(Get-CimInstance Win32_LogonSession -ErrorAction SilentlyContinue | Where-Object { $_.LogonType -in 2, 10 } | Select-Object -First 5)
"    interactive logon sessions: $($wts.Count)"

$explorer = @(Get-Process explorer -ErrorAction SilentlyContinue)
"explorer processes: $($explorer.Count) $(($explorer | ForEach-Object { "pid=$($_.Id) session=$($_.SessionId)" }) -join '; ')"
$result.explorer = $explorer.Count

Add-Type -TypeDefinition @'
using System;
using System.Text;
using System.Collections.Generic;
using System.Runtime.InteropServices;
public class Win {
  [DllImport("user32.dll", SetLastError=true, CharSet=CharSet.Auto)] public static extern IntPtr FindWindow(string cls, string name);
  [DllImport("user32.dll", SetLastError=true, EntryPoint="FindWindowW", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindowN(string cls, IntPtr name);
  [DllImport("user32.dll", SetLastError=true, CharSet=CharSet.Auto)] public static extern IntPtr FindWindowEx(IntPtr parent, IntPtr after, string cls, string name);
  [DllImport("user32.dll", SetLastError=true, EntryPoint="FindWindowExW", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindowExN(IntPtr parent, IntPtr after, string cls, IntPtr name);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
  [DllImport("user32.dll")] public static extern IntPtr GetParent(IntPtr h);
  [DllImport("user32.dll", CharSet=CharSet.Auto)] public static extern int GetClassName(IntPtr h, StringBuilder s, int max);
  [DllImport("user32.dll", CharSet=CharSet.Auto)] public static extern int GetWindowText(IntPtr h, StringBuilder s, int max);
  [DllImport("user32.dll")] public static extern bool EnumWindows(EnumProc f, IntPtr l);
  [DllImport("user32.dll")] public static extern bool EnumChildWindows(IntPtr parent, EnumProc f, IntPtr l);
  [DllImport("user32.dll", SetLastError=true)] public static extern IntPtr SendMessageTimeout(IntPtr h, uint msg, IntPtr w, IntPtr l, uint flags, uint timeout, out IntPtr result);
  [DllImport("user32.dll")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);
  public delegate bool EnumProc(IntPtr h, IntPtr l);
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left, Top, Right, Bottom; }
  public static string ClassOf(IntPtr h) { var s = new StringBuilder(256); GetClassName(h, s, 256); return s.ToString(); }
  public static string TitleOf(IntPtr h) { var s = new StringBuilder(256); GetWindowText(h, s, 256); return s.ToString(); }
  public static List<IntPtr> TopLevel() {
    var found = new List<IntPtr>();
    EnumWindows((h, l) => { found.Add(h); return true; }, IntPtr.Zero);
    return found;
  }
  public static List<IntPtr> Children(IntPtr parent) {
    var found = new List<IntPtr>();
    EnumChildWindows(parent, (h, l) => { found.Add(h); return true; }, IntPtr.Zero);
    return found;
  }
}
'@

function Show-Class($cls) {
  $h = [Win]::FindWindowN($cls, [IntPtr]::Zero)
  $vis = if ($h -ne [IntPtr]::Zero) { [Win]::IsWindowVisible($h) } else { $false }
  # Write-Host, not a bare string: a string on the pipeline would join the return value and the handle would come
  # back as an array, which is what broke the handle numbers in the first run of this probe.
  Write-Host "FindWindow $cls -> $h visible=$vis"
  return $h
}
$progman = Show-Class 'Progman'
$workerw = Show-Class 'WorkerW'
$tray = Show-Class 'Shell_TrayWnd'
$defview = if ($progman -ne [IntPtr]::Zero) { [Win]::FindWindowExN($progman, [IntPtr]::Zero, 'SHELLDLL_DefView', [IntPtr]::Zero) } else { [IntPtr]::Zero }
"FindWindowEx Progman/SHELLDLL_DefView -> $defview visible=$([Win]::IsWindowVisible($defview))"
$iconList = if ($defview -ne [IntPtr]::Zero) { [Win]::FindWindowExN($defview, [IntPtr]::Zero, 'SysListView32', [IntPtr]::Zero) } else { [IntPtr]::Zero }
"FindWindowEx SHELLDLL_DefView/SysListView32 (the icon list) -> $iconList"

# the WorkerW windows that sit behind the icons: one of them carries SHELLDLL_DefView, the others are the host a
# wallpaper has to be parented to
$top = @([Win]::Top())
$workerws = @($top | Where-Object { ($_ -split '\|')[1] -eq 'WorkerW' })
"WorkerW windows in the top-level list: $($workerws.Count)"
$workerws | ForEach-Object {
  $p = $_ -split '\|'
  $h = [IntPtr][int64]$p[0]
  $child = [Win]::FindWindowExN($h, [IntPtr]::Zero, 'SHELLDLL_DefView', [IntPtr]::Zero)
  $rect = New-Object Win+RECT
  [void][Win]::GetWindowRect($h, [ref]$rect)
  "    WorkerW $($p[0]) visible=$($p[3]) rect=$($rect.Left),$($rect.Top),$($rect.Right),$($rect.Bottom) carries SHELLDLL_DefView=$child"
}
if ($tray -ne [IntPtr]::Zero) {
  $rect = New-Object Win+RECT
  [void][Win]::GetWindowRect($tray, [ref]$rect)
  "Shell_TrayWnd rect=$($rect.Left),$($rect.Top),$($rect.Right),$($rect.Bottom)"
}
"--- top-level windows as this session sees them ($($top.Count))"
$top | ForEach-Object { $p = $_ -split '\|'; "    class=$($p[1]) visible=$($p[3]) title=$($p[2])" }

$result.progman = [int64]$progman
$result.defview = [int64]$defview
$result.workerwCount = $workerws.Count
$result.tray = [int64]$tray

"--- the screen as this session sees it"
try {
  Add-Type -AssemblyName System.Windows.Forms, System.Drawing
  $b = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
  "    primary screen: $($b.Width)x$($b.Height) at $($b.X),$($b.Y)"
  $bmp = New-Object System.Drawing.Bitmap $b.Width, $b.Height
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  $g.CopyFromScreen($b.Location, [System.Drawing.Point]::Empty, $b.Size)
  $shot = Join-Path $out 'desktop-shell.png'
  $bmp.Save($shot, [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose(); $bmp.Dispose()
  "    saved $shot ($((Get-Item $shot).Length) bytes)"
  $result.screenshot = $shot
} catch { "    screen capture failed: $($_.Exception.Message)" }

# --- the whole desktop window tree, and what 0x052C does to it ------------------------------------------------
# SHELLDLL_DefView is normally a child of a WorkerW rather than a top-level window, and it can sit deeper still, so
# a top-level search is not enough to say the icon view is missing. EnumChildWindows walks the whole subtree.
function Show-Subtree($root, $label) {
  $kids = @([Win]::Children($root))
  Write-Host "subtree of $label ($root): $($kids.Count) descendant window(s)"
  foreach ($h in $kids) {
    $parent = [Win]::GetParent($h)
    $pcls = if ($parent -ne [IntPtr]::Zero) { [Win]::ClassOf($parent) } else { '-' }
    Write-Host "    $h class=$([Win]::ClassOf($h)) parent=$parent parentClass=$pcls visible=$([Win]::IsWindowVisible($h))"
  }
  return $kids
}
function Get-Surfaces {
  # every WorkerW with its rectangle, whether it carries the icon view, and whether it is screen-sized
  $screen = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $list = New-Object System.Collections.ArrayList
  foreach ($h in @([Win]::TopLevel() | Where-Object { [Win]::ClassOf($_) -eq 'WorkerW' })) {
    $rect = New-Object Win+RECT
    [void][Win]::GetWindowRect($h, [ref]$rect)
    $dv = [Win]::FindWindowExN($h, [IntPtr]::Zero, 'SHELLDLL_DefView', [IntPtr]::Zero)
    $covers = ($rect.Left -le $screen.Left) -and ($rect.Top -le $screen.Top) -and ($rect.Right -ge $screen.Right) -and ($rect.Bottom -ge $screen.Bottom)
    [void]$list.Add([pscustomobject]@{ Handle = [int64]$h; Rect = "$($rect.Left),$($rect.Top),$($rect.Right),$($rect.Bottom)"; DefView = [int64]$dv; Visible = [Win]::IsWindowVisible($h); ScreenSized = $covers })
  }
  return $list
}
function Show-Surfaces($label) {
  $s = @(Get-Surfaces)
  Write-Host "${label}: $($s.Count) WorkerW surface(s), $(@($s | Where-Object { $_.ScreenSized }).Count) of them screen-sized, $(@($s | Where-Object { $_.DefView -ne 0 }).Count) carrying SHELLDLL_DefView"
  $s | ForEach-Object { Write-Host "    WorkerW $($_.Handle) rect=$($_.Rect) screenSized=$($_.ScreenSized) carriesDefView=$($_.DefView) visible=$($_.Visible)" }
  return $s
}
Add-Type -AssemblyName System.Windows.Forms
$before = @(Show-Surfaces 'before asking the shell for a background layer')
$progman = [Win]::FindWindowN('Progman', [IntPtr]::Zero)
if ($progman -ne [IntPtr]::Zero) {
  $msgResult = [IntPtr]::Zero
  $sent = [Win]::SendMessageTimeout($progman, 0x052C, [IntPtr]::Zero, [IntPtr]::Zero, 0, 2000, [ref]$msgResult)
  "sent 0x052C to Progman ${progman}: return $sent, result $msgResult"
} else { "no Progman, so 0x052C had nowhere to go" }
Start-Sleep -Seconds 3
$after = @(Show-Surfaces 'after asking the shell for a background layer')

$allDescendants = New-Object System.Collections.ArrayList
$roots = @()
if ($progman -ne [IntPtr]::Zero) { $roots += [pscustomobject]@{ h = $progman; label = 'Progman' } }
foreach ($w in $after) { $roots += [pscustomobject]@{ h = [IntPtr][int64]$w.Handle; label = 'WorkerW' } }
foreach ($r in $roots) { foreach ($h in (Show-Subtree $r.h $r.label)) { [void]$allDescendants.Add($h) } }
if ($progman -ne [IntPtr]::Zero) {
  $prect = New-Object Win+RECT
  [void][Win]::GetWindowRect($progman, [ref]$prect)
  "Progman $progman rect=$($prect.Left),$($prect.Top),$($prect.Right),$($prect.Bottom)"
  foreach ($h in @([Win]::Children($progman))) {
    $r = New-Object Win+RECT
    [void][Win]::GetWindowRect($h, [ref]$r)
    "    child $h class=$([Win]::ClassOf($h)) rect=$($r.Left),$($r.Top),$($r.Right),$($r.Bottom) visible=$([Win]::IsWindowVisible($h))"
  }
}
$defviews = @($allDescendants | Where-Object { [Win]::ClassOf($_) -eq 'SHELLDLL_DefView' })
$iconLists = @($allDescendants | Where-Object { [Win]::ClassOf($_) -eq 'SysListView32' })
"SHELLDLL_DefView anywhere in the desktop tree: $($defviews.Count)"
$defviews | ForEach-Object { "    $_ visible=$([Win]::IsWindowVisible($_)) parent=$([Win]::GetParent($_)) parentClass=$([Win]::ClassOf([Win]::GetParent($_)))" }
"SysListView32 (the icon list) anywhere in the desktop tree: $($iconLists.Count)"
$iconLists | ForEach-Object { "    $_ visible=$([Win]::IsWindowVisible($_))" }

$hideIcons = $null
try {
  $adv = Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Explorer\Advanced' -ErrorAction Stop
  $hideIcons = $adv.HideIcons
  "HKCU HideIcons = $hideIcons (0 or absent means the icons are meant to be shown)"
} catch { "HKCU HideIcons could not be read: $($_.Exception.Message)" }
$result.iconView = $defviews.Count
$result.screenSizedSurfaces = @($after | Where-Object { $_.ScreenSized }).Count
$result.workerwBefore = $before.Count
$result.workerwAfter = $after.Count
$result.iconHostSearch = 'subtree of Progman and every WorkerW, before and after 0x052C'

$shell = ($explorer.Count -gt 0) -and ($progman -ne [IntPtr]::Zero) -and ($tray -ne [IntPtr]::Zero)
$result.desktopShell = $shell
$result.verdict = if ($shell) { 'INTERACTIVE DESKTOP WITH THE SHELL RUNNING' } else { 'NO SHELL IN THIS SESSION' }
"--- verdict: $($result.verdict)"
$result | ConvertTo-Json -Depth 4 | Set-Content -Path (Join-Path $out 'desktop-shell.json') -Encoding utf8
if (Test-Path (Join-Path $out 'desktop-shell.json')) { exit 0 }

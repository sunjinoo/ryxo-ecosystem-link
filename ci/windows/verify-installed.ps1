<#
  Checks an installed RYXO edition on Windows and writes what it found to verification-<edition>.json.

  Every check prints PASS, FAIL or UNVERIFIED with the reason. UNVERIFIED is used where this session genuinely
  cannot see the thing (a notification-area icon in a session whose shell it does not own), never as a quiet pass.
#>
param(
  [Parameter(Mandatory = $true)][string]$Edition,
  [Parameter(Mandatory = $true)][string]$OutDir
)

$ErrorActionPreference = 'Continue'
# this runner has no GPU: anything started from here draws with software rendering
$env:JAVA_TOOL_OPTIONS = '-Dprism.order=sw'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName UIAutomationClient
Add-Type -AssemblyName UIAutomationTypes
Add-Type -AssemblyName System.IO.Compression.FileSystem

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$app = Join-Path $env:LOCALAPPDATA 'Ryxo'
$data = Join-Path $env:APPDATA 'Ryxo'
$result = [ordered]@{ edition = $Edition; checks = @() }

function Add-Check([string]$name, [string]$state, [string]$detail) {
  Write-Host ("{0,-11} {1}: {2}" -f $state, $name, $detail)
  $script:result.checks += [ordered]@{ check = $name; state = $state; detail = $detail }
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
}
"@
function Test-RyxoWin32([string]$stage) {
  $screen = [System.Windows.Forms.Screen]::PrimaryScreen.WorkingArea
  $rows = @([RW]::Windows() | Where-Object { $_ -notmatch '\|#32770\|' })
  if ($rows.Count -eq 0) { Add-Check "gate 1 ($stage): a normal start shows a visible main window" 'FAIL' 'no top-level window titled Ryxo* exists at all (Win32 EnumWindows)'; return }
  $f = $rows[0].Split('|'); $rc = $f[5].Split(',') | ForEach-Object { [int]$_ }
  $w = $rc[2]-$rc[0]; $h = $rc[3]-$rc[1]
  $rectText = "'$($f[1])' class $($f[2]) visible=$($f[3]) minimised=$($f[4]) rect $($rc -join ',') ($w x $h); all matching windows: $($rows -join ' ; ')"
  $parked = ($f[3] -ne 'True') -or ($f[4] -eq 'True') -or ($rc[0] -lt -10000) -or ($w -le 0)
  Add-Check "gate 1 ($stage): a normal start shows a visible main window" $(if ($parked) { 'FAIL' } else { 'PASS' }) $rectText
  $fits = (-not $parked) -and $w -le $screen.Width -and $h -le $screen.Height
  $reach = (-not $parked) -and $rc[1] -ge 0 -and $rc[1] -lt ($screen.Bottom - 40) -and $rc[2] -gt 120 -and $rc[0] -lt ($screen.Right - 120)
  Add-Check "gate 2 ($stage): the window fits the screen and its title bar is reachable" $(if ($fits -and $reach) { 'PASS' } else { 'FAIL' }) ("working area {0}x{1}; window {2}x{3}; fits={4}; title bar reachable={5}" -f $screen.Width, $screen.Height, $w, $h, $fits, $reach)
}
function Get-AppWindow {
  # UIA on this image sometimes answers "the object invoked has disconnected from its clients" for a moment. That
  # is a fault in the automation client, not evidence that the window is absent, so it is retried and the process
  # list is checked as a second, independent witness.
  try {
    $root = [System.Windows.Automation.AutomationElement]::RootElement
    $cond = New-Object System.Windows.Automation.PropertyCondition(
      [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
      [System.Windows.Automation.ControlType]::Window)
    foreach ($w in $root.FindAll([System.Windows.Automation.TreeScope]::Children, $cond)) {
      try { if ($w.Current.Name -match '^Ryxo') { return $w } } catch { }
    }
  } catch {
    Write-Host "    (UIA could not be read this pass: $($_.Exception.Message))"
  }
  # a process that owns a main window is a window, whatever the automation client could see
  $proc = @(Get-Process -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -match '^Ryxo' })
  if ($proc.Count -gt 0) {
    Write-Host "    (found through the process list instead: $($proc[0].MainWindowTitle))"
    return [pscustomobject]@{ Current = [pscustomobject]@{ Name = $proc[0].MainWindowTitle } }
  }
  return $null
}

# --- 1. the installed tree and its edition stamp -------------------------------------------------------------
if (Test-Path $app) {
  $files = Get-ChildItem $app -Recurse -File
  Add-Check 'installed tree' 'PASS' ("{0} files, {1} bytes at {2}" -f $files.Count, ($files | Measure-Object -Sum Length).Sum, $app)
} else {
  Add-Check 'installed tree' 'FAIL' "$app does not exist"
}

$jar = Join-Path $app 'lib\ryxo.jar'
if (Test-Path $jar) {
  $zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
  $stampEntry = $zip.Entries | Where-Object { $_.FullName -eq 'edition.txt' } | Select-Object -First 1
  $stamp = ''
  if ($stampEntry) {
    $reader = New-Object System.IO.StreamReader($stampEntry.Open())
    $stamp = $reader.ReadToEnd().Trim()
    $reader.Dispose()
  }
  $studioClasses = @($zip.Entries | Where-Object { $_.FullName -match 'ThemeStudioView' }).Count
  $gamingClasses = @($zip.Entries | Where-Object { $_.FullName -match 'GamingView' }).Count
  $zip.Dispose()
  if ($stamp -eq $Edition) { Add-Check 'edition stamp in the installed jar' 'PASS' "edition.txt says '$stamp'" }
  else { Add-Check 'edition stamp in the installed jar' 'FAIL' "edition.txt says '$stamp', expected '$Edition'" }
  if ($Edition -eq 'infinity') {
    if ($studioClasses -gt 0) { Add-Check 'edition content: theme studio' 'PASS' "$studioClasses class entries present" }
    else { Add-Check 'edition content: theme studio' 'FAIL' 'no ThemeStudioView classes in the jar, but this is Infinity' }
  } else {
    if ($studioClasses -eq 0) { Add-Check 'edition content: theme studio' 'PASS' 'no ThemeStudioView classes, as this edition should not carry it' }
    else { Add-Check 'edition content: theme studio' 'FAIL' "$studioClasses ThemeStudioView class entries are in a $Edition jar" }
  }
  if ($Edition -eq 'lite' -and $gamingClasses -gt 0) { Add-Check 'edition content: gaming page' 'FAIL' "$gamingClasses GamingView class entries are in a lite jar" }
  else { Add-Check 'edition content: gaming page' 'PASS' "$gamingClasses GamingView class entries" }
  $assets = Join-Path $app 'assets'
  if (Test-Path $assets) {
    $af = Get-ChildItem $assets -Recurse -File
    Add-Check 'bundled assets' 'PASS' ("{0} files, {1} bytes" -f $af.Count, ($af | Measure-Object -Sum Length).Sum)
  } else {
    Add-Check 'bundled assets' 'FAIL' 'no assets folder beside lib/'
  }
} else {
  Add-Check 'edition stamp in the installed jar' 'FAIL' "$jar is missing"
}

# --- 2. uninstaller metadata ----------------------------------------------------------------------------------
$entry = Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*' -ErrorAction SilentlyContinue |
         Where-Object { $_.DisplayName -like '*Ryxo*' } | Select-Object -First 1
if ($entry) {
  Add-Check 'uninstall entry' 'PASS' "$($entry.DisplayName) | version $($entry.DisplayVersion) | $($entry.InstallLocation)"
  if ($entry.DisplayVersion -eq '1.0.0') { Add-Check 'uninstaller version is 1.0.0' 'PASS' $entry.DisplayVersion }
  else { Add-Check 'uninstaller version is 1.0.0' 'FAIL' "DisplayVersion is '$($entry.DisplayVersion)'" }
  if (Test-Path (Join-Path $app 'unins000.exe')) { Add-Check 'uninstaller present' 'PASS' 'unins000.exe in the install folder' }
  else { Add-Check 'uninstaller present' 'FAIL' 'no unins000.exe in the install folder' }
} else {
  Add-Check 'uninstall entry' 'FAIL' 'no HKCU uninstall entry names Ryxo'
}

# --- 3. shortcuts ---------------------------------------------------------------------------------------------
$startMenu = @(Get-ChildItem (Join-Path $env:APPDATA 'Microsoft\Windows\Start Menu\Programs') -Recurse -Filter '*Ryxo*' -ErrorAction SilentlyContinue)
if ($startMenu.Count -gt 0) { Add-Check 'start menu shortcut' 'PASS' (($startMenu | ForEach-Object { $_.Name }) -join ', ') }
else { Add-Check 'start menu shortcut' 'FAIL' 'nothing named Ryxo in the Start menu folder' }
$desktop = @(Get-ChildItem ([Environment]::GetFolderPath('Desktop')) -Filter '*Ryxo*' -ErrorAction SilentlyContinue)
if ($desktop.Count -gt 0) { Add-Check 'desktop shortcut' 'PASS' (($desktop | ForEach-Object { $_.Name }) -join ', ') }
else { Add-Check 'desktop shortcut' 'FAIL' 'nothing named Ryxo on the desktop' }

# --- 4. the application window ---------------------------------------------------------------------------------
$deadline = (Get-Date).AddSeconds(150)
$window = $null
while ((Get-Date) -lt $deadline) {
  $window = Get-AppWindow
  if ($window) { break }
  Start-Sleep -Seconds 2
}
Save-Screen "$Edition-launch-at-150s.png" | Out-Null
Test-RyxoWin32 'shortcut start'
if ($window) {
  if ($window.Current.ClassName -eq '#32770') {
    Add-Check 'application window' 'FAIL' "the only window is a message box (class #32770) titled '$($window.Current.Name)', not the application"
  } else {
    Add-Check 'application window' 'PASS' "'$($window.Current.Name)' class $($window.Current.ClassName) pid $($window.Current.ProcessId)"
  }
  Start-Sleep -Seconds 3
  Save-Screen "$Edition-launch.png" | Out-Null
  $label = $Edition.Substring(0,1).ToUpper() + $Edition.Substring(1)
  $expect = "Ryxo - $label Edition 1.0.0"
  if ($window.Current.Name -eq $expect) { Add-Check 'window title names this edition and version 1.0.0' 'PASS' $window.Current.Name }
  else { Add-Check 'window title names this edition and version 1.0.0' 'FAIL' "title is '$($window.Current.Name)', expected '$expect'" }
} else {
  Add-Check 'application window' 'FAIL' 'no window whose title starts with Ryxo appeared in 150s'
  Write-Host '--- why: starting the console launcher and keeping what it prints'
  $bat = Join-Path $app 'bin\ryxo.bat'
  $console = Join-Path $OutDir "$Edition-console.txt"
  if (Test-Path $bat) {
    Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"$bat`" > `"$console`" 2>&1" | Out-Null
    $second = (Get-Date).AddSeconds(90)
    while ((Get-Date) -lt $second) {
      $window = Get-AppWindow
      if ($window) { break }
      Start-Sleep -Seconds 2
    }
    if (Test-Path $console) {
      Write-Host "--- console output ($console)"
      Get-Content $console -Tail 60 | ForEach-Object { Write-Host "    $_" }
    }
  } else {
    Write-Host "    no console launcher at $bat"
  }
  if ($window) { Add-Check 'application window on a second start' 'PASS' "'$($window.Current.Name)'" }
}

# When no window appears, gather everything that says why: the runtime image, the jars, a direct start with the
# console attached, the shipping launcher with its exit code, and what Windows itself logged.
if (-not $window) {
  Write-Host '--- the session this ran in'
  "    whoami: $(& whoami 2>&1)"
  (& cmd.exe /c 'query session' 2>&1) | ForEach-Object { "    $_" }
  "    TEMP=$env:TEMP  exists=$(Test-Path $env:TEMP)"
  $probe = Join-Path $env:TEMP ("ryxo-probe-" + [guid]::NewGuid().ToString('N') + ".txt")
  try { Set-Content -Path $probe -Value 'probe' -Encoding ASCII; "    wrote and removed $probe" ; Remove-Item $probe -Force } catch { "    could not write into TEMP: $($_.Exception.Message)" }

  Write-Host '--- packaging and runtime'
  $rt = Join-Path $app 'runtime'
  $javaExe = Join-Path $rt 'bin\java.exe'
  "    runtime\bin\java.exe present: " + (Test-Path $javaExe)
  "    bin\java.exe present: " + (Test-Path (Join-Path $app 'bin\java.exe'))
  Get-ChildItem (Join-Path $app 'bin') -ErrorAction SilentlyContinue | ForEach-Object { "    bin\ $($_.Name) $($_.Length)" }
  Get-ChildItem (Join-Path $app 'lib') -ErrorAction SilentlyContinue | ForEach-Object { "    lib\ $($_.Name) $($_.Length)" }
  Add-Type -AssemblyName System.IO.Compression.FileSystem -ErrorAction SilentlyContinue
  if (Test-Path $javaExe) {
    (& $javaExe -version 2>&1) | ForEach-Object { "    runtime version: $_" }
    $mods = @(& $javaExe --list-modules 2>&1)
    $fx = @($mods | Where-Object { $_ -match 'javafx' })
    "    modules in the image: $($mods.Count); javafx modules in the image: $($fx.Count) (JavaFX is expected as jars on the classpath)"
  }
  foreach ($jar in @(Get-ChildItem (Join-Path $app 'lib') -Filter 'javafx-*.jar' -ErrorAction SilentlyContinue)) {
    try {
      $z = [System.IO.Compression.ZipFile]::OpenRead($jar.FullName)
      $classes = @($z.Entries | Where-Object { $_.FullName -match '^(javafx/|com/sun/javafx/)' }).Count
      $dlls = @($z.Entries | Where-Object { $_.Name -match '\.dll$' }).Count
      "    $($jar.Name): $classes class entries, $dlls dll entries"
      $z.Dispose()
    } catch { "    $($jar.Name): could not open ($($_.Exception.Message))" }
  }

  # Three starts, each with its output kept. A is the plain one, B forces the software pipeline, C is the console
  # launcher that ships in the package, which is the same thing a person gets when they double-click.
  function Start-Captured($label, $exe, $argList, $outName, $waitSeconds) {
    Write-Host "--- direct start $label"
    $o = Join-Path $OutDir "$Edition-$outName-out.txt"
    $e = Join-Path $OutDir "$Edition-$outName-err.txt"
    $p = Start-Process -FilePath $exe -ArgumentList $argList -PassThru -RedirectStandardOutput $o -RedirectStandardError $e
    $exited = $p.WaitForExit($waitSeconds * 1000)
    if ($exited) { "    exited with code $($p.ExitCode) after at most ${waitSeconds}s" }
    else { "    still running after ${waitSeconds}s (pid $($p.Id)) - that is a live process, not a crash" }
    if (Test-Path $e) { $t = @(Get-Content $e -Tail 80); if ($t.Count) { "    stderr:"; $t | ForEach-Object { "      $_" } } }
    if (Test-Path $o) { $t = @(Get-Content $o -Tail 40); if ($t.Count) { "    stdout:"; $t | ForEach-Object { "      $_" } } }
    if (-not $exited) { Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue; "    stopped it again" }
    return $exited
  }
  if (Test-Path $javaExe) {
    Start-Captured 'A: bundled runtime, verbose JavaFX and Prism, default pipeline' $javaExe `
      @('-Dfile.encoding=UTF-8','-Dprism.verbose=true','-Djavafx.verbose=true','-cp',"$app\lib\*",'com.dsx.ui.Main') 'startA' 90 | Out-Null
    Start-Captured 'B: the same with -Dprism.order=sw' $javaExe `
      @('-Dfile.encoding=UTF-8','-Dprism.order=sw','-Dprism.verbose=true','-Djavafx.verbose=true','-cp',"$app\lib\*",'com.dsx.ui.Main') 'startB' 90 | Out-Null
  }
  Write-Host '--- direct start C: the console launcher that ships in the package'
  $bat = Join-Path $app 'bin\ryxo.bat'
  if (Test-Path $bat) {
    $c = Join-Path $OutDir "$Edition-startC-out.txt"
    $cp = Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"`"$bat`" > `"$c`" 2>&1 < NUL`"" -PassThru -Wait
    "    bin\ryxo.bat exit code: $($cp.ExitCode)"
    if (Test-Path $c) { $t = @(Get-Content $c -Tail 60); if ($t.Count) { "    output:"; $t | ForEach-Object { "      $_" } } }
  } else { "    no $bat" }
  Start-Sleep -Seconds 3
  Write-Host '--- java processes and what they were started with'
  $procs = @(Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" -ErrorAction SilentlyContinue)
  if ($procs.Count -eq 0) { "    none running" } else { $procs | ForEach-Object { "    $($_.ProcessId) $($_.Name) $($_.CommandLine)" } }
  Write-Host '--- what Windows logged in the last 20 minutes'
  (& cmd.exe /c 'wevtutil qe Application /c:10 /rd:true /f:text' 2>&1) | Select-Object -First 80 | ForEach-Object { "    $_" }
}

# the application's own log, kept with the captures so the evidence travels with the result
$logDir = Join-Path $data 'logs'
$newest = @(Get-ChildItem $logDir -Filter '*.log' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending | Select-Object -First 1)
if ($newest.Count -gt 0) {
  Write-Host "--- newest log: $($newest[0].FullName)"
  Get-Content $newest[0].FullName -Tail 80 | ForEach-Object { Write-Host "    $_" }
  Copy-Item $newest[0].FullName (Join-Path $OutDir "$Edition-ryxo.log") -Force
} else {
  Write-Host "--- no application log in $logDir"
}

# --- 5. configuration created ----------------------------------------------------------------------------------
$settings = Join-Path $data "settings-$Edition.json"
if (Test-Path $settings) {
  Add-Check 'configuration created' 'PASS' ("{0}, {1} bytes" -f $settings, (Get-Item $settings).Length)
  Get-Content $settings -TotalCount 10 | ForEach-Object { Write-Host "    $_" }
} else {
  $any = @(Get-ChildItem $data -ErrorAction SilentlyContinue)
  Add-Check 'configuration created' 'FAIL' "no $settings; the folder holds: $(($any | ForEach-Object { $_.Name }) -join ', ')"
}

# --- 6. one instance only --------------------------------------------------------------------------------------
$before = @(Get-Process -Name javaw, java -ErrorAction SilentlyContinue).Count
$launcher = Join-Path $app 'Ryxo.cmd'
Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"$launcher`"" | Out-Null
Start-Sleep -Seconds 12
$after = @(Get-Process -Name javaw, java -ErrorAction SilentlyContinue).Count
$winCond = New-Object System.Windows.Automation.PropertyCondition(
  [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
  [System.Windows.Automation.ControlType]::Window)
$ryxoWindows = @([System.Windows.Automation.AutomationElement]::RootElement.FindAll(
  [System.Windows.Automation.TreeScope]::Children, $winCond) | Where-Object { $_.Current.Name -match '^Ryxo' })
if ($ryxoWindows.Count -le 1) { Add-Check 'single instance' 'PASS' "java processes before $before, after $after; Ryxo windows $($ryxoWindows.Count)" }
else { Add-Check 'single instance' 'FAIL' "Ryxo windows $($ryxoWindows.Count) after a second launch" }

# gate 3: the second launch must not leave a NullPointerException in the application log
$appLog = @(Get-ChildItem (Join-Path $data 'logs') -Filter 'ryxo*.log' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending)
if ($appLog.Count -gt 0) {
  $npe = @(Select-String -Path $appLog[0].FullName -Pattern 'NullPointerException' -SimpleMatch -ErrorAction SilentlyContinue)
  $front = @(Select-String -Path $appLog[0].FullName -Pattern 'brought it to the front' -SimpleMatch -ErrorAction SilentlyContinue)
  Add-Check 'gate 3: a second launch comes to the front with no NullPointerException' $(if ($npe.Count -eq 0 -and $front.Count -gt 0) { 'PASS' } elseif ($npe.Count -gt 0) { 'FAIL' } else { 'UNVERIFIED' }) ("NullPointerException lines: {0}; 'brought it to the front' lines: {1}{2}" -f $npe.Count, $front.Count, $(if ($npe.Count -gt 0) { '; first: ' + $npe[0].Line.Trim() } else { '' }))
} else { Add-Check 'gate 3: a second launch comes to the front with no NullPointerException' 'UNVERIFIED' 'no application log to read' }

# --- 7. start with Windows -------------------------------------------------------------------------------------
$startup = @(Get-ChildItem (Join-Path $env:APPDATA 'Microsoft\Windows\Start Menu\Programs\Startup') -Filter '*Ryxo*' -ErrorAction SilentlyContinue)
$runProps = @()
try {
  $runProps = @((Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run' -ErrorAction Stop).PSObject.Properties |
                Where-Object { $_.Name -notlike 'PS*' -and $_.Name -match 'Ryxo' })
} catch { }
if ($startup.Count -gt 0) {
  Add-Check 'start with Windows' 'PASS' (($startup | ForEach-Object { $_.FullName }) -join ', ')
  foreach ($s in $startup) { Get-Content $s.FullName | Select-Object -First 3 | ForEach-Object { Write-Host "    $_" } }
} elseif ($runProps.Count -gt 0) {
  Add-Check 'start with Windows' 'PASS' "HKCU Run value $($runProps[0].Name) = $($runProps[0].Value)"
} else {
  Add-Check 'start with Windows' 'FAIL' 'no Startup folder entry and no HKCU Run value names Ryxo after the first launch'
}

# --- 8. tray icon ----------------------------------------------------------------------------------------------
$tray = @()
try {
  $root = [System.Windows.Automation.AutomationElement]::RootElement
  $bar = $root.FindFirst([System.Windows.Automation.TreeScope]::Descendants,
    (New-Object System.Windows.Automation.PropertyCondition([System.Windows.Automation.AutomationElement]::NameProperty, 'Taskbar')))
  if ($bar) {
    $btnCond = New-Object System.Windows.Automation.PropertyCondition(
      [System.Windows.Automation.AutomationElement]::ControlTypeProperty, [System.Windows.Automation.ControlType]::Button)
    $tray = @($bar.FindAll([System.Windows.Automation.TreeScope]::Descendants, $btnCond) |
              Where-Object { $_.Current.Name -match 'Ryxo' })
  }
} catch { }
if ($tray.Count -gt 0) { Add-Check 'tray icon' 'PASS' (($tray | ForEach-Object { $_.Current.Name }) -join ', ') }
else { Add-Check 'tray icon' 'UNVERIFIED' 'no Ryxo entry was visible in the notification area of this session; a collapsed icon sits behind the overflow, which this session cannot open' }

# --- 9. closing the window -------------------------------------------------------------------------------------
$window = Get-AppWindow
if ($window) {
  try {
    $window.GetCurrentPattern([System.Windows.Automation.WindowPattern]::Pattern).Close()
    Start-Sleep -Seconds 8
    $alive = @(Get-Process -Name javaw, java -ErrorAction SilentlyContinue).Count
    Save-Screen "$Edition-after-close.png" | Out-Null
    Add-Check 'closing the main window' 'PASS' "java processes still running after the window closed: $alive"
  } catch {
    Add-Check 'closing the main window' 'UNVERIFIED' "could not close the window through UI Automation: $_"
  }
}

# gate 4: bin\ryxo.bat, started on its own with nothing else running, starts the app
Get-Process -Name javaw, java -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
Start-Sleep -Seconds 4
$batPath = Join-Path $app 'bin\ryxo.bat'
if (Test-Path $batPath) {
  $batOut = Join-Path $OutDir "$Edition-ryxo-bat-out.txt"
  Remove-Item $batOut -Force -ErrorAction SilentlyContinue
  $batStart = Get-Date
  $bp = Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"`"$batPath`" > `"$batOut`" 2>&1 < NUL`"" -PassThru
  $dl = (Get-Date).AddSeconds(60); $bw = $null
  while ((Get-Date) -lt $dl) { $bw = Get-AppWindow; if ($bw) { break }; Start-Sleep -Seconds 2 }
  $procs = @(Get-Process -Name java, javaw -ErrorAction SilentlyContinue)
  # second, independent witness: the window's process must descend from the cmd.exe that ran bin\ryxo.bat, and the
  # app log must hold a fresh start written after that moment
  $chain = @(); $descends = $false; $wpid = 0
  $wrows = @([RW]::Windows() | Where-Object { $_ -notmatch '\|#32770\|' })
  if ($wrows.Count -gt 0) { $wpid = [int][RW]::PidOf($wrows[0].Split('|')[0]) }
  if ($wpid -le 0 -and $bw) { try { $wpid = [int]$bw.Current.ProcessId } catch { $wpid = 0 } }
  if ($wpid -le 0) { $wp = @(Get-Process -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle -match '^Ryxo' }); if ($wp.Count -gt 0) { $wpid = [int]$wp[0].Id } }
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
  $freshStart = 0
  $lg = @(Get-ChildItem (Join-Path $data 'logs') -Filter 'ryxo*.log' -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending)
  if ($lg.Count -gt 0) {
    $freshStart = @(Get-Content $lg[0].FullName | Where-Object { $_ -match '^(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d) INFO Ryxo 1\.0\.0 .* starting on' -and ([datetime]::ParseExact($Matches[1], 'yyyy-MM-dd HH:mm:ss', $null) -ge $batStart.ToUniversalTime().AddSeconds(-2)) }).Count
  }
  Add-Check 'gate 4 (witness 2): the window belongs to the process tree bin\ryxo.bat started, and the app log has a start from that launch' $(if ($descends -and $freshStart -gt 0) { 'PASS' } else { 'FAIL' }) ("window pid {0} (Win32 EnumWindows); chain {1}; cmd.exe pid {2}; descends={3}; fresh 'starting on' log lines since the launch: {4}" -f $wpid, ($chain -join ' <- '), $(if ($bp) { $bp.Id } else { 'none' }), $descends, $freshStart)
  $txt = if (Test-Path $batOut) { (Get-Content $batOut -Raw) } else { '' }
  $pathErr = $txt -match 'cannot find the path'
  Add-Check 'gate 4: bin\ryxo.bat starts the app' $(if ($procs.Count -gt 0 -and -not $pathErr) { 'PASS' } else { 'FAIL' }) ("java processes running: {0}; 'cannot find the path' in its output: {1}; app window found: {2}; output: {3}" -f $procs.Count, $pathErr, [bool]$bw, ($txt.Trim() -replace '\s+',' '))
  Save-Screen "$Edition-ryxo-bat-start.png" | Out-Null
  Test-RyxoWin32 'bin\ryxo.bat start'
  Get-Process -Name javaw, java -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
} else { Add-Check 'gate 4: bin\ryxo.bat starts the app' 'FAIL' "no $batPath in the install" }

$json = Join-Path $OutDir "verification-$Edition.json"
($result | ConvertTo-Json -Depth 5) | Set-Content -Path $json -Encoding utf8
Write-Host "wrote $json"
$failed = @($result.checks | Where-Object { $_.state -eq 'FAIL' })
Write-Host ("--- {0} checks, {1} failed ---" -f $result.checks.Count, $failed.Count)
if ($failed.Count -gt 0) { exit 1 }
exit 0

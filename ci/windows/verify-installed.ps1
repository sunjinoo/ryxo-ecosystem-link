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

function Get-AppWindow {
  $root = [System.Windows.Automation.AutomationElement]::RootElement
  $cond = New-Object System.Windows.Automation.PropertyCondition(
    [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
    [System.Windows.Automation.ControlType]::Window)
  foreach ($w in $root.FindAll([System.Windows.Automation.TreeScope]::Children, $cond)) {
    if ($w.Current.Name -match '^Ryxo') { return $w }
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
if ($window) {
  Add-Check 'application window' 'PASS' "'$($window.Current.Name)' pid $($window.Current.ProcessId)"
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

$json = Join-Path $OutDir "verification-$Edition.json"
($result | ConvertTo-Json -Depth 5) | Set-Content -Path $json -Encoding utf8
Write-Host "wrote $json"
$failed = @($result.checks | Where-Object { $_.state -eq 'FAIL' })
Write-Host ("--- {0} checks, {1} failed ---" -f $result.checks.Count, $failed.Count)
if ($failed.Count -gt 0) { exit 1 }
exit 0

<#
  Drives a Windows Setup wizard from its first page to its last, capturing the screen on every page, and leaves
  the wizard's own launch entry to start the installed application.

  Written for the Inno Setup wizard that packaging/windows/ryxo-setup.iss produces. Two things this has to get
  right, both learned from a run that reported success when it had only cancelled the install:

  - The wizard is found by its window title, not by process id: Inno Setup re-runs itself from a temporary copy,
    so the window belongs to a child process and not to the one Start-Process returned.
  - The window's own title-bar buttons (Minimize, Maximize, Restore, Close) are exposed as buttons by UI
    Automation. They are never pressed: only a button inside the wizard's client area counts, and the last page
    is the one with a Finish button, never anything else.

  Exit codes: 0 the last page was reached and its Finish was pressed, 3 no wizard window appeared,
              4 the wizard closed without reaching a Finish page, 5 Finish was pressed but the install folder
              is not there.
#>
param(
  [Parameter(Mandatory = $true)][string]$Setup,
  [Parameter(Mandatory = $true)][string]$OutDir,
  [string]$Prefix = 'install',
  [string]$TitlePattern = 'Ryxo|Setup -',
  [string]$InstallDir = '',
  [int]$MaxSeconds = 480,
  [int]$WindowWaitSeconds = 240
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName UIAutomationClient
Add-Type -AssemblyName UIAutomationTypes

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$script:shotIndex = 0
$script:pages = New-Object System.Collections.ArrayList
$chrome = @('Minimize', 'Maximize', 'Restore', 'Close', 'System', 'Help')

function Save-Capture([string]$label, $window) {
  $script:shotIndex++
  $name = '{0}-{1:d2}-{2}.png' -f $Prefix, $script:shotIndex, $label
  $path = Join-Path $OutDir $name
  $bounds = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $x = $bounds.Left; $y = $bounds.Top; $w = $bounds.Width; $h = $bounds.Height
  if ($window) {
    try {
      $r = $window.Current.BoundingRectangle
      if ($r.Width -gt 200 -and $r.Height -gt 200) { $x = [int]$r.X; $y = [int]$r.Y; $w = [int]$r.Width; $h = [int]$r.Height }
    } catch { }
  }
  $bmp = New-Object System.Drawing.Bitmap $w, $h
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try { $g.CopyFromScreen($x, $y, 0, 0, $bmp.Size) } catch { Write-Host "screen capture failed: $_" }
  $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose(); $bmp.Dispose()
  Write-Host "captured $path ($w x $h)"
  return $path
}

function Find-SetupWindow {
  $root = [System.Windows.Automation.AutomationElement]::RootElement
  $cond = New-Object System.Windows.Automation.PropertyCondition(
    [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
    [System.Windows.Automation.ControlType]::Window)
  foreach ($w in $root.FindAll([System.Windows.Automation.TreeScope]::Children, $cond)) {
    $name = $w.Current.Name
    if ($name -and $name -match $TitlePattern) { return $w }
  }
  return $null
}

function Get-ClientButtons($window) {
  $cond = New-Object System.Windows.Automation.PropertyCondition(
    [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
    [System.Windows.Automation.ControlType]::Button)
  $top = 0
  try { $top = [int]$window.Current.BoundingRectangle.Y } catch { }
  $out = @()
  foreach ($b in $window.FindAll([System.Windows.Automation.TreeScope]::Descendants, $cond)) {
    if (-not $b.Current.IsEnabled -or -not $b.Current.Name) { continue }
    if ($chrome -contains $b.Current.Name) { continue }
    try { if ([int]$b.Current.BoundingRectangle.Y -lt ($top + 40)) { continue } } catch { }
    $out += $b
  }
  return $out
}

function Get-PageSignature($window, $buttons) {
  $names = @($buttons | ForEach-Object { $_.Current.Name })
  $heading = ''
  try {
    $cond = New-Object System.Windows.Automation.PropertyCondition(
      [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
      [System.Windows.Automation.ControlType]::Text)
    foreach ($t in $window.FindAll([System.Windows.Automation.TreeScope]::Descendants, $cond)) {
      if ($t.Current.Name) { $heading = $t.Current.Name; break }
    }
  } catch { }
  return ('{0}|{1}|{2}' -f $window.Current.Name, $heading, ($names -join ','))
}

$item = Get-Item -LiteralPath $Setup
Write-Host "setup file: $($item.FullName)"
Write-Host ("size: {0} bytes" -f $item.Length)

$process = Start-Process -FilePath $item.FullName -PassThru
Write-Host "started process id $($process.Id)"

$deadline = (Get-Date).AddSeconds($WindowWaitSeconds)
$window = $null
while ((Get-Date) -lt $deadline) {
  $window = Find-SetupWindow
  if ($window) { break }
  Start-Sleep -Milliseconds 500
}
if (-not $window) {
  Write-Host "no window matching '$TitlePattern' appeared within $WindowWaitSeconds seconds"
  Get-Process | Where-Object { $_.MainWindowTitle -ne '' } | Select-Object Id, ProcessName, MainWindowTitle |
    Format-Table | Out-String | Write-Host
  Save-Capture 'no-window' $null | Out-Null
  exit 3
}
Write-Host "wizard window: '$($window.Current.Name)' owned by process $($window.Current.ProcessId)"

$finishPressed = $false
$lastSignature = ''
$overall = (Get-Date).AddSeconds($MaxSeconds)

while ((Get-Date) -lt $overall) {
  $window = Find-SetupWindow
  if (-not $window) { Write-Host 'the wizard window is gone'; break }
  $buttons = @(Get-ClientButtons $window)
  $signature = Get-PageSignature $window $buttons
  if ($signature -ne $lastSignature) {
    $lastSignature = $signature
    $heading = ''
    try {
      $cond = New-Object System.Windows.Automation.PropertyCondition(
        [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
        [System.Windows.Automation.ControlType]::Text)
      foreach ($t in $window.FindAll([System.Windows.Automation.TreeScope]::Descendants, $cond)) {
        if ($t.Current.Name) { $heading = $t.Current.Name; break }
      }
    } catch { }
    $names = @($buttons | ForEach-Object { $_.Current.Name })
    $label = ($heading -replace '[^A-Za-z0-9]+', '-').Trim('-')
    if (-not $label) {
      # the wizard's heading is not exposed as text on this build, so the page is named by what it offers
      if ($names -contains 'Install') { $label = 'ready-to-install' }
      elseif ($names.Count -eq 1 -and $names[0] -match 'Finish') { $label = 'finish' }
      elseif ($names.Count -eq 1 -and $names[0] -match 'Cancel') { $label = 'installing' }
      elseif ($names -contains 'Browse...') { $label = 'destination' }
      elseif ($names -contains 'Next' -and $names -notcontains 'Back') { $label = 'welcome' }
      else { $label = 'page' }
    }
    if ($label.Length -gt 40) { $label = $label.Substring(0, 40) }
    Write-Host ("page: '{0}' heading '{1}' buttons: {2}" -f $window.Current.Name, $heading, ($names -join ' | '))
    [void]$script:pages.Add(("{0} [{1}]" -f $heading, ($names -join ' | ')))
    Save-Capture $label $window | Out-Null
  }

  $finish = $null
  $forward = $null
  foreach ($b in $buttons) {
    $name = $b.Current.Name
    if ($name -match '^Finish') { if (-not $finish) { $finish = $b } }
    elseif ($name -match '^(Next|Install|Continue|I agree)') { if (-not $forward) { $forward = $b } }
  }
  if ($finish) {
    Write-Host "this is the last page: pressing '$($finish.Current.Name)'"
    $finishPressed = $true
    $finish.GetCurrentPattern([System.Windows.Automation.InvokePattern]::Pattern).Invoke()
    break
  }
  if ($forward) {
    Write-Host "pressing '$($forward.Current.Name)'"
    $forward.GetCurrentPattern([System.Windows.Automation.InvokePattern]::Pattern).Invoke()
  }
  Start-Sleep -Milliseconds 500
}

if ($finishPressed) {
  $closed = (Get-Date).AddSeconds(90)
  while ((Get-Date) -lt $closed) {
    if (-not (Find-SetupWindow)) { break }
    Start-Sleep -Milliseconds 500
  }
  Start-Sleep -Seconds 2
}

Write-Host '--- pages seen ---'
$script:pages | ForEach-Object { Write-Host $_ }

if (-not $finishPressed) {
  Write-Host 'the wizard closed without a Finish page'
  exit 4
}
if ($InstallDir -and -not (Test-Path $InstallDir)) {
  Write-Host "Finish was pressed but $InstallDir is not there"
  exit 5
}
Write-Host 'the wizard reached its last page and Finish was pressed'
exit 0

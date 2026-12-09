<#
  Drives a Windows Setup wizard from its first page to its last, capturing the screen on every page,
  and leaves the wizard's own "launch" entry to start the installed application.

  Written for the Inno Setup wizard that packaging/windows/ryxo-setup.iss produces. The wizard is found by its
  window title rather than by process id: Inno Setup re-runs itself from a temporary copy, so the window belongs
  to a child process and not to the one Start-Process returned. Buttons are found and pressed through UI
  Automation, and every page is captured whether or not a button was found, so a wizard that stops moving shows
  up in the captures and in the log.

  Exit codes: 0 the wizard reached its last page and closed, 3 no wizard window appeared,
              4 the wizard stopped advancing before its last page.
#>
param(
  [Parameter(Mandatory = $true)][string]$Setup,
  [Parameter(Mandatory = $true)][string]$OutDir,
  [string]$Prefix = 'install',
  [string]$TitlePattern = 'Ryxo|Setup -',
  [int]$MaxPages = 16,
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

function Save-Capture([string]$label, $window) {
  $script:shotIndex++
  $name = '{0}-{1:d2}-{2}.png' -f $Prefix, $script:shotIndex, $label
  $path = Join-Path $OutDir $name
  $bounds = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $x = $bounds.Left; $y = $bounds.Top; $w = $bounds.Width; $h = $bounds.Height
  if ($window) {
    try {
      $r = $window.Current.BoundingRectangle
      if ($r.Width -gt 200 -and $r.Height -gt 200) {
        $x = [int]$r.X; $y = [int]$r.Y; $w = [int]$r.Width; $h = [int]$r.Height
      }
    } catch { }
  }
  $bmp = New-Object System.Drawing.Bitmap $w, $h
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try {
    $g.CopyFromScreen($x, $y, 0, 0, $bmp.Size)
  } catch {
    Write-Host "screen capture failed: $_"
  }
  $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose()
  $bmp.Dispose()
  Write-Host "captured $path ($w x $h)"
  return $path
}

function Find-SetupWindow {
  $root = [System.Windows.Automation.AutomationElement]::RootElement
  $cond = New-Object System.Windows.Automation.PropertyCondition(
    [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
    [System.Windows.Automation.ControlType]::Window)
  $windows = $root.FindAll([System.Windows.Automation.TreeScope]::Children, $cond)
  foreach ($w in $windows) {
    $name = $w.Current.Name
    if ($name -and $name -match $TitlePattern) { return $w }
  }
  return $null
}

function Get-Buttons($window) {
  $cond = New-Object System.Windows.Automation.PropertyCondition(
    [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
    [System.Windows.Automation.ControlType]::Button)
  return $window.FindAll([System.Windows.Automation.TreeScope]::Descendants, $cond)
}

function Get-EnabledNames($buttons) {
  $names = @()
  foreach ($b in $buttons) {
    if ($b.Current.IsEnabled -and $b.Current.Name) { $names += $b.Current.Name }
  }
  return $names
}

function Invoke-Button($button) {
  $pattern = $button.GetCurrentPattern([System.Windows.Automation.InvokePattern]::Pattern)
  $pattern.Invoke()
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
  Start-Sleep -Milliseconds 700
}

if (-not $window) {
  Write-Host "no window matching '$TitlePattern' appeared within $WindowWaitSeconds seconds"
  Get-Process | Where-Object { $_.MainWindowTitle -ne '' } |
    Select-Object Id, ProcessName, MainWindowTitle | Format-Table | Out-String | Write-Host
  Save-Capture 'no-window' $null | Out-Null
  exit 3
}

Write-Host "wizard window: '$($window.Current.Name)' owned by process $($window.Current.ProcessId)"

$reachedLastPage = $false
$previousSignature = ''
$stalled = 0

for ($page = 1; $page -le $MaxPages; $page++) {
  Start-Sleep -Seconds 2
  $window = Find-SetupWindow
  if (-not $window) {
    Write-Host "page ${page}: the wizard window is gone"
    break
  }
  try { $window.SetFocus() } catch { }

  $title = $window.Current.Name
  $buttons = Get-Buttons $window
  $names = Get-EnabledNames $buttons
  $signature = '{0}|{1}' -f $title, ($names -join ',')
  Write-Host ("page {0}: '{1}' buttons: {2}" -f $page, $title, ($names -join ' | '))
  [void]$script:pages.Add(("page {0}: {1} [{2}]" -f $page, $title, ($names -join ' | ')))
  Save-Capture ('page{0:d2}' -f $page) $window | Out-Null

  if ($signature -eq $previousSignature) { $stalled++ } else { $stalled = 0 }
  $previousSignature = $signature

  $finish = $null
  $forward = $null
  foreach ($b in $buttons) {
    if (-not $b.Current.IsEnabled) { continue }
    $name = $b.Current.Name
    if ($name -match '^(Finish|Close)') { if (-not $finish) { $finish = $b } }
    elseif ($name -match '^(Next|Install|Continue|I agree)') { if (-not $forward) { $forward = $b } }
  }

  if ($finish) {
    Write-Host "page ${page} is the last page: pressing '$($finish.Current.Name)'"
    $reachedLastPage = $true
    Invoke-Button $finish
    break
  }
  if ($forward) {
    Write-Host "pressing '$($forward.Current.Name)'"
    Invoke-Button $forward
    continue
  }
  if ($stalled -ge 8) {
    Write-Host 'the wizard has not changed for 8 checks and offers no way forward; stopping here'
    break
  }
}

# Let the wizard close and its launch entry start the application.
$closed = (Get-Date).AddSeconds(120)
while ((Get-Date) -lt $closed) {
  if (-not (Find-SetupWindow)) { break }
  Start-Sleep -Seconds 1
}
Write-Host "wizard window still open: $([bool](Find-SetupWindow))"
Start-Sleep -Seconds 3

Write-Host '--- pages seen ---'
$script:pages | ForEach-Object { Write-Host $_ }

if (-not $reachedLastPage) {
  Write-Host 'the wizard did not reach its last page'
  exit 4
}
Write-Host 'the wizard reached its last page and closed'
exit 0

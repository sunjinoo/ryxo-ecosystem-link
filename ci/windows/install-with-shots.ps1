<#
  Drives a Windows Setup wizard from its first page to its last, capturing the screen on every page,
  and leaves the wizard's own "launch" entry to start the installed application.

  Written for the Inno Setup wizard that packaging/windows/ryxo-setup.iss produces. Buttons are found and
  pressed through UI Automation rather than by guessing coordinates, and every page is recorded whether
  or not a button was found, so a wizard that stops moving is visible in the captures and the log.

  Exit codes: 0 the wizard reached its last page and closed, 3 no wizard window appeared,
              4 the wizard stopped advancing before its last page.
#>
param(
  [Parameter(Mandatory = $true)][string]$Setup,
  [Parameter(Mandatory = $true)][string]$OutDir,
  [string]$Prefix = 'install',
  [int]$MaxPages = 16
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName UIAutomationClient
Add-Type -AssemblyName UIAutomationTypes

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$script:shotIndex = 0
$script:log = New-Object System.Collections.ArrayList

function Save-Screen([string]$label) {
  $script:shotIndex++
  $name = '{0}-{1:d2}-{2}.png' -f $Prefix, $script:shotIndex, $label
  $path = Join-Path $OutDir $name
  $bounds = [System.Windows.Forms.SystemInformation]::VirtualScreen
  $bmp = New-Object System.Drawing.Bitmap $bounds.Width, $bounds.Height
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  try {
    $g.CopyFromScreen($bounds.Left, $bounds.Top, 0, 0, $bmp.Size)
  } catch {
    Write-Host "screen capture failed: $_"
  }
  $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose()
  $bmp.Dispose()
  Write-Host "captured $path"
  return $path
}

function Get-SetupWindow([int]$procId) {
  $root = [System.Windows.Automation.AutomationElement]::RootElement
  $cond = New-Object System.Windows.Automation.PropertyCondition(
    [System.Windows.Automation.AutomationElement]::ProcessIdProperty, $procId)
  $win = $root.FindFirst([System.Windows.Automation.TreeScope]::Children, $cond)
  if (-not $win) {
    $win = $root.FindFirst([System.Windows.Automation.TreeScope]::Descendants, $cond)
  }
  return $win
}

function Get-Buttons($win) {
  $cond = New-Object System.Windows.Automation.PropertyCondition(
    [System.Windows.Automation.AutomationElement]::ControlTypeProperty,
    [System.Windows.Automation.ControlType]::Button)
  return $win.FindAll([System.Windows.Automation.TreeScope]::Descendants, $cond)
}

function Get-EnabledNames($buttons) {
  $names = @()
  foreach ($b in $buttons) {
    if ($b.Current.IsEnabled -and $b.Current.Name) { $names += $b.Current.Name }
  }
  return $names
}

function Invoke-Button($btn) {
  $pattern = $btn.GetCurrentPattern([System.Windows.Automation.InvokePattern]::Pattern)
  $pattern.Invoke()
}

Write-Host "setup file: $Setup"
$item = Get-Item -LiteralPath $Setup
Write-Host ("size: {0} bytes" -f $item.Length)

$proc = Start-Process -FilePath $item.FullName -PassThru
$deadline = (Get-Date).AddSeconds(180)
$win = $null
while ((Get-Date) -lt $deadline) {
  $proc.Refresh()
  if ($proc.HasExited) { break }
  $win = Get-SetupWindow $proc.Id
  if ($win) { break }
  Start-Sleep -Milliseconds 700
}

if (-not $win) {
  Write-Host "no wizard window appeared within 180s (process exited: $($proc.HasExited))"
  Save-Screen 'no-window' | Out-Null
  exit 3
}

$reachedFinish = $false
$previousSignature = ''
$stalledPages = 0

for ($page = 1; $page -le $MaxPages; $page++) {
  Start-Sleep -Seconds 2
  $proc.Refresh()
  $win = Get-SetupWindow $proc.Id
  if (-not $win) {
    if ($proc.HasExited) { Write-Host "the setup process exited"; break }
    Write-Host "page ${page}: no window, waiting"
    Start-Sleep -Seconds 2
    continue
  }

  $title = $win.Current.Name
  $buttons = Get-Buttons $win
  $names = Get-EnabledNames $buttons
  $signature = '{0}|{1}' -f $title, ($names -join ',')
  Write-Host ("page {0}: window '{1}' buttons: {2}" -f $page, $title, ($names -join ' | '))
  [void]$script:log.Add(("page {0}: {1} [{2}]" -f $page, $title, ($names -join ' | ')))
  Save-Screen ('page{0:d2}' -f $page) | Out-Null

  if ($signature -eq $previousSignature) { $stalledPages++ } else { $stalledPages = 0 }
  $previousSignature = $signature

  # The last page is the one whose only way forward is Finish.
  $finish = $null
  $next = $null
  foreach ($b in $buttons) {
    if (-not $b.Current.IsEnabled) { continue }
    $name = $b.Current.Name
    if ($name -match '^(Finish|Close)\b') { if (-not $finish) { $finish = $b } }
    elseif ($name -match '^(Next|Install|Continue)\b') { if (-not $next) { $next = $b } }
  }

  if ($finish) {
    Write-Host "page ${page} is the last page: pressing $($finish.Current.Name)"
    $reachedFinish = $true
    Invoke-Button $finish
    break
  }

  if ($next) {
    Write-Host "pressing $($next.Current.Name)"
    Invoke-Button $next
    continue
  }

  # No forward button: the wizard is installing. Wait for it to move on.
  if ($stalledPages -ge 6) {
    Write-Host "the wizard has not changed for 6 checks and offers no way forward; stopping here"
    break
  }
}

# Let the installer finish its last work and the launch entry start the application.
$proc.Refresh()
if (-not $proc.HasExited) {
  $exited = $proc.WaitForExit(180000)
  Write-Host "setup process exited within 180s: $exited"
}
Start-Sleep -Seconds 3
Save-Screen 'after-setup' | Out-Null

Write-Host '--- pages seen ---'
$script:log | ForEach-Object { Write-Host $_ }

if (-not $reachedFinish) {
  Write-Host 'the wizard did not reach its last page'
  exit 4
}
Write-Host 'the wizard reached its last page and closed'
exit 0

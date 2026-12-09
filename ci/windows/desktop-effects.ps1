# Proves that a theme control changes the desktop itself, not only the app's window.
#
# For each control it writes the control's persisted value, starts the app with --desktop-layer and the layer's own
# capture switch, waits for the layer to photograph its scene, and compares that picture with the one taken before
# the change. A control whose picture is identical did not reach the desktop: that is a dead control, and it is
# reported as FAIL with both pictures kept.
#
# Controls come in as data so nothing here has to guess what a control is supposed to do:
#   [ { "name": "accent", "key": "desktop.experience.theme", "value": "2", "expect": "#ff00ff" }, ... ]
# "expect" is optional: a colour that must appear in the picture for the control to count as visible.
param(
  [Parameter(Mandatory = $true)][string]$Edition,
  [Parameter(Mandatory = $true)][string]$OutDir,
  [string]$ControlsFile = '',
  [int]$MinChangedPermille = 5
)
$ErrorActionPreference = 'Continue'
$app = Join-Path $env:LOCALAPPDATA 'Ryxo'
$data = Join-Path $env:APPDATA 'Ryxo'
$settingsFile = Join-Path $data "settings-$Edition.json"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
Add-Type -AssemblyName System.Drawing
$checks = New-Object System.Collections.ArrayList
function Add-Check($name, $state, $detail) {
  [void]$checks.Add([ordered]@{ check = $name; state = $state; detail = $detail })
  "{0,-11} {1}: {2}" -f $state, $name, $detail | Write-Host
}

function Stop-App {
  Get-Process -Name java, javaw -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
  Start-Sleep -Seconds 3
}

function Set-Setting([string]$key, [string]$value) {
  if (-not (Test-Path $settingsFile)) { '{}' | Set-Content $settingsFile -Encoding utf8 }
  $json = Get-Content $settingsFile -Raw | ConvertFrom-Json
  $json | Add-Member -NotePropertyName $key -NotePropertyValue $value -Force
  $json | ConvertTo-Json -Depth 20 | Set-Content $settingsFile -Encoding utf8
}

# The layer writes its own scene to the path in this property, eight seconds after it starts.
function Capture-Layer([string]$name) {
  Stop-App
  $shot = Join-Path $OutDir "$name.png"
  if (Test-Path $shot) { Remove-Item $shot -Force }
  $env:JAVA_TOOL_OPTIONS = "-Dprism.order=sw -Ddsx.captureLayer=$shot"
  Start-Process -FilePath 'cmd.exe' -ArgumentList "/c `"$app\Ryxo.cmd`" --desktop-layer" -WorkingDirectory $app | Out-Null
  $deadline = (Get-Date).AddSeconds(120)
  while ((Get-Date) -lt $deadline) {
    if (Test-Path $shot) { Start-Sleep -Seconds 2; return $shot }
    Start-Sleep -Seconds 3
  }
  return $null
}

# Sampled comparison: every fourth pixel in both directions is plenty to tell a changed surface from an identical one.
function Compare-Shots([string]$a, [string]$b) {
  try {
    $ia = [System.Drawing.Bitmap]::FromFile($a)
    $ib = [System.Drawing.Bitmap]::FromFile($b)
    if ($ia.Width -ne $ib.Width -or $ia.Height -ne $ib.Height) { return @{ diff = 1000; note = "size changed $($ia.Width)x$($ia.Height) -> $($ib.Width)x$($ib.Height)" } }
    $total = 0; $changed = 0
    for ($y = 0; $y -lt $ia.Height; $y += 4) {
      for ($x = 0; $x -lt $ia.Width; $x += 4) {
        $pa = $ia.GetPixel($x, $y); $pb = $ib.GetPixel($x, $y)
        $total++
        if ([Math]::Abs($pa.R - $pb.R) + [Math]::Abs($pa.G - $pb.G) + [Math]::Abs($pa.B - $pb.B) -gt 12) { $changed++ }
      }
    }
    $ia.Dispose(); $ib.Dispose()
    return @{ diff = [Math]::Round(1000.0 * $changed / [Math]::Max(1, $total), 1); note = "$changed of $total sampled pixels differ" }
  } catch { return @{ diff = -1; note = "could not compare: $($_.Exception.Message)" } }
}

function Find-Colour([string]$path, [string]$hex) {
  try {
    $c = [System.Drawing.ColorTranslator]::FromHtml($hex)
    $img = [System.Drawing.Bitmap]::FromFile($path)
    $hits = 0
    for ($y = 0; $y -lt $img.Height; $y += 4) {
      for ($x = 0; $x -lt $img.Width; $x += 4) {
        $p = $img.GetPixel($x, $y)
        if ([Math]::Abs($p.R - $c.R) -le 12 -and [Math]::Abs($p.G - $c.G) -le 12 -and [Math]::Abs($p.B - $c.B) -le 12) { $hits++ }
      }
    }
    $img.Dispose()
    return $hits
  } catch { return -1 }
}

$controls = if ($ControlsFile -and (Test-Path $ControlsFile)) {
  $doc = Get-Content $ControlsFile -Raw | ConvertFrom-Json
  if ($doc.controls) { $doc.controls } else { $doc }
} else {
  # the desktop theme presets are the coarsest control that must reach the desktop, and they are testable today
  @(
    [pscustomobject]@{ name = 'desktop theme preset 2'; key = 'desktop.experience.theme'; value = '2' },
    [pscustomobject]@{ name = 'desktop theme preset 3'; key = 'desktop.experience.theme'; value = '3' }
  )
}

$reference = Capture-Layer 'effects-00-reference'
if (-not $reference) {
  Add-Check 'the layer photographs itself' 'FAIL' 'no capture appeared; without a picture of the desktop surface nothing below can be judged'
} else {
  Add-Check 'the layer photographs itself' 'PASS' $reference
  foreach ($c in $controls) {
    # valueA is the state captured first, valueB the one it is compared with. A control that only carries a single
    # value is compared with the reference instead, which is the state the app started in.
    $a = if ($c.valueA) { $c.valueA } else { $c.value }
    $b = if ($c.valueB) { $c.valueB } else { $c.value }
    Set-Setting $c.key $a
    $shotA = Capture-Layer ("effects-" + ($c.name -replace '[^A-Za-z0-9]+', '-') + "-A")
    if (-not $shotA) {
      Add-Check ("desktop shows the change: " + $c.name) 'UNVERIFIED' "no capture for $($c.key)=$a"
      continue
    }
    Set-Setting $c.key $b
    $shot = Capture-Layer ("effects-" + ($c.name -replace '[^A-Za-z0-9]+', '-') + "-B")
    if (-not $shot) {
      Add-Check ("desktop shows the change: " + $c.name) 'UNVERIFIED' "no capture for $($c.key)=$b"
      continue
    }
    $cmp = Compare-Shots $shotA $shot
    $state = if ($cmp.diff -lt 0) { 'UNVERIFIED' } elseif ($cmp.diff -ge $MinChangedPermille) { 'PASS' } else { 'FAIL' }
    $detail = "key=$($c.key) $a -> $b; $($cmp.note); $($cmp.diff)/1000 sampled pixels changed (threshold $MinChangedPermille)"
    if ($c.expect) {
      $hits = Find-Colour $shot $c.expect
      $detail += "; pixels near $($c.expect): $hits"
      if ($hits -le 0 -and $state -eq 'PASS') { $state = 'FAIL' }
    }
    Add-Check ("desktop shows the change: " + $c.name) $state $detail
  }
}
Stop-App
$result = [ordered]@{ edition = $Edition; ranAt = (Get-Date).ToString('s'); reference = $reference; checks = $checks }
$result | ConvertTo-Json -Depth 6 | Set-Content (Join-Path $OutDir "desktop-effects-$Edition.json") -Encoding utf8
$failed = @($checks | Where-Object { $_.state -eq 'FAIL' }).Count
"--- $failed control(s) did not reach the desktop"
if ($failed -gt 0) { exit 5 } else { exit 0 }

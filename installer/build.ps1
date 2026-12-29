# Builds RYXO's installer: the uninstaller, the setup program, and one .exe carrying the app-image as its payload.
#
#   .\build.ps1 -Edition lite -Version 2.5.7 -AppImage ..\dist\appimage\RYXO -OutDir ..\dist
#
param(
    [Parameter(Mandatory = $true)][string]$Edition,
    [Parameter(Mandatory = $true)][string]$Version,
    [Parameter(Mandatory = $true)][string]$AppImage,
    [Parameter(Mandatory = $true)][string]$OutDir
)

$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $here
Push-Location $root
try {
    # ---- the compiler that ships with the Visual Studio build tools on the runner
    $vswhere = Join-Path ${env:ProgramFiles(x86)} 'Microsoft Visual Studio\Installer\vswhere.exe'
    if (-not (Test-Path $vswhere)) { throw "vswhere is not on this machine, so MSBuild cannot be found" }
    $msbuild = & $vswhere -latest -products * -requires Microsoft.Component.MSBuild -find 'MSBuild\**\Bin\MSBuild.exe' | Select-Object -First 1
    if (-not $msbuild -or -not (Test-Path $msbuild)) { throw "MSBuild is not on this machine" }
    "msbuild: $msbuild"

    # ---- the facts this build carries
    $buildCs = Join-Path $here 'generated\Build.cs'
    @"
// Written by installer/build.ps1 at build time.
namespace RyxoSetup
{
    internal static class Build
    {
        public const string Edition = "$Edition";
        public const string Version = "$Version";
    }
}
"@ | Set-Content -Path $buildCs -Encoding UTF8
    "build: edition $Edition version $Version"

    # ---- the icon and the mark, from the app's own brand assets
    # The tile the app wears, not the bare glyph: the .exe, the shortcut and the Start menu entry all draw this file.
    $tileIcon = Join-Path $root 'assets\brand\ryxo-tile.ico'
    if (-not (Test-Path $tileIcon)) { throw "no tile icon at $tileIcon" }
    Copy-Item -Path $tileIcon -Destination (Join-Path $here 'Setup\icon.ico') -Force
    Copy-Item -Path $tileIcon -Destination (Join-Path $here 'Uninstall\icon.ico') -Force
    $mark = Join-Path $root 'app\resources\branding\ryxo-256.png'
    if (-not (Test-Path $mark)) { $mark = Join-Path $root 'assets\brand\dsx-mark-1024.png' }
    if (-not (Test-Path $mark)) { throw "no mark image for the installer" }
    Copy-Item -Path $mark -Destination (Join-Path $here 'Setup\mark.png') -Force

    # ---- the uninstaller first, because the installer carries it
    & $msbuild (Join-Path $here 'Uninstall\RyxoUninstall.csproj') /p:Configuration=Release /v:minimal /nologo
    if ($LASTEXITCODE -ne 0) { throw "the uninstaller did not build (exit $LASTEXITCODE)" }
    Copy-Item -Path (Join-Path $here 'Uninstall\bin\RyxoUninstall.exe') -Destination (Join-Path $here 'Setup\uninstaller.exe') -Force
    "uninstaller: $((Get-Item (Join-Path $here 'Setup\uninstaller.exe')).Length) bytes"

    # ---- the installer
    & $msbuild (Join-Path $here 'Setup\RyxoSetup.csproj') /p:Configuration=Release /v:minimal /nologo
    if ($LASTEXITCODE -ne 0) { throw "the installer did not build (exit $LASTEXITCODE)" }
    $setup = Join-Path $here 'Setup\bin\RyxoSetup.exe'
    if (-not (Test-Path $setup)) { throw "the installer was not produced at $setup" }
    "setup program: $((Get-Item $setup).Length) bytes"

    # ---- one file: the program, then the payload, then the footer that says where the payload starts
    if (-not (Test-Path $AppImage)) { throw "no app image at $AppImage" }
    New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
    $exe = Join-Path (Resolve-Path $OutDir).Path "RYXO-Setup-$Version-$Edition.exe"
    python (Join-Path $here 'pack_payload.py') --image $AppImage --setup $setup --out $exe
    if ($LASTEXITCODE -ne 0) { throw "the payload was not packed (exit $LASTEXITCODE)" }

    $item = Get-Item $exe
    $hash = (Get-FileHash $exe -Algorithm SHA256).Hash.ToLower()
    "installer: $($item.FullName)"
    "installer bytes: $($item.Length)"
    "installer sha256: $hash"
    "INSTALLER_EXE=$($item.FullName)" | Out-File -FilePath $env:GITHUB_ENV -Append -Encoding utf8
}
finally {
    Pop-Location
}

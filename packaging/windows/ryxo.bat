@echo off
rem Console launcher: same as "Ryxo.cmd" but keeps the window so errors are readable.
rem This file sits in bin\, and the runtime and the libraries sit beside bin, not inside it: %~dp0 alone is the bin
rem folder, so the two paths below are built from its parent. With %~dp0 the launcher asked for bin\runtime\bin\java.exe
rem and bin\lib\*, found neither, and printed "The system cannot find the path specified."
rem
rem A folder whose name is outside the console code page cannot be used by the runtime: it reports "could not find
rem java.dll" before the app starts, measured on a real Windows image, and the same folder reached through an ASCII
rem junction starts normally. So the junction is used when the name needs one. The folder travels to PowerShell in the
rem environment, never on a command line, so its characters arrive intact. A plain ASCII folder is used as it is.
setlocal
set "HERE=%~dp0.."
set "RYXO_DIR=%HERE%"
set "RUN=%HERE%"
set "MADE="
for /f "usebackq delims=" %%J in (`powershell -NoProfile -NonInteractive -ExecutionPolicy Bypass -Command "$t=$env:RYXO_DIR; if ($t -match '[^\x00-\x7F]') { $h=0; foreach($c in $t.ToCharArray()){$h=($h*31+[int]$c)%%1000003}; $j=Join-Path $env:PUBLIC ('RyxoRun-' + $h); if (Test-Path -LiteralPath $j) { $cur=(Get-Item -LiteralPath $j -Force).Target; if ($cur -and ($cur.TrimEnd('\') -ieq $t.TrimEnd('\'))) { Write-Output $j; exit 0 }; cmd /c rmdir $j | Out-Null }; New-Item -ItemType Junction -Path $j -Target $t | Out-Null; Write-Output $j }"`) do set "RUN=%%J"
rem Only a path that really reaches this copy is used: PowerShell's own words, or a half-written line, must never
rem become the folder the app is started from.
if not exist "%RUN%\runtime\bin\java.exe" set "RUN=%HERE%"
if not "%RUN%"=="%HERE%" set "MADE=1"
rem A portable copy keeps its data beside the launcher, and the app reads that from the working directory, so the real
rem folder is handed over as well.
set "DSXHOME="
if exist "%HERE%\data" set "DSXHOME=-Ddsx.home=%HERE%"
"%RUN%\runtime\bin\java.exe" -Dfile.encoding=UTF-8 %DSXHOME% -cp "%RUN%\lib\*" com.dsx.ui.Main %*
set "RC=%ERRORLEVEL%"
set "RYXO_RUN=%RUN%"
if defined MADE cmd /c rmdir "%RYXO_RUN%" >nul 2>&1
rem A prompt is for the person who double-clicked. A caller that passed an argument is a script, and a script that
rem waits at a prompt has been given no diagnosis, only a hang: the failure code comes back to it instead.
if %RC% neq 0 if "%~1"=="" pause
endlocal

@echo off
rem ============================================================================
rem  Ryxo - INFINITY EDITION - Windows installer
rem  One file, no editing required. Double-click, or run: installer.cmd
rem  Every download is checked against the published SHA-256 before it is used.
rem  Nothing is left half-installed: the package is unpacked into a staging
rem  folder and only moved into place once it is complete and verified.
rem ============================================================================
setlocal EnableExtensions EnableDelayedExpansion

rem --- identity and release -------------------------------------------------
set "APPNAME=Ryxo"
rem The launcher is a .cmd: this build carries no compiled .exe of its own yet.
set "EDITION=INFINITY EDITION"
set "VERSION=2.0.0"
set "PUBLISHER=Mohamed.A.F"
set "RELEASE_BASE=https://dsx-downloads.surge.sh"
set "FULL_FILE=ryxo-%VERSION%-infinity.1-windows-x64-full.zip"
set "LITE_FILE=ryxo-%VERSION%-infinity.1-windows-x64-lite.zip"
rem Stamped by packaging/build-cmd-installer.sh from dist\SHA256SUMS.txt.
rem PENDING means the package is not published yet; the menu says so.
set "FULL_SHA=__FULL_SHA__"
set "LITE_SHA=__LITE_SHA__"

set "INSTALL_DIR=%LOCALAPPDATA%\%APPNAME%"
set "STAGE_DIR=%LOCALAPPDATA%\%APPNAME%-staging"
set "TEMP_ZIP=%TEMP%\dsx-download.zip"
set "LOG=%LOCALAPPDATA%\%APPNAME%-install.log"
set "RUN_KEY=HKCU\Software\Microsoft\Windows\CurrentVersion\Run"

rem --- colour ---------------------------------------------------------------
rem Windows 10 and later understands ANSI when virtual terminal processing is on.
for /F %%a in ('echo prompt $E ^| cmd') do set "ESC=%%a"
set "C_OK=%ESC%[92m"
set "C_WARN=%ESC%[93m"
set "C_ERR=%ESC%[91m"
set "C_ACC=%ESC%[96m"
set "C_DIM=%ESC%[90m"
set "C_BOLD=%ESC%[1m"
set "C_OFF=%ESC%[0m"

call :banner
goto :menu

rem ===========================================================================
:banner
cls
echo.
echo   %C_ACC%%C_BOLD%  ____  _____ ____ _  __%C_OFF%
echo   %C_ACC%%C_BOLD% ^|  _ \^| ____/ ___^| ^|/ /%C_OFF%   %C_BOLD%%APPNAME%%C_OFF%
echo   %C_ACC%%C_BOLD% ^| ^| ^| ^|  _^| \___ \ ^|   '%C_OFF%   %C_DIM%%EDITION%  -  version %VERSION%%C_OFF%
echo   %C_ACC%%C_BOLD% ^| ^|_^| ^| ^|___ ___) ^| ^| . \%C_OFF%   %C_DIM%%PUBLISHER%  -  All Rights Reserved%C_OFF%
echo   %C_ACC%%C_BOLD% ^|____/^|_____^|____/^|_^|\_\%C_OFF%
echo.
echo   %C_DIM%Desktop customisation: skins, wallpaper, widgets, window frames.%C_OFF%
echo   %C_DIM%This installer needs no editing. Every file is checksum-verified.%C_OFF%
echo.
exit /b 0

rem ===========================================================================
:menu
echo   %C_BOLD%Choose an option%C_OFF%
echo.
echo     %C_ACC%1%C_OFF%  Install the full package   %C_DIM%(the application plus the media and web modules and the plugin compiler)%C_OFF%
echo     %C_ACC%2%C_OFF%  Install the lite package   %C_DIM%(the application only: no media or web modules, no plugin compiler)%C_OFF%
echo     %C_ACC%3%C_OFF%  Uninstall %APPNAME%
echo     %C_ACC%4%C_OFF%  Check the current installation
echo     %C_ACC%0%C_OFF%  Exit
echo.
set "CHOICE="
set /p "CHOICE=  Selection: "
if "%CHOICE%"=="1" goto :install_full
if "%CHOICE%"=="2" goto :install_lite
if "%CHOICE%"=="3" goto :uninstall
if "%CHOICE%"=="4" goto :status
if "%CHOICE%"=="0" goto :end
echo.
echo   %C_ERR%Not one of the options. Type 1, 2, 3, 4 or 0.%C_OFF%
timeout /t 2 >nul
call :banner
goto :menu

rem ===========================================================================
:install_full
set "PKG_FILE=%FULL_FILE%"
set "PKG_SHA=%FULL_SHA%"
set "PKG_NAME=full edition"
goto :install

:install_lite
set "PKG_FILE=%LITE_FILE%"
set "PKG_SHA=%LITE_SHA%"
set "PKG_NAME=lite edition"
goto :install

:install
echo.
if /i "%PKG_SHA%"=="PENDING" goto :not_published
if /i "%PKG_SHA%"=="" goto :not_published
echo   %C_BOLD%Installing the %PKG_NAME%%C_OFF%
echo   %C_DIM%Package : %PKG_FILE%%C_OFF%
echo   %C_DIM%Target  : %INSTALL_DIR%%C_OFF%
echo.
if exist "%INSTALL_DIR%\%APPNAME%.cmd" (
  echo   %C_WARN%An installation already exists and will be replaced.%C_OFF%
  choice /c YN /m "  Continue"
  if errorlevel 2 goto :cancelled
)
call :download "%RELEASE_BASE%/%PKG_FILE%" "%TEMP_ZIP%"
if errorlevel 1 goto :download_failed
call :verify "%TEMP_ZIP%" "%PKG_SHA%"
if errorlevel 1 goto :checksum_failed
call :unpack "%TEMP_ZIP%" "%STAGE_DIR%"
if errorlevel 1 goto :unpack_failed
call :promote "%STAGE_DIR%" "%INSTALL_DIR%"
if errorlevel 1 goto :promote_failed
call :register
del /q "%TEMP_ZIP%" 2>nul
echo.
echo   %C_OK%Installed.%C_OFF% %APPNAME% %VERSION% is in %INSTALL_DIR%
echo   %C_DIM%Start it from the Start menu, or run "%INSTALL_DIR%\%APPNAME%.cmd"%C_OFF%
echo.
choice /c YN /m "  Start it now"
if errorlevel 2 goto :menu
start "" "%INSTALL_DIR%\%APPNAME%.cmd"
goto :end

rem ---------------------------------------------------------------------------
:download
rem %1 url, %2 destination. Real progress from PowerShell, no fake bar.
echo   %C_DIM%Downloading...%C_OFF%
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop'; $ProgressPreference='Continue';" ^
  "try { Invoke-WebRequest -Uri '%~1' -OutFile '%~2' -UseBasicParsing }" ^
  "catch { Write-Host $_.Exception.Message -ForegroundColor Red; exit 1 }"
if errorlevel 1 exit /b 1
exit /b 0

:verify
rem %1 file, %2 expected sha256. A mismatch is fatal, and the file is deleted.
set "GOT="
for /f "usebackq tokens=*" %%h in (`powershell -NoProfile -ExecutionPolicy Bypass -Command "(Get-FileHash -Algorithm SHA256 -LiteralPath '%~1').Hash.ToLower()"`) do set "GOT=%%h"
if /i "%GOT%"=="%~2" (
  echo   %C_OK%Checksum verified%C_OFF% %C_DIM%%GOT%%C_OFF%
  exit /b 0
)
echo   %C_ERR%Checksum mismatch.%C_OFF%
echo   %C_DIM%expected %~2%C_OFF%
echo   %C_DIM%got      %GOT%%C_OFF%
exit /b 1

:unpack
rem %1 zip, %2 staging folder. The staging folder is always rebuilt from empty.
if exist "%~2" rd /s /q "%~2"
mkdir "%~2" 2>nul
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='Stop';" ^
  "try { Expand-Archive -LiteralPath '%~1' -DestinationPath '%~2' -Force }" ^
  "catch { Write-Host $_.Exception.Message -ForegroundColor Red; exit 1 }"
if errorlevel 1 exit /b 1
exit /b 0

:promote
rem %1 staging, %2 install dir. Old install is kept until the new one is in place.
if exist "%~2" (
  if exist "%~2.old" rd /s /q "%~2.old"
  move "%~2" "%~2.old" >nul 2>&1
)
move "%~1" "%~2" >nul 2>&1
if errorlevel 1 (
  if exist "%~2.old" move "%~2.old" "%~2" >nul 2>&1
  exit /b 1
)
if exist "%~2.old" rd /s /q "%~2.old"
exit /b 0

:register
rem Start with Windows, per user, so the desktop is customised when the PC opens.
reg add "%RUN_KEY%" /v "%APPNAME%" /t REG_SZ /d "\"%INSTALL_DIR%\%APPNAME%.cmd\" --tray" /f >nul 2>&1
rem Start menu shortcut, with the product icon on it
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$ErrorActionPreference='SilentlyContinue';" ^
  "$s=(New-Object -ComObject WScript.Shell).CreateShortcut('%APPDATA%\Microsoft\Windows\Start Menu\Programs\%APPNAME%.lnk');" ^
  "$s.TargetPath='%INSTALL_DIR%\%APPNAME%.cmd';" ^
  "$s.IconLocation='%INSTALL_DIR%\ryxo.ico,0';" ^
  "$s.WorkingDirectory='%INSTALL_DIR%';" ^
  "$s.Save()" >nul 2>&1
echo   %C_DIM%Start with Windows: on (remove it in the app: Settings - Startup)%C_OFF%
exit /b 0

rem ===========================================================================
:not_published
echo   %C_WARN%The Windows package for this version is not published.%C_OFF%
echo   %C_DIM%This copy of the installer carries no checksum for it, so it will not download it.%C_OFF%
echo   %C_DIM%Get the current installer from the download page, which carries the checksums.%C_OFF%
echo.
choice /c YN /m "  Open the download page for what does exist"
if errorlevel 2 goto :menu
start "" "%RELEASE_BASE%/"
goto :menu

:download_failed
echo   %C_ERR%Download failed.%C_OFF% Nothing was installed.
echo   %C_DIM%Check the connection, then try again. The log is %LOG%%C_OFF%
echo [%DATE% %TIME%] download failed >> "%LOG%"
goto :failed

:checksum_failed
del /q "%TEMP_ZIP%" 2>nul
echo   %C_ERR%The download does not match the published checksum, so it was deleted and nothing was installed.%C_OFF%
echo   %C_DIM%This means the file was corrupted or altered in transit. Try again; if it repeats, do not install it.%C_OFF%
echo [%DATE% %TIME%] checksum mismatch >> "%LOG%"
goto :failed

:unpack_failed
if exist "%STAGE_DIR%" rd /s /q "%STAGE_DIR%"
del /q "%TEMP_ZIP%" 2>nul
echo   %C_ERR%The package could not be unpacked.%C_OFF% Nothing was installed; the previous installation is untouched.
echo [%DATE% %TIME%] unpack failed >> "%LOG%"
goto :failed

:promote_failed
if exist "%STAGE_DIR%" rd /s /q "%STAGE_DIR%"
echo   %C_ERR%The files could not be moved into place.%C_OFF% The previous installation was put back.
echo   %C_DIM%Close %APPNAME% if it is running, then try again.%C_OFF%
echo [%DATE% %TIME%] promote failed >> "%LOG%"
goto :failed

:failed
echo.
pause
call :banner
goto :menu

:cancelled
echo.
echo   %C_DIM%Cancelled. Nothing was changed.%C_OFF%
timeout /t 2 >nul
call :banner
goto :menu

rem ===========================================================================
:uninstall
echo.
if not exist "%INSTALL_DIR%" (
  echo   %C_WARN%%APPNAME% is not installed for this user.%C_OFF%
  echo   %C_DIM%Nothing to remove.%C_OFF%
  timeout /t 3 >nul
  call :banner
  goto :menu
)
echo   %C_BOLD%Uninstalling %APPNAME%%C_OFF%
echo   %C_DIM%From %INSTALL_DIR%%C_OFF%
echo.
choice /c YN /m "  Remove it"
if errorlevel 2 goto :cancelled
rem Stop the copy that is running, by the process id it wrote itself. Never by image name: the package carries no
rem Ryxo.exe, so a taskkill by name matched nothing and still read as if it had stopped something. With no pid file,
rem or a pid that is not a running Java process, nothing is killed and the removal goes ahead.
set "RyxoPid="
if exist "%APPDATA%\%APPNAME%\desktop-layer.pid" set /p RyxoPid=<"%APPDATA%\%APPNAME%\desktop-layer.pid"
if defined RyxoPid (
  echo %RyxoPid%| findstr /r /c:"^[0-9][0-9]*$" >nul
  if errorlevel 1 set "RyxoPid="
)
if defined RyxoPid (
  tasklist /fi "PID eq %RyxoPid%" /nh 2>nul | findstr /i "java.exe javaw.exe" >nul
  if errorlevel 1 set "RyxoPid="
)
if defined RyxoPid (
  taskkill /f /pid %RyxoPid% >nul 2>&1
  echo   %C_DIM%Stopped the running copy: process %RyxoPid%.%C_OFF%
) else (
  echo   %C_DIM%No running copy to stop.%C_OFF%
)
rem RYXO may be showing its own desktop background. It is handed back before anything is deleted, so an uninstall
rem never leaves the buyer's desktop wearing a wallpaper with nothing left to change it.
if exist "%APPDATA%\%APPNAME%\wallpaper-backup.txt" (
  "%INSTALL_DIR%\runtime\bin\javaw.exe" -Dfile.encoding=UTF-8 -cp "%INSTALL_DIR%\lib\*" com.dsx.ui.Main --restore-wallpaper
)
reg delete "%RUN_KEY%" /v "%APPNAME%" /f >nul 2>&1
del /q "%USERPROFILE%\Desktop\%APPNAME%.lnk" 2>nul
del /q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\%APPNAME%.lnk" 2>nul
rd /s /q "%INSTALL_DIR%" 2>nul
if exist "%INSTALL_DIR%" (
  echo   %C_ERR%Some files could not be removed.%C_OFF% Close the app and run this again.
  echo.
  pause
  goto :menu
)
echo   %C_OK%Removed.%C_OFF% %C_DIM%Your settings in %APPDATA%\%APPNAME% were kept.%C_OFF%
echo   %C_DIM%Delete that folder too if you want a completely clean machine.%C_OFF%
echo.
pause
call :banner
goto :menu

rem ===========================================================================
:status
echo.
echo   %C_BOLD%Installation check%C_OFF%
echo.
if exist "%INSTALL_DIR%" (
  echo   %C_OK%Installed%C_OFF% at %INSTALL_DIR%
  for %%f in ("%INSTALL_DIR%\%APPNAME%.cmd") do if exist "%%f" echo   %C_DIM%launcher  %%f  (%%~zf bytes)%C_OFF%
  reg query "%RUN_KEY%" /v "%APPNAME%" >nul 2>&1 && (echo   %C_DIM%start with Windows: on%C_OFF%) || (echo   %C_DIM%start with Windows: off%C_OFF%)
  echo   %C_DIM%Size on disk:%C_OFF%
  powershell -NoProfile -ExecutionPolicy Bypass -Command ^
    "$s=(Get-ChildItem -LiteralPath '%INSTALL_DIR%' -Recurse -File | Measure-Object -Sum Length).Sum; '{0:N0} MB' -f ($s/1MB)"
) else (
  echo   %C_WARN%Not installed for this user.%C_OFF%
)
echo.
echo   %C_DIM%Published packages for this version:%C_OFF%
if /i "%FULL_SHA%"=="PENDING" (echo   %C_DIM%full edition  not published%C_OFF%) else (echo   %C_DIM%full edition  %FULL_FILE%C_OFF%)
if /i "%LITE_SHA%"=="PENDING" (echo   %C_DIM%lite edition  not published%C_OFF%) else (echo   %C_DIM%lite edition  %LITE_FILE%C_OFF%)
echo.
pause
call :banner
goto :menu

rem ===========================================================================
:end
echo.
echo   %C_DIM%Nothing else to do.%C_OFF%
endlocal
exit /b 0

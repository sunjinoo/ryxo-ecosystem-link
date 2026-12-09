@echo off
rem ============================================================================
rem  Ryxo - Windows installer, three editions in one file
rem  One file, no editing required. Double-click, or run: installer.cmd
rem  It offers only the editions it carries a checksum for: Lite, Max, Infinity.
rem  Every download is checked against the published SHA-256 before it is used.
rem  /uninstall (or --uninstall) removes an existing install without the menu. That is what the
rem  Add or remove programs entry runs.
rem  Nothing is left half-installed: the package is unpacked into a staging
rem  folder and only moved into place once it is complete and verified.
rem ============================================================================
setlocal EnableExtensions EnableDelayedExpansion

rem --- identity and release -------------------------------------------------
set "APPNAME=Ryxo"
rem The launcher is a .cmd: this build carries no compiled .exe of its own yet.
set "EDITION=Windows x64"
set "VERSION=2.0.0"
set "PUBLISHER=Mohamed.A.F"
rem Where the three edition packages really are: the release they were uploaded to, not a page that describes them.
set "RELEASE_BASE=https://github.com/sunjinoo/ryxo-downloads/releases/download/v2.0.0"
set "PAGE_URL=https://github.com/sunjinoo/ryxo-downloads/releases/tag/v2.0.0"
rem Stamped by packaging/build-cmd-installer.sh from the release's own SHA256SUMS.txt: the file name and the checksum
rem of each edition, taken from that file, never typed in by hand. PENDING means that edition is not in this copy of the
rem installer, and the menu does not offer it.
set "LITE_FILE=__LITE_FILE__"
set "LITE_SHA=__LITE_SHA__"
set "MAX_FILE=__MAX_FILE__"
set "MAX_SHA=__MAX_SHA__"
set "INFINITY_FILE=__INFINITY_FILE__"
set "INFINITY_SHA=__INFINITY_SHA__"

set "INSTALL_DIR=%LOCALAPPDATA%\%APPNAME%"
set "STAGE_DIR=%LOCALAPPDATA%\%APPNAME%-staging"
set "TEMP_ZIP=%TEMP%\dsx-download.zip"
set "LOG=%LOCALAPPDATA%\%APPNAME%-install.log"
set "RUN_KEY=HKCU\Software\Microsoft\Windows\CurrentVersion\Run"
set "UNINSTALL_KEY=HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\%APPNAME%"

rem Which editions this copy can actually install: a name and a checksum, or the edition is not offered at all.
set "LITE_OK="
set "MAX_OK="
set "INFINITY_OK="
if /i not "%LITE_SHA%"=="PENDING" if not "%LITE_SHA%"=="" set "LITE_OK=1"
if /i not "%MAX_SHA%"=="PENDING" if not "%MAX_SHA%"=="" set "MAX_OK=1"
if /i not "%INFINITY_SHA%"=="PENDING" if not "%INFINITY_SHA%"=="" set "INFINITY_OK=1"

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

rem Add or remove programs runs this file from the install folder with /uninstall: no menu and no second confirmation
rem beyond the one Windows already asked, and the same stop and the same wallpaper restore as the menu path.
set "UNATTENDED="
if /i "%~1"=="/uninstall" set "UNATTENDED=1"
if /i "%~1"=="--uninstall" set "UNATTENDED=1"
if defined UNATTENDED goto :uninstall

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
if defined LITE_OK echo     %C_ACC%1%C_OFF%  Install Lite       %C_DIM%(the desktop, its editors and its pages)%C_OFF%
if defined MAX_OK echo     %C_ACC%2%C_OFF%  Install Max        %C_DIM%(Lite plus gaming mode and its pages)%C_OFF%
if defined INFINITY_OK echo     %C_ACC%3%C_OFF%  Install Infinity   %C_DIM%(everything: every editor, Icon Studio, Mod Forge, window effects)%C_OFF%
echo     %C_ACC%4%C_OFF%  Uninstall %APPNAME%
echo     %C_ACC%5%C_OFF%  Check the current installation
echo     %C_ACC%0%C_OFF%  Exit
echo.
set "CHOICE="
set /p "CHOICE=  Selection: "
if "%CHOICE%"=="1" if defined LITE_OK goto :install_lite
if "%CHOICE%"=="2" if defined MAX_OK goto :install_max
if "%CHOICE%"=="3" if defined INFINITY_OK goto :install_infinity
if "%CHOICE%"=="1" goto :not_offered
if "%CHOICE%"=="2" goto :not_offered
if "%CHOICE%"=="3" goto :not_offered
if "%CHOICE%"=="4" goto :uninstall
if "%CHOICE%"=="5" goto :status
if "%CHOICE%"=="0" goto :end
echo.
echo   %C_ERR%Not one of the options.%C_OFF%
timeout /t 2 >nul
call :banner
goto :menu

rem ===========================================================================
:install_lite
set "PKG_FILE=%LITE_FILE%"
set "PKG_SHA=%LITE_SHA%"
set "PKG_NAME=Lite edition"
set "PKG_TAG=Lite"
goto :install

:install_max
set "PKG_FILE=%MAX_FILE%"
set "PKG_SHA=%MAX_SHA%"
set "PKG_NAME=Max edition"
set "PKG_TAG=Max"
goto :install

:install_infinity
set "PKG_FILE=%INFINITY_FILE%"
set "PKG_SHA=%INFINITY_SHA%"
set "PKG_NAME=Infinity edition"
set "PKG_TAG=Infinity"
goto :install

:not_offered
echo.
echo   %C_WARN%That edition is not in this copy of the installer.%C_OFF%
echo   %C_DIM%This file carries the checksums of the editions it can install, and that one is not among them.%C_OFF%
echo   %C_DIM%Get the current installer from the download page.%C_OFF%
timeout /t 3 >nul
call :banner
goto :menu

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
> "%INSTALL_DIR%\installed-edition.txt" echo %PKG_TAG%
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
rem The uninstall entry points at a copy of this file inside the install folder: Add or remove programs needs a command
rem that exists on disk, and that copy carries the same stop and the same wallpaper restore as this one.
copy /y "%~f0" "%INSTALL_DIR%\installer.cmd" >nul 2>&1
reg add "%UNINSTALL_KEY%" /v DisplayName /t REG_SZ /d "%APPNAME% %VERSION% (%PKG_TAG%)" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v DisplayVersion /t REG_SZ /d "%VERSION%" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v Publisher /t REG_SZ /d "%PUBLISHER%" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v InstallLocation /t REG_SZ /d "%INSTALL_DIR%" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v DisplayIcon /t REG_SZ /d "%INSTALL_DIR%\ryxo.ico,0" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v NoModify /t REG_DWORD /d 1 /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v NoRepair /t REG_DWORD /d 1 /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v UninstallString /t REG_SZ /d "\"%INSTALL_DIR%\installer.cmd\" /uninstall" /f >nul 2>&1
echo   %C_DIM%Start with Windows: on (remove it in the app: Settings - Startup)%C_OFF%
echo   %C_DIM%Added to Add or remove programs as %APPNAME% %VERSION% (%PKG_TAG%).%C_OFF%
exit /b 0

rem ===========================================================================
:not_published
echo   %C_WARN%The Windows package for this version is not published.%C_OFF%
echo   %C_DIM%This copy of the installer carries no checksum for it, so it will not download it.%C_OFF%
echo   %C_DIM%Get the current installer from the download page, which carries the checksums.%C_OFF%
echo.
choice /c YN /m "  Open the download page for what does exist"
if errorlevel 2 goto :menu
start "" "%PAGE_URL%"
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
rem Add or remove programs runs the copy of this file that lives in the install folder, and Windows will not let a
rem batch file delete the folder it is being read from. So when that is where this file is running from, a copy goes
rem to %TEMP% and does the removal, which frees the folder. The copy is left in %TEMP% on purpose: it is a few
rem kilobytes and Windows clears %TEMP% itself.
if /i "%~dp0"=="%INSTALL_DIR%\" (
  copy /y "%~f0" "%TEMP%\ryxo-uninstall.cmd" >nul 2>&1
  start "" "%TEMP%\ryxo-uninstall.cmd" /uninstall
  exit /b 0
)
if not exist "%INSTALL_DIR%" (
  echo   %C_WARN%%APPNAME% is not installed for this user.%C_OFF%
  echo   %C_DIM%Nothing to remove.%C_OFF%
  reg delete "%UNINSTALL_KEY%" /f >nul 2>&1
  if defined UNATTENDED goto :end
  timeout /t 3 >nul
  call :banner
  goto :menu
)
echo   %C_BOLD%Uninstalling %APPNAME%%C_OFF%
echo   %C_DIM%From %INSTALL_DIR%%C_OFF%
echo.
if not defined UNATTENDED (
  choice /c YN /m "  Remove it"
  if errorlevel 2 goto :cancelled
)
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
reg delete "%UNINSTALL_KEY%" /f >nul 2>&1
del /q "%USERPROFILE%\Desktop\%APPNAME%.lnk" 2>nul
del /q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\%APPNAME%.lnk" 2>nul
rd /s /q "%INSTALL_DIR%" 2>nul
if exist "%INSTALL_DIR%" (
  echo   %C_ERR%Some files could not be removed.%C_OFF% Close the app and run this again.
  if defined UNATTENDED goto :end
  echo.
  pause
  goto :menu
)
echo   %C_OK%Removed.%C_OFF% %C_DIM%Your settings in %APPDATA%\%APPNAME% were kept.%C_OFF%
echo   %C_DIM%Delete that folder too if you want a completely clean machine.%C_OFF%
echo.
if defined UNATTENDED goto :end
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
rem Not inside an if-block: a set /p and the echo that prints it have to be separate statements, or the
rem %INSTALLED% in the echo is expanded before the set has run and prints nothing.
set "INSTALLED="
if exist "%INSTALL_DIR%\installed-edition.txt" set /p INSTALLED=<"%INSTALL_DIR%\installed-edition.txt"
if defined INSTALLED echo   %C_DIM%edition: %INSTALLED%%C_OFF%
echo   %C_DIM%Editions this installer can install:%C_OFF%
if defined LITE_OK (echo   %C_DIM%Lite      %LITE_FILE%%C_OFF%) else (echo   %C_DIM%Lite      not in this installer%C_OFF%)
if defined MAX_OK (echo   %C_DIM%Max       %MAX_FILE%%C_OFF%) else (echo   %C_DIM%Max       not in this installer%C_OFF%)
if defined INFINITY_OK (echo   %C_DIM%Infinity  %INFINITY_FILE%%C_OFF%) else (echo   %C_DIM%Infinity  not in this installer%C_OFF%)
echo   %C_DIM%Downloaded from: %RELEASE_BASE%%C_OFF%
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

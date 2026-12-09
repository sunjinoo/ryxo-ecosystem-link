@echo off
rem ============================================================================
rem  Ryxo - __EDITION__ Edition - Windows x64 Setup
rem  This file installs the copy it sits in. Everything it needs is in this
rem  folder: it makes no network connection of any kind, before, during or
rem  after the install, and it downloads nothing.
rem  Run it from the folder it came in, next to runtime\ and lib\.
rem  /uninstall (or --uninstall) removes an installation without the menu; that
rem  is what the Add or remove programs entry runs.
rem ============================================================================
setlocal EnableExtensions EnableDelayedExpansion

rem --- identity, stamped when the package is cut -----------------------------
set "APPNAME=Ryxo"
set "EDITION=__EDITION__"
set "VERSION=__VERSION__"
set "BUILD=__BUILD__"
set "PUBLISHER=Mohamed.A.F"
rem The SHA-256 of lib\ryxo.jar as it was when this package was cut, so a folder that lost or damaged a file in
rem transit is refused instead of installed. Read from the package, never from a network. The check is made with
rem certutil.exe, a plain program every supported Windows carries in System32: it does not use PowerShell, a cmdlet or
rem a module, so a caller's environment - PSModulePath, execution policy, a stripped PATH - cannot change the answer.
set "JAR_SHA=__JAR_SHA__"

rem --- where things go ------------------------------------------------------
rem %~dp0 ends with a backslash: the package folder this file is in.
set "SRC=%~dp0"
set "SELF=%~f0"
set "INSTALL_DIR=%LOCALAPPDATA%\%APPNAME%"
set "STAGE_DIR=%LOCALAPPDATA%\%APPNAME%-staging"
set "LOG=%LOCALAPPDATA%\%APPNAME%-setup.log"
rem The checksum check writes one small file, and a caller can hand us a blank or missing TEMP.
if not exist "%TEMP%\" set "TEMP=%LOCALAPPDATA%\Temp"
if not exist "%TEMP%\" mkdir "%TEMP%" 2>nul
set "RUN_KEY=HKCU\Software\Microsoft\Windows\CurrentVersion\Run"
set "UNINSTALL_KEY=HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\%APPNAME%"
set "START_MENU=%APPDATA%\Microsoft\Windows\Start Menu\Programs\%APPNAME%.lnk"

rem --- colour ---------------------------------------------------------------
for /F %%a in ('echo prompt $E ^| cmd') do set "ESC=%%a"
set "C_OK=%ESC%[92m"
set "C_WARN=%ESC%[93m"
set "C_ERR=%ESC%[91m"
set "C_ACC=%ESC%[96m"
set "C_DIM=%ESC%[90m"
set "C_BOLD=%ESC%[1m"
set "C_OFF=%ESC%[0m"

rem Add or remove programs runs the copy of this file that lives in the install folder, with /uninstall: no menu, and
rem no second confirmation beyond the one Windows has already asked.
set "UNATTENDED="
if /i "%~1"=="/uninstall" set "UNATTENDED=1"
if /i "%~1"=="--uninstall" set "UNATTENDED=1"
if defined UNATTENDED goto :uninstall

call :check_package
if errorlevel 1 goto :end
call :banner
goto :menu

rem ===========================================================================
:banner
cls
echo.
echo   %C_ACC%%C_BOLD%  ____  _____ ____ _  __%C_OFF%
echo   %C_ACC%%C_BOLD% ^|  _ \^| ____/ ___^| ^|/ /%C_OFF%   %C_BOLD%%APPNAME% %EDITION%%C_OFF%
echo   %C_ACC%%C_BOLD% ^| ^| ^| ^|  _^| \___ \ ^|   '%C_OFF%   %C_DIM%%VERSION%  -  Windows x64%C_OFF%
echo   %C_ACC%%C_BOLD% ^| ^|_^| ^| ^|___ ___) ^| ^| . \%C_OFF%   %C_DIM%%PUBLISHER%  -  All Rights Reserved%C_OFF%
echo   %C_ACC%%C_BOLD% ^|____/^|_____^|____/^|_^|\_\%C_OFF%
echo.
echo   %C_DIM%Installs from this folder. No download, no network connection.%C_OFF%
echo.
exit /b 0

rem ===========================================================================
:menu
echo   %C_BOLD%Choose an option%C_OFF%
echo.
echo     %C_ACC%1%C_OFF%  Install %APPNAME% %EDITION%   %C_DIM%(%INSTALL_DIR%)%C_OFF%
echo     %C_ACC%2%C_OFF%  Uninstall %APPNAME%
echo     %C_ACC%3%C_OFF%  Check what this folder carries and what is installed
echo     %C_ACC%0%C_OFF%  Exit
echo.
set "CHOICE="
set /p "CHOICE=  Selection: "
if "%CHOICE%"=="1" goto :install
if "%CHOICE%"=="2" goto :uninstall
if "%CHOICE%"=="3" goto :status
if "%CHOICE%"=="0" goto :end
echo.
echo   %C_ERR%Not one of the options.%C_OFF%
timeout /t 2 >nul
call :banner
goto :menu

rem ===========================================================================
:check_package
rem Everything the app needs to reach a window, checked in the folder this file was run from.
set "MISSING="
for %%f in ("Ryxo.cmd" "lib\ryxo.jar" "runtime\bin\java.exe" "runtime\bin\javaw.exe" "runtime\lib\modules" "bin\launch-hidden.vbs") do if not exist "%SRC%%%~f" set "MISSING=%%~f"
if not defined MISSING goto :check_package_hash
echo.
echo   %C_ERR%This folder is not a complete Ryxo package.%C_OFF%
echo   %C_DIM%Missing: %MISSING%%C_OFF%
echo   %C_DIM%Extract the whole zip you downloaded, then run Setup.cmd from inside the folder it made.%C_OFF%
echo.
if defined UNATTENDED goto :end
pause
exit /b 1

:check_package_hash
if /i "%JAR_SHA%"=="PENDING" exit /b 0
call :hash_matches "%SRC%lib\ryxo.jar" "%JAR_SHA%"
if errorlevel 3 goto :no_hash_tool
if errorlevel 1 goto :hash_mismatch
exit /b 0

rem ---------------------------------------------------------------------------
rem :hash_matches <file> <expected sha256>
rem 0 the file is that file. 1 the file is a different file. 3 the check could not be made at all.
rem The three are kept apart because they send a buyer to three different places: a damaged download, a missing
rem Windows tool, and nothing wrong at all.
:hash_matches
if not exist "%SystemRoot%\System32\certutil.exe" exit /b 3
certutil -hashfile "%~1" SHA256 >"%TEMP%\ryxo-hash.txt" 2>&1
if errorlevel 1 exit /b 3
rem The hash is on the line under the file name. Some images print it as one run of hex digits and some print it in
rem groups of two, so the second test takes the spaces out before comparing.
findstr /i /c:"%~2" "%TEMP%\ryxo-hash.txt" >nul
if not errorlevel 1 goto :hash_ok
set "GOT="
for /f "usebackq skip=1 tokens=* delims=" %%h in ("%TEMP%\ryxo-hash.txt") do if not defined GOT set "GOT=%%h"
set "GOT=%GOT: =%"
if /i "%GOT%"=="%~2" goto :hash_ok
exit /b 1
:hash_ok
del /q "%TEMP%\ryxo-hash.txt" 2>nul
exit /b 0

:no_hash_tool
echo.
echo   %C_ERR%This Setup cannot check the files it carries, so it has not installed anything.%C_OFF%
echo   %C_DIM%The check is made by certutil.exe, which every supported Windows has in System32, and it did not run here.%C_OFF%
echo   %C_DIM%That is a missing or blocked Windows tool, not a damaged download: there is nothing wrong with the file you have.%C_OFF%
echo   %C_DIM%Check that %SystemRoot%\System32\certutil.exe exists, then run this Setup again.%C_OFF%
echo.
if defined UNATTENDED goto :end
pause
exit /b 1

:hash_mismatch
echo.
echo   %C_ERR%lib\ryxo.jar in this folder is not the file this Setup was cut with.%C_OFF%
echo   %C_DIM%expected %JAR_SHA%%C_OFF%
echo   %C_DIM%The folder was changed or damaged after download. Extract the zip again and run this Setup from there.%C_OFF%
echo.
if defined UNATTENDED goto :end
pause
exit /b 1

rem ===========================================================================
:install
echo.
if exist "%INSTALL_DIR%\Ryxo.cmd" (
  echo   %C_WARN%An installation already exists and will be replaced.%C_OFF%
  choice /c YN /m "  Continue"
  if errorlevel 2 goto :cancelled
  call :stop_running
)
echo   %C_BOLD%Installing %APPNAME% %EDITION% %VERSION%%C_OFF%
echo   %C_DIM%From   : %SRC%%C_OFF%
echo   %C_DIM%To     : %INSTALL_DIR%%C_OFF%
echo.
if exist "%STAGE_DIR%" rd /s /q "%STAGE_DIR%"
mkdir "%STAGE_DIR%" 2>nul
echo   %C_DIM%Copying the package...%C_OFF%
robocopy "%SRC%." "%STAGE%" /e /njh /njs /ndl /nfl /nns /np /r:1 /w:1 >nul
if errorlevel 8 goto :copy_failed
for %%f in ("lib\ryxo.jar" "runtime\bin\javaw.exe" "Ryxo.cmd") do if not exist "%STAGE%%%~f" goto :copy_failed
call :hash_matches "%STAGE%\lib\ryxo.jar" "%JAR_SHA%"
if errorlevel 3 goto :no_hash_tool
if errorlevel 1 goto :copy_failed
call :promote "%STAGE%" "%INSTALL_DIR%"
if errorlevel 1 goto :promote_failed
> "%INSTALL_DIR%\installed-edition.txt" echo %EDITION% %VERSION% %BUILD%
call :register
echo.
echo   %C_OK%Installed.%C_OFF% %APPNAME% %EDITION% %VERSION% is in %INSTALL_DIR%
echo   %C_DIM%Start it from the Start menu, or run "%INSTALL_DIR%\Ryxo.cmd"%C_OFF%
echo.
choice /c YN /m "  Start it now"
if errorlevel 2 goto :menu
start "" "%INSTALL_DIR%\Ryxo.cmd"
goto :end

rem ---------------------------------------------------------------------------
:promote
rem %1 staging, %2 install folder. The previous installation is kept until the new one is in place.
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

:stop_running
rem Stop the copy that is running, by the process id it wrote itself. Never by image name: the package carries no
rem Ryxo.exe, so a taskkill by name matches nothing. With no pid file, or a pid that is not a running Java process,
rem nothing is killed.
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
exit /b 0

:register
rem Start with Windows, per user, so the desktop is customised when the PC opens.
reg add "%RUN_KEY%" /v "%APPNAME%" /t REG_SZ /d "\"%INSTALL_DIR%\Ryxo.cmd\" --tray" /f >nul 2>&1
rem Start menu shortcut, with the product icon on it. No desktop shortcut: the buyer's desktop is left alone.
rem Made by Windows' own script host, the same one the app's launcher uses, rather than by PowerShell: a shortcut must
rem not depend on the caller's shell environment any more than the checksum does.
set "LNK_VBS=%TEMP%\ryxo-shortcut.vbs"
> "%LNK_VBS%" echo Set s = CreateObject("WScript.Shell").CreateShortcut("%START_MENU%")
>> "%LNK_VBS%" echo s.TargetPath = "%INSTALL_DIR%\Ryxo.cmd"
>> "%LNK_VBS%" echo s.IconLocation = "%INSTALL_DIR%\ryxo.ico,0"
>> "%LNK_VBS%" echo s.WorkingDirectory = "%INSTALL_DIR%"
>> "%LNK_VBS%" echo s.Save
"%SystemRoot%\System32\wscript.exe" //nologo //e:vbscript "%LNK_VBS%" >nul 2>&1
del /q "%LNK_VBS%" 2>nul
if not exist "%START_MENU%" echo   %C_WARN%The Start menu shortcut could not be made. The app still starts from %INSTALL_DIR%\Ryxo.cmd%C_OFF%
rem The Add or remove entry points at the copy of this Setup that the install put in the install folder: Add or remove
rem programs needs a command that exists on disk, and that copy carries the same stop and the same wallpaper restore.
reg add "%UNINSTALL_KEY%" /v DisplayName /t REG_SZ /d "%APPNAME% %VERSION% (%EDITION%)" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v DisplayVersion /t REG_SZ /d "%VERSION%" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v Publisher /t REG_SZ /d "%PUBLISHER%" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v InstallLocation /t REG_SZ /d "%INSTALL_DIR%" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v DisplayIcon /t REG_SZ /d "%INSTALL_DIR%\ryxo.ico,0" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v NoModify /t REG_DWORD /d 1 /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v NoRepair /t REG_DWORD /d 1 /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v UninstallString /t REG_SZ /d "\"%INSTALL_DIR%\Setup.cmd\" /uninstall" /f >nul 2>&1
echo   %C_DIM%Start menu entry: %APPNAME%. Start with Windows: on (the app's Settings - Startup switch removes it).%C_OFF%
echo   %C_DIM%Added to Add or remove programs as %APPNAME% %VERSION% (%EDITION%).%C_OFF%
exit /b 0

rem ===========================================================================
:status
echo.
echo   %C_BOLD%This folder%C_OFF%
echo   %C_DIM%package   %APPNAME% %EDITION% %VERSION%  (%BUILD%)%C_OFF%
echo   %C_DIM%location  %SRC%%C_OFF%
for %%f in ("lib\ryxo.jar") do if exist "%SRC%%%~f" echo   %C_DIM%application  lib\ryxo.jar, %%~zf bytes%C_OFF%
call :hash_matches "%SRC%lib\ryxo.jar" "%JAR_SHA%"
if errorlevel 3 (echo   %C_WARN%checksum     could not be checked: certutil.exe did not run%C_OFF%) else (if errorlevel 1 (echo   %C_ERR%checksum     does not match the value this Setup was cut with%C_OFF%) else (echo   %C_DIM%checksum     matches the value this Setup was cut with%C_OFF%))
if exist "%SRC%assets" for /f %%n in ('dir /s /b "%SRC%assets" ^| find /c /v ""') do echo   %C_DIM%assets       %%n files%C_OFF%
echo.
echo   %C_BOLD%This machine%C_OFF%
if exist "%INSTALL_DIR%\Ryxo.cmd" (
  echo   %C_OK%Installed%C_OFF% at %INSTALL_DIR%
  set "INSTALLED="
  if exist "%INSTALL_DIR%\installed-edition.txt" set /p INSTALLED=<"%INSTALL_DIR%\installed-edition.txt"
  if defined INSTALLED echo   %C_DIM%edition  %INSTALLED%%C_OFF%
  reg query "%RUN_KEY%" /v "%APPNAME%" >nul 2>&1 && (echo   %C_DIM%start with Windows: on%C_OFF%) || (echo   %C_DIM%start with Windows: off%C_OFF%)
  reg query "%UNINSTALL_KEY%" /v UninstallString >nul 2>&1 && (echo   %C_DIM%listed in Add or remove programs: yes%C_OFF%) || (echo   %C_DIM%listed in Add or remove programs: no%C_OFF%)
) else (
  echo   %C_WARN%Not installed for this user.%C_OFF%
)
echo.
pause
call :banner
goto :menu

rem ===========================================================================
:copy_failed
if exist "%STAGE_DIR%" rd /s /q "%STAGE_DIR%"
echo   %C_ERR%The package could not be copied, or the copy did not match the file this Setup was cut with.%C_OFF%
echo   %C_DIM%Nothing was installed; an existing installation is untouched.%C_OFF%
echo [%DATE% %TIME%] copy failed >> "%LOG%"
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
call :stop_running
rem RYXO may be showing its own desktop background. It is handed back before anything is deleted, so an uninstall
rem never leaves the buyer's desktop wearing a wallpaper with nothing left to change it.
if exist "%APPDATA%\%APPNAME%\wallpaper-backup.txt" (
  "%INSTALL_DIR%\runtime\bin\javaw.exe" -Dfile.encoding=UTF-8 -cp "%INSTALL_DIR%\lib\*" com.dsx.ui.Main --restore-wallpaper
)
reg delete "%RUN_KEY%" /v "%APPNAME%" /f >nul 2>&1
reg delete "%UNINSTALL_KEY%" /f >nul 2>&1
del /q "%USERPROFILE%\Desktop\%APPNAME%.lnk" 2>nul
del /q "%START_MENU%" 2>nul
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
:end
echo.
echo   %C_DIM%Nothing else to do.%C_OFF%
endlocal
exit /b 0

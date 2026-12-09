@echo off
rem ============================================================================
rem  Ryxo - __EDITION__ Edition - Windows x64 Setup
rem  Installs the copy it sits in. Everything it needs is in this folder: it
rem  makes no network connection of any kind, before, during or after the
rem  install, and it downloads nothing.
rem
rem  A person double-clicks this file and gets a menu. A script uses a switch,
rem  and then this file never asks a question and never waits for a key:
rem
rem    Setup.cmd                              the menu
rem    Setup.cmd /install [edition] /quiet     install, no questions
rem    Setup.cmd /uninstall /quiet             remove, no questions
rem    Setup.cmd /check                        report, then exit
rem    Setup.cmd /help                         the switches and the exit codes
rem
rem  Every run prints one line per step, so silence always means something is
rem  wrong rather than "it is thinking". Exit codes: 0 done, 1 bad usage or the
rem  wrong edition, 2 this folder is not a complete package, 3 the jar is not the
rem  file this Setup was cut with, 4 the checksum tool did not run, 5 the copy
rem  failed, 6 the files could not be moved into place, 7 nothing installed to
rem  remove, 8 some files could not be removed.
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
set "RUN_KEY=HKCU\Software\Microsoft\Windows\CurrentVersion\Run"
set "UNINSTALL_KEY=HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\%APPNAME%"
set "START_MENU=%APPDATA%\Microsoft\Windows\Start Menu\Programs\%APPNAME%.lnk"
rem The checksum check writes one small file, and a caller can hand us a blank or missing TEMP.
if not exist "%TEMP%\" set "TEMP=%LOCALAPPDATA%\Temp"
if not exist "%TEMP%\" mkdir "%TEMP%" 2>nul

rem --- colour ---------------------------------------------------------------
for /F %%a in ('echo prompt $E ^| cmd') do set "ESC=%%a"
set "C_OK=%ESC%[92m"
set "C_WARN=%ESC%[93m"
set "C_ERR=%ESC%[91m"
set "C_ACC=%ESC%[96m"
set "C_DIM=%ESC%[90m"
set "C_BOLD=%ESC%[1m"
set "C_OFF=%ESC%[0m"

rem --- the switches ---------------------------------------------------------
set "MODE="
set "WANT="
set "QUIET="
set "INTERACTIVE="
set "UNKNOWN="
:parse
if "%~1"=="" goto :parsed
set "A=%~1"
if /i "%A%"=="/install" goto :arg_install
if /i "%A%"=="install" goto :arg_install
if /i "%A%"=="/uninstall" goto :arg_uninstall
if /i "%A%"=="uninstall" goto :arg_uninstall
if /i "%A%"=="/check" goto :arg_check
if /i "%A%"=="check" goto :arg_check
if /i "%A%"=="/help" goto :arg_help
if /i "%A%"=="--help" goto :arg_help
if /i "%A%"=="-h" goto :arg_help
if /i "%A%"=="/?" goto :arg_help
if /i "%A%"=="/quiet" goto :arg_quiet
if /i "%A%"=="-q" goto :arg_quiet
if /i "%A%"=="/q" goto :arg_quiet
if /i "%A%"=="lite" goto :arg_lite
if /i "%A%"=="max" goto :arg_max
if /i "%A%"=="infinity" goto :arg_infinity
set "UNKNOWN=%~1"
goto :parsed

:arg_install
set "MODE=install"
shift
goto :parse
:arg_uninstall
set "MODE=uninstall"
shift
goto :parse
:arg_check
set "MODE=check"
shift
goto :parse
:arg_quiet
set "QUIET=1"
shift
goto :parse
:arg_lite
set "WANT=lite"
shift
goto :parse
:arg_max
set "WANT=max"
shift
goto :parse
:arg_infinity
set "WANT=infinity"
shift
goto :parse
:arg_help
set "MODE=help"
shift
goto :parse

:parsed
if defined UNKNOWN goto :usage_unknown
if defined MODE goto :dispatch
if defined QUIET goto :usage_no_mode
rem No switch at all: a person double-clicked the file.
set "INTERACTIVE=1"
call :banner
goto :menu

:dispatch
if /i "%MODE%"=="help" goto :usage
if /i "%MODE%"=="install" goto :install
if /i "%MODE%"=="uninstall" goto :uninstall
if /i "%MODE%"=="check" goto :check_only
goto :menu

rem ===========================================================================
:usage
echo.
echo   %C_BOLD%%APPNAME% %EDITION% %VERSION% Setup%C_OFF%
echo.
echo   Setup.cmd                              the menu (double-click this file)
echo   Setup.cmd /install [edition] /quiet     install, no questions asked
echo   Setup.cmd /uninstall /quiet             remove, no questions asked
echo   Setup.cmd /check                        report on this folder and this machine
echo   Setup.cmd /help                         this text
echo.
echo   %C_DIM%[edition] is lite, max or infinity. This package is the %EDITION% edition, so naming another%C_OFF%
echo   %C_DIM%edition is refused rather than installed.%C_OFF%
echo.
echo   %C_DIM%/quiet never asks a question and never waits for a key. Every run still prints one line per step.%C_OFF%
echo.
echo   %C_BOLD%Exit codes%C_OFF%
echo   %C_DIM%0  done        1  bad usage or the wrong edition    2  this folder is not a complete package%C_OFF%
echo   %C_DIM%3  the jar is not the file this Setup was cut with  4  the checksum tool did not run%C_OFF%
echo   %C_DIM%5  the copy failed   6  the files could not be moved into place%C_OFF%
echo   %C_DIM%7  nothing installed to remove   8  some files could not be removed%C_OFF%
echo.
if defined INTERACTIVE goto :end_ok
endlocal
exit /b 0

:usage_unknown
echo.
echo   %C_ERR%Unknown switch: %UNKNOWN%%C_OFF%
goto :usage
:usage_no_mode
echo.
echo   %C_ERR%/quiet needs an action: /install or /uninstall.%C_OFF%
goto :usage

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
if "%CHOICE%"=="3" goto :check_menu
if "%CHOICE%"=="0" goto :end_ok
echo.
echo   %C_ERR%Not one of the options.%C_OFF%
timeout /t 2 >nul
call :banner
goto :menu

rem ===========================================================================
rem The package in this folder: is everything the app needs here, and is the jar
rem the file this Setup was cut with? Prints one line, sets errorlevel.
:check_package
set "MISSING="
for %%f in ("Ryxo.cmd" "lib\ryxo.jar" "runtime\bin\java.exe" "runtime\bin\javaw.exe" "runtime\lib\modules" "bin\launch-hidden.vbs") do if not exist "%SRC%%%~f" set "MISSING=%%~f"
if defined MISSING exit /b 2
exit /b 0

rem :hash_matches <file> <expected sha256>
rem 0 the file is that file. 1 the file is a different file. 3 the check could not be made at all.
rem The three are kept apart because they send a buyer to three different places: a damaged download, a missing
rem Windows tool, and nothing wrong at all.
:hash_matches
if /i "%~2"=="PENDING" exit /b 0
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

rem ===========================================================================
:install
echo.
echo   %C_BOLD%%APPNAME% %EDITION% %VERSION% - install%C_OFF%
echo.
rem The package must be the edition that was asked for. Installing a Max package as Lite would give a buyer an app
rem that is not the one they chose, so it is refused rather than quietly done.
if not defined WANT goto :install_1
if /i "%WANT%"=="%EDITION%" goto :install_1
echo   %C_ERR%step 0/8 failed: this package is the %EDITION% edition and %WANT% was asked for.%C_OFF%
echo   %C_DIM%Download the %WANT% package and run the Setup inside it.%C_OFF%
endlocal
exit /b 1

:install_1
echo   [1/8] checking this folder is a complete package
call :check_package
if not errorlevel 1 goto :install_2
echo   %C_ERR%step 1/8 failed: this folder is not a complete Ryxo package.%C_OFF%
echo   %C_DIM%Missing: %MISSING%%C_OFF%
echo   %C_DIM%Extract the whole zip you downloaded, then run Setup.cmd from inside the folder it made.%C_OFF%
endlocal
exit /b 2

:install_2
echo   [2/8] checking lib\ryxo.jar against the checksum this Setup was cut with
call :hash_matches "%SRC%lib\ryxo.jar" "%JAR_SHA%"
if errorlevel 3 goto :fail_no_tool
if errorlevel 1 goto :fail_mismatch

:install_3
if not exist "%INSTALL_DIR%\Ryxo.cmd" goto :install_4
echo   %C_WARN%      an installation already exists and will be replaced%C_OFF%
if not defined INTERACTIVE goto :install_3b
choice /c YN /m "  Continue"
if errorlevel 2 goto :cancelled
:install_3b
call :stop_running

:install_4
rem A silent minute is what makes a buyer think it has crashed, so xcopy names each file as it copies it and prints its
rem own summary: there is always a line moving. The destination is checked before the copy runs and the exact command
rem line is printed, because a copy that dies on an empty value must show the value it died on.
rem
rem There is no expected-file-count comparison here, on purpose. The previous one counted directories as well as files
rem (609 against 565) and could never pass on any machine. What proves the payload is intact is the jar's checksum
rem before the copy and again after it, which this step does and a count cannot improve on. The count printed at the
rem end is information, not a test.
if not defined STAGE_DIR goto :fail_no_dest
if not defined SRC goto :fail_no_dest
echo   [3/8] copying the package to %STAGE_DIR%
echo   %C_DIM%      this takes a moment; a line appears for every file copied%C_OFF%
if exist "%STAGE_DIR%" rd /s /q "%STAGE_DIR%"
mkdir "%STAGE_DIR%" 2>nul
if not exist "%STAGE_DIR%\" goto :fail_no_dest
echo   %C_DIM%      source      : [%SRC%]%C_OFF%
echo   %C_DIM%      destination : [%STAGE_DIR%]%C_OFF%
echo   %C_DIM%      running     : xcopy "%SRC%*" "%STAGE_DIR%" /E /I /H /Y%C_OFF%
xcopy "%SRC%*" "%STAGE_DIR%" /E /I /H /Y
if errorlevel 1 goto :fail_copy
for %%f in ("lib\ryxo.jar" "runtime\bin\javaw.exe" "Ryxo.cmd") do if not exist "%STAGE_DIR%%%~f" goto :fail_copy
set "COPIED="
for /f %%n in ('dir /s /b /a-d "%STAGE_DIR%" 2^>nul ^| find /c /v ""') do set "COPIED=%%n"
echo   %C_DIM%      files in the copy: [%COPIED%]%C_OFF%

:install_5
echo   [4/8] checking the copy against the same checksum (a few seconds on a 130 MB file)
call :hash_matches "%STAGE_DIR%\lib\ryxo.jar" "%JAR_SHA%"
if errorlevel 3 goto :fail_no_tool
if errorlevel 1 goto :fail_copy

:install_6
if not defined INSTALL_DIR goto :fail_no_dest
echo   [5/8] moving the copy into %INSTALL_DIR%
call :promote "%STAGE_DIR%" "%INSTALL_DIR%"
if errorlevel 1 goto :fail_promote
> "%INSTALL_DIR%\installed-edition.txt" echo %EDITION% %VERSION% %BUILD%

:install_7
echo   [6/8] Start menu entry: %APPNAME%
call :make_shortcut

:install_8
echo   [7/8] registry entries: start with Windows, and Add or remove programs
call :register
echo   [8/8] done
echo.
echo   %C_OK%Installed.%C_OFF% %APPNAME% %EDITION% %VERSION% is in %INSTALL_DIR%
echo   %C_DIM%Start it from the Start menu, or run "%INSTALL_DIR%\Ryxo.cmd"%C_OFF%
echo   %C_DIM%Remove it from Add or remove programs as "%APPNAME% %VERSION% (%EDITION%)".%C_OFF%
if not defined INTERACTIVE goto :end_ok
echo.
choice /c YN /m "  Start it now"
if errorlevel 2 goto :menu
start "" "%INSTALL_DIR%\Ryxo.cmd"
goto :end_ok

rem ---------------------------------------------------------------------------
:fail_no_tool
echo   %C_ERR%step 2/8 failed: the checksum could not be made.%C_OFF%
echo   %C_DIM%This Setup checks the files it carries with certutil.exe, which every supported Windows has in System32,%C_OFF%
echo   %C_DIM%and it did not run here. That is a missing or blocked Windows tool, not a damaged download: there is%C_OFF%
echo   %C_DIM%nothing wrong with the file you have. Check that this exists, then run this Setup again:%C_OFF%
echo   %C_DIM%%SystemRoot%\System32\certutil.exe%C_OFF%
endlocal
exit /b 4

:fail_mismatch
echo   %C_ERR%step 2/8 failed: lib\ryxo.jar in this folder is not the file this Setup was cut with.%C_OFF%
echo   %C_DIM%expected %JAR_SHA%%C_OFF%
echo   %C_DIM%The folder was changed or damaged after download. Extract the zip again and run this Setup from there.%C_OFF%
endlocal
exit /b 3

:fail_no_dest
echo   %C_ERR%step 3/8 failed: a folder name this Setup needs was empty, so nothing was copied.%C_OFF%
echo   %C_DIM%source      : [%SRC%]%C_OFF%
echo   %C_DIM%destination : [%STAGE_DIR%]%C_OFF%
echo   %C_DIM%That is this machine's user profile being unusual rather than a damaged download.%C_OFF%
endlocal
exit /b 5

:fail_copy
if exist "%STAGE_DIR%" rd /s /q "%STAGE_DIR%"
echo   %C_ERR%step 3/8 failed: the copy failed, or a file the app needs is missing from it.%C_OFF%
echo   %C_DIM%source      : [%SRC%]%C_OFF%
echo   %C_DIM%destination : [%STAGE_DIR%]%C_OFF%
echo   %C_DIM%files in the copy: [%COPIED%]%C_OFF%
echo   %C_DIM%Nothing was installed; an existing installation is untouched.%C_OFF%
endlocal
exit /b 5

:fail_promote
if exist "%STAGE_DIR%" rd /s /q "%STAGE_DIR%"
echo   %C_ERR%step 5/8 failed: the files could not be moved into place.%C_OFF%
echo   %C_DIM%The previous installation was put back. Close %APPNAME% if it is running, then try again.%C_OFF%
endlocal
exit /b 6

:cancelled
echo.
echo   %C_DIM%Cancelled. Nothing was changed.%C_OFF%
if not defined INTERACTIVE goto :end_ok
timeout /t 2 >nul
call :banner
goto :menu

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
rem nothing is killed and this returns.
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
  echo   %C_DIM%      stopped the running copy: process %RyxoPid%%C_OFF%
) else (
  echo   %C_DIM%      no running copy to stop%C_OFF%
)
exit /b 0

:make_shortcut
rem Made by Windows' own script host, the same one the app's launcher uses, rather than by PowerShell: a shortcut must
rem not depend on the caller's shell environment any more than the checksum does. No desktop shortcut is made: the
rem buyer's desktop is left alone.
set "LNK_VBS=%TEMP%\ryxo-shortcut.vbs"
> "%LNK_VBS%" echo Set s = CreateObject("WScript.Shell").CreateShortcut("%START_MENU%")
>> "%LNK_VBS%" echo s.TargetPath = "%INSTALL_DIR%\Ryxo.cmd"
>> "%LNK_VBS%" echo s.IconLocation = "%INSTALL_DIR%\ryxo.ico,0"
>> "%LNK_VBS%" echo s.WorkingDirectory = "%INSTALL_DIR%"
>> "%LNK_VBS%" echo s.Save
"%SystemRoot%\System32\wscript.exe" //nologo //e:vbscript "%LNK_VBS%" >nul 2>&1
del /q "%LNK_VBS%" 2>nul
if exist "%START_MENU%" echo   %C_DIM%      %START_MENU%%C_OFF%
if not exist "%START_MENU%" echo   %C_WARN%      the shortcut could not be made; the app still starts from %INSTALL_DIR%\Ryxo.cmd%C_OFF%
exit /b 0

:register
reg add "%RUN_KEY%" /v "%APPNAME%" /t REG_SZ /d "\"%INSTALL_DIR%\Ryxo.cmd\" --tray" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v DisplayName /t REG_SZ /d "%APPNAME% %VERSION% (%EDITION%)" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v DisplayVersion /t REG_SZ /d "%VERSION%" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v Publisher /t REG_SZ /d "%PUBLISHER%" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v InstallLocation /t REG_SZ /d "%INSTALL_DIR%" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v DisplayIcon /t REG_SZ /d "%INSTALL_DIR%\ryxo.ico,0" /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v NoModify /t REG_DWORD /d 1 /f >nul 2>&1
reg add "%UNINSTALL_KEY%" /v NoRepair /t REG_DWORD /d 1 /f >nul 2>&1
rem /quiet, so Add or remove programs never leaves a console waiting for a key.
reg add "%UNINSTALL_KEY%" /v UninstallString /t REG_SZ /d "\"%INSTALL_DIR%\Setup.cmd\" /uninstall /quiet" /f >nul 2>&1
echo   %C_DIM%      start with Windows: on (the app's Settings - Startup switch removes it)%C_OFF%
echo   %C_DIM%      Add or remove programs: %APPNAME% %VERSION% (%EDITION%)%C_OFF%
exit /b 0

rem ===========================================================================
:check_menu
call :check
echo.
pause
call :banner
goto :menu

:check_only
call :check
if errorlevel 1 endlocal & exit /b 2
echo.
echo   %C_DIM%Checked. Nothing was changed.%C_OFF%
endlocal & exit /b %CHECK_RC%

:check
set "CHECK_RC=0"
echo.
echo   %C_BOLD%This folder%C_OFF%
echo   %C_DIM%package      %APPNAME% %EDITION% %VERSION%  (%BUILD%)%C_OFF%
echo   %C_DIM%location     %SRC%%C_OFF%
call :check_package
if not errorlevel 1 goto :check_files
echo   %C_ERR%incomplete   missing %MISSING%%C_OFF%
echo   %C_DIM%             extract the whole zip again and run Setup.cmd from inside it%C_OFF%
goto :check_machine
:check_files
for %%f in ("lib\ryxo.jar") do if exist "%SRC%%%~f" echo   %C_DIM%application  lib\ryxo.jar, %%~zf bytes%C_OFF%
set "CHECK_RC=0"
call :hash_matches "%SRC%lib\ryxo.jar" "%JAR_SHA%"
if errorlevel 3 (set "CHECK_RC=4" & echo   %C_WARN%checksum     could not be checked: certutil.exe did not run%C_OFF%) else (if errorlevel 1 (set "CHECK_RC=3" & echo   %C_ERR%checksum     does not match the value this Setup was cut with%C_OFF%) else (echo   %C_DIM%checksum     matches the value this Setup was cut with%C_OFF%))
if exist "%SRC%assets" for /f %%n in ('dir /s /b "%SRC%assets" ^| find /c /v ""') do echo   %C_DIM%assets       %%n files%C_OFF%
:check_machine
echo.
echo   %C_BOLD%This machine%C_OFF%
if not exist "%INSTALL_DIR%\Ryxo.cmd" goto :check_none
echo   %C_OK%installed%C_OFF% at %INSTALL_DIR%
set "INSTALLED="
if exist "%INSTALL_DIR%\installed-edition.txt" set /p INSTALLED=<"%INSTALL_DIR%\installed-edition.txt"
if defined INSTALLED echo   %C_DIM%edition      %INSTALLED%%C_OFF%
reg query "%RUN_KEY%" /v "%APPNAME%" >nul 2>&1 && (echo   %C_DIM%start with Windows: on%C_OFF%) || (echo   %C_DIM%start with Windows: off%C_OFF%)
reg query "%UNINSTALL_KEY%" /v UninstallString >nul 2>&1 && (echo   %C_DIM%Add or remove programs: yes%C_OFF%) || (echo   %C_DIM%Add or remove programs: no%C_OFF%)
exit /b 0
:check_none
echo   %C_WARN%not installed for this user%C_OFF%
exit /b 0

rem ===========================================================================
:uninstall
echo.
rem Add or remove programs runs the copy of this file that lives in the install folder, and Windows will not let a
rem batch file delete the folder it is being read from. So when that is where this file is running from, a copy goes
rem to %TEMP% and does the removal, which frees the folder. The copy is left in %TEMP% on purpose: it is a few
rem kilobytes and Windows clears %TEMP% itself.
if /i not "%~dp0"=="%INSTALL_DIR%\" goto :uninstall_check
copy /y "%~f0" "%TEMP%\ryxo-uninstall.cmd" >nul 2>&1
if defined QUIET (
  start "" "%TEMP%\ryxo-uninstall.cmd" /uninstall /quiet
) else (
  start "" "%TEMP%\ryxo-uninstall.cmd" /uninstall
)
endlocal
exit /b 0

:uninstall_check
echo   %C_BOLD%%APPNAME% - uninstall%C_OFF%
echo.
echo   [1/4] checking what is installed
if exist "%INSTALL_DIR%\Ryxo.cmd" goto :uninstall_2
echo   %C_WARN%      nothing is installed for this user%C_OFF%
reg delete "%UNINSTALL_KEY%" /f >nul 2>&1
if defined INTERACTIVE goto :uninstall_none_menu
endlocal
exit /b 7
:uninstall_none_menu
timeout /t 3 >nul
call :banner
goto :menu

:uninstall_2
echo   %C_DIM%      %INSTALL_DIR%%C_OFF%
if not defined INTERACTIVE goto :uninstall_2b
choice /c YN /m "  Remove it"
if errorlevel 2 goto :cancelled
:uninstall_2b
echo   [2/4] stopping a running copy, and handing the wallpaper back
call :stop_running
if not exist "%APPDATA%\%APPNAME%\wallpaper-backup.txt" goto :uninstall_3
"%INSTALL_DIR%\runtime\bin\javaw.exe" -Dfile.encoding=UTF-8 -cp "%INSTALL_DIR%\lib\*" com.dsx.ui.Main --restore-wallpaper
:uninstall_3
echo   [3/4] removing the entries and the shortcuts
reg delete "%RUN_KEY%" /v "%APPNAME%" /f >nul 2>&1
reg delete "%UNINSTALL_KEY%" /f >nul 2>&1
del /q "%USERPROFILE%\Desktop\%APPNAME%.lnk" 2>nul
del /q "%START_MENU%" 2>nul
echo   [4/4] removing %INSTALL_DIR%
rd /s /q "%INSTALL_DIR%" 2>nul
if not exist "%INSTALL_DIR%" goto :uninstall_done
echo   %C_ERR%step 4/4 failed: some files could not be removed.%C_OFF%
echo   %C_DIM%Close %APPNAME% and run this again. Everything else was removed.%C_OFF%
if not defined INTERACTIVE goto :fail_end
pause
goto :menu

:uninstall_done
echo.
echo   %C_OK%Removed.%C_OFF% %C_DIM%Your settings in %APPDATA%\%APPNAME% were kept.%C_OFF%
echo   %C_DIM%Delete that folder too if you want a completely clean machine.%C_OFF%
if not defined INTERACTIVE goto :end_ok
echo.
pause
call :banner
goto :menu

:fail_end
endlocal
exit /b 8

rem ===========================================================================
:end_ok
echo.
endlocal
exit /b 0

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
rem  failed, 6 the files could not be moved into place or the uninstaller could
rem  not make its working copy, 7 the checksum returned a result this Setup does
rem  not recognise, 8 some files could not be removed, 9 the build record
rem  is missing or does not name the jar in this folder. An uninstall
rem  that finds nothing to remove exits 0: the end state is the one the buyer
rem  asked for, so it is not a failure.
rem
rem  Every run also writes %TEMP%\ryxo-setup.log: one line per step, with the
rem  values it used, and the path is printed at the end. A console scrolls and a
rem  buyer cannot be asked to reproduce a failure; this file can be read.
rem
rem  How variables are read here, and it matters. Delayed expansion is on. A read
rem  on its own line is expanded when that line runs, which is after whatever came
rem  before it, so %NAME% is right there. A read inside a parenthesised block or a
rem  FOR body is expanded when the whole block is parsed, before the block runs, so
rem  a value the block sets is still empty at that moment: those reads use !NAME!.
rem  Every construct in this file that can read a value it set in the same block
rem  was either moved out of the block or converted to !NAME!; there are none left.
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
rem The local engine this edition carries. Empty in an edition that carries none, so every engine check below
rem is skipped rather than passed by accident.
set "ENGINE_FILE=__ENGINE_FILE__"
set "ENGINE_SHA=__ENGINE_SHA__"
set "ENGINE_BYTES=__ENGINE_BYTES__"
rem The program that runs the model: llama-cli.exe and the DLLs it loads, in ai\engine\bin beside the weights. It is
rem checked file by file from the list further down, because a program that lost one DLL starts, says nothing useful
rem and exits - which looks to a buyer like a broken assistant rather than a damaged download.
set "ENGINE_RUNTIME=__ENGINE_RUNTIME__"
rem Whether this edition carries a signed build record, stamped at cut time: 1 for Max and Infinity, 0 for Lite,
rem which ships none on purpose because its jar has no class that could read one.
set "RECORD_REQUIRED=__RECORD_REQUIRED__"

rem --- where things go ------------------------------------------------------
rem %~dp0 ends with a backslash: the package folder this file is in. It is not quoted, but a caller can hand this file
rem a quoted path through a wrapper, and then the quotes ride along inside it. They are stripped here, once, so no call
rem below has to think about it.
set "SRC=%~dp0"
set "SRC=%SRC:"=%"
rem THE RULE FOR ANY CALL ADDED BELOW: a path that ends in a backslash is passed to a program as "%VAR%." and never as
rem "%VAR%". A quoted path ending in a backslash ends in an escaped quote - every program that parses its arguments the
rem C runtime way reads \" as a literal quote - so the quote lands inside the path and the program refuses it. %SRC% is
rem such a path, which is why the measuring tool is called with "%SRC%."; a call site that appends something to %SRC%
rem is fine, because the backslash is no longer last.
rem This does NOT apply to CALL. `call :label "%SRC%"` goes through cmd's own argument handling, which does not treat \"
rem as an escape and where %~1 strips the quotes, and the two helpers that take it that way - :check_record and
rem :check_runtime - append a filename inside, so a trailing dot there would build ".build-record.json" and look for a
rem different file. Those stay exactly as they are.
rem The path to this file and the command line it was given, saved before anything shifts the argument list. `shift`
rem moves %0 along with %1..%9, so after the switch loop %~f0 is the last switch and %* is what is left of the list.
rem The .19 uninstall printed `copy /y "C:\quiet" ...` and removed nothing for exactly that reason: it read %~f0 after
rem the loop. Nothing below this line reads %0, %~f0 or %* again; they read SELF and ARGS.
set "SELF=%~f0"
set "ARGS=%*"
set "INSTALL_DIR=%LOCALAPPDATA%\%APPNAME%"
set "STAGE_DIR=%LOCALAPPDATA%\%APPNAME%-staging"
set "RUN_KEY=HKCU\Software\Microsoft\Windows\CurrentVersion\Run"
set "UNINSTALL_KEY=HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\%APPNAME%"
set "START_MENU=%APPDATA%\Microsoft\Windows\Start Menu\Programs\%APPNAME%.lnk"
rem The checksum check writes one small file, and a caller can hand us a blank or missing TEMP.
if not exist "%TEMP%\" set "TEMP=%LOCALAPPDATA%\Temp"
if not exist "%TEMP%\" mkdir "%TEMP%" 2>nul
rem The run log. It is written here, after TEMP is known to be usable, and every write to it is allowed to fail:
rem a machine that cannot write to TEMP loses the log and nothing else.

rem --- colour ---------------------------------------------------------------
for /F %%a in ('echo prompt $E ^| cmd') do set "ESC=%%a"
set "C_OK=!ESC![92m"
set "C_WARN=!ESC![93m"
set "C_ERR=!ESC![91m"
set "C_ACC=!ESC![96m"
set "C_DIM=!ESC![90m"
set "C_BOLD=!ESC![1m"
set "C_OFF=%ESC%[0m"

set "LOG=%TEMP%\ryxo-setup.log"

rem --- the installation modes -------------------------------------------------
rem Generated by tools/gen-install-modes.py from app/resources/install-modes.json: the same table the application
rem reads. It is loaded by :load_modes, which an install and the menu call, and which a removal does not - see there.
rem It used to be loaded here, for every invocation, with a guard that refused a folder without it. A removal needs no
rem mode, and the installed Setup re-executes a copy of itself from %TEMP% where no mode table sits beside it, so
rem that guard refused every uninstall with exit 2 and left 898 files on the disk.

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
rem /from-copy is not a switch for people: it marks the working copy the uninstall hands off to, so that the copy cannot
rem mistake itself for the original and hand off again. It is parsed here so that the copy does not read it as an
rem unknown switch and stop with the usage text.
if /i "%A%"=="/from-copy" goto :arg_from_copy
rem /launched is not a switch for people either: it marks the copy in %TEMP% that the installed Setup.cmd re-executes
rem from, so that copy does the removal instead of re-executing itself. Parsed here so it is not read as unknown.
if /i "%A%"=="/launched" goto :arg_launched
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
:arg_from_copy
set "FROM_COPY=1"
shift
goto :parse
:arg_launched
set "LAUNCHED=1"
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
rem A removal is dispatched before anything that an install needs, because a removal needs nothing but the folder it
rem is removing. Everything below this line may depend on the package; :uninstall may not.
if /i "%MODE%"=="uninstall" goto :uninstall
call :load_modes
if not defined MODES_OK (
  echo   %C_ERR%this package is missing install-modes.cmd, so it cannot offer the installation modes.%C_OFF%
  echo   %C_DIM%Extract the whole zip you downloaded, then run Setup.cmd from inside the folder it made.%C_OFF%
  endlocal
  exit /b 2
)
if /i "%MODE%"=="help" goto :usage
rem /install means "install with the defaults", so the default mode is taken from the table the include at the top of
rem this file defines - before this line runs, which is checked in the case that reads the include's position. Without
rem it, /install reached step 3 with nothing chosen and refused to copy anything.
if /i "%MODE%"=="install" call :mode_from %DEFAULT_MODE%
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
echo   %C_BOLD%What gets installed%C_OFF%
echo   %C_DIM%Minimal    the application and its runtime only%C_OFF%
echo   %C_DIM%Complete   everything this package carries. This is what /quiet installs, and what pressing Enter%C_OFF%
echo   %C_DIM%           on the mode question installs%C_OFF%
echo   %C_DIM%Custom     the parts you tick, each shown with its measured size%C_OFF%
echo   %C_DIM%The sizes come from the package's own table, measured on this folder at the moment you ask. Leaving the%C_OFF%
echo   %C_DIM%mode question with 0 installs nothing at all.%C_OFF%
echo.
echo   %C_DIM%/quiet never asks a question and never waits for a key. Every run still prints one line per step.%C_OFF%
echo.
echo   %C_BOLD%Exit codes%C_OFF%
echo   %C_DIM%0  done        1  bad usage or the wrong edition    2  this folder is not a complete package%C_OFF%
echo   %C_DIM%3  the jar is not the file this Setup was cut with  4  the checksum tool did not run%C_OFF%
echo   %C_DIM%5  the copy failed   6  the files could not be moved into place, or no working copy could be made%C_OFF%
echo   %C_DIM%8  some files could not be removed%C_OFF%
echo   %C_DIM%An uninstall that finds nothing to remove exits 0: nothing left is the end state that was asked for.%C_OFF%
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
call :load_modes
if not defined MODES_OK (
  echo   %C_ERR%this package is missing install-modes.cmd, so it cannot offer the installation modes.%C_OFF%
  echo   %C_DIM%Extract the whole zip you downloaded, then run Setup.cmd from inside the folder it made.%C_OFF%
  endlocal
  exit /b 2
)
echo   %C_BOLD%Choose an option%C_OFF%
echo.
echo     %C_ACC%1%C_OFF%  Install %APPNAME% %EDITION%   %C_DIM%(%INSTALL_DIR%)%C_OFF%
echo     %C_ACC%2%C_OFF%  Uninstall %APPNAME%
echo     %C_ACC%3%C_OFF%  Check what this folder carries and what is installed
echo     %C_ACC%0%C_OFF%  Exit
echo.
set "CHOICE="
set /p "CHOICE=  Selection: "
if "%CHOICE%"=="1" goto :choose_mode
if "%CHOICE%"=="2" goto :uninstall
if "%CHOICE%"=="3" goto :check_menu
if "%CHOICE%"=="0" goto :end_ok
echo.
echo   %C_ERR%Not one of the options.%C_OFF%
timeout /t 2 >nul
call :banner
goto :menu

rem ===========================================================================
rem What to install. The sizes are not typed here: they are measured on this folder, now, by the application's own
rem code reading the table this Setup was cut with. A number written into a batch file goes stale in silence.
:mode_size
rem %1 and %2 are the line's first two words, %3 and %4 its human size and its unit. Called once per line of the
rem measuring tool's output, so the values are set here, at the top level of a subroutine, and never inside a block.
if /i "%~1 %~2"=="mode minimal" (
  set "SIZE_MINIMAL=%~3 %~4"
  set /a MATCH_MINIMAL+=1
)
if /i "%~1 %~2"=="mode complete" (
  set "SIZE_COMPLETE=%~3 %~4"
  set /a MATCH_COMPLETE+=1
)
exit /b 0

:choose_mode
if defined QUIET goto :mode_quiet
set "MODES_OUT=%TEMP%\ryxo-modes.txt"
set "MODES_ERR=%TEMP%\ryxo-modes-err.txt"
del /q "%MODES_OUT%" "%MODES_ERR%" >nul 2>&1
call :log "      mode sizes: the package folder is [%SRC%]"
rem The folder is passed as "%SRC%." and not as "%SRC%". %SRC% ends with a backslash, and a quoted path that ends with a
rem backslash ends with an escaped quote: java reads "D:\dir\" as D:\dir" and refuses it with InvalidPathException.
rem That is what happened on 117 - the tool exited 1 with an illegal character at the last index, the redirect file was
rem empty, and the menu had nothing to print. The dot after the backslash closes the path on a character that cannot
rem escape anything, and Path.of("D:\dir\.") is the same folder.
"%SRC%runtime\bin\java.exe" -cp "%SRC%lib\ryxo.jar" com.dsx.pkg.InstallModesTool "%SRC%." > "%MODES_OUT%" 2> "%MODES_ERR%"
set "MODES_RC=%ERRORLEVEL%"
rem The exit code goes into the install log, and so does the first line the tool said on its way out - whenever it said
rem anything, not only when it failed. This call's stderr used to go to nul, so a tool that died while measuring the
rem folder left three "unknown"s on the screen and nothing anywhere else, and a run could not say why. It matters just
rem as much when the tool succeeds: a run that could not measure a locked file still prints its sizes, and the warning
rem that says so is the only record that the numbers are short. Two lines when something was skipped, one when nothing
rem was, and never a silent drop.
call :log "      mode sizes: the measuring tool exited [%MODES_RC%]"
if exist "%MODES_ERR%" (
  set "MODES_FIRST="
  for /f "usebackq delims=" %%L in ("%MODES_ERR%") do if not defined MODES_FIRST set "MODES_FIRST=%%L"
  if defined MODES_FIRST call :log "      mode sizes: the tool said [!MODES_FIRST!]"
)
rem Three facts about the file this menu reads, in the log, because the question they answer - did the redirect land,
rem and did the pattern match - is one nobody can answer from a screenshot of a menu with no sizes on it. A file of
rem zero bytes means findstr was never the problem; a non-empty file with no match means the pattern or the shape is.
set "MODES_BYTES=absent"
for %%F in ("%MODES_OUT%") do if exist "%%~fF" set "MODES_BYTES=%%~zF"
call :log "      mode sizes: [%MODES_OUT%] is [%MODES_BYTES%] bytes"
set "SIZE_MINIMAL="
set "SIZE_COMPLETE="
set "MATCH_MINIMAL=0"
set "MATCH_COMPLETE=0"
rem The file is read line by line and each line is identified by its first two words, not by a findstr pattern. Two
rem reasons, both learned the hard way. findstr with a space in the pattern and no /c: searches for EITHER word, so
rem "mode minimal" matched every mode line and the last one read won - Minimal would have carried Complete's number.
rem And a for /f over a command string sets its variable inside the loop body; here the value is handed to a
rem subroutine instead, so nothing the menu prints is a variable set inside a block.
for /f "usebackq tokens=1,2,6,7" %%A in ("%MODES_OUT%") do call :mode_size "%%A" "%%B" "%%C" "%%D"
call :log "      mode sizes: matched [%MATCH_MINIMAL%] minimal line(s) and [%MATCH_COMPLETE%] complete line(s)"
if not defined SIZE_MINIMAL if not defined SIZE_COMPLETE (
  set "MODES_LINE1="
  for /f "usebackq delims=" %%L in ("%MODES_OUT%") do if not defined MODES_LINE1 set "MODES_LINE1=%%L"
  if defined MODES_LINE1 call :log "      mode sizes: the first line of the file is [!MODES_LINE1!]"
)
rem The sixth and seventh fields of that line are "human=<number>" and "MB", so the label comes off here: what the
rem menu prints is a number and a unit and nothing else. No size is written in this file, not even in a comment - the
rem suite refuses a typed size anywhere in it, and it is right to.
rem The field is "human=<number> MB" and the menu must show the number and the unit. Stripping the word alone leaves
rem the equals sign in front of it - cmd will not remove "human=" in one substitution, because the first equals sign is
rem the separator - so it goes in two steps: everything up to and including "human", then the equals sign left at the
rem front.
if defined SIZE_MINIMAL set "SIZE_MINIMAL=%SIZE_MINIMAL:*human=%"
if defined SIZE_COMPLETE set "SIZE_COMPLETE=%SIZE_COMPLETE:*human=%"
if defined SIZE_MINIMAL set "SIZE_MINIMAL=%SIZE_MINIMAL:~1%"
if defined SIZE_COMPLETE set "SIZE_COMPLETE=%SIZE_COMPLETE:~1%"
rem A size that could not be measured prints no parenthetical at all - not the word unknown, and not a range made of
rem two unknowns. A person choosing between these modes is helped by a size and confused by a word; the log carries
rem the failure. The padding each line used to carry is inside the parenthetical, so an unmeasured line ends where its
rem description ends and no gap is left behind.
rem Custom carries no size on purpose. The tool reports custom at the complete total because every part starts
rem selected, so a range from minimal to complete would be this file's arithmetic rather than a measurement, and it
rem would put a figure in front of a person that is not their figure. Custom has no size until they choose, and each
rem part shows its own size inside it. Two real numbers on this screen, not three with one invented.
rem A size that could not be read prints "size unknown" rather than nothing. A missing field is invisible; a field
rem that says it does not know is a bug report a person can read back to us.
set "PAREN_MINIMAL=        (size unknown)"
set "PAREN_COMPLETE=             (size unknown)"
if defined SIZE_MINIMAL set "PAREN_MINIMAL=        (%SIZE_MINIMAL%)"
if defined SIZE_COMPLETE set "PAREN_COMPLETE=             (%SIZE_COMPLETE%)"
rem What the two echo lines will print, in the log, so a run proves the menu's text before a screenshot has to.
call :log "      mode sizes: the menu will show [%PAREN_MINIMAL%] and [%PAREN_COMPLETE%]"
echo.
echo   %C_BOLD%What should this install?%C_OFF%
echo.
echo     %C_ACC%1%C_OFF%  Minimal   the application and its runtime only%C_DIM%%PAREN_MINIMAL%%C_OFF%
echo     %C_ACC%2%C_OFF%  Complete  everything this package carries%C_DIM%%PAREN_COMPLETE%%C_OFF%  %C_OK%[default]%C_OFF%
echo     %C_ACC%3%C_OFF%  Custom    choose the parts, each with its size
echo     %C_ACC%0%C_OFF%  Back, and install nothing
echo.
echo   %C_DIM%Press Enter for Complete. A quiet install (/quiet) takes Complete and asks nothing.%C_OFF%
echo.
set "MODECHOICE="
set /p "MODECHOICE=  Install: "
if "%MODECHOICE%"=="0" goto :mode_none
if "%MODECHOICE%"=="1" goto :mode_minimal
if "%MODECHOICE%"=="3" goto :mode_custom
if "%MODECHOICE%"=="" goto :mode_complete
if "%MODECHOICE%"=="2" goto :mode_complete
echo   %C_ERR%not one of the options, so nothing is installed.%C_OFF%
timeout /t 2 >nul
goto :mode_none

:mode_none
rem Nothing has been copied at this point and nothing will be: the copy step refuses to run without a mode.
echo   %C_DIM%Nothing was installed.%C_OFF%
call :log "no mode chosen; nothing installed"
call :banner
goto :menu

:mode_quiet
rem A scripted install never sees a question. The mode comes from the table, which names it once.
call :mode_from %QUIET_MODE%
call :log "quiet install: mode [%QUIET_MODE%] carries [%MODE_GROUPS%]"
goto :install

:mode_minimal
call :mode_from minimal
goto :mode_chosen

:mode_complete
call :mode_from complete
goto :mode_chosen

:mode_custom
rem The application is always carried; every other group is a question with its measured size beside it.
call :mode_from minimal
set "MODE_NAME=Custom"
echo.
echo   %C_BOLD%Which parts?%C_OFF%  %C_DIM%y to include, n to leave out.%C_OFF%
for %%G in (renders wallpapers video-wallpapers cursors sounds skins engine) do call :ask_group %%G
goto :mode_chosen

:mode_from
rem %1 is a mode id from the table. Its group list and its name are read from the include rather than typed here, and
rem read through `set` so this file never has to build a variable name out of another one.
set "MID=%~1"
set "MODE_GROUPS="
set "MODE_NAME="
for /f "tokens=1,* delims==" %%A in ('set MODE_!MID!_ 2^>nul') do (
  if /i "%%A"=="MODE_!MID!_GROUPS" set "MODE_GROUPS=%%B"
  if /i "%%A"=="MODE_!MID!_LABEL" set "MODE_NAME=%%B"
)
if not defined MODE_GROUPS echo   %C_ERR%the mode table has no mode called %MID%.%C_OFF%
exit /b 0

:ask_group
set "GID=%~1"
set "GVAR=%GID:-=_%"
set "GPATH="
set "GLABEL="
for /f "tokens=1,* delims==" %%A in ('set GROUP_!GVAR!_ 2^>nul') do (
  if /i "%%A"=="GROUP_!GVAR!_PATH" set "GPATH=%%B"
  if /i "%%A"=="GROUP_!GVAR!_LABEL" set "GLABEL=%%B"
)
set "GSIZE="
for /f "tokens=4,5" %%A in ('findstr /b "group %GID% " "%MODES_OUT%" 2^>nul') do set "GSIZE=%%A %%B"
if defined GSIZE set "GSIZE=%GSIZE:human=%"
set "GPAREN="
if defined GSIZE set "GPAREN= (%GSIZE%)"
set "GANS="
set /p "GANS=  %GLABEL%%C_DIM%%GPAREN%%C_OFF%  [y/N]: "
if /i "%GANS%"=="y" set "MODE_GROUPS=%MODE_GROUPS%,%GID%"
exit /b 0

:mode_chosen
echo.
echo   %C_BOLD%%MODE_NAME%%C_OFF% %C_DIM%- carrying %MODE_GROUPS%%C_OFF%
call :log "mode chosen: [%MODE_NAME%] carrying [%MODE_GROUPS%]"
goto :install

rem ===========================================================================
rem The package in this folder: is everything the app needs here, and is the jar
rem the file this Setup was cut with? Prints one line, sets errorlevel.
:check_package
set "MISSING="
for %%f in ("Ryxo.cmd" "lib\ryxo.jar" "runtime\bin\java.exe" "runtime\bin\javaw.exe" "runtime\lib\modules" "bin\launch-hidden.vbs") do if not exist "!SRC!%%~f" set "MISSING=%%~f"
if defined MISSING exit /b 2
exit /b 0

rem :check_record <root>
rem The build record the app presents at the handshake, checked for completeness rather than for trust: it has to
rem name the jar that is in this folder, and in an edition that carries one it has to be there at all. A record
rem naming a different jar is a package put together from two different builds, and the app would present an identity
rem that contradicts the files beside it. 0 fine, 1 missing when required or naming another jar. It compares against
rem FILE_SHA, the hash of the jar on the disk, which :hash_matches reads out of certutil.
rem ===========================================================================
rem What build this folder is, read out of the package's own signed record so a person can see it without trusting a
rem website and without unpacking the jar. The record is written at cut time by tools/make-build-record.sh and carries
rem the full source commit, the edition, the version and the jar's hash; this prints it, it does not judge it.
rem The record is printed from build-record.txt, which the cut writes from the same values it signs into
rem build-record.json. This block used to parse the JSON in batch: it shipped once reading one line of a multi-line
rem file and printing nothing, and once searching a field with a substitution inside the wrong expansion and printing
rem nothing again, while the record was there and sound both times. Batch string surgery on JSON is the defect, so the
rem parser is gone: the cut writes the lines a person should read, and this prints them.
:print_record
if not exist "%~1build-record.txt" goto :print_record_none
type "%~1build-record.txt"
goto :print_record_done
:print_record_none
echo   %C_WARN%build record  this package carries none, so the build it came from is not named in it%C_OFF%
:print_record_done
exit /b 0

:check_record
set "REC_RC=0"
if not exist "%~1build-record.json" goto :check_record_absent
set "REC_LINE="
for /f "usebackq delims=" %%a in ("%~1build-record.json") do set "REC_LINE=%%a"
if not defined REC_LINE goto :check_record_bad
set "REC_TAIL=!REC_LINE:*jar_sha256=!"
if "!REC_TAIL!"=="!REC_LINE!" goto :check_record_bad
rem after the marker comes the colon and the opening quote, three characters, then the 64 hex digits
set "REC_TAIL=!REC_TAIL:~3!"
set "REC_SHA=!REC_TAIL:~0,64!"
rem The comparison is against the hash of the jar that is in this folder, read out of certutil a moment ago, not
rem against the value this Setup was cut with. The mismatch check owns "is this the jar we cut"; this one owns "does
rem the record name the jar that is here". Comparing the record with JAR_SHA answered neither question: a record
rem naming the file on disk was refused because it was not JAR_SHA, and a record naming JAR_SHA was accepted without
rem anything looking at the jar on the disk at all.
if not defined FILE_SHA set "FILE_SHA=%JAR_SHA%"
if /i not "!REC_SHA!"=="%FILE_SHA%" goto :check_record_bad
goto :check_record_done
:check_record_absent
if "%RECORD_REQUIRED%"=="1" set "REC_RC=1"
goto :check_record_done
:check_record_bad
set "REC_RC=1"
:check_record_done
exit /b %REC_RC%

rem :clean_stage
rem Removes the partial copy step 3 made and sets STAGE_NOTE to what happened to it, so every refusal from step 3 on
rem can say it in one line. Before this, three of those refusals deleted the folder without saying so and three left
rem it in place without saying so, and the runner could not tell which had happened from the outside: it found
rem Ryxo-staging created by a refused install and had no way to know whether it was still there.
:clean_stage
set "STAGE_NOTE="
if not defined STAGE_DIR exit /b 0
if not exist "%STAGE_DIR%\" exit /b 0
rd /s /q "%STAGE_DIR%" >nul 2>&1
set "STAGE_NOTE=the partial copy in [%STAGE_DIR%] was removed"
if exist "%STAGE_DIR%\" set "STAGE_NOTE=the partial copy is still at [%STAGE_DIR%] and can be deleted by hand"
exit /b 0

rem :engine_matches <file>
rem 0 the engine is the file this Setup was cut with, at the recorded size. 1 it is not. 3 it could not be checked.
rem The size is compared before the hash: a truncated copy of a 522 MB file is the failure this is here to catch,
rem and certutil would take minutes to say the same thing.
:engine_matches
if not exist "%~1" exit /b 1
for %%f in ("%~1") do if not "%%~zf"=="%ENGINE_BYTES%" exit /b 1
call :hash_matches "%~1" "%ENGINE_SHA%"
exit /b %ERRORLEVEL%

rem :check_runtime <root>
rem Checks every file of the runtime program against the size and hash this Setup was cut with. %1 is the folder the
rem files sit under: the package first, then the staged copy after it is made. Sets RT_RC, kept apart the same way as
rem the jar: 0 all present and unchanged, 1 a file missing or different, 3 a file could not be checked.
rem The list below is written out one file at a time by the build, from what was actually copied, and the first
rem failure stops the rest: the buyer needs the first thing that is wrong, not everything after it.
:check_runtime
if not defined ENGINE_RUNTIME exit /b 0
set "RT_ROOT=%~1"
set "RT_RC=0"
rem The file being checked. The manifest below sets it before it tests each file, and every test is followed by a jump
rem out, so when a check fails this still names the file that failed: before this, a damaged llama.dll was reported as
rem "the engine this edition carries is not the file this Setup was cut with", and the engine is the model, not the
rem program that runs it.
set "RT_CUR="
rem __ENGINE_RUNTIME_MANIFEST__
:check_runtime_done
exit /b %RT_RC%



rem :hash_matches <file> <expected sha256>
rem 0 the file is that file. 1 the file is a different file. 3 the check could not be made at all.
rem The three are kept apart because they send a buyer to three different places: a damaged download, a missing
rem Windows tool, and nothing wrong at all.
:hash_matches
rem %1 the file, %2 the checksum it has to have. 0 it does, 1 it does not, 3 it could not be checked.
rem
rem The value read out of certutil is kept in FILE_SHA when it matches, because that is the hash of the file that is
rem actually on this disk. :check_record compares the build record against FILE_SHA rather than against the value this
rem Setup was cut with, so the record check is about the file that is here and the mismatch check is about whether
rem that file is the one this Setup was cut with. Neither one stands in for the other any more.
if /i not "%~2"=="PENDING" goto :hash_matches_run
set "FILE_SHA=PENDING"
exit /b 0
:hash_matches_run
if not exist "%SystemRoot%\System32\certutil.exe" exit /b 3
certutil -hashfile "%~1" SHA256 >"%TEMP%\ryxo-hash.txt" 2>&1
if errorlevel 1 exit /b 3
rem The hash is on the line under the file name. Some images print it as one run of hex digits and some print it in
rem groups of two, so the spaces come out before the comparison. The value is read out either way: the earlier
rem version searched certutil's output for the expected string and stopped there, so nothing in this file ever knew
rem the hash of the file that was on the disk.
set "GOT="
for /f "usebackq skip=1 tokens=* delims=" %%h in ("%TEMP%\ryxo-hash.txt") do if not defined GOT set "GOT=%%h"
set "GOT=%GOT: =%"
del /q "%TEMP%\ryxo-hash.txt" 2>nul
if not defined GOT exit /b 3
if /i not "%GOT%"=="%~2" exit /b 1
set "FILE_SHA=%GOT%"
exit /b 0

rem ---------------------------------------------------------------------------
rem The run log. :log_start empties it, :log appends one line, :say_log prints
rem where it is. Nothing in here can fail a run: every write is allowed to fail.
:log_start
if not defined LOG exit /b 0
2>nul >"%LOG%" echo(
exit /b 0

:log
if not defined LOG exit /b 0
2>nul >>"%LOG%" echo(%*
exit /b 0

:say_log
if not defined LOG exit /b 0
echo   %C_DIM%the log of this run: %LOG%%C_OFF%
exit /b 0

rem ===========================================================================
:install
call :load_modes
if not defined MODES_OK (
  echo   %C_ERR%this package is missing install-modes.cmd, so it cannot offer the installation modes.%C_OFF%
  echo   %C_DIM%Extract the whole zip you downloaded, then run Setup.cmd from inside the folder it made.%C_OFF%
  endlocal
  exit /b 2
)
call :log_start
call :log "Ryxo Setup - %EDITION% Edition %VERSION% (%BUILD%)"
call :log "started %DATE% %TIME%"
call :log "  package     : [%SRC%]"
call :log "  install dir : [%INSTALL_DIR%]"
call :log "  staging dir : [%STAGE_DIR%]"
call :log "  temp        : [%TEMP%]"
call :log "  switches    : [%ARGS%]"
echo.
echo   %C_BOLD%%APPNAME% %EDITION% %VERSION% - install%C_OFF%
echo.
rem The package must be the edition that was asked for. Installing a Max package as Lite would give a buyer an app
rem that is not the one they chose, so it is refused rather than quietly done.
if not defined WANT goto :install_1
if /i "%WANT%"=="%EDITION%" goto :install_1
echo   %C_ERR%step 0/8 failed: this package is the %EDITION% edition and %WANT% was asked for.%C_OFF%
echo   %C_DIM%Download the %WANT% package and run the Setup inside it.%C_OFF%
call :log "FAILED step 0/8: this package is [%EDITION%] and [%WANT%] was asked for"
call :say_log
endlocal
exit /b 1

:install_1
echo   [1/8] checking this folder is a complete package
call :log "[1/8] checking this folder is a complete package, in [%SRC%]"
call :check_package
if not errorlevel 1 goto :install_2
echo   %C_ERR%step 1/8 failed: this folder is not a complete Ryxo package.%C_OFF%
echo   %C_DIM%Missing: %MISSING%%C_OFF%
echo   %C_DIM%Extract the whole zip you downloaded, then run Setup.cmd from inside the folder it made.%C_OFF%
call :log "FAILED step 1/8: [%MISSING%] is missing from [%SRC%]"
call :say_log
endlocal
exit /b 2

:install_2
echo   [2/8] checking lib\ryxo.jar against the checksum this Setup was cut with
call :log "[2/8] checking [%SRC%lib\ryxo.jar] against [%JAR_SHA%]"
call :hash_matches "%SRC%lib\ryxo.jar" "%JAR_SHA%"
set "HASH_RC=%ERRORLEVEL%"
call :log "      result: [%HASH_RC%] (0 match, 1 different file, 3 could not be checked)"
if "%HASH_RC%"=="3" goto :fail_no_tool
if "%HASH_RC%"=="1" goto :fail_mismatch
rem A result that is none of the three is not a pass either, and it is not the missing-tool failure either: it gets
rem its own label and says what it got, so a person reading the line is told what happened rather than a story about
rem certutil that may not be true.
if not "%HASH_RC%"=="0" goto :fail_hash_unknown
goto :hash_matched

rem The one path that continues into the install. It is a label of its own, reached only by the goto above, so every
rem failure is somewhere else in the file and nothing can be reached by falling through a conditional. This block used
rem to sit between the branches and a failure label, which refused a jar that matched and let a jar that did not match
rem walk on as if it were fine.
:hash_matched
call :log "      the jar in this folder is the one this Setup was cut with"
call :check_record "%SRC%"
set "REC_RC=%ERRORLEVEL%"
call :log "[2/8] build record under [%SRC%], required [%RECORD_REQUIRED%], result [%REC_RC%]"
if "%REC_RC%"=="1" goto :fail_record
echo   %C_DIM%      the build record in this folder names the jar it ships%C_OFF%

if not defined ENGINE_FILE goto :install_3
echo   %C_DIM%      checking the engine it carries, %ENGINE_FILE%, against the checksum this Setup was cut with%C_OFF%
call :engine_matches "%SRC%%ENGINE_FILE%"
set "ENGINE_RC=%ERRORLEVEL%"
call :log "[2/8] engine [%SRC%%ENGINE_FILE%] against [%ENGINE_SHA%], result [%ENGINE_RC%]"
if "%ENGINE_RC%"=="3" goto :fail_no_tool
if "%ENGINE_RC%"=="1" goto :fail_engine
rem The runtime program is checked the same way, file by file, before and after the copy. The three steps are written
rem out one per line rather than in a bracketed block: inside a block cmd expands %RT_RC% when it parses the block,
rem which is before the check has run, and the failure would then be read as an empty string and ignored.
if not defined ENGINE_RUNTIME goto :install_2_runtime_done
echo   %C_DIM%      checking the program that runs it, file by file, against the checksums this Setup was cut with%C_OFF%
call :check_runtime "%SRC%"
call :log "[2/8] runtime program under [%SRC%], result [%RT_RC%]"
if "%RT_RC%"=="3" goto :fail_no_tool
if "%RT_RC%"=="1" goto :fail_engine_program
:install_2_runtime_done

:install_3
if not exist "%INSTALL_DIR%\Ryxo.cmd" goto :install_4
echo   %C_WARN%      an installation already exists and will be replaced%C_OFF%
call :log "      an installation already exists at [%INSTALL_DIR%] and will be replaced"
if not defined INTERACTIVE goto :install_3b
choice /c YN /m "  Continue"
if errorlevel 2 goto :cancelled
:install_3b
call :stop_running

:install_4
rem The copy is judged by xcopy's own exit code, which is what an exit code is for: 0 is success and anything else is
rem named on the failure line. Nothing here counts files, lists a directory or reads a value it set a moment ago.
rem
rem That is a deliberate subtraction, not a simplification. Three versions of this step counted what the copy had done
rem and three of them were wrong: one counted folders as files (609 against the real 565), and one printed an empty
rem count after a copy that had worked. A count cannot prove anything the checksum does not prove better, so step 4
rem hashes the jar that actually landed in the staging folder against the value this Setup was cut with. If the payload
rem is intact, that check passes; if a file is missing or damaged, it fails, and it fails on evidence rather than on
rem arithmetic. A silent minute is still covered: xcopy names each file as it copies it.
if not defined STAGE_DIR goto :fail_no_dest
if not defined SRC goto :fail_no_dest
rem A copy without a mode is a copy nobody asked for. Every route into this step sets MODE_GROUPS first: the menu, the
rem quiet path, the custom list, and /install through the default taken at the dispatch. An empty one here means the
rem step was reached by a route that does not exist, and it refuses rather than copying something nobody asked for.
if not defined MODE_GROUPS goto :fail_no_mode
echo   [3/8] copying the package to %STAGE_DIR%
echo   %C_DIM%      mode        : %MODE_NAME% (%MODE_GROUPS%)%C_OFF%
echo   %C_DIM%      this takes a moment; a line appears for every file copied%C_OFF%
call :log "[3/8] copying the package"
call :log "      source      : [%SRC%]"
call :log "      destination : [%STAGE_DIR%]"
call :log "      command     : xcopy, source wildcard to destination, /E /I /H /Y"
if exist "%STAGE_DIR%" rd /s /q "%STAGE_DIR%"
mkdir "%STAGE_DIR%" 2>nul
if not exist "%STAGE_DIR%\" goto :fail_no_dest
echo   %C_DIM%      source      : [%SRC%]%C_OFF%
echo   %C_DIM%      destination : [%STAGE_DIR%]%C_OFF%
echo   %C_DIM%      running     : xcopy "%SRC%*" "%STAGE_DIR%" /E /I /H /Y%C_OFF%
xcopy "%SRC%*" "%STAGE_DIR%" /E /I /H /Y
set "XCOPY_RC=%ERRORLEVEL%"
call :log "      xcopy exit code: [%XCOPY_RC%]"
if not "%XCOPY_RC%"=="0" goto :fail_copy
rem The mode decides what stays, and it decides it after the copy, by removing the folders this mode does not carry.
rem It used to decide it during the copy through an exclude file in %TEMP%, and on a real Windows run xcopy could not
rem read that file at all: "Can't read file ... ryxo-exclude.txt", 0 File(s) copied, exit 5. A file written by one
rem process and read by another, in a folder neither of them owns, is a dependency this step does not need. The copy
rem is local and the source is already on the disk, so copying everything and removing what was not asked for costs
rem nothing and can be seen afterwards in the staging folder.
call :prune_groups
rem Control has to leave here. The prune is a subroutine whose body sits a few lines below, so without this goto a
rem successful copy returned from the call, fell into :prune_groups, ran the loop a second time and then hit
rem `exit /b 0` - the batch file ended after step 3 with the package in staging, nothing installed, and success on the
rem screen. That is worse than a failed copy, because it reports green.
goto :install_5

rem ===========================================================================
rem The groups this mode does not carry, removed from the staging copy one at a time. Each folder comes from the table
rem the package was cut with, and a group with no folder of its own removes nothing rather than removing the root.
:load_modes
rem The mode table is what an install chooses from and what the menu offers. A removal chooses nothing, so it does not
rem come through here, and the copy of this script that the installed one re-executes from %TEMP% can remove the
rem program without a mode table beside it.
set "MODES_OK="
if not exist "%~dp0install-modes.cmd" goto :load_modes_done
call "%~dp0install-modes.cmd"
set "MODES_OK=1"
:load_modes_done
exit /b 0

:prune_groups
set "CHOSEN=,!MODE_GROUPS!,"
set "PRUNED="
for %%G in (renders wallpapers video-wallpapers cursors sounds skins engine) do call :prune_one "%%G"
call :log "      left out    : [%PRUNED%]"
exit /b 0

:prune_one
set "PGID=%~1"
rem Chosen? Then removing ,group, from the list leaves it different, and this group stays. Not chosen leaves it
rem identical, and only then is the folder removed. The comparison was the other way round in the cut that shipped:
rem a Complete install announced that it was leaving out renders, wallpapers, cursors, sounds and skins - the exact
rem groups Complete carries - and would have installed 203 files of 897 and reported success.
if not "!CHOSEN:,%PGID%,=!"=="!CHOSEN!" goto :prune_done
set "PGVAR=!PGID:-=_!"
set "PPATH="
for /f "tokens=1,* delims==" %%P in ('set GROUP_!PGVAR!_PATH 2^>nul') do set "PPATH=%%Q"
if not defined PPATH echo   %C_WARN%      %PGID% is not carried and no folder is known for it, so nothing was removed%C_OFF%
if not defined PPATH goto :prune_done
if not exist "%STAGE_DIR%\%PPATH%\" goto :prune_done
echo   %C_DIM%      leaving out %PGID%: %PPATH%%C_OFF%
rd /s /q "%STAGE_DIR%\%PPATH%" 2>nul
if exist "%STAGE_DIR%\%PPATH%\" echo   %C_ERR%      %PPATH% could not be removed, so this install carries more than the mode asked for%C_OFF%
if exist "%STAGE_DIR%\%PPATH%\" set "PRUNED=!PRUNED! %PGID%-failed"
if not exist "%STAGE_DIR%\%PPATH%\" set "PRUNED=!PRUNED! %PGID%"
:prune_done
exit /b 0

:fail_no_mode
call :clean_stage
echo   %C_ERR%step 3/8 failed: no installation mode was chosen, so nothing was copied.%C_OFF%
echo   %C_DIM%Choose Minimal, Complete or Custom on the question the menu asks. Nothing was installed, and an%C_OFF%
echo   %C_DIM%existing installation is untouched.%C_OFF%
if defined STAGE_NOTE echo   %C_DIM%%STAGE_NOTE%%C_OFF%
if defined STAGE_NOTE call :log "      %STAGE_NOTE%"
call :log "FAILED step 3/8: MODE_GROUPS was empty"
call :say_log
endlocal
exit /b 1

:install_5
echo   [4/8] checking the copy against the same checksum (a few seconds on a 130 MB file)
call :log "[4/8] checking the jar that landed in [%STAGE_DIR%] against [%JAR_SHA%]"
call :hash_matches "%STAGE_DIR%\lib\ryxo.jar" "%JAR_SHA%"
set "HASH_RC=%ERRORLEVEL%"
call :log "      result: [%HASH_RC%] (0 match, 1 different file, 3 could not be checked)"
if "%HASH_RC%"=="3" goto :fail_no_tool_4
if "%HASH_RC%"=="1" goto :fail_staged
call :log "      the copy carries the jar this Setup was cut with"

if not defined ENGINE_FILE goto :install_6
call :engine_matches "%STAGE_DIR%\%ENGINE_FILE%"
set "ENGINE_RC=%ERRORLEVEL%"
call :log "[4/8] engine in [%STAGE_DIR%] result [%ENGINE_RC%]"
if "%ENGINE_RC%"=="3" goto :fail_no_tool_4
if "%ENGINE_RC%"=="1" goto :fail_engine_staged
if not defined ENGINE_RUNTIME goto :install_5_runtime_done
call :check_runtime "%STAGE_DIR%"
call :log "[4/8] runtime program in [%STAGE_DIR%], result [%RT_RC%]"
if "%RT_RC%"=="3" goto :fail_no_tool_4
if "%RT_RC%"=="1" goto :fail_engine_program_staged
:install_5_runtime_done

:install_6
if not defined INSTALL_DIR goto :fail_no_dest
echo   [5/8] moving the copy into %INSTALL_DIR%
call :log "[5/8] moving [%STAGE_DIR%] into [%INSTALL_DIR%]"
call :promote "%STAGE_DIR%" "%INSTALL_DIR%"
if errorlevel 1 goto :fail_promote
> "%INSTALL_DIR%\installed-edition.txt" echo %EDITION% %VERSION% %BUILD%

:install_7
echo   [6/8] Start menu entry: %APPNAME%
call :log "[6/8] Start menu entry: [%START_MENU%]"
call :make_shortcut

:install_8
echo   [7/8] registry entries: start with Windows, and Add or remove programs
call :log "[7/8] registry entries in [%RUN_KEY%] and [%UNINSTALL_KEY%]"
call :register
echo   [8/8] writing the uninstaller beside the settings, so this install can be removed later
call :log "[8/8] writing the uninstaller beside the settings"
del /q "%APPDATA%\%APPNAME%\ryxo-uninstall-*.cmd" 2>nul
rem The fixed name is swept as well: the glob above needs a dash after "uninstall" and so never matched it, which is how
rem a copy that survived an uninstall stayed in the settings folder until the next install wrote over it.
del /q "%APPDATA%\%APPNAME%\ryxo-uninstall.cmd" 2>nul
call :make_uninstaller "%APPDATA%\%APPNAME%\ryxo-uninstall.cmd"
if not exist "%APPDATA%\%APPNAME%\ryxo-uninstall.cmd" goto :fail_uninstaller
call :log "      done, %APPNAME% %EDITION% %VERSION% in [%INSTALL_DIR%]"
echo.
echo   %C_OK%Installed.%C_OFF% %APPNAME% %EDITION% %VERSION% is in %INSTALL_DIR%
echo   %C_DIM%Start it from the Start menu, or run "%INSTALL_DIR%\Ryxo.cmd"%C_OFF%
echo   %C_DIM%Remove it from Add or remove programs as "%APPNAME% %VERSION% (%EDITION%)".%C_OFF%
call :say_log
if not defined INTERACTIVE goto :end_ok
echo.
choice /c YN /m "  Start it now"
if errorlevel 2 goto :menu
start "" "%INSTALL_DIR%\Ryxo.cmd" < nul
goto :end_ok

rem ---------------------------------------------------------------------------
:fail_no_tool
echo   %C_ERR%step 2/8 failed: the checksum could not be made.%C_OFF%
echo   %C_DIM%This Setup checks the files it carries with certutil.exe, which every supported Windows has in System32,%C_OFF%
echo   %C_DIM%and it did not run here. That is a missing or blocked Windows tool, not a damaged download: there is%C_OFF%
echo   %C_DIM%nothing wrong with the file you have. Check that this exists, then run this Setup again:%C_OFF%
echo   %C_DIM%%SystemRoot%\System32\certutil.exe%C_OFF%
call :log "FAILED step 2/8: the checksum could not be made, certutil.exe did not run"
call :say_log
endlocal
exit /b 4

:fail_no_tool_4
call :clean_stage
echo   %C_ERR%step 4/8 failed: the checksum of the copy could not be made.%C_OFF%
echo   %C_DIM%The copy itself finished. This Setup checks it with certutil.exe, which every supported Windows has in%C_OFF%
echo   %C_DIM%System32, and it did not run here. Check that this exists, then run this Setup again:%C_OFF%
echo   %C_DIM%%SystemRoot%\System32\certutil.exe%C_OFF%
echo   %C_DIM%Nothing was installed; an existing installation is untouched.%C_OFF%
if defined STAGE_NOTE echo   %C_DIM%%STAGE_NOTE%%C_OFF%
if defined STAGE_NOTE call :log "      %STAGE_NOTE%"
call :log "FAILED step 4/8: the checksum of the copy could not be made, certutil.exe did not run"
call :say_log
endlocal
exit /b 4

:fail_record
echo   %C_ERR%step 2/8 failed: the build record in this folder does not name the jar it ships.%C_OFF%
echo   %C_DIM%the record names %REC_SHA%%C_OFF%
echo   %C_DIM%the jar here is %FILE_SHA%%C_OFF%
echo   %C_DIM%The record is the identity the app presents when it pairs, and it names a different jar from the one that is in this folder.%C_OFF%
echo   %C_DIM%Extract the zip again and run this Setup from there. Nothing was installed; an existing installation is untouched.%C_OFF%
call :log "FAILED step 2/8: build-record.json in [%SRC%] names [%REC_SHA%] and the jar there is [%FILE_SHA%], or the record is missing"
call :say_log
endlocal
exit /b 9

:fail_mismatch
echo   %C_ERR%step 2/8 failed: lib\ryxo.jar in this folder is not the file this Setup was cut with.%C_OFF%
echo   %C_DIM%expected %JAR_SHA%%C_OFF%
echo   %C_DIM%The folder was changed or damaged after download. Extract the zip again and run this Setup from there.%C_OFF%
call :log "FAILED step 2/8: [%SRC%lib\ryxo.jar] is not [%JAR_SHA%]"
call :say_log
endlocal
exit /b 3

:fail_hash_unknown
echo   %C_ERR%step 2/8 failed: the checksum of lib\ryxo.jar gave a result this Setup does not recognise.%C_OFF%
echo   %C_DIM%the check returned [%HASH_RC%]; it answers 0 for a match, 1 for a different file and 3 for one it could not make%C_OFF%
echo   %C_DIM%Nothing was installed; an existing installation is untouched.%C_OFF%
call :log "FAILED step 2/8: the checksum returned [%HASH_RC%], which is not 0, 1 or 3"
call :say_log
endlocal
exit /b 7

:fail_engine_program
echo   %C_ERR%step 2/8 failed: a file of the program that runs the model is not the file this Setup was cut with.%C_OFF%
echo   %C_DIM%the file that does not match: %RT_CUR%%C_OFF%
echo   %C_DIM%This is the program, not the model. The model is %ENGINE_FILE%, and it has its own check.%C_OFF%
echo   %C_DIM%The folder was changed or damaged after download. Extract the zip again and run this Setup from there.%C_OFF%
call :log "FAILED step 2/8: runtime program file [%SRC%%RT_CUR%] is not the file this Setup was cut with"
call :say_log
endlocal
exit /b 3

:fail_engine_program_staged
call :clean_stage
echo   %C_ERR%step 4/8 failed: a file of the program that runs the model, as it landed in the copy, is not the file this Setup was cut with.%C_OFF%
echo   %C_DIM%the file that does not match: %RT_CUR%%C_OFF%
echo   %C_DIM%The copy was made but a file in it is not the one this Setup carries. There is usually no room left on the disk.%C_OFF%
echo   %C_DIM%Nothing was installed; an existing installation is untouched.%C_OFF%
if defined STAGE_NOTE echo   %C_DIM%%STAGE_NOTE%%C_OFF%
if defined STAGE_NOTE call :log "      %STAGE_NOTE%"
call :log "FAILED step 4/8: runtime program file [%STAGE_DIR%%RT_CUR%] is not the file this Setup was cut with"
call :say_log
endlocal
exit /b 3

:fail_engine
echo   %C_ERR%step 2/8 failed: the engine this edition carries is not the file this Setup was cut with.%C_OFF%
echo   %C_DIM%expected %ENGINE_SHA% for %ENGINE_FILE%%C_OFF%
echo   %C_DIM%The folder was changed or damaged after download. Extract the zip again and run this Setup from there.%C_OFF%
call :log "FAILED step 2/8: engine [%SRC%%ENGINE_FILE%] is not [%ENGINE_SHA%]"
call :say_log
endlocal
exit /b 3

:fail_engine_staged
call :clean_stage
echo   %C_ERR%step 4/8 failed: the engine that landed in the copy is not the file this Setup was cut with.%C_OFF%
echo   %C_DIM%expected %ENGINE_SHA% for %ENGINE_FILE%%C_OFF%
echo   %C_DIM%step 2 cleared the engine in the folder you ran this Setup from, so the copy is the one that differs.%C_OFF%
echo   %C_DIM%Nothing was installed; an existing installation is untouched.%C_OFF%
if defined STAGE_NOTE echo   %C_DIM%%STAGE_NOTE%%C_OFF%
if defined STAGE_NOTE call :log "      %STAGE_NOTE%"
call :log "FAILED step 4/8: engine in [%STAGE_DIR%] is not [%ENGINE_SHA%]"
call :say_log
endlocal
exit /b 3

:fail_no_dest
call :clean_stage
echo   %C_ERR%step 3/8 failed: a folder name this Setup needs was empty, so nothing was copied.%C_OFF%
echo   %C_DIM%source      : [%SRC%]%C_OFF%
echo   %C_DIM%destination : [%STAGE_DIR%]%C_OFF%
echo   %C_DIM%That is this machine's user profile being unusual rather than a damaged download.%C_OFF%
if defined STAGE_NOTE echo   %C_DIM%%STAGE_NOTE%%C_OFF%
if defined STAGE_NOTE call :log "      %STAGE_NOTE%"
call :log "FAILED step 3/8: a folder name was empty, source [%SRC%], destination [%STAGE_DIR%]"
call :say_log
endlocal
exit /b 5

:fail_copy
call :clean_stage
echo   %C_ERR%step 3/8 failed: the copy did not finish.%C_OFF%
echo   %C_DIM%xcopy returned [%XCOPY_RC%]: 0 is success, 1 no files found, 2 stopped, 4 it could not start, 5 a write failed.%C_OFF%
echo   %C_DIM%source      : [%SRC%]%C_OFF%
echo   %C_DIM%destination : [%STAGE_DIR%]%C_OFF%
echo   %C_DIM%Nothing was installed; an existing installation is untouched.%C_OFF%
if defined STAGE_NOTE echo   %C_DIM%%STAGE_NOTE%%C_OFF%
if defined STAGE_NOTE call :log "      %STAGE_NOTE%"
call :log "FAILED step 3/8: xcopy exit code [%XCOPY_RC%], source [%SRC%], destination [%STAGE_DIR%]"
call :say_log
endlocal
exit /b 5

:fail_staged
call :clean_stage
echo   %C_ERR%step 4/8 failed: the copy finished, but the jar inside it is not the file this Setup was cut with.%C_OFF%
echo   %C_DIM%expected %JAR_SHA%%C_OFF%
echo   %C_DIM%step 2 cleared lib\ryxo.jar in the folder you ran this Setup from, so the jar that differs is the one in the copy.%C_OFF%
echo   %C_DIM%xcopy reported success, so the copy ran: a different jar means the disk or the download is damaged.%C_OFF%
echo   %C_DIM%Nothing was installed; an existing installation is untouched.%C_OFF%
if defined STAGE_NOTE echo   %C_DIM%%STAGE_NOTE%%C_OFF%
if defined STAGE_NOTE call :log "      %STAGE_NOTE%"
call :log "FAILED step 4/8: the jar in [%STAGE_DIR%] is not [%JAR_SHA%], xcopy exit code was [%XCOPY_RC%]"
call :say_log
endlocal
exit /b 5

:fail_promote
call :clean_stage
rem Two lines here, and the order is the point: the diagnostic first so it can be quoted, the action last so it is the
rem last thing on the screen and the thing that survives being read. The reassurance is not repeated - the refusal
rem block above this one already says the copy that is installed keeps working, and saying it twice in six lines reads
rem as a template. The instruction covers both cases without looping: the app is stopped by its pid file before
rem :promote runs, so it is already closed when this text appears and what holds a file in the folder is a helper
rem started from it. The hold is the one the uninstall paths already use - a pause a scripted run skips, because a run
rem nobody is watching must not wait for a key.
echo   %C_ERR%step 5/8 failed: the files could not be moved into place.%C_OFF%
echo   %C_DIM%Close %APPNAME% if it is open. If it is already closed, restart the computer, then run this installer again.%C_OFF%
if defined STAGE_NOTE echo   %C_DIM%%STAGE_NOTE%%C_OFF%
if defined STAGE_NOTE call :log "      %STAGE_NOTE%"
call :log "FAILED step 5/8: could not move [%STAGE_DIR%] into [%INSTALL_DIR%]"
call :say_log
if not defined INTERACTIVE goto :fail_promote_exit
echo.
pause
:fail_promote_exit
endlocal
exit /b 6

:make_uninstaller
rem %1 is the file to write. It writes this same Setup, so the copy is the same edition, the same jar checksum and the
rem same code.
rem
rem Nothing in here is judged by ERRORLEVEL. A copy into a folder that does not exist prints "0 file(s) copied." and
rem "The system cannot find the path specified." and still returns 0, and a redirect that fails does the same. So the
rem folder is created, the file is written, and then both are checked by looking at the disk. If the file is not there,
rem this failed, whatever any command said on its way out.
set "UNINST_COPY=%~1"
rem %~dp1 ends with a backslash, and a path that ends in a backslash inside quotes is not one this can rely on: the
rem trailing \" is read as an escaped quote. The backslash is dropped here, and every check then asks for the folder as
rem "path\." so that no check depends on a trailing backslash either.
set "UNINST_HOME=%~dp1"
set "UNINST_HOME=!UNINST_HOME:~0,-1!"
echo   %C_DIM%      folder      : [%UNINST_HOME%]%C_OFF%
if exist "!UNINST_HOME!\." goto :make_uninstaller_folder_ok
echo   %C_DIM%      creating    : mkdir "!UNINST_HOME!"%C_OFF%
mkdir "!UNINST_HOME!" 2>nul
:make_uninstaller_folder_ok
if not exist "!UNINST_HOME!\." goto :make_uninstaller_no_folder
echo   %C_DIM%      folder      : there%C_OFF%
echo   %C_DIM%      running     : copy /y "%SELF%" "%UNINST_COPY%"%C_OFF%
call :log "      writing the working copy: [%UNINST_COPY%]"
copy /y "%SELF%" "%UNINST_COPY%"
if exist "%UNINST_COPY%" goto :make_uninstaller_written
echo   %C_ERR%      the copy is not there, and the reason is the line above%C_OFF%
call :log "      the working copy is not there: [%UNINST_COPY%]"
exit /b 1
:make_uninstaller_written
echo   %C_DIM%      file        : there%C_OFF%
call :log "      the working copy is there: [%UNINST_COPY%]"
exit /b 0
:make_uninstaller_no_folder
echo   %C_ERR%      the folder [%UNINST_HOME%] is not there and could not be created%C_OFF%
call :log "      the folder is not there and could not be created: [%UNINST_HOME%]"
exit /b 1

:fail_uninstaller
echo   %C_ERR%step 8/8 failed: the uninstaller could not be written beside the settings.%C_OFF%
echo   %C_DIM%tried       : [%APPDATA%\%APPNAME%\ryxo-uninstall.cmd]%C_OFF%
echo   %C_DIM%%APPNAME% is installed, but this install could not leave a way to remove it, so it is reported as failed%C_OFF%
echo   %C_DIM%rather than quietly left unable to be uninstalled. The reason is the line above this block.%C_OFF%
echo   %C_DIM%Nothing was installed by this step; the files are in [%INSTALL_DIR%].%C_OFF%
call :log "FAILED step 8/8: the uninstaller could not be written to [%APPDATA%\%APPNAME%\ryxo-uninstall.cmd]"
call :say_log
endlocal
exit /b 6

rem The guard that makes a self-referencing handoff loud instead of endless. If this ever prints, the two checks above it
rem are both wrong, and the run says so in one place with the two paths and the count, and removes nothing.
:fail_handoff_loop
echo   %C_ERR%the uninstaller is handing off to itself, and was stopped before it started another copy.%C_OFF%
echo   %C_DIM%this file    : [%SELF%]%C_OFF%
echo   %C_DIM%working copy : [%UNINST_COPY%]%C_OFF%
echo   %C_DIM%handoffs     : [%UNINST_GEN%]%C_OFF%
echo   %C_DIM%Nothing was removed. This is a fault in the uninstaller, not in your installation.%C_OFF%
call :log "FAILED: the uninstaller handed off to itself, [%SELF%] to [%UNINST_COPY%], %UNINST_GEN% handoffs; nothing was removed"
call :say_log
set "BYE_RC=6"
goto :bye


:fail_reexec
echo   %C_ERR%the uninstaller could not be copied to %TEMP%, so the removal cannot start.%C_OFF%
echo   %C_DIM%tried       : [%REEXEC_COPY%]%C_OFF%
echo   %C_DIM%Nothing was removed.%C_OFF%
call :log "FAILED: could not copy this file to [%REEXEC_COPY%]"
call :say_log
set "BYE_RC=6"
goto :bye

:fail_reexec_loop
echo   %C_ERR%the uninstaller is re-executing itself, and was stopped before it started another copy.%C_OFF%
echo   %C_DIM%this file    : [%SELF%]%C_OFF%
echo   %C_DIM%re-exec copy : [%TEMP%\ryxo-uninstall-launcher.cmd]%C_OFF%
echo   %C_DIM%Nothing was removed.%C_OFF%
call :log "FAILED: the uninstaller re-executed itself from [%SELF%]"
call :say_log
set "BYE_RC=6"
goto :bye

:fail_no_copy
if exist "%UNINST_COPY%" del /q "%UNINST_COPY%" 2>nul
echo   %C_ERR%step 0/4 failed: the uninstaller could not put a working copy in %APPDATA%\%APPNAME%%C_OFF%
echo   %C_DIM%tried       : [%UNINST_COPY%]%C_OFF%
echo   %C_DIM%Nothing was removed. A batch file cannot delete the folder it is being read from, so the removal has to%C_OFF%
echo   %C_DIM%run from a copy, and without one there is nothing safe to do.%C_OFF%
call :log "FAILED step 0/4: could not copy this file to [%UNINST_COPY%]"
call :say_log
set "BYE_RC=6"
goto :bye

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
rem
rem The move-aside is checked, and that check is the whole of this routine. It used to be a bare move whose result was
rem never read: when a file in the folder was open, the folder stayed where it was, the next move then put the staging
rem tree INSIDE it, and a directory move into an existing directory succeeds. The install printed Installed over a root
rem holding two trees - 945 files became 1889 - and nothing above noticed, because the exit code was zero.
rem
rem The two arguments are read as %~1 and %~2 here and in :promote_place, which are labels a `call` reaches. The retry
rem section below is reached only by a goto from itself, and setup-lint refuses an argument read in a section no `call`
rem reaches - the read is right at run time, but the rule cannot tell it from a read of the command line after the
rem switch loop shifted it, and it is right to be strict. So the two values are copied into variables for that section
rem only, and the move that matters keeps the plain form the suite checks for.
set "PROMOTE_STAGE=%~1"
set "PROMOTE_ROOT=%~2"
if not exist "%~2" goto :promote_place
if exist "%~2.old" rd /s /q "%~2.old"
move "%~2" "%~2.old" >nul 2>&1
if not exist "%~2" goto :promote_place
rem Still there: something holds a file open in it. The app itself is stopped before this routine runs; a helper
rem started from inside the folder is not hunted down by executable path, because that scan needed a cmdlet and a
rem shipped installer does not reach for one. So the retries below are the whole recovery, and when they run out the
rem refusal is the ending: exit code 10, the folder untouched, the wording a person can act on.
set "PROMOTE_TRY=0"
:promote_retry
set /a PROMOTE_TRY+=1
ping -n 2 127.0.0.1 >nul
move "%PROMOTE_ROOT%" "%PROMOTE_ROOT%.old" >nul 2>&1
if not exist "%PROMOTE_ROOT%" goto :promote_place
if %PROMOTE_TRY% LSS 3 goto :promote_retry
rem The sentence says what a person can act on: the folder is in use by a program running from it, not a file that is
rem open, because an open file never stopped a folder being renamed and telling someone to close a file they cannot see
rem helps nobody. The folder is named. No instruction is printed here and no exit code reaches the screen: :fail_promote
rem runs immediately after this on the same path, because `if errorlevel 1 goto :fail_promote` is true for 10, and it
rem carries the one instruction that always works. The code 10 - which nothing else in this file returns; 8 belongs to
rem the uninstall path's "the folder is still there" - is in the log line below and in the exit status, where a script
rem reads it. This text is waiting on the installer translation pass: it is the only new user-visible sentence in
rem this change and it stays English on purpose: measured on the Windows runner, this console draws Arabic glyphs but
rem does not join them or order them right to left, so a translated line here would read backwards letter by letter.
rem The console is a technical log in English; anything a person has to read and act on belongs in the GUI, which
rem carries six languages properly.
echo   %C_ERR%      RYXO could not be updated: the folder is in use by a program running from it.%C_OFF%
echo   %C_DIM%      Folder: %PROMOTE_ROOT%%C_OFF%
echo   %C_DIM%      Nothing was installed, and the copy you already have keeps working.%C_OFF%
call :log "      promote refused after %PROMOTE_TRY% attempts: [%PROMOTE_ROOT%] is still in place; exit code 10"
if exist "%PROMOTE_ROOT%.old" move "%PROMOTE_ROOT%.old" "%PROMOTE_ROOT%" >nul 2>&1
exit /b 10
:promote_place
move "%~1" "%~2" >nul 2>&1
if errorlevel 1 (
  if exist "%~2.old" move "%~2.old" "%~2" >nul 2>&1
  exit /b 1
)
if exist "%~2.old" rd /s /q "%~2.old"
rem The result is proved, not assumed: the launcher at the top of the folder, and no staging tree left inside it. This
rem assertion is the one that would have caught the nested promote in the run that produced 1889.
if not exist "%~2\Ryxo.cmd" (
  call :log "      promote produced no Ryxo.cmd at the top of [%~2]"
  exit /b 1
)
for %%S in ("%~1") do set "PROMOTE_LEAF=%%~nxS"
if exist "%~2\%PROMOTE_LEAF%\" (
  call :log "      promote left a nested [%PROMOTE_LEAF%] inside [%~2]"
  exit /b 1
)
exit /b 0

:stop_running
rem The uninstall path has already left the install folder, at its own top and again in the copy: a folder cannot be
rem removed while any process has it as its current directory.
set "RyxoPid="
if exist "%APPDATA%\%APPNAME%\desktop-layer.pid" set /p RyxoPid=<"%APPDATA%\%APPNAME%\desktop-layer.pid"
if defined RyxoPid (
  echo !RyxoPid!| findstr /r /c:"^[0-9][0-9]*$" >nul
  if errorlevel 1 set "RyxoPid="
)
if defined RyxoPid (
  tasklist /fi "PID eq !RyxoPid!" /nh 2>nul | findstr /i "java.exe javaw.exe" >nul
  if errorlevel 1 set "RyxoPid="
)
if not defined RyxoPid goto :stop_running_none
taskkill /f /pid !RyxoPid! >nul 2>&1
rem Wait for the process to be gone rather than issuing the kill and moving on. A process that is still exiting keeps
rem the files it has open, and the removal then runs against a folder that is still in use.
set "STOP_WAIT=0"
:stop_running_wait
tasklist /fi "PID eq !RyxoPid!" /nh 2>nul | findstr /i "java.exe javaw.exe" >nul
if errorlevel 1 goto :stop_running_gone
set /a STOP_WAIT+=1
if %STOP_WAIT% GEQ 10 goto :stop_running_slow
ping -n 2 127.0.0.1 >nul
goto :stop_running_wait
:stop_running_gone
echo   %C_DIM%      stopped the running copy: process !RyxoPid!, and it is gone%C_OFF%
goto :stop_running_launcher
:stop_running_slow
echo   %C_WARN%      process !RyxoPid! was still there after ten seconds; going on with the removal%C_OFF%
goto :stop_running_launcher
:stop_running_none
echo   %C_DIM%      no running copy to stop%C_OFF%
:stop_running_launcher
rem The launcher that started the app waits for it and keeps this folder as its own current directory, and when the app
rem stops with an error it puts a box on the screen and waits for a person to dismiss it. Either one keeps the folder
rem from being removed, and the box is what the last run left on the screen three minutes after the uninstall. It
rem carries the app's own name and nothing else on the machine does, so it is closed here, before the removal runs. The
rem title is the literal the launcher puts on that box, not %APPNAME%: the comparison then needs no case folding.
ping -n 2 127.0.0.1 >nul
taskkill /f /fi "WINDOWTITLE eq RYXO" >nul 2>&1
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
rem Add or remove programs runs the working copy, not the launcher inside this folder. The copy lives in %APPDATA%,
rem which no removal deletes, and it is the entry point the .20 run proved clean: exit 0, empty stderr. The launcher in
rem this folder still removes the app when a person runs it, but the registry never points at a file that the removal
rem itself deletes. Step 8 writes the copy and fails the install if it cannot, so the entry cannot dangle from a fresh
rem install; the uninstall path rewrites it if an older install left none.
reg add "%UNINSTALL_KEY%" /v UninstallString /t REG_SZ /d "\"%APPDATA%\%APPNAME%\ryxo-uninstall.cmd\" /uninstall /quiet" /f >nul 2>&1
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
for %%f in ("lib\ryxo.jar") do if exist "!SRC!%%~f" echo   %C_DIM%application  lib\ryxo.jar, %%~zf bytes%C_OFF%
set "CHECK_RC=0"
call :hash_matches "%SRC%lib\ryxo.jar" "%JAR_SHA%"
if errorlevel 3 (set "CHECK_RC=4" & echo   %C_WARN%checksum     could not be checked: certutil.exe did not run%C_OFF%) else (if errorlevel 1 (set "CHECK_RC=3" & echo   %C_ERR%checksum     does not match the value this Setup was cut with%C_OFF%) else (echo   %C_DIM%checksum     matches the value this Setup was cut with%C_OFF%))
rem Two ways into the engine block, and both are closed. Without the first, an edition that ships no engine fell
rem straight into :check_engine with ENGINE_FILE empty, "%SRC%%ENGINE_FILE%" collapsed to the package folder, which
rem exists, and the check reported the folder's own 4096 bytes against an empty expected size and exited 3. Without
rem the second, control fell out of the record print into the same label a second time, so a fixed Lite printed
rem "none in this edition" and then measured the folder anyway. A label that is entered by falling out of the line
rem above it is not a subroutine, it is a hole.
if not defined ENGINE_FILE goto :check_no_engine
call :check_engine
goto :check_record_line
:check_no_engine
echo   %C_DIM%engine       none in this edition%C_OFF%
:check_record_line
call :print_record "%SRC%"
goto :check_machine

rem No file or asset count is printed here. That was a directory listing fed to a counter, the same construct that
rem judged a good copy a bad one at step 3 three times over, and a number nothing tests is not information.
:check_engine
if not exist "%SRC%%ENGINE_FILE%" goto :check_engine_missing
for %%f in ("%SRC%%ENGINE_FILE%") do echo   %C_DIM%engine       %ENGINE_FILE%, %%~zf bytes%C_OFF%
call :hash_matches "%SRC%%ENGINE_FILE%" "%ENGINE_SHA%"
if errorlevel 3 (set "CHECK_RC=4" & echo   %C_WARN%engine       could not be checked: certutil.exe did not run%C_OFF%) else (if errorlevel 1 (set "CHECK_RC=3" & echo   %C_ERR%engine       does not match the value this Setup was cut with%C_OFF%) else (echo   %C_DIM%engine       matches the value this Setup was cut with%C_OFF%))
exit /b 0
:check_engine_missing
set "CHECK_RC=3"
echo   %C_ERR%engine       missing %ENGINE_FILE%%C_OFF%
exit /b 0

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
rem This file is the launcher, and when Add or remove programs runs it, it sits inside the folder the removal deletes.
rem cmd reads a batch file a line at a time, so once that folder is gone cmd can no longer open its own script: the
rem runner measured a removal that had worked coming back as exit code 1 with two "The system cannot find the path
rem specified." lines, and those two lines were cmd failing to reopen itself, not the removal failing. So the launcher
rem does not do the removal. It copies itself to %TEMP%, which this uninstall never removes, and re-executes from
rem there; that copy does the work and returns its code. Nothing else in this file is read by the launcher after the
rem handoff, which is why the handoff and the exit are on one line.
rem
rem /launched marks the copy, so it does the work instead of re-executing itself and there is no loop. REEXEC_GEN is
rem the second net: the copy inherits it, and a second re-execution fails loudly instead of starting another copy.
if defined LAUNCHED goto :uninstall_launched
rem REEXEC_GEN is given a value before it is compared. cmd expands %VAR% in a line before it runs any of it, so
rem `if defined X if %X% GEQ 1` becomes `if defined X if  GEQ 1` when X is unset, and cmd then aborts the whole batch
rem file there. REEXEC_GEN is set further down, after the copy is made, so that line read an unset name on every
rem ordinary removal: the .18 package could not uninstall at all, on any entry point, exit 255 with
rem "1 was unexpected at this time." and nothing after it run.
if not defined REEXEC_GEN set "REEXEC_GEN=0"
if %REEXEC_GEN% GEQ 1 goto :fail_reexec_loop
set "REEXEC_COPY=%TEMP%\ryxo-uninstall-launcher.cmd"
rem The source and the destination are printed on their own lines, so a run quotes both instead of one line that
rem leaves which path was which to be worked out. The .19 run printed them joined and the source was the last switch.
echo   %C_DIM%      re-exec     : copy /y%C_OFF%
echo   %C_DIM%      source      : [%SELF%]%C_OFF%
echo   %C_DIM%      destination : [%REEXEC_COPY%]%C_OFF%
call :log "      re-exec: copy /y"
call :log "      source      : [%SELF%]"
call :log "      destination : [%REEXEC_COPY%]"
copy /y "%SELF%" "%REEXEC_COPY%"
if not exist "%REEXEC_COPY%" goto :fail_reexec
set "REEXEC_GEN=1"
rem The handoff itself is the last line of this file, at :uninstall_handoff_end, and nothing follows it. cmd reads a
rem batch file a line at a time and reads ahead, so any line after the handoff has to be read from a file that the
rem removal may already have deleted: that is where the two "The system cannot find the path specified." lines and the
rem exit code 1 came from on the .20 run, on the one entry point that starts here. Nothing is printed after the handoff
rem either, for the same reason: the child prints its own result, and this process returns the child's code.
goto :uninstall_handoff_end
:uninstall_launched
rem A batch file cannot go on reading itself from a folder that is being deleted: cmd wants the next line, the folder
rem is gone, and the run dies with "The batch file cannot be found" after doing all of the work. So /uninstall always
rem hands off to a working copy first, and the copy does the removal. Unconditionally, and before anything is removed,
rem because the previous version only handed off when it could tell it was running from the install folder, and when
rem that test was wrong the removal ran in place and deleted the file it was reading.
rem
rem The copy is written at install time, in step 8, where the environment is known to work and the install can refuse to
rem finish if it cannot be written. An install that cannot be removed is worse than an install that will not start, so
rem that is a failed install rather than a silent one. Here the copy is only checked, and made only if an older install
rem left none.
rem
rem start /wait, not call, and the exit on the same line. A call comes back into this file and cmd then wants its next
rem line from a folder that no longer exists. A line is read before it runs, so with the whole handoff on one line
rem nothing here is read again, and the exit code this process returns is the copy's own.
rem Leave the folder before anything else: cmd starts in the folder this file was run from, and the folder being removed
rem cannot be removed while any process has it as its current directory. Both lines around the cd are here so that a
rem "The system cannot find the path specified." in a run is attributed to a command instead of guessed at.
echo   %C_DIM%      leaving     : [%CD%]%C_OFF%
call :log "      leaving [%CD%] for [%TEMP%]"
cd /d "%TEMP%"
echo   %C_DIM%      working in  : [%CD%]%C_OFF%
call :log "      working in [%CD%]"
set "UNINST_COPY=%APPDATA%\%APPNAME%\ryxo-uninstall.cmd"
rem The number of times this file has handed off to its own copy. It starts at 0 here so that the count below is a
rem number rather than an empty string, and it is carried into the copy through the environment.
if not defined UNINST_GEN set "UNINST_GEN=0"
rem The working copy is a copy of this same file, so it runs this same code and arrives back here. It must not hand off
rem to a copy of itself: that starts one process per generation, removes nothing and never ends. The .14 uninstall did
rem exactly that 4,146 times in 300 seconds, and the machine went from 148 processes to 7,947. Three separate checks stop
rem it, because one of them being wrong is how it happened, and each of them alone would be enough:
rem   1. the handoff carries /from-copy, the switch parser sets FROM_COPY, and a run that has it goes straight to the
rem      removal. The marker is parsed rather than scanned for, because a scan of %* is a line of its own that breaks
rem      when the file is run with no arguments at all, which is exactly how the menu runs it;
rem   2. a run whose own file is the copy goes straight to the removal;
rem   3. the handoffs are counted in the environment, and a second one fails loudly with both paths printed.
rem The path comparison has no trailing backslash on either side. A path that ends in a backslash inside quotes ends in
rem a trailing \" , which is read as an escaped quote, and the comparison then quietly never matches: that is what the
rem check that used to sit here compared, %~dp0 with the settings folder, and it never once matched.
if defined FROM_COPY goto :uninstall_from_copy
if /i "%SELF%"=="%UNINST_COPY%" goto :uninstall_from_copy
if defined UNINST_GEN if %UNINST_GEN% GEQ 2 goto :fail_handoff_loop
if exist "%UNINST_COPY%" goto :uninstall_handoff
echo   %C_WARN%      this install left no uninstaller beside the settings; writing one now%C_OFF%
call :make_uninstaller "%UNINST_COPY%"
if not exist "%UNINST_COPY%" goto :fail_no_copy
:uninstall_handoff
echo   %C_DIM%      working copy: [%UNINST_COPY%]%C_OFF%
rem The count and the marker are set before the copy starts, and the copy inherits both. A second handoff is caught by
rem the check above, so a mistake here becomes one line and an exit code rather than another generation of processes.
set /a UNINST_GEN=UNINST_GEN+1
rem The exit code is the copy's, and it is corrected once against the end state: if the install folder is gone, the
rem removal did what it was asked to do and this returns 0 whatever the copy said on its way out. A non-zero code only
rem survives when something is still there, which is the one case worth reporting to Add or remove programs. The folder
rem is asked for as "path\.", not as a path ending in a backslash.
if defined QUIET goto :uninstall_handoff_quiet
start /b /wait "" "%UNINST_COPY%" /uninstall /from-copy < nul & set "UNINST_RC=!ERRORLEVEL!" & if not exist "%INSTALL_DIR%\." set "UNINST_RC=0" & echo   %C_DIM%      the removal exited [!UNINST_RC!]%C_OFF% & exit /b !UNINST_RC!
:uninstall_handoff_quiet
start /b /wait "" "%UNINST_COPY%" /uninstall /quiet /from-copy < nul & set "UNINST_RC=!ERRORLEVEL!" & if not exist "%INSTALL_DIR%\." set "UNINST_RC=0" & echo   %C_DIM%      the removal exited [!UNINST_RC!]%C_OFF% & exit /b !UNINST_RC!

:uninstall_from_copy
set "SELF_COPY=1"
rem The copy is started from wherever the original was, so it leaves the folder as well before anything is removed.
echo   %C_DIM%      leaving     : [%CD%]%C_OFF%
call :log "      the copy leaves [%CD%] for [%TEMP%]"
cd /d "%TEMP%"
echo   %C_DIM%      working in  : [%CD%]%C_OFF%
call :log "      the copy works in [%CD%]"

:uninstall_check
call :log_start
call :log "Ryxo Setup - uninstall - %EDITION% %VERSION% (%BUILD%)"
call :log "started %DATE% %TIME%"
call :log "  install dir : [%INSTALL_DIR%]"
call :log "  switches    : [%ARGS%]"
echo   %C_BOLD%%APPNAME% - uninstall%C_OFF%
echo.
echo   [1/4] checking what is installed
call :log "[1/4] checking [%INSTALL_DIR%\Ryxo.cmd]"
if exist "%INSTALL_DIR%\Ryxo.cmd" goto :uninstall_2
rem The folder is checked as well as the registry. The registry entry can be gone while the folder is still there - an
rem earlier removal that failed, a manual delete of the entry, an install interrupted before it registered - and
rem reporting "nothing is installed" while the app's files sit on the disk is wrong, whatever the registry says.
if exist "%INSTALL_DIR%\." goto :uninstall_leftover
echo   %C_WARN%      nothing is installed for this user%C_OFF%
call :log "      nothing is installed for this user; the entries it may have left are cleared"
rem The app writes the same Run value Setup writes - HKCU\...\Run\Ryxo - the first time it starts, so it can be there
rem with no installation behind it. Left alone it would relaunch a deleted app at every sign-in, so every removal path
rem clears it, including this one where there is nothing else to remove.
reg delete "%RUN_KEY%" /v "%APPNAME%" /f >nul 2>&1
del /q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\%APPNAME%.cmd" 2>nul
reg delete "%UNINSTALL_KEY%" /f >nul 2>&1
if defined INTERACTIVE goto :uninstall_none_menu
call :log "      the end state is what was asked for: nothing of this app is left"
call :say_log
set "BYE_RC=0"
goto :bye
:uninstall_none_menu
timeout /t 3 >nul
call :banner
goto :menu

:uninstall_leftover
echo   %C_WARN%      no %APPNAME%.cmd in %INSTALL_DIR%, but the folder is still there and will be removed%C_OFF%
call :log "      no Ryxo.cmd in [%INSTALL_DIR%], but the folder exists: removing it as a leftover"
rem The running copy and the wallpaper handback both need the app's own files, so a leftover skips them and goes
rem straight to the entries and the folder.
goto :uninstall_3

:uninstall_2
echo   %C_DIM%      %INSTALL_DIR%%C_OFF%
if not defined INTERACTIVE goto :uninstall_2b
choice /c YN /m "  Remove it"
if errorlevel 2 goto :cancelled
:uninstall_2b
echo   [2/4] stopping a running copy, and handing the wallpaper back
call :log "[2/4] stopping a running copy"
call :stop_running
if not exist "%APPDATA%\%APPNAME%\wallpaper-backup.txt" goto :uninstall_3
echo   %C_DIM%      wallpaper   : handing it back%C_OFF%
call :log "      handing the wallpaper back"
"%INSTALL_DIR%\runtime\bin\javaw.exe" -Dfile.encoding=UTF-8 -cp "%INSTALL_DIR%\lib\*" com.dsx.ui.Main --restore-wallpaper
echo   %C_DIM%      wallpaper   : the app returned, exit [%ERRORLEVEL%]%C_OFF%
call :log "      the wallpaper handback returned [%ERRORLEVEL%]"
:uninstall_3
echo   [3/4] removing the entries and the shortcuts
call :log "[3/4] removing the registry entries and the shortcuts"
reg delete "%RUN_KEY%" /v "%APPNAME%" /f >nul 2>&1
reg delete "%UNINSTALL_KEY%" /f >nul 2>&1
rem An earlier build started the app from the Startup folder; the app cleans that file up itself when autostart is
rem turned on, and a machine that never turned it on can still carry it.
del /q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\%APPNAME%.cmd" 2>nul
del /q "%USERPROFILE%\Desktop\%APPNAME%.lnk" 2>nul
del /q "%START_MENU%" 2>nul
echo   [4/4] removing %INSTALL_DIR%
call :log "[4/4] removing [%INSTALL_DIR%]"
rem Five attempts, a second apart. A folder held by a process that is only just exiting goes on the next attempt; a
rem folder held for good is named at the end rather than reported as "some files could not be removed".
set "RM_TRIES=0"
:uninstall_4_retry
taskkill /f /fi "WINDOWTITLE eq RYXO" >nul 2>&1
rd /s /q "%INSTALL_DIR%" 2>nul
if not exist "%INSTALL_DIR%\." goto :uninstall_done
set /a RM_TRIES+=1
if %RM_TRIES% GEQ 5 goto :uninstall_4_stuck
echo   %C_DIM%      the folder is still there, trying again in a second (%RM_TRIES% of 5)%C_OFF%
ping -n 2 127.0.0.1 >nul
goto :uninstall_4_retry
:uninstall_4_stuck
echo   %C_ERR%step 4/4 failed: %INSTALL_DIR% could not be removed after five tries.%C_OFF%
echo   %C_DIM%what is still in it:%C_OFF%
dir /a /b "%INSTALL_DIR%" 2>nul
echo   %C_DIM%processes still running:%C_OFF%
tasklist /fi "IMAGENAME eq javaw.exe" /nh 2>nul
tasklist /fi "IMAGENAME eq java.exe" /nh 2>nul
tasklist /fi "IMAGENAME eq wscript.exe" /nh 2>nul
tasklist /fi "IMAGENAME eq cmd.exe" /nh 2>nul
echo   %C_DIM%this run is working in: [%CD%]%C_OFF%
echo   %C_DIM%Close %APPNAME% and anything that started it, then run this again. Everything else was removed.%C_OFF%
call :log "FAILED step 4/4: [%INSTALL_DIR%] is still there after five tries; the lines above name what is left"
call :say_log
if not defined INTERACTIVE goto :uninstall_4_stuck_exit
pause
:uninstall_4_stuck_exit
set "BYE_RC=8"
goto :bye


:uninstall_done
echo.
echo   %C_OK%Removed.%C_OFF% %C_DIM%Your settings in %APPDATA%\%APPNAME% were kept.%C_OFF%
echo   %C_DIM%Delete that folder too if you want a completely clean machine.%C_OFF%
call :log "removed [%INSTALL_DIR%]; settings in [%APPDATA%\%APPNAME%] were kept"
call :say_log
rem rd can return before the directory is really gone, and a single look right after it loses that race. The end state
rem is read from the disk over the next five seconds, and the exit code is set from that reading, not from the moment
rem rd returned. The line it prints is the decision, so a run shows the correction happening.
set "GONE_WAIT=0"
:uninstall_done_poll
if not exist "%INSTALL_DIR%\." goto :uninstall_done_gone
set /a GONE_WAIT+=1
if %GONE_WAIT% GEQ 5 goto :uninstall_done_left
ping -n 2 127.0.0.1 >nul
goto :uninstall_done_poll
:uninstall_done_gone
echo   %C_DIM%      install folder gone: exit code 0%C_OFF%
call :log "      the install folder is gone: exit code 0"
set "BYE_RC=0"
goto :uninstall_done_exit
:uninstall_done_left
echo   %C_WARN%      the install folder is still there: exit code 8%C_OFF%
call :log "      the install folder is still there five seconds later: exit code 8"
set "BYE_RC=8"
:uninstall_done_exit
if not defined INTERACTIVE goto :bye
echo.
pause
call :banner
goto :menu

rem ===========================================================================
:end_ok
echo.
set "BYE_RC=0"
goto :bye

rem Every end of this file goes through here, so the working copy deletes itself on the way out whatever happened: a
rem failed uninstall must not leave litter behind either. It is not deleted by this process. A batch file cannot delete
rem the file cmd is reading, and the (goto) 2>nul trick that was meant to release it has now failed twice on Windows,
rem leaving the copy behind and turning a clean removal into exit code 1. Instead a detached cmd waits two seconds,
rem until this process is gone, and deletes the copy from outside it: no handle to release and no race. The exit code is
rem the one set above.
:bye
if defined SELF_COPY goto :bye_delete
endlocal & exit /b %BYE_RC%
:bye_delete
echo   %C_DIM%      the working copy removes itself in a moment%C_OFF%
call :log "      the working copy removes itself from a detached command"
start "" /b cmd /c "ping -n 3 127.0.0.1 >nul & del /q "%UNINST_COPY%" >nul 2>&1" < nul
rem The copy this removal was launched from is the other file that used to survive: %TEMP%\ryxo-uninstall-launcher.cmd.
rem It is a full copy of this file, so a removal that left it behind left 51,903 bytes of the installer in the user's
rem TEMP folder on every path the runner tried. It is deleted from outside too, and later than the working copy, because
rem it is the process waiting for this one and it is still running while this line executes.
if defined REEXEC_COPY start "" /b cmd /c "ping -n 6 127.0.0.1 >nul & del /q "%REEXEC_COPY%" >nul 2>&1" < nul
endlocal & exit /b %BYE_RC%

rem ===========================================================================
rem The re-execution handoff, and the last line of this file. It is reached by a goto from :uninstall, after the copy
rem has been written and checked. /launched marks the copy so it does the removal instead of handing off again, and the
rem quiet switch is built here rather than in two separate blocks so that there is one handoff line and it is the last
rem one. Nothing may be added below it: a line here would have to be read from a file the removal may have deleted.
rem
rem Every launch in this file that hands work to another process now takes its input from nul. Measured on the Windows
rem runner: with the output in a pipe the removal returned in 7.7 s, and with the output redirected to a file it never
rem returned - killed at 600 s - with its console sitting at a command prompt. A child inherits the parent's input, so
rem with a pipe it reads end of file and finishes, and with a file or a console keyboard it waits for a person who is not
rem there. An install or a removal nobody is watching must not be able to wait for input, so none of them can reach it.
:uninstall_handoff_end
set "QSW="
if defined QUIET set "QSW=/quiet "
start /b /wait "" "%REEXEC_COPY%" /uninstall !QSW!/launched < nul & set "LAUNCH_RC=!ERRORLEVEL!" & exit /b !LAUNCH_RC!

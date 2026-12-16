@echo off
rem RYXO: starts the app with no console window and keeps what the launcher writes, so a start that fails shows a
rem message box with the last lines instead of doing nothing at all. bin\ryxo.bat shows the output live.
setlocal
set "HERE=%~dp0"
rem An argument that starts with a dash is a question for the app, not a request to open it: --list-pages,
rem --self-check and their kin answer on standard output and exit. The hidden start below has no console to print on,
rem so those go to the console launcher, which prints what the app says. A double-click passes nothing and still gets
rem the quiet start.
set "FIRST=%~1"
if not "%FIRST%"=="" if "%FIRST:~0,1%"=="-" (
    call "%HERE%bin\ryxo.bat" %*
    exit /b %ERRORLEVEL%
)
start "" "%SystemRoot%\System32\wscript.exe" //nologo //e:vbscript "%HERE%bin\launch-hidden.vbs" "%HERE%" %*
endlocal

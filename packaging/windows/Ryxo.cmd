@echo off
rem RYXO: starts the app with no console window and keeps what the launcher writes, so a start that fails shows a
rem message box with the last lines instead of doing nothing at all. bin\ryxo.bat shows the output live.
setlocal
set "HERE=%~dp0"
start "" "%SystemRoot%\System32\wscript.exe" //nologo //e:vbscript "%HERE%bin\launch-hidden.vbs" "%HERE%" %*
endlocal

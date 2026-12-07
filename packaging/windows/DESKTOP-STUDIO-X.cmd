@echo off
rem Launcher: no console window. Use bin\desktop-studio-x.bat to see errors.
setlocal
set "HERE=%~dp0"
start "" "%HERE%runtime\bin\javaw.exe" -Dfile.encoding=UTF-8 -cp "%HERE%lib\*" com.dsx.ui.Main %*
endlocal

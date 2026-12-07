@echo off
rem Console launcher: same as "DESKTOP STUDIO X.cmd" but keeps the window so errors are readable.
setlocal
set "HERE=%~dp0"
"%HERE%runtime\bin\java.exe" -Dfile.encoding=UTF-8 -cp "%HERE%lib\*" com.dsx.ui.Main %*
if errorlevel 1 pause
endlocal

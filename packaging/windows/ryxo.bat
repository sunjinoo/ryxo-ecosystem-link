@echo off
rem Console launcher: same as "Ryxo.cmd" but keeps the window so errors are readable.
rem This file sits in bin\, and the runtime and the libraries sit beside bin, not inside it: %~dp0 alone is the bin
rem folder, so the two paths below are built from its parent. With %~dp0 the launcher asked for bin\runtime\bin\java.exe
rem and bin\lib\*, found neither, and printed "The system cannot find the path specified."
setlocal
set "HERE=%~dp0.."
"%HERE%\runtime\bin\java.exe" -Dfile.encoding=UTF-8 -cp "%HERE%\lib\*" com.dsx.ui.Main %*
if errorlevel 1 pause
endlocal

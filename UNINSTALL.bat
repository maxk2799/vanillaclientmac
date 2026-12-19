@echo off
title Vanilla Uninstaller
echo.
echo   Removing Vanilla...
echo.

REM kill running daemon
taskkill /F /FI "WINDOWTITLE eq java*vanilla.jar*" >nul 2>&1
for /f "tokens=2" %%P in ('tasklist /FI "IMAGENAME eq javaw.exe" /FO LIST ^| find "PID:"') do (
    wmic process where "ProcessId=%%P" get CommandLine 2>nul | find "vanilla.jar" >nul && taskkill /F /PID %%P >nul 2>&1
)

del /Q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\Vanilla.lnk" 2>nul
rmdir /S /Q "%LOCALAPPDATA%\Vanilla" 2>nul

echo   done.
pause

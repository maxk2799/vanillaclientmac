@echo off
REM Vanilla uninstaller — removes the install + startup shortcut + any running
REM daemon. Keeps %APPDATA%\Vanilla (logs, session cache, saved config) so a
REM reinstall picks up where you left off. Use CLEANER.bat for full wipe.
setlocal
title Vanilla Uninstaller
color 0F
echo.
echo   Removing Vanilla...
echo.

REM ---- 1. stop the daemon processes ----
echo [1/4] killing running Vanilla.exe + any java holding vanilla.jar
taskkill /F /IM Vanilla.exe >nul 2>&1
for /f "tokens=2 delims=," %%P in ('wmic process where "name='javaw.exe' or name='java.exe'" get processid^,commandline /format:csv ^| findstr /I "vanilla.jar"') do (
    taskkill /F /PID %%P >nul 2>&1
)

REM ---- 2. remove the jpackage install if present ----
echo [2/4] uninstalling jpackage-installed Vanilla (if present)
for /f "tokens=2 delims==" %%I in ('wmic product where "Name='Vanilla'" get IdentifyingNumber /value 2^>nul') do (
    msiexec /x %%I /quiet /norestart
)
if exist "%LOCALAPPDATA%\Vanilla\Vanilla.exe" (
    REM user picked per-user install path — nuke the folder jpackage put it in
    rmdir /S /Q "%LOCALAPPDATA%\Vanilla\runtime" 2>nul
    del   /F /Q "%LOCALAPPDATA%\Vanilla\Vanilla.exe" 2>nul
)
if exist "C:\Program Files\Vanilla" rmdir /S /Q "C:\Program Files\Vanilla" 2>nul

REM ---- 3. remove the portable install + shortcuts ----
echo [3/4] removing portable install + shortcuts
del /F /Q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\Vanilla.lnk" 2>nul
rmdir /S /Q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\Vanilla" 2>nul
del /F /Q "%LOCALAPPDATA%\Vanilla\vanilla.jar" 2>nul
del /F /Q "%USERPROFILE%\Desktop\Vanilla.lnk" 2>nul

REM ---- 4. report ----
echo [4/4] done.
echo.
echo   kept: %%APPDATA%%\Vanilla\ (logs + session cache + saved config)
echo   to wipe those too: run CLEANER.bat
echo.
pause

@echo off
REM Vanilla uninstaller — removes the install + startup shortcut + any
REM running daemon. Keeps %APPDATA%\Vanilla (logs, session cache, saved
REM config) so a reinstall picks up where you left off.
REM
REM Use CLEANER.bat for a full wipe including logs and config.
setlocal EnableDelayedExpansion
title Vanilla Uninstaller
color 0F
echo.
echo   Removing Vanilla...
echo.

REM ---- 1. stop the daemon processes ----
echo [1/4] killing running Vanilla.exe + any java holding the vanilla jar
taskkill /F /IM Vanilla.exe        >nul 2>&1
taskkill /F /IM "Installer of Vanilla Client.exe" >nul 2>&1
powershell -NoProfile -Command ^
  "Get-CimInstance Win32_Process -Filter \"Name='javaw.exe' or Name='java.exe'\" | Where-Object { $_.CommandLine -match 'vanilla' } | ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue } catch {} }"

REM ---- 2. uninstall the jpackage install via its own registered uninstaller ----
echo [2/4] running the registered uninstaller (if present)
powershell -NoProfile -Command ^
  "$keys = @('HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall', 'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall', 'HKLM:\Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall');" ^
  "foreach ($k in $keys) { if (Test-Path $k) { Get-ChildItem $k | ForEach-Object { try { $p = Get-ItemProperty $_.PSPath; if ($p.DisplayName -like 'Vanilla*') { $u = $p.UninstallString; $q = $p.QuietUninstallString; $cmd = if ($q) { $q } else { $u + ' /quiet /norestart' }; if ($cmd) { Start-Process -FilePath 'cmd.exe' -ArgumentList '/c',$cmd -Wait -NoNewWindow -ErrorAction SilentlyContinue } } } catch {} } } }"

REM ---- 3. remove remaining install dirs + shortcuts ----
echo [3/4] removing install dirs + shortcuts
if exist "%LOCALAPPDATA%\Vanilla\Vanilla.exe" del /F /Q "%LOCALAPPDATA%\Vanilla\Vanilla.exe" 2>nul
if exist "%LOCALAPPDATA%\Vanilla\app"         rmdir /S /Q "%LOCALAPPDATA%\Vanilla\app" 2>nul
if exist "%LOCALAPPDATA%\Vanilla\runtime"     rmdir /S /Q "%LOCALAPPDATA%\Vanilla\runtime" 2>nul
if exist "C:\Program Files\Vanilla"           rmdir /S /Q "C:\Program Files\Vanilla" 2>nul
del /F /Q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\Vanilla.lnk" 2>nul
rmdir /S /Q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\Vanilla" 2>nul
del /F /Q "%USERPROFILE%\Desktop\Vanilla.lnk" 2>nul

echo [4/4] done.
echo.
echo   kept: %%APPDATA%%\Vanilla\ (logs + session cache + saved config)
echo   to wipe those too: run CLEANER.bat
echo.
pause

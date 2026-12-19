@echo off
REM Vanilla cleaner — scorched earth. Removes every trace of Vanilla from
REM this user account: install, logs, session cache, keys, startup entries,
REM registry uninstall records, shortcuts, and any stray javaw processes
REM still holding the jar.
REM
REM Does NOT touch Minecraft, mods, worlds, or saves.
REM Does NOT un-inject a running Minecraft — close Minecraft first.
setlocal
title Vanilla Cleaner
color 0C
echo.
echo   ######################################
echo   #           VANILLA CLEANER          #
echo   #   removes every known trace from   #
echo   #           this user account        #
echo   ######################################
echo.
set /p CONF=Type YES to proceed:
if /I not "%CONF%"=="YES" (echo aborted. & pause & exit /b 0)

REM ---- 1. processes ----
echo [1/7] killing processes
taskkill /F /IM Vanilla.exe >nul 2>&1
for /f "tokens=2 delims=," %%P in ('wmic process where "name='javaw.exe' or name='java.exe'" get processid^,commandline /format:csv ^| findstr /I "vanilla"') do (
    taskkill /F /PID %%P >nul 2>&1
)

REM ---- 2. jpackage install (msi-managed) ----
echo [2/7] uninstalling jpackage MSI/EXE install (if any)
for /f "tokens=2 delims==" %%I in ('wmic product where "Name='Vanilla'" get IdentifyingNumber /value 2^>nul') do (
    msiexec /x %%I /quiet /norestart
)

REM ---- 3. install dirs ----
echo [3/7] removing install dirs
rmdir /S /Q "C:\Program Files\Vanilla"     2>nul
rmdir /S /Q "%LOCALAPPDATA%\Vanilla"       2>nul

REM ---- 4. config / logs / session / keys ----
echo [4/7] removing config, logs, session cache, keys
rmdir /S /Q "%APPDATA%\Vanilla"            2>nul

REM ---- 5. shortcuts ----
echo [5/7] removing shortcuts
del   /F /Q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup\Vanilla.lnk" 2>nul
rmdir /S /Q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\Vanilla"             2>nul
del   /F /Q "%USERPROFILE%\Desktop\Vanilla.lnk"                                   2>nul
del   /F /Q "%PUBLIC%\Desktop\Vanilla.lnk"                                        2>nul

REM ---- 6. registry (uninstall entries, run-at-login) ----
echo [6/7] removing registry entries
reg delete "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\Vanilla" /f >nul 2>&1
reg delete "HKLM\Software\Microsoft\Windows\CurrentVersion\Uninstall\Vanilla" /f >nul 2>&1
reg delete "HKCU\Software\Microsoft\Windows\CurrentVersion\Run" /v Vanilla /f >nul 2>&1
reg delete "HKLM\Software\Microsoft\Windows\CurrentVersion\Run" /v Vanilla /f >nul 2>&1
reg delete "HKCU\Software\Vanilla"                                /f >nul 2>&1
reg delete "HKLM\Software\Vanilla"                                /f >nul 2>&1

REM ---- 7. any orphan temp files ----
echo [7/7] sweeping temp
del /F /Q "%TEMP%\vanilla-*.log" 2>nul
del /F /Q "%TEMP%\vanilla-*.jar" 2>nul

echo.
echo   done. nothing of Vanilla should remain on this account.
echo.
echo   note: if Minecraft was running with the agent injected, it is still
echo         running in that process — close Minecraft to drop it.
echo.
pause

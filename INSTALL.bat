@echo off
REM ============================================================
REM  Vanilla — one-double-click installer.
REM  Double-click this file in Explorer. Does the whole thing:
REM    - checks for / finds the JDK
REM    - builds the jar if missing
REM    - installs the daemon to %LOCALAPPDATA%\Vanilla
REM    - creates a login-startup shortcut
REM    - launches it
REM ============================================================
setlocal EnableDelayedExpansion
title Vanilla Installer
color 0F

echo.
echo   ######################################
echo   #           VANILLA CLIENT           #
echo   #            INSTALLER               #
echo   ######################################
echo.

set ROOT=%~dp0
set JDK_CACHE=%ROOT%build\deps\jdk

REM --- 1. find / set a JDK ------------------------------------
where javac >nul 2>&1
if not errorlevel 1 (
    for /f "delims=" %%I in ('where javac') do set FOUND_JAVAC=%%I
    for %%I in ("!FOUND_JAVAC!\..\..") do set JAVA_HOME=%%~fI
    echo [1/5] found JDK at !JAVA_HOME!
    goto :have_jdk
)

REM try the one you extracted into Downloads
set DLJDK=C:\Users\%USERNAME%\Downloads\OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2\jdk-21.0.13.1+2
if exist "%DLJDK%\bin\javac.exe" (
    set JAVA_HOME=%DLJDK%
    echo [1/5] using JDK in Downloads: !JAVA_HOME!
    goto :have_jdk
)

REM search LOCALAPPDATA and Program Files for any JDK 21
for /d %%D in ("%LOCALAPPDATA%\*jdk*" "C:\Program Files\Java\*" "C:\Program Files\Eclipse Adoptium\*") do (
    if exist "%%~fD\bin\javac.exe" (
        set JAVA_HOME=%%~fD
        echo [1/5] discovered JDK at !JAVA_HOME!
        goto :have_jdk
    )
)

echo.
echo [1/5] NO JDK found. Opening Adoptium download page for you...
start "" "https://adoptium.net/temurin/releases/?version=21^&os=windows^&arch=x64^&package=jdk"
echo        Download the ".msi", run it (tick "Set JAVA_HOME"),
echo        then re-run this installer.
pause
exit /b 1

:have_jdk
set PATH=%JAVA_HOME%\bin;%PATH%

REM --- 2. build the jar ---------------------------------------
if exist "%ROOT%build\libs\vanilla-all-1.0.0.jar" (
    echo [2/5] jar already built: build\libs\vanilla-all-1.0.0.jar
) else (
    echo [2/5] building...
    call "%ROOT%build.bat"
    if errorlevel 1 (
        echo        build failed. scroll up for the error.
        pause
        exit /b 1
    )
)

REM --- 3. install to LocalAppData ------------------------------
set INSTDIR=%LOCALAPPDATA%\Vanilla
if not exist "%INSTDIR%" mkdir "%INSTDIR%"
copy /Y "%ROOT%build\libs\vanilla-all-1.0.0.jar" "%INSTDIR%\vanilla.jar" >nul
echo [3/5] installed to %INSTDIR%\vanilla.jar

REM --- 4. startup shortcut ------------------------------------
set STARTUP=%APPDATA%\Microsoft\Windows\Start Menu\Programs\Startup
set SHORTCUT=%STARTUP%\Vanilla.lnk
powershell -NoProfile -Command ^
  "$w = New-Object -ComObject WScript.Shell; " ^
  "$s = $w.CreateShortcut('%SHORTCUT%'); " ^
  "$s.TargetPath = '%JAVA_HOME%\bin\javaw.exe'; " ^
  "$s.Arguments = '-jar \"%INSTDIR%\vanilla.jar\"'; " ^
  "$s.WorkingDirectory = '%INSTDIR%'; " ^
  "$s.IconLocation = '%JAVA_HOME%\bin\javaw.exe'; " ^
  "$s.Save()"
echo [4/5] startup shortcut created (runs on login)

REM --- 5. launch now -------------------------------------------
start "" "%JAVA_HOME%\bin\javaw.exe" -jar "%INSTDIR%\vanilla.jar"
echo [5/5] daemon started. look for the "V" in your system tray.
echo.
echo   Launch Minecraft 26.4 — Vanilla will auto-inject within 2 seconds.
echo   In-game: F9 for menu, End to kill.
echo.
pause

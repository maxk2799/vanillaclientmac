@echo off
REM Build a native Vanilla.exe (plus bundled JRE) via jpackage app-image.
REM Output: build\dist\Vanilla\Vanilla.exe — double-click to run, no Java install needed on the target machine.

setlocal EnableDelayedExpansion
set ROOT=%~dp0

REM --- 1. locate JDK (needs jpackage, which ships with JDK 17+) ----------
where jpackage >nul 2>&1
if not errorlevel 1 goto :have_jpackage

set DLJDK=C:\Users\%USERNAME%\Downloads\OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2\jdk-21.0.13.1+2
if exist "%DLJDK%\bin\jpackage.exe" (
    set JAVA_HOME=%DLJDK%
    set PATH=%JAVA_HOME%\bin;%PATH%
    goto :have_jpackage
)
echo [vanilla] jpackage not found. Install JDK 21+ first.
pause
exit /b 1

:have_jpackage

REM --- 2. make sure the fat jar exists ------------------------------------
if not exist "%ROOT%build\libs\vanilla-all-1.0.0.jar" (
    echo [vanilla] jar not built yet — running build.bat first.
    call "%ROOT%build.bat"
    if errorlevel 1 (echo build failed & pause & exit /b 1)
)

REM --- 3. clean dist dir --------------------------------------------------
if exist "%ROOT%build\dist" rmdir /S /Q "%ROOT%build\dist"
mkdir "%ROOT%build\dist"

REM --- 4. invoke jpackage -------------------------------------------------
jpackage ^
    --type app-image ^
    --name Vanilla ^
    --app-version 1.0.0 ^
    --vendor Vanilla ^
    --description "Vanilla Client" ^
    --dest "%ROOT%build\dist" ^
    --input "%ROOT%build\libs" ^
    --main-jar vanilla-all-1.0.0.jar ^
    --main-class com.vanilla.loader.Loader ^
    --java-options -Xms64m ^
    --java-options -Xmx256m ^
    --win-console false
if errorlevel 1 (echo [vanilla] jpackage failed & pause & exit /b 1)

echo.
echo [vanilla] built: %ROOT%build\dist\Vanilla\Vanilla.exe
echo [vanilla] double-click that to run the daemon. everything it needs is in the Vanilla folder.
echo.
pause

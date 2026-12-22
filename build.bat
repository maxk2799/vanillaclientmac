@echo off
REM Plain javac build - no Gradle needed. Produces build\libs\vanilla-all-1.0.0.jar.
REM Pulls ASM + Netty from Maven Central the first time.

setlocal EnableDelayedExpansion
set ROOT=%~dp0
set OUT=%ROOT%build
set CLASSES=%OUT%\classes
set LIBS=%OUT%\libs
set DEPS=%OUT%\deps

if exist "%CLASSES%" rd /s /q "%CLASSES%"
mkdir "%CLASSES%"
if not exist "%LIBS%"    mkdir "%LIBS%"
if not exist "%DEPS%"    mkdir "%DEPS%"

REM --- check JDK ---
where javac >nul 2>&1
if errorlevel 1 (
    echo.
    echo [vanilla] javac not found. install JDK 21 from
    echo    https://adoptium.net/temurin/releases/?version=21
    echo and reopen this powershell window.
    exit /b 1
)

REM --- fetch deps ---
set ASM_VERSION=9.11.1
call :fetch asm           asm           %ASM_VERSION%
call :fetch asm-tree      asm-tree      %ASM_VERSION%
call :fetch asm-commons   asm-commons   %ASM_VERSION%
call :fetch asm-util      asm-util      %ASM_VERSION%

set CP=%DEPS%\asm-%ASM_VERSION%.jar;%DEPS%\asm-tree-%ASM_VERSION%.jar;%DEPS%\asm-commons-%ASM_VERSION%.jar;%DEPS%\asm-util-%ASM_VERSION%.jar

REM --- compile ---
dir /s /b "%ROOT%src\main\java\*.java" > "%OUT%\sources.txt"
javac --release 21 -d "%CLASSES%" -cp "%CP%" @"%OUT%\sources.txt"
if errorlevel 1 (echo [vanilla] compile failed & exit /b 1)

REM --- unpack deps into classes dir so they end up in the fat jar ---
pushd "%CLASSES%"
for %%N in (asm-%ASM_VERSION%.jar asm-tree-%ASM_VERSION%.jar asm-commons-%ASM_VERSION%.jar asm-util-%ASM_VERSION%.jar) do (
    "%JAVA_HOME%\bin\jar.exe" xf "%DEPS%\%%N"
)
if exist module-info.class del /q module-info.class
rd /s /q META-INF 2>nul
popd

REM --- write manifest + jar ---
(
    echo Manifest-Version: 1.0
    echo Main-Class: com.vanilla.loader.Loader
    echo Premain-Class: com.vanilla.agent.VanillaAgent
    echo Agent-Class: com.vanilla.agent.VanillaAgent
    echo Launcher-Agent-Class: com.vanilla.agent.VanillaAgent
    echo Can-Redefine-Classes: true
    echo Can-Retransform-Classes: true
) > "%OUT%\manifest.mf"

"%JAVA_HOME%\bin\jar.exe" cfm "%LIBS%\vanilla-all-1.0.0.jar" "%OUT%\manifest.mf" -C "%CLASSES%" .
echo.
echo [vanilla] built %LIBS%\vanilla-all-1.0.0.jar
endlocal
exit /b 0

REM =====================================================================
REM :fetch artifactId fileBase version [groupPath]
REM   group defaults to org/ow2/asm
REM =====================================================================
:fetch
set ARTIFACT=%~1
set BASE=%~2
set VERSION=%~3
set GROUP=%~4
if "%GROUP%"=="" set GROUP=org/ow2/asm
set FILENAME=%BASE%-%VERSION%.jar
if exist "%DEPS%\%FILENAME%" goto :eof
echo [vanilla] fetching %FILENAME%
set URL=https://repo1.maven.org/maven2/%GROUP%/%ARTIFACT%/%VERSION%/%FILENAME%
powershell -NoProfile -Command "Invoke-WebRequest -Uri '%URL%' -OutFile '%DEPS%\%FILENAME%'"
if errorlevel 1 (
    echo [vanilla] download failed for %URL%
    exit /b 1
)
goto :eof

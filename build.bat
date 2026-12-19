@echo off
REM Plain javac build — no Gradle needed. Produces build\libs\vanilla-all-1.0.0.jar.
REM Pulls ASM + Netty from Maven Central the first time.

setlocal EnableDelayedExpansion
set ROOT=%~dp0
set OUT=%ROOT%build
set CLASSES=%OUT%\classes
set LIBS=%OUT%\libs
set DEPS=%OUT%\deps

if not exist "%CLASSES%" mkdir "%CLASSES%"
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
call :fetch asm           asm           9.7
call :fetch asm-tree      asm-tree      9.7
call :fetch asm-commons   asm-commons   9.7
call :fetch asm-util      asm-util      9.7

set CP=%DEPS%\asm-9.7.jar;%DEPS%\asm-tree-9.7.jar;%DEPS%\asm-commons-9.7.jar;%DEPS%\asm-util-9.7.jar

REM --- compile ---
dir /s /b "%ROOT%src\main\java\*.java" > "%OUT%\sources.txt"
javac --release 21 -d "%CLASSES%" -cp "%CP%" @"%OUT%\sources.txt"
if errorlevel 1 (echo [vanilla] compile failed & exit /b 1)

REM --- unpack deps into classes dir so they end up in the fat jar ---
pushd "%CLASSES%"
for %%J in ("%DEPS%\*.jar") do (
    "%JAVA_HOME%\bin\jar.exe" xf "%%J"
)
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

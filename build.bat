@echo off
REM Plain javac build — no Gradle needed. Produces build\libs\vanilla-all.jar.
REM Pulls ASM from Maven Central the first time.

setlocal
set ROOT=%~dp0
set OUT=%ROOT%build
set CLASSES=%OUT%\classes
set LIBS=%OUT%\libs
set DEPS=%OUT%\deps

if not exist "%CLASSES%" mkdir "%CLASSES%"
if not exist "%LIBS%"    mkdir "%LIBS%"
if not exist "%DEPS%"    mkdir "%DEPS%"

REM --- fetch ASM once ---
for %%J in (asm-9.7.jar asm-tree-9.7.jar asm-commons-9.7.jar asm-util-9.7.jar) do (
    if not exist "%DEPS%\%%J" (
        echo [vanilla] fetching %%J
        powershell -Command "Invoke-WebRequest -Uri https://repo1.maven.org/maven2/org/ow2/asm/%%~nJ/9.7/%%J -OutFile '%DEPS%\%%J'"
    )
)
REM --- fetch Netty (compile only — MC provides it at runtime) ---
if not exist "%DEPS%\netty-all-4.1.100.Final.jar" (
    echo [vanilla] fetching netty-all
    powershell -Command "Invoke-WebRequest -Uri https://repo1.maven.org/maven2/io/netty/netty-all/4.1.100.Final/netty-all-4.1.100.Final.jar -OutFile '%DEPS%\netty-all-4.1.100.Final.jar'"
)

REM --- compile ---
set CP=%DEPS%\asm-9.7.jar;%DEPS%\asm-tree-9.7.jar;%DEPS%\asm-commons-9.7.jar;%DEPS%\asm-util-9.7.jar;%DEPS%\netty-all-4.1.100.Final.jar
dir /s /b "%ROOT%src\main\java\*.java" > "%OUT%\sources.txt"
javac --release 21 -d "%CLASSES%" -cp "%CP%" @"%OUT%\sources.txt"
if errorlevel 1 (echo compile failed & exit /b 1)

REM --- build fat jar ---
cd "%CLASSES%"
for %%J in ("%DEPS%\*.jar") do (
    "%JAVA_HOME%\bin\jar.exe" xf "%%J"
)
rd /s /q META-INF 2>nul
cd "%ROOT%"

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
echo [vanilla] built %LIBS%\vanilla-all-1.0.0.jar
endlocal

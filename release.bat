@echo off
setlocal enabledelayedexpansion

set VERSION=%1
if "%VERSION%"=="" set VERSION=1.0.0

echo === Building release version %VERSION% ===

set JAR_NAME=vanilla-all-%VERSION%.jar

REM Build the fat jar
echo === Building fat jar ===
call gradle wrapper --gradle-version 8.10
call .\gradlew.bat fatJar --no-daemon -PreleaseVersion=%VERSION%

if not exist "build\libs\%JAR_NAME%" (
    echo Error: Jar not found
    exit /b 1
)
echo Built: build\libs\%JAR_NAME%

REM Create release directory
mkdir release 2>nul
cd release

REM Build Windows EXE installer (requires WiX Toolset v3)
echo === Building Windows EXE installer ===
jpackage ^
  --type exe ^
  --name Vanilla ^
  --app-version %VERSION% ^
  --vendor Vanilla ^
  --description "Vanilla Client" ^
  --dest . ^
  --input ..\build\libs ^
  --main-jar %JAR_NAME% ^
  --main-class com.vanilla.loader.Loader ^
  --win-dir-chooser ^
  --win-menu ^
  --win-menu-group Vanilla ^
  --win-shortcut ^
  --win-per-user-install ^
  --win-upgrade-uuid 8e1b1e78-7e34-4a89-9f0b-6b2db9148f1a ^
  --add-modules java.base,java.desktop,java.management,java.net.http,java.naming,jdk.attach,jdk.management,jdk.unsupported,jdk.crypto.ec,jdk.crypto.cryptoki ^
  --java-options -Xms64m ^
  --java-options -Xmx256m ^
  --java-options -Dvanilla.version=%VERSION% ^
  --java-options -Dhttps.protocols=TLSv1.3,TLSv1.2

echo Built: Vanilla-*.exe

REM Build Windows portable (app-image)
echo === Building Windows portable ===
jpackage ^
  --type app-image ^
  --name Vanilla ^
  --app-version %VERSION% ^
  --vendor Vanilla ^
  --description "Vanilla Client" ^
  --dest . ^
  --input ..\build\libs ^
  --main-jar %JAR_NAME% ^
  --main-class com.vanilla.loader.Loader ^
  --win-console false ^
  --add-modules java.base,java.desktop,java.management,java.net.http,java.naming,jdk.attach,jdk.management,jdk.unsupported,jdk.crypto.ec,jdk.crypto.cryptoki ^
  --java-options -Xms64m ^
  --java-options -Xmx256m ^
  --java-options -Dvanilla.version=%VERSION%

REM Zip the portable version
if exist "Vanilla" (
    echo === Creating portable zip ===
    powershell -Command "Compress-Archive -Path Vanilla -DestinationPath Vanilla-portable-windows-x64-%VERSION%.zip -Force"
    echo Built: Vanilla-portable-windows-x64-%VERSION%.zip
)

REM List all built artifacts
echo === Release artifacts ===
dir /b *.exe *.zip Vanilla 2>nul

echo.
echo === Build complete ===
echo Windows EXE: Vanilla-%VERSION%-windows-x64.exe
echo Windows Portable: Vanilla-portable-windows-x64-%VERSION%.zip
echo.
echo For macOS builds, run release.sh on a Mac or use GitHub Actions.

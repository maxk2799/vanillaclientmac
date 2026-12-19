@echo off
REM One-click build. Points JAVA_HOME at the JDK you extracted into Downloads,
REM then runs build.bat.
set JAVA_HOME=C:\Users\toywo\Downloads\OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2\jdk-21.0.13.1+2
set PATH=%JAVA_HOME%\bin;%PATH%
echo [vanilla] JAVA_HOME=%JAVA_HOME%
javac -version
if errorlevel 1 (
    echo [vanilla] javac still not working — check JDK path above.
    pause
    exit /b 1
)
call "%~dp0build.bat"
pause

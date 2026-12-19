@echo off
REM One-click daemon launcher. Uses the JDK you extracted into Downloads.
set JAVA_HOME=C:\Users\toywo\Downloads\OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2\jdk-21.0.13.1+2
"%JAVA_HOME%\bin\java.exe" -jar "%~dp0build\libs\vanilla-all-1.0.0.jar"
pause

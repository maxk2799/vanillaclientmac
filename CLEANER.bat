@echo off
REM Vanilla cleaner — scorched earth. Removes every trace of Vanilla from
REM this user account: install, logs, session cache, keys, startup entries,
REM registry uninstall records, shortcuts, and any stray java processes
REM still holding the jar.
REM
REM Modern Windows (10/11 incl. 24H2+): uses PowerShell Get-CimInstance
REM for the parts where wmic was removed.
REM
REM Does NOT touch Minecraft, mods, worlds, or saves.
REM Does NOT un-inject a running Minecraft — close Minecraft first.
setlocal EnableDelayedExpansion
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
taskkill /F /IM Vanilla.exe        >nul 2>&1
taskkill /F /IM "Installer of Vanilla Client.exe" >nul 2>&1
powershell -NoProfile -Command ^
  "Get-CimInstance Win32_Process -Filter \"Name='javaw.exe' or Name='java.exe'\" | Where-Object { $_.CommandLine -match 'vanilla' } | ForEach-Object { try { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue } catch {} }"

REM ---- 2. jpackage install (msi-managed) — look it up in the registry, not wmic ----
echo [2/7] uninstalling jpackage install (if any)
powershell -NoProfile -Command ^
  "$keys = @('HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall', 'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall', 'HKLM:\Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall');" ^
  "foreach ($k in $keys) { if (Test-Path $k) { Get-ChildItem $k | ForEach-Object { try { $p = Get-ItemProperty $_.PSPath; if ($p.DisplayName -like 'Vanilla*') { $u = $p.UninstallString; $q = $p.QuietUninstallString; $cmd = if ($q) { $q } else { $u + ' /quiet /norestart' }; if ($cmd) { Start-Process -FilePath 'cmd.exe' -ArgumentList '/c',$cmd -Wait -NoNewWindow -ErrorAction SilentlyContinue } } } catch {} } } }"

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

REM ---- 6. registry (uninstall entries, run-at-login, app config) ----
echo [6/7] removing registry entries
powershell -NoProfile -Command ^
  "$targets = @('HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall','HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall','HKLM:\Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall');" ^
  "foreach ($k in $targets) { if (Test-Path $k) { Get-ChildItem $k | ForEach-Object { try { $p = Get-ItemProperty $_.PSPath; if ($p.DisplayName -like 'Vanilla*') { Remove-Item $_.PSPath -Recurse -Force -ErrorAction SilentlyContinue } } catch {} } } };" ^
  "try { Remove-ItemProperty -Path 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run' -Name Vanilla -ErrorAction SilentlyContinue } catch {};" ^
  "try { Remove-ItemProperty -Path 'HKLM:\Software\Microsoft\Windows\CurrentVersion\Run' -Name Vanilla -ErrorAction SilentlyContinue } catch {};" ^
  "try { Remove-Item -Path 'HKCU:\Software\Vanilla' -Recurse -Force -ErrorAction SilentlyContinue } catch {};" ^
  "try { Remove-Item -Path 'HKLM:\Software\Vanilla' -Recurse -Force -ErrorAction SilentlyContinue } catch {}"

REM ---- 7. any orphan temp files ----
echo [7/7] sweeping temp
del /F /Q "%TEMP%\vanilla-*.log" 2>nul
del /F /Q "%TEMP%\vanilla-*.jar" 2>nul
del /F /Q "%TEMP%\vanilla-update-*.exe" 2>nul

echo.
echo   done. nothing of Vanilla should remain on this account.
echo.
echo   note: if Minecraft was running with the agent injected, it is still
echo         running in that process — close Minecraft to drop it.
echo.
pause

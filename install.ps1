#  Vanilla install helper.
#  If you produced the jpackage installer EXE with `gradlew installer`, run
#  that instead of this script — it's the full Windows installer with Add/
#  Remove-Programs entry, start-menu group and uninstaller.
#
#  This script is for the portable path: drops the fat jar into %LOCALAPPDATA%,
#  registers a startup shortcut so the tray daemon auto-runs on login, and
#  tells you where it went.

$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$fatJar      = Get-ChildItem "$projectRoot\build\libs\vanilla-all-*.jar" | Select-Object -First 1
if (-not $fatJar) { throw "fat jar not found — run 'gradlew fatJar' first." }

$installDir = "$env:LOCALAPPDATA\Vanilla"
if (-not (Test-Path $installDir)) { New-Item -ItemType Directory -Path $installDir | Out-Null }
Copy-Item $fatJar.FullName -Destination "$installDir\vanilla.jar" -Force
Write-Host "[vanilla] installed to $installDir\vanilla.jar"

# startup shortcut — runs javaw.exe (no console) with the fat jar as arg
$javaw = Join-Path $env:JAVA_HOME 'bin\javaw.exe'
if (-not (Test-Path $javaw)) { $javaw = (Get-Command javaw.exe).Source }

$startup = "$env:APPDATA\Microsoft\Windows\Start Menu\Programs\Startup"
$shortcut = "$startup\Vanilla.lnk"

$wsh = New-Object -ComObject WScript.Shell
$lnk = $wsh.CreateShortcut($shortcut)
$lnk.TargetPath = $javaw
$lnk.Arguments  = "-jar `"$installDir\vanilla.jar`""
$lnk.WorkingDirectory = $installDir
$lnk.IconLocation     = $javaw
$lnk.Save()

Write-Host "[vanilla] startup shortcut created: $shortcut"
Write-Host "[vanilla] starting the daemon now..."
Start-Process $javaw -ArgumentList "-jar `"$installDir\vanilla.jar`"" -WorkingDirectory $installDir

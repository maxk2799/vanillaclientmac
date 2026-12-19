#  Vanilla uninstall helper (portable path only; the jpackage installer has
#  its own Add/Remove-Programs entry).
$ErrorActionPreference = 'SilentlyContinue'

Get-Process javaw -ErrorAction SilentlyContinue | Where-Object {
    $_.CommandLine -match 'vanilla\.jar'
} | ForEach-Object { Stop-Process -Id $_.Id -Force }

Remove-Item "$env:APPDATA\Microsoft\Windows\Start Menu\Programs\Startup\Vanilla.lnk" -Force
Remove-Item "$env:LOCALAPPDATA\Vanilla" -Recurse -Force
Write-Host "[vanilla] removed."

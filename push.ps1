# Vanilla — one-shot: install gh (if missing), auth (opens a browser once),
# create a private repo on your account, push the existing commit.
#
# Run from PowerShell:
#   cd C:\Users\toywo\VanillaClient
#   .\push.ps1

$ErrorActionPreference = 'Stop'
$ProgressPreference    = 'SilentlyContinue'

Set-Location -Path (Split-Path -Parent $MyInvocation.MyCommand.Path)

function Have($exe) { [bool](Get-Command $exe -ErrorAction SilentlyContinue) }

# --- 1. gh ---
if (-not (Have 'gh')) {
    Write-Host "[vanilla] installing GitHub CLI via winget..."
    winget install --id GitHub.cli --silent --accept-package-agreements --accept-source-agreements
    # winget may install into a path PowerShell hasn't picked up yet
    $ghDir = "$env:LOCALAPPDATA\Programs\GitHub CLI"
    if (Test-Path "$ghDir\gh.exe") { $env:Path = "$ghDir;$env:Path" }
    if (-not (Have 'gh')) {
        Write-Host "[vanilla] gh still not on PATH. Open a new PowerShell window after winget and re-run this script." -ForegroundColor Yellow
        exit 1
    }
}

# --- 2. auth ---
$auth = (gh auth status 2>&1) -join "`n"
if ($LASTEXITCODE -ne 0 -or $auth -notmatch 'Logged in') {
    Write-Host "[vanilla] opening GitHub auth in your browser..."
    gh auth login --git-protocol https --hostname github.com --web
}

# --- 3. repo + push ---
$repo = 'VanillaClient'
$existing = gh repo view $repo 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Host "[vanilla] creating private repo $repo..."
    gh repo create $repo --private --source=. --remote=origin --push `
        --description "Minecraft Java 26.x injectable client — JVM agent via Attach API. Windows + macOS."
} else {
    Write-Host "[vanilla] repo $repo already exists — pushing current branch..."
    $me = (gh api user --jq '.login').Trim()
    git remote remove origin 2>$null
    git remote add origin "https://github.com/$me/$repo.git"
    git push -u origin main
}

Write-Host ""
Write-Host "[vanilla] done. repo URL:"
gh repo view --json url --jq .url

# Starts Infoveri backend and frontend in separate PowerShell windows for local dev.
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$BackendDir = Join-Path $Root "dms-backend"
$FrontendDir = Join-Path $Root "frontend"

# Load root .env if present so the backend picks up DB/Supabase/JWT variables.
$RootEnv = Join-Path $Root ".env"
if (Test-Path $RootEnv) {
    Get-Content $RootEnv | ForEach-Object {
        if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
            [System.Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), "Process")
        }
    }
}

Write-Host "Starting Infoveri backend on http://localhost:8080 ..." -ForegroundColor Cyan
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$BackendDir'; .\mvnw.cmd spring-boot:run"

Write-Host "Starting Infoveri frontend on http://localhost:5173 ..." -ForegroundColor Cyan
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$FrontendDir'; npm run dev"

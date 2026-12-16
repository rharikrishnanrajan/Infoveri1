# Builds and tests both backend and frontend from the monorepo root.
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot

Write-Host "==> Building and testing dms-backend (Maven verify)..." -ForegroundColor Cyan
Push-Location (Join-Path $Root "dms-backend")
try {
    .\mvnw.cmd -B clean verify
    if ($LASTEXITCODE -ne 0) { throw "Backend build/tests failed." }
} finally {
    Pop-Location
}

Write-Host "==> Building and testing frontend (npm ci, build, test)..." -ForegroundColor Cyan
Push-Location (Join-Path $Root "frontend")
try {
    npm ci
    if ($LASTEXITCODE -ne 0) { throw "Frontend npm ci failed." }
    npm run build
    if ($LASTEXITCODE -ne 0) { throw "Frontend build failed." }
    npm test
    if ($LASTEXITCODE -ne 0) { throw "Frontend tests failed." }
} finally {
    Pop-Location
}

Write-Host "==> All builds and tests passed." -ForegroundColor Green

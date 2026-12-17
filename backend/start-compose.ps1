$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
& (Join-Path $PSScriptRoot 'init-env.ps1')
if ($LASTEXITCODE -and $LASTEXITCODE -ne 0) { throw 'Environment initialization failed' }
Push-Location $root
try {
    docker info *> $null
    if ($LASTEXITCODE -ne 0) { throw 'Start Docker Desktop, wait for the engine, then run this script again.' }
    docker compose --env-file .env -f backend/docker-compose.yml up -d --build --wait --wait-timeout 360
    if ($LASTEXITCODE -ne 0) { throw 'Compose failed. Inspect: docker compose --env-file .env -f backend/docker-compose.yml logs' }
    $settings = @{}
    Get-Content -LiteralPath (Join-Path $root '.env') | ForEach-Object {
        if ($_ -match '^([^#=]+)=(.*)$') { $settings[$matches[1]] = $matches[2] }
    }
    $port = if ($settings['APP_PORT']) { $settings['APP_PORT'] } else { '8080' }
    Write-Host "Web: http://localhost:$port/"
    Write-Host "Swagger: http://localhost:$port/swagger-ui.html"
    Write-Host "Health: http://localhost:$port/actuator/health"
    Write-Host 'Admin temporary credentials: root .env. Change the password on first login.'
} finally { Pop-Location }

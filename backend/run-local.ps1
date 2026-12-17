# Run the same backend against a separately prepared local KR3 database.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'
if (-not (Test-Path -LiteralPath $envFile)) { & (Join-Path $PSScriptRoot 'init-env.ps1') }
Get-Content -LiteralPath $envFile | ForEach-Object {
    if ($_ -match '^([^#=]+)=(.*)$') { [Environment]::SetEnvironmentVariable($matches[1],$matches[2],'Process') }
}
if (-not $env:SPRING_DATASOURCE_URL) { $env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:$($env:POSTGRES_PORT)/$($env:POSTGRES_DB)" }
Push-Location $root
try {
    mvn -f backend/pom.xml spring-boot:run
    if ($LASTEXITCODE -ne 0) { throw 'Backend failed' }
} finally { Pop-Location }

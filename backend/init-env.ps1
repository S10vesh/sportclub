$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$envPath = Join-Path $root '.env'
$mailPath = Join-Path $root 'mail.properties'
if (-not (Test-Path -LiteralPath $mailPath)) {
    Copy-Item -LiteralPath (Join-Path $root 'mail.properties.example') -Destination $mailPath
    Write-Host 'Created mail.properties template. Configure SMTP to enable registration emails.'
}
if (Test-Path -LiteralPath $envPath) {
    $content = Get-Content -LiteralPath $envPath -Raw
    if ($content -match '(?m)^JWT_SECRET_BASE64=' -and $content -match '(?m)^BOOTSTRAP_ADMIN_PASSWORD=') {
        Write-Host 'Existing .env preserved.'
        exit 0
    }
    throw 'Existing .env is incomplete. Add KR3 settings from .env.example; existing values will not be overwritten.'
}
# RandomNumberGenerator.Fill is unavailable in Windows PowerShell 5.1 / .NET Framework.
function New-CompatibleSecret([int]$length) {
    $bytes = New-Object byte[] $length
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($bytes)
}
$dbSecret = 'Db1!' + (New-CompatibleSecret 24)
$jwtSecret = New-CompatibleSecret 48
$adminSecret = 'Adm1!' + (New-CompatibleSecret 24)
$lines = @(
    'POSTGRES_DB=sportclub'
    'POSTGRES_USER=fitness_app'
    "POSTGRES_PASSWORD=$dbSecret"
    'POSTGRES_PORT=55432'
    'APP_PORT=8080'
    "JWT_SECRET_BASE64=$jwtSecret"
    'JWT_ISSUER=fitness-booking'
    'ACCESS_TOKEN_MINUTES=15'
    'REFRESH_TOKEN_DAYS=14'
    'BOOTSTRAP_ADMIN_EMAIL=admin@example.org'
    'BOOTSTRAP_ADMIN_NAME=Club Administrator'
    "BOOTSTRAP_ADMIN_PASSWORD=$adminSecret"
    'CORS_ALLOWED_ORIGINS=http://localhost:8080'
    'COOKIE_SECURE=false'
    'PERMANENT_DELETE_ENABLED=true'
    'SPRING_PROFILES_ACTIVE=demo'
    'YOOKASSA_SHOP_ID='
    'YOOKASSA_SECRET_KEY='
    'PAYMENT_PUBLIC_BASE_URL=http://localhost:8080'
)
[System.IO.File]::WriteAllLines($envPath, $lines, (New-Object System.Text.UTF8Encoding $false))
Write-Host 'Created root .env with random local secrets. Admin email and temporary password are in .env.'

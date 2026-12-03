param(
    [string] $OutputPath = "./backups/postgresql"
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $OutputPath | Out-Null
$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$file = Join-Path $OutputPath "application-$timestamp.dump"

docker compose exec -T postgres sh -lc 'pg_dump -Fc -U "$POSTGRES_USER" -d "$POSTGRES_DB"' > $file
if ($LASTEXITCODE -ne 0) {
    throw "PostgreSQL backup failed"
}
Write-Output "Backup created: $file"

param(
    [Parameter(Mandatory = $true)]
    [string] $BackupFile
)

$ErrorActionPreference = "Stop"
if (-not (Test-Path -LiteralPath $BackupFile)) {
    throw "Backup file not found"
}

Write-Warning "This restore replaces the application database contents."
docker compose exec -T postgres sh -lc 'pg_restore --clean --if-exists -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < $BackupFile
if ($LASTEXITCODE -ne 0) {
    throw "PostgreSQL restore failed"
}
Write-Output "Restore completed"

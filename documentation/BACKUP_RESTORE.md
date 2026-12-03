# Backup and restore

Backups use PostgreSQL custom format through Docker Compose.

Create:

```powershell
scripts\backup-postgres.ps1
```

Restore only in an authorized maintenance environment:

```powershell
scripts\restore-postgres.ps1 -BackupFile .\backups\postgresql\application-YYYYMMDD-HHMMSS.dump
```

The restore script does not provision credentials or bypass deletion tombstones. Production backups require encryption, expiration, access controls, restore drills and replay of deletion requests.

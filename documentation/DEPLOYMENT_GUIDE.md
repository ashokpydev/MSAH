# Deployment guide

Backend deployment is Docker-only. The normal workflow is Compose for development and externally managed container orchestration for production.

Before deployment:

1. Replace every development secret.
2. Configure managed TLS and secrets.
3. Run database migrations.
4. Disable mock providers.
5. Configure Redis/PostgreSQL persistence and backups.
6. Run security, migration, and integration tests.
7. Obtain explicit production authorization.

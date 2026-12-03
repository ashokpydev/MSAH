# Architecture

The backend is divided into Core API, private AI service, and Celery worker processes. PostgreSQL owns persistent domain records, Redis is an ephemeral broker/cache, and public knowledge remains separate from personal data.

Security-sensitive verdicts use deterministic rules. AI and external providers may explain or enrich evidence but do not make blocking or payment decisions.

The API uses bearer access tokens and rotating refresh tokens in local development. The current in-memory domain store is a development foundation; PostgreSQL migrations define the durable target schema and must be exercised in Docker.

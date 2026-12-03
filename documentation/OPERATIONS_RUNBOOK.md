# Operations runbook

Health endpoints report liveness/readiness. Readiness checks database and Redis.

On failure:

- Inspect container health and logs.
- Confirm database/Redis connectivity.
- Check request-correlated generic error records.
- Do not expose raw prompt, credential or incident content.
- Restart only stateless application containers.
- Restore PostgreSQL from an authorized backup and validate deletion tombstones.

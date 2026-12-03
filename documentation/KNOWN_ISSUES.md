# Known issues

- The in-memory store is not PostgreSQL-backed and does not provide durable service restarts.
- OTP verification uses the development challenge code and no delivery provider.
- Password and refresh-token work is development-oriented and must be replaced/validated with production secret and persistence controls.
- No real call screening, SMS, app/APK, device, network, threat, billing, family, or cloud integration is active.
- Docker and Android builds remain environment-blocked.
- Retention, deletion tombstones, RLS, backup restore, and signed reputation snapshots are not implemented.

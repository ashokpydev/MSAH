# Deployment guide

Backend deployment is Docker-only. The normal workflow is Compose for development and externally managed container orchestration for production.

Development runs open-source stand-ins for the proposed AWS services (Caddy, Valkey, SeaweedFS, Celery on Valkey, `.env`). They are configured through the same variables production will use. See [local cloud alternatives](engineering/local-cloud-alternatives.md) for the mapping and switch-over steps.

Before deployment:

1. Replace every development secret.
2. Configure managed TLS and secrets.
3. Run database migrations.
4. Disable mock providers.
5. Configure Redis/PostgreSQL persistence and backups.
6. Run security, migration, and integration tests.
7. Obtain explicit production authorization.

## Home-network development deployment (2026-12-08)

This serves the Docker stack to phones on the same Wi-Fi without a USB cable. It is a development deployment only. It is not production.

```powershell
./scripts/lan-gateway.ps1                     # detects the Wi-Fi IPv4; or -LanHost 192.168.1.3
cd mobile/android
./gradlew :app:installOnlineDebug -PbackendBaseUrl=https://<LAN IP>:8443 -PbackendCa=dev-ca/lan-root.crt
```

- **Exposure.**
  - The plain-HTTP gateway port (`8000`) is now bound to `127.0.0.1`, so it is no longer reachable from the network. The emulator (`10.0.2.2`) and `adb reverse` still work.
  - `docker-compose.lan.yml` adds an HTTPS listener bound to the Wi-Fi address only (`<LAN IP>:8443`).
  - The script refuses non-private addresses.
  - API routes are shared through `configuration/gateway/routes.caddy`, so admin routes and docs still return 404 on both listeners.
- **TLS.**
  - Caddy's local CA issues an IP-address certificate. The CA is kept in the `gateway-pki` volume.
  - The public root certificate is exported to `mobile/android/dev-ca/lan-root.crt`, which is git-ignored.
  - Android debug builds generate their network security config (`generateDevNetworkSecurityConfig`). That config trusts the CA for the LAN address only, allows cleartext only to `10.0.2.2` and `127.0.0.1`, and fails the build for any other plain-HTTP address.
  - Release builds trust system CAs only.
- **Firewall.** Docker Desktop's existing rules already allowed the phone to reach port 8443, so no rule was added. If a phone cannot connect, run the script elevated with `-AddFirewallRule`. That adds an inbound rule limited to `LocalSubnet`.
- **Limits.**
  - Development sign-in still uses the fixed code `1234`, so anyone on the same Wi-Fi could create a test account.
  - Never forward port 8443 on the router, and never run this on a shared or public network.
  - If DHCP gives the PC a new IP, rerun the script and rebuild the app.

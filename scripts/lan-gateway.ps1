<#
.SYNOPSIS
Serves the development backend to phones on the same home Wi-Fi over HTTPS.

.DESCRIPTION
Starts the Compose stack with docker-compose.lan.yml, waits for the HTTPS listener and
exports the gateway's local root CA to mobile/android/dev-ca/lan-root.crt (git-ignored) so
an Android debug build can trust it for this address only. Prints the Gradle command to
build the phone app against it. Development only: never forward the port on the router.

.PARAMETER LanHost
This computer's Wi-Fi IPv4 address. Detected from the "Wi-Fi" adapter when omitted.

.PARAMETER AddFirewallRule
Also adds an inbound Windows Firewall rule for the HTTPS port, limited to the local subnet.
Needs an elevated (administrator) PowerShell.
#>
param(
    [string] $LanHost,
    [int] $Port = 8443,
    [switch] $AddFirewallRule
)

$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)

if (-not $LanHost) {
    $LanHost = (Get-NetIPAddress -InterfaceAlias "Wi-Fi" -AddressFamily IPv4 -ErrorAction Stop |
        Where-Object { $_.PrefixOrigin -ne "WellKnown" } | Select-Object -First 1).IPAddress
}
if (-not ($LanHost -match '^(10|172\.(1[6-9]|2\d|3[01])|192\.168)\.')) {
    throw "LAN_HOST '$LanHost' is not a private IPv4 address. Refusing to expose the development API."
}

$env:LAN_HOST = $LanHost
$env:LAN_HTTPS_PORT = "$Port"
# Compose reports progress on stderr; judge success by the exit code only.
$ErrorActionPreference = "Continue"
docker compose -f docker-compose.yml -f docker-compose.lan.yml up -d --wait
$upExit = $LASTEXITCODE
$ErrorActionPreference = "Stop"
if ($upExit -ne 0) { throw "docker compose up failed" }

if ($AddFirewallRule) {
    $name = "Development API gateway (LAN HTTPS $Port)"
    if (-not (Get-NetFirewallRule -DisplayName $name -ErrorAction SilentlyContinue)) {
        New-NetFirewallRule -DisplayName $name -Direction Inbound -Protocol TCP -LocalPort $Port `
            -RemoteAddress LocalSubnet -Action Allow -Profile Any | Out-Null
    }
}

# Caddy creates its CA and the IP certificate at start-up; copy the public root cert once it
# exists. Native-command stderr is not treated as a terminating error in this loop.
$caDir = "mobile/android/dev-ca"
New-Item -ItemType Directory -Force -Path $caDir | Out-Null
$gateway = (docker compose -f docker-compose.yml -f docker-compose.lan.yml ps -q gateway).Trim()
$ErrorActionPreference = "Continue"
for ($i = 0; $i -lt 15; $i++) {
    docker cp "${gateway}:/data/caddy/pki/authorities/local/root.crt" "$caDir/lan-root.crt" *> $null
    if ($LASTEXITCODE -eq 0) { break }
    Start-Sleep -Seconds 1
}
$ErrorActionPreference = "Stop"
if (-not (Test-Path "$caDir/lan-root.crt")) { throw "Could not export the gateway root CA" }

Write-Output "HTTPS API on the home network: https://${LanHost}:$Port"
Write-Output "Root CA (public certificate only): $caDir/lan-root.crt"
Write-Output "Build the phone app (debug, online flavour):"
Write-Output "  cd mobile/android"
Write-Output "  ./gradlew :app:installOnlineDebug -PbackendBaseUrl=https://${LanHost}:$Port -PbackendCa=dev-ca/lan-root.crt"

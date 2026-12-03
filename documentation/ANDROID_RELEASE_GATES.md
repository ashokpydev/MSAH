# Android release gates

Status: **NOT VERIFIED**

Before release:

- Approve a neutral application name and package identity.
- Build and test with the configured Android SDK and Gradle.
- Review target/API 36 Play requirements.
- Obtain Play approval for Call Screen role if implemented.
- Review SMS policy eligibility; no automatic SMS access is currently declared.
- Review share-intent and notification behavior.
- Obtain explicit consent and review for VpnService.
- Test camera denial and QR preview flows.
- Prohibit execution of untrusted APKs.
- For APK metadata/file scanning, quarantine uploads and use isolated processing.
- Test battery, memory, background limits, low-network and denial states.
- Complete Play Data Safety and restricted permission declarations.

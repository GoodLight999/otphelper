# OTP Helper — HONOR MagicOS resilience fork

This repository is a maintained fork of [`jd1378/otphelper`](https://github.com/jd1378/otphelper). It preserves the original offline OTP/SMS functionality while adding a dedicated resilience layer for HONOR MagicOS, Android 15/16 notification restrictions, safer candidate-ranked OTP extraction, complete phrase-list backup, and reproducible diagnostics.

> [!IMPORTANT]
> Installable APKs are published only as GitHub **prereleases** of this repository, and only after every automated check has passed and every APK has been verified against the repository-pinned permanent certificate. Publication stays blocked while the **existing** permanent signer is missing from the repository Actions Secrets; never generate a replacement key to unblock it. The earlier physical-test APK used an unrecoverable ephemeral key and needs the one-time migration in [`docs/SIGNING_MIGRATION.md`](docs/SIGNING_MIGRATION.md).

## Fork status

- default branch `main` carries the fork (former Draft PR #1 was merged into it)
- [`upstream-sync.yml`](.github/workflows/upstream-sync.yml) runs daily: it merges `jd1378/otphelper:main`, runs Android CI (unit tests incl. the fork detection corpus, lint, APK contracts, API 35/36 emulators), privacy contracts and the upstream full build against the merge, fast-forwards `main` only when all pass, and publishes a fixed-signed prerelease; conflicts or failures open/update the issue "Upstream sync needs attention"
- every push to `main` that passes Android CI is published the same way
- HONOR physical checks ([`docs/HONOR_PHYSICAL_TEST_PLAN.md`](docs/HONOR_PHYSICAL_TEST_PLAN.md)) are not automated

Start with the canonical current-state handoff:

- [`docs/CURRENT_HANDOFF.md`](docs/CURRENT_HANDOFF.md)

Architecture and operational rules:

- [`docs/PROJECT_CONTINUITY.md`](docs/PROJECT_CONTINUITY.md)
- [`docs/FORK_MAINTENANCE.md`](docs/FORK_MAINTENANCE.md)
- [`docs/PLATFORM_CONTRACTS.md`](docs/PLATFORM_CONTRACTS.md)
- [`docs/OTP_DETECTION_REGRESSIONS.md`](docs/OTP_DETECTION_REGRESSIONS.md)
- [`docs/SIGNING_MIGRATION.md`](docs/SIGNING_MIGRATION.md)
- [`docs/HONOR_PHYSICAL_TEST_PLAN.md`](docs/HONOR_PHYSICAL_TEST_PLAN.md)
- [`docs/DATA_BACKUP_POLICY.md`](docs/DATA_BACKUP_POLICY.md)
- [`tools/README.md`](tools/README.md)

## What this fork adds

### MagicOS persistence

- normal visible Recents task instead of hiding the app card;
- visible `specialUse` foreground service using `START_STICKY`;
- low-priority, silent, ongoing persistence notification rather than a hidden/minimum-priority event;
- one-minute listener-health heartbeat;
- 15-minute WorkManager watchdog;
- AlarmManager recovery after task removal or service destruction;
- boot, user-unlock, and package-replacement recovery;
- HONOR/Huawei App launch targets plus a System Manager fallback when MagicOS rejects direct launch;
- built-in guidance for App launch controls, Recents locking, and battery optimization.

Android's explicit **Force stop** places the package in the stopped state. An ordinary app cannot bypass that state; the user must launch it again or a permitted system action must clear it.

### Notification-reading paths

1. **Standard NotificationListenerService** — primary path.
2. **Notification-only Accessibility service** — optional fallback limited to `TYPE_NOTIFICATION_STATE_CHANGED`; it does not request window content, gestures, key events, or screenshots.
3. **Shizuku repair** — optional Android 15+ repair for the standard listener. Shizuku is not used as a general notification reader.
4. **SMS receiver** — independent path retained in the normal flavor.

The standard listener and Accessibility path share package+code duplicate suppression. Service/Binder connection is never presented as proof that a particular third-party OTP body was exposed.

### Safer OTP selection

The fork does not accept the first code-looking token blindly. It prefers standards-based WebOTP, ranks heuristic candidates by authentication context/proximity, and locally penalizes competing identifiers such as order/tracking/account/coupon/technical IDs.

Notification title/sender/conversation metadata is evaluated separately from body authentication text so a bare metadata number cannot borrow an OTP phrase from another field. Cross-line fallback uses body fields when structured notification data is available.

Reported false positives/negatives are retained as regressions. In particular, the observed `244080` / `923030` case must select `923030`, while grouped OTP forms such as `123 456` remain supported and normalize to `123456`.

### Phrase backup

The sensitive/detection, ignored/exclusion, and cleanup/removal phrase screens support:

- individual import and export;
- complete import and export of all three lists;
- versioned JSON;
- JSON string arrays and one-phrase-per-line UTF-8 text for individual imports;
- atomic complete restore;
- type, schema, version, size, and regular-expression validation.

Persisted default phrases are version-migrated conservatively: untouched historical defaults may upgrade, while edited/imported/reordered/empty/custom lists are preserved. The only exception is a phrase that did not exist in any earlier default (for example the Rakuten Card rule and the email cleanup rule): it is inserted once into customized lists that are still based on a default profile, and stays removed if the user deletes it afterwards.

### Diagnostics and validation

The app can copy or export a redacted diagnostic report containing actual connection state, foreground-service/watchdog state, battery and standby information, optional Shizuku state, and bounded rotating logs.

CI validates:

- normal/play JVM tests and Android Lint;
- all normal/play debug and minified release APKs;
- exact flavor-specific permission allowlists;
- absence of internet, network-state, and direct battery-whitelist permissions;
- debug APKs remain debuggable while release APKs do not;
- merged APK Manifest contracts;
- Recents visibility;
- foreground service and watchdog startup;
- real NotificationListener and Accessibility service binding on API 35 and API 36 emulators;
- absence of LeakCanary and experiment-only fixtures;
- signature-protected/private internal action surfaces;
- fixed signing-certificate identity when permanent signing Secrets are configured;
- signing bootstrap and existing-signer configuration contracts, including exact no-newline Secret transport;
- Android backup allowlists and rejection of committed signing/migration secrets.

## How OTP detection works

### Notification mode

The app receives posted notifications through the selected ingestion path. It evaluates notification text with field/line boundaries preserved where available, applies ignored/cleanup rules, ranks plausible OTP candidates against authentication context, and handles the selected code according to clipboard, notification, history, and optional dismissal settings.

Android 15/16 or the source app may redact sensitive notification content. A connected listener proves service connectivity, not that a particular third-party OTP body was exposed. Real OTP capability is therefore validated separately on the target firmware.

### SMS mode

The normal flavor listens for incoming SMS messages, applies the same ignore/cleanup/detection policy, and handles the extracted code according to the user's settings.

## Local development

Requirements:

- JDK 17;
- Android SDK with API 36 and current Build Tools;
- PowerShell 7 for the signing/migration helpers.

Run JVM tests, Lint, and debug builds:

```bash
./gradlew --no-daemon \
  :app:testNormalDebugUnitTest \
  :app:testPlayDebugUnitTest \
  :app:lintNormalDebug \
  :app:lintPlayDebug \
  :app:assembleNormalDebug \
  :app:assemblePlayDebug
```

Debug APKs are written below:

```text
app/build/outputs/apk/normal/debug/
app/build/outputs/apk/play/debug/
```

A local debug build without the permanent signing environment variables uses the machine's ordinary debug identity. It is suitable for isolated development only and must not be distributed as the fork's update lineage.

Release and distributable debug builds require the fixed signing inputs documented in [`docs/SIGNING_MIGRATION.md`](docs/SIGNING_MIGRATION.md).

## Permanent signing configuration

The permanent signing identity has **already been created** and its public certificate SHA-256 is pinned in `.github/signing/otphelper-cert-sha256.txt`. Routine work must restore that same identity, never create a replacement.

Exactly four repository Actions Secrets carry the private signer: JKS Base64, keystore password, alias, and key password. The certificate fingerprint is public repository state, not a fifth Secret.

From an authenticated operator environment holding an existing backup of the permanent JKS, the recommended activation command is:

```powershell
pwsh ./tools/configure-otphelper-signing-secrets.ps1 `
  -KeystorePath '<private-path-to-existing-jks>' `
  -TriggerVerificationWorkflow `
  -ConfirmConfigure
```

Before any Secret write, the helper exports the JKS certificate and requires it to match the repository pin. A mismatch aborts before Secret write or CI dispatch. On success the optional trigger starts ordinary Android CI; it does not publish a release.

`tools/new-otphelper-signing-key.ps1` is retained only as a guarded bootstrap/CI-contract tool and intentionally refuses routine replacement-key generation now that the permanent pin exists.

## One-time device migration

The old physical-test signature cannot be updated in place. Preserve its private data before replacing it:

```powershell
pwsh ./tools/otphelper-adb-migration.ps1 `
  -Action Backup `
  -BackupDirectory ./otphelper-adb-backup
```

Restore only after installing a debuggable APK signed by the permanent key. Restore requires the expected permanent certificate SHA-256 and refuses to clear data when the installed certificate differs.

See [`docs/SIGNING_MIGRATION.md`](docs/SIGNING_MIGRATION.md) for the complete sequence.

## Fork distribution boundary

Fixed-signed fork releases are limited to this repository's GitHub prereleases. Each release contains:

- normal release APK;
- play-flavor release APK;
- `SHA256SUMS.txt`;
- `release-metadata.json` containing the source commit and public signing-certificate SHA-256.

The workflow deliberately does not generate or upload a Google Play App Bundle. The fork's permanent signing identity is independent of the upstream project's official distribution identities.

## Upstream project and store builds

The original project and its official store/release channels remain available from [`jd1378/otphelper`](https://github.com/jd1378/otphelper).

Those APKs are signed by identities not controlled by this fork. They are not interchangeable in place with permanent-key fork builds despite sharing the same package ID.

## Privacy

OTP Helper works offline. Final APK inspection rejects `INTERNET` and `ACCESS_NETWORK_STATE`, and notification/SMS contents are processed on-device. Diagnostic persistence and Logcat output redact OTP/PIN/code-like values and long standalone numeric runs before they are written.

Android system backup and device transfer include only DataStore settings and phrase lists. The Room OTP-history database is excluded. The one-time ADB signing-migration archive is different: it may contain OTP history and must remain private. See [`docs/DATA_BACKUP_POLICY.md`](docs/DATA_BACKUP_POLICY.md).

## Credits

This fork retains and builds upon the work of the upstream author and contributors. Original project credits, translations, store listings, and donation information are maintained in the upstream repository.

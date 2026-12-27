# Security Policy

## Zero-Network Guarantee
AegisVault intentionally does **not** declare `android.permission.INTERNET` in `AndroidManifest.xml`. This is verified automatically in CI on every push and pull request.

## Cryptography
- **File & data encryption:** AES-256-GCM backed by Android Keystore hardware-backed keys when available.
- **Master PIN:** Salted `PBKDF2WithHmacSHA256` with 120,000 iterations.
- **2FA (TOTP):** Pure-Kotlin RFC 6238 implementation (`HMAC-SHA1`, `SHA256`, `SHA512`).
- **Backups:** `android:allowBackup="false"`, `android:fullBackupContent="false"`, and `android:dataExtractionRules="@xml/data_extraction_rules"` block both cloud backups and Android 12+ device-to-device transfers.

## Reporting a Vulnerability
If you discover a security issue, please **do not** open a public issue with exploit details. Instead, use GitHub's **Private Vulnerability Reporting** (Security tab → Report a vulnerability).

Please include:
1. Android version and device model
2. App version
3. Steps to reproduce
4. Expected vs. actual behavior

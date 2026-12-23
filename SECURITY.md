# Security Policy

## Reporting a Vulnerability

If you discover a security issue in Updora (for example: signature/checksum bypass, path traversal in APK staging, XSS in `updora`, or unsafe installer intents):

1. **Do not** open a public issue with exploit details.
2. Open a private advisory under **Security → Report a vulnerability** on GitHub, or email the maintainer listed on the repository profile.
3. Include the affected Updora version, platform (Android or Web), minimal reproduction steps, and impact.

We aim to acknowledge reports within **48 hours** and release a patched `fix:` version promptly.

## Security Practices in Updora

- **Checksum verification:** `UpdateRepository.download()` calculates SHA-256 across the complete staged APK (including resumed HTTP `Range` downloads) and deletes any file that fails verification.
- **Archive validation:** Downloads are checked as valid ZIP archives containing `AndroidManifest.xml` before launching the Android installer.
- **Scoped sharing:** APKs are exposed strictly from `cache/updater/` via `FileProvider` with temporary read permission.
- **HTTPS recommended:** Host update manifests and release assets over HTTPS. Android apps should keep `android:usesCleartextTraffic="false"`.
- **Safe DOM rendering:** `updora` builds banner elements using `textContent` rather than `innerHTML` to prevent XSS from untrusted feed fields.
- **Optional tokens:** Private repo tokens are passed strictly via your `tokenProvider` lambda and never persisted or logged by Updora.

# AURORA Mobile APK updates

## Update behavior

- On app launch, AURORA checks for a newer public GitHub Release at most once every 24 hours.
- Settings → Обновление приложения → Проверить обновления always performs an immediate manual check.
- A found update is offered to the user. Download and installation start only after explicit confirmation.
- Before installation, AURORA validates the installed package ID, increasing version code, CI signature-verification flag, persistent signing mode, signer certificate fingerprint, HTTPS source and APK SHA-256.
- Android's package installer performs the final user confirmation. A normal in-place update preserves chats, settings, Gemini configuration, local models and imported files.

## CI metadata and package identity

The GitHub Actions workflow builds the Android debug variant. Release metadata derives the package ID from `applicationId` and `applicationIdSuffix` in `app/build.gradle.kts`. For the current AURORA test variant this resolves to:

`com.mikhaildezprofi.mobileaiagent.aurora.test`

The updater compares metadata against the actual installed `context.packageName`, rather than a hard-coded package string. This prevents test and production application IDs from being confused.

Public APK releases are intentionally disabled unless the persistent signing secrets exist. CI may still build and upload test artifacts, but it will not publish an APK signed with a temporary runner key.

## Required persistent signing setup

Create a long-lived PKCS#12 signing key locally. Do not commit it, upload it to chat, or place it in the repository:

```bash
keytool -genkeypair -v \
  -keystore aurora-mobile.p12 \
  -storetype PKCS12 \
  -alias mobile-ai-agent \
  -keyalg RSA -keysize 3072 \
  -validity 10000
```

Use the same strong password for the keystore and key. Keep an offline encrypted backup of `aurora-mobile.p12`; losing it means future APKs cannot update existing installations.

Base64-encode the keystore locally:

```bash
base64 -w0 aurora-mobile.p12 > aurora-mobile.p12.b64
```

In the GitHub mirror repository, open **Settings → Secrets and variables → Actions → New repository secret** and add:

- `ANDROID_DEBUG_KEYSTORE_BASE64`: the complete contents of `aurora-mobile.p12.b64`.
- `ANDROID_DEBUG_KEYSTORE_PASSWORD`: the PKCS#12 password.

Never paste either value into chat or commit them. The workflow expects alias `mobile-ai-agent` and PKCS#12 format.

## One-time migration from the currently installed test build

The currently installed 0.4.2 test APK was signed with a temporary GitLab debug certificate. A newly generated persistent key has a different signing identity. Android will not permit an in-place update across that boundary.

Do not attempt to install a differently signed APK over the existing app. Before migration:

1. Export an AURORA backup and verify that the backup file exists outside the app's private folders.
2. Preserve imported avatar files separately; the current backup format does not include them.
3. Configure the persistent GitHub signing secrets and publish a release whose package ID is `com.mikhaildezprofi.mobileaiagent.aurora.test` and whose `versionCode` is greater than the installed 24.
4. Confirm the release metadata signer fingerprint matches the APK built by CI.
5. Only then perform the one-time uninstall/reinstall migration and restore the backup.

The backup includes chat history and selected runtime preferences/files. It deliberately excludes the Gemini API key and model binaries. Re-enter the Gemini key and re-download local models after a destructive reinstall. Do not uninstall the current app until the backup has been exported and checked.

## Release checklist

- [ ] Persistent keystore secrets configured in GitHub Actions.
- [ ] APK metadata contains the exact variant package ID and a verified signer fingerprint.
- [ ] Release `versionCode` is strictly greater than the installed version.
- [ ] Installed certificate fingerprint equals the release signer fingerprint.
- [ ] In-place update tested on a device with preservation of chats and settings.

# AURORA Mobile APK updates

## Normal update flow

1. The app opens **Settings → Обновление приложения → Проверить обновления**.
2. It checks the latest public GitHub Release for the canonical mobile-app mirror.
3. Before offering installation it verifies the package ID, monotonically increasing version code, persistent signing mode and signing-certificate fingerprint.
4. The APK is downloaded over HTTPS, limited to 250 MB and checked against the SHA-256 digest in the release metadata.
5. Android's package installer asks the user to confirm the update. The app does not silently install packages.

A normal in-place update keeps application data, chats, preferences, locally stored models, and imported avatars. Android may request the one-time **Install unknown apps** permission for AURORA.

## Required one-time signing setup

Public APK releases are intentionally disabled unless the persistent signing secrets exist. The CI job can still build and upload test artifacts, but it will not publish an APK signed with a temporary runner key.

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

Do not paste either value into a chat or commit them. The workflow expects alias `mobile-ai-agent` and PKCS#12 format.

## One-time transition from old builds

Earlier CI builds used temporary debug signing keys. Android will reject an APK signed by a different certificate as an in-place update. The app updater compares certificate fingerprints and blocks incompatible installation instead of risking an Android install failure.

Before switching signing identity:
1. In AURORA, export the app backup from the existing backup controls in Settings.
2. Keep the backup file outside the app's private folders.
3. Configure the persistent signing secrets and wait for a successful signed release.
4. If the installed APK fingerprint differs, a one-time uninstall/reinstall may be required. Restore the backup after installing the persistent-signed APK.

The current backup format includes chat history and selected runtime preferences/files. It deliberately excludes the Gemini API key and model binaries; the API key must be entered again after a destructive reinstall, and local models may need to be downloaded again. Imported avatar image files are not currently included in the backup and should be copied separately before uninstalling if they must be preserved.

Never uninstall the current app until the backup has been exported and checked.

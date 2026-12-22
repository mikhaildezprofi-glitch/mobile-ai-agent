package com.mikhaildezprofi.mobileaiagent

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Secure sideloaded APK updater.
 *
 * It only accepts the newest public GitHub Release, requires a persistent
 * signing key, checks package/version/signer metadata and verifies the APK
 * SHA-256 before handing the file to Android's package installer.
 */
object AppUpdateManager {
    private const val RELEASE_API =
        "https://api.github.com/repos/mikhaildezprofi-glitch/mobile-ai-agent/releases/latest"
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 45_000
    private val allowedDownloadHosts = setOf(
        "github.com",
        "release-assets.githubusercontent.com",
        "objects.githubusercontent.com"
    )

    data class UpdateInfo(
        val versionName: String,
        val versionCode: Long,
        val releaseNotes: String,
        val releaseUrl: String,
        val apkUrl: String,
        val apkSha256: String,
        val signerSha256: String,
        val signatureMatches: Boolean
    )

    suspend fun checkForUpdate(context: Context): UpdateInfo? = withContext(Dispatchers.IO) {
        val release = JSONObject(requestText(RELEASE_API, 512 * 1024))
        require(!release.optBoolean("draft", true) && !release.optBoolean("prerelease", true)) {
            "Последний релиз не является стабильным публичным релизом."
        }

        val assets = release.optJSONArray("assets") ?: error("В релизе отсутствуют файлы.")
        var apkUrl: String? = null
        var metadataUrl: String? = null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            when (asset.optString("name")) {
                "app-debug.apk" -> apkUrl = asset.optString("browser_download_url")
                "build-metadata.json" -> metadataUrl = asset.optString("browser_download_url")
            }
        }
        val safeApkUrl = apkUrl ?: error("В релизе нет APK.")
        val safeMetadataUrl = metadataUrl ?: error("В релизе нет build-metadata.json.")
        require(isOfficialReleaseAsset(safeApkUrl) && isOfficialReleaseAsset(safeMetadataUrl)) {
            "Ссылка на файл ведёт за пределы официального репозитория."
        }

        val metadata = JSONObject(requestText(safeMetadataUrl, 64 * 1024))
        require(metadata.optString("application_id") == context.packageName) {
            "APK предназначен для другого applicationId."
        }
        require(metadata.optBoolean("apk_signature_verified", false)) {
            "Подпись APK не подтверждена CI. Установка заблокирована."
        }
        require(metadata.optString("apk_signing_mode") == "persistent-github-secret") {
            "Релиз подписан временным ключом. Установка заблокирована ради защиты от несовместимых и подменённых APK."
        }

        val remoteVersionCode = metadata.optLong("version_code", -1L)
        require(remoteVersionCode > 0L) { "В метаданных некорректный versionCode." }
        val installedInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_SIGNING_CERTIFICATES
        )
        val installedVersionCode = installedInfo.longVersionCode
        if (remoteVersionCode <= installedVersionCode) return@withContext null

        val expectedApkHash = metadata.optString("apk_sha256").lowercase()
        val expectedSigner = metadata.optString("apk_signer_certificate_sha256")
            .lowercase().replace(":", "")
        require(expectedApkHash.matches(Regex("[0-9a-f]{64}"))) {
            "В метаданных отсутствует корректный SHA-256 APK."
        }
        require(expectedSigner.matches(Regex("[0-9a-f]{64}"))) {
            "В метаданных отсутствует корректный отпечаток сертификата."
        }
        val currentSigners = installedInfo.signingInfo?.apkContentsSigners
            ?: error("Не удалось прочитать подпись установленного приложения.")
        val currentSigner = currentSigners.firstOrNull()?.toByteArray()
            ?: error("У установленного приложения нет сертификата подписи.")
        val currentSignerHash = sha256(currentSigner)

        UpdateInfo(
            versionName = metadata.optString("version_name").ifBlank { "версия $remoteVersionCode" },
            versionCode = remoteVersionCode,
            releaseNotes = release.optString("body"),
            releaseUrl = release.optString("html_url"),
            apkUrl = safeApkUrl,
            apkSha256 = expectedApkHash,
            signerSha256 = expectedSigner,
            signatureMatches = currentSignerHash == expectedSigner
        )
    }

    suspend fun downloadAndVerify(context: Context, update: UpdateInfo): File =
        withContext(Dispatchers.IO) {
            require(isOfficialReleaseAsset(update.apkUrl)) { "Недоверенный адрес APK." }
            val directory = File(context.cacheDir, "updates")
            require(directory.exists() || directory.mkdirs()) { "Не удалось создать каталог обновлений." }
            val target = File(directory, "aurora-${update.versionCode}.apk")
            val temporary = File(directory, "aurora-${update.versionCode}.apk.part")
            if (temporary.exists()) temporary.delete()

            val connection = openConnection(update.apkUrl, MAX_APK_BYTES)
            try {
                require(connection.responseCode == HttpURLConnection.HTTP_OK) {
                    "Сервер APK ответил HTTP ${connection.responseCode}."
                }
                require(connection.url.protocol == "https" &&
                    connection.url.host.lowercase() in allowedDownloadHosts) {
                    "Загрузка перенаправлена на недоверенный сервер."
                }
                val declared = connection.contentLengthLong
                require(declared in 1..MAX_APK_BYTES) { "Размер APK отсутствует или превышает 250 МБ." }

                val digest = MessageDigest.getInstance("SHA-256")
                var total = 0L
                connection.inputStream.use { input ->
                    temporary.outputStream().buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= MAX_APK_BYTES) { "APK превышает лимит 250 МБ." }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                        }
                    }
                }
                require(total == declared) { "Загружен неполный APK." }
                val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                require(actualHash == update.apkSha256) { "SHA-256 APK не совпадает. Установка отменена." }

                // Verify the downloaded APK itself, not only the release metadata.
                // Metadata and APK can be replaced together; the installed Android
                // package signature must still match the certificate on the actual file.
                require(update.signatureMatches) {
                    "Сертификат релиза не совпадает с установленным приложением."
                }
                val archiveInfo = context.packageManager.getPackageArchiveInfo(
                    temporary.absolutePath,
                    PackageManager.GET_SIGNING_CERTIFICATES
                ) ?: error("Android не смог прочитать APK после загрузки.")
                require(archiveInfo.packageName == context.packageName) {
                    "Загруженный APK предназначен для другого приложения."
                }
                val archiveSigners = archiveInfo.signingInfo?.apkContentsSigners
                    ?: error("Не удалось прочитать сертификат загруженного APK.")
                require(archiveSigners.size == 1) {
                    "APK подписан неподдерживаемым набором сертификатов."
                }
                val archiveSignerHash = sha256(archiveSigners.single().toByteArray())
                require(archiveSignerHash == update.signerSha256) {
                    "Сертификат загруженного APK не совпадает с проверенными метаданными."
                }

                if (target.exists()) target.delete()
                check(temporary.renameTo(target)) { "Не удалось сохранить проверенный APK." }
                target
            } catch (error: Exception) {
                temporary.delete()
                throw error
            } finally {
                connection.disconnect()
            }
        }

    /**
     * Returns false only when Android's per-app unknown-source permission
     * must first be enabled in Settings.
     */
    fun openInstaller(context: Context, apk: File): Boolean {
        require(apk.isFile && apk.length() > 0L) { "Проверенный APK не найден." }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return false
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk
        )
        val installIntent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(installIntent)
        return true
    }

    private fun requestText(address: String, maxBytes: Long): String {
        val connection = openConnection(address, maxBytes)
        try {
            require(connection.responseCode == HttpURLConnection.HTTP_OK) {
                "Сервер обновлений ответил HTTP ${connection.responseCode}."
            }
            require(connection.url.protocol == "https" &&
                connection.url.host.lowercase() in allowedDownloadHosts + "api.github.com") {
                "Ответ получен с недоверенного сервера."
            }
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    require(output.size().toLong() + count <= maxBytes) {
                        "Ответ сервера обновлений слишком большой."
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            return String(bytes, Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(address: String, maxBytes: Long): HttpURLConnection {
        require(address.startsWith("https://")) { "Разрешены только HTTPS-соединения." }
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "AURORA-Android-Updater/1")
        }
        return connection
    }

    private fun isOfficialReleaseAsset(address: String): Boolean =
        address.startsWith("https://github.com/mikhaildezprofi-glitch/mobile-ai-agent/releases/download/")

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
}

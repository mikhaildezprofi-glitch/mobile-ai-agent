package com.mikhaildezprofi.mobileaiagent.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.graphics.BitmapFactory
import java.io.File

/**
 * Private, persistent avatar catalog. Imported assets are copied out of the
 * provider URI so the avatar remains available after the picker grant expires.
 */
object AvatarCatalog {
    private const val MAX_BYTES = 12L * 1024L * 1024L
    private const val MAX_DIMENSION = 4096

    fun directory(context: Context): File {
        val appExternal = context.getExternalFilesDir(null)
        val root = if (appExternal != null) File(appExternal, "AURORA/Avatars")
            else File(context.filesDir, "aurora/avatars")
        return root.apply { mkdirs() }
    }

    fun list(context: Context): List<File> =
        directory(context).listFiles()
            ?.filter { it.isFile && it.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp") }
            ?.sortedByDescending { it.lastModified() }
            ?.take(30)
            ?: emptyList()

    fun importFromUri(context: Context, uri: Uri): File {
        val mime = context.contentResolver.getType(uri)?.lowercase()
            ?: throw IllegalArgumentException("Неизвестный формат изображения")
        val extension = when (mime) {
            "image/png" -> "png"
            "image/jpeg", "image/jpg" -> "jpg"
            "image/webp" -> "webp"
            else -> throw IllegalArgumentException("Поддерживаются PNG, JPEG и WebP")
        }
        val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            .orEmpty()
        val safeName = displayName.substringBeforeLast('.', displayName)
            .replace(Regex("[^A-Za-zА-Яа-я0-9_-]"), "_")
            .take(40)
            .ifBlank { "avatar" }
        val target = File(directory(context), "${safeName}_${System.currentTimeMillis()}.$extension")

        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().buffered().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_BYTES) { "Файл аватара больше 12 МБ" }
                        output.write(buffer, 0, count)
                    }
                }
            } ?: throw IllegalArgumentException("Не удалось открыть файл")

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(target.absolutePath, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0 &&
                bounds.outWidth <= MAX_DIMENSION && bounds.outHeight <= MAX_DIMENSION) {
                "Изображение повреждено или превышает 4096×4096"
            }
            return target
        } catch (error: Exception) {
            target.delete()
            throw error
        }
    }
}

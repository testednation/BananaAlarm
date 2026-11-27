package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.CustomRingtoneDao
import com.example.model.AlarmEntity
import com.example.model.CustomRingtoneEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

/**
 * Manages user-imported custom music ringtones using Android's zero-permission Storage Access
 * Framework (OpenDocument). Copies audio files into private app storage so scheduled alarms
 * play reliably even after restarts or file moves.
 */
class CustomRingtoneRepository(
    private val context: Context,
    private val dao: CustomRingtoneDao
) {
    val ringtones: Flow<List<CustomRingtoneEntity>> = dao.observeAll()

    suspend fun findById(id: String): CustomRingtoneEntity? = dao.findById(id)

    suspend fun importAudioUri(uri: Uri): Result<CustomRingtoneEntity> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri).orEmpty().lowercase(Locale.US)
            val originalName = queryDisplayName(uri) ?: "Custom Music"
            val ext = resolveAudioExtension(originalName, mime)
            val isAllowedAudio = mime.startsWith("audio/") || ext in ALLOWED_EXTENSIONS
            if (!isAllowedAudio) {
                return@withContext Result.failure(
                    IllegalArgumentException("Please select an audio file (MP3, M4A, WAV, OGG, FLAC).")
                )
            }

            val dir = File(context.filesDir, RINGTONES_DIR).apply { mkdirs() }
            val uuid = UUID.randomUUID().toString().replace("-", "").take(12)
            val destFile = File(dir, "ringtone_$uuid.$ext")

            var totalBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > MAX_AUDIO_FILE_BYTES) {
                            destFile.delete()
                            return@withContext Result.failure(
                                IllegalArgumentException("Audio file exceeds 30 MB limit.")
                            )
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return@withContext Result.failure(
                IllegalStateException("Could not read selected audio file.")
            )

            if (totalBytes == 0L) {
                destFile.delete()
                return@withContext Result.failure(IllegalArgumentException("Selected audio file is empty."))
            }

            val cleanTitle = originalName
                .substringBeforeLast('.')
                .replace('_', ' ')
                .trim()
                .ifBlank { "Custom Track" }
                .take(60)

            val entity = CustomRingtoneEntity(
                id = "${AlarmEntity.CUSTOM_SOUND_PREFIX}$uuid",
                title = cleanTitle,
                filePath = destFile.absolutePath,
                addedAtMillis = System.currentTimeMillis()
            )
            dao.insert(entity)
            Result.success(entity)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun deleteRingtone(entity: CustomRingtoneEntity) = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(entity.filePath)
            val root = File(context.filesDir, RINGTONES_DIR).canonicalPath
            if (file.canonicalPath.startsWith(root) && file.exists()) {
                file.delete()
            }
        }
        dao.delete(entity)
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun resolveAudioExtension(fileName: String, mime: String): String {
        val fromName = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        if (fromName in ALLOWED_EXTENSIONS) return fromName
        return when {
            mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
            mime.contains("mp4") || mime.contains("m4a") || mime.contains("aac") -> "m4a"
            mime.contains("wav") -> "wav"
            mime.contains("ogg") -> "ogg"
            mime.contains("flac") -> "flac"
            else -> "mp3"
        }
    }

    companion object {
        private const val RINGTONES_DIR = "custom_ringtones"
        private const val MAX_AUDIO_FILE_BYTES = 30L * 1024L * 1024L // 30 MB
        private val ALLOWED_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus")
    }
}

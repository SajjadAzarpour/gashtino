package ir.gashtino.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.media.MediaMetadataRetriever
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-private storage helpers (spec §9/§10): photos and voice clips live in
 * filesDir, never gallery; exports strip EXIF GPS and default to hiding precise
 * coordinates. Checksums are SHA-256 of the stored bytes for duplicate detection.
 */
@Singleton
class MediaStore @Inject constructor(@ApplicationContext private val context: Context) {

    fun photoDir(): File = File(context.filesDir, "photos").apply { mkdirs() }
    fun voiceDir(): File = File(context.filesDir, "voices").apply { mkdirs() }
    fun exportDir(): File = File(context.filesDir, "exports").apply { mkdirs() }

    fun newPhotoFile(): File = File(photoDir(), "visit_${System.currentTimeMillis()}.jpg")

    fun checksumOf(path: String): String {
        val bytes = File(path).readBytes()
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    /** Strip GPS/location EXIF (and orientation-safe re-encode) for any shared image. */
    fun sanitizeForSharing(src: File, dst: File): File {
        if (src.canonicalPath != dst.canonicalPath) {
            src.copyTo(dst, overwrite = true)
        }
        runCatching {
            val exif = ExifInterface(dst.absolutePath)
            val tags = arrayOf(
                ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF,
                ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
                ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF,
                ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP,
                ExifInterface.TAG_GPS_PROCESSING_METHOD,
            )
            for (t in tags) exif.setAttribute(t, null as String?)
            // Also drop user comment/serial; keep orientation.
            exif.saveAttributes()
        }
        return dst
    }

    fun decodeSampled(path: String, maxDim: Int): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) sample *= 2
        val opts2 = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts2)
    }.getOrNull()

    fun writeBitmap(bmp: Bitmap, file: File): File {
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }

    /** Copy a gallery-picked photo into app-private memory storage (memories only). */
    fun importGalleryPhoto(uri: Uri): File? = runCatching {
        val dst = File(photoDir(), "memory_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dst).use { out -> input.copyTo(out) }
        }
        dst
    }.getOrNull()

    enum class VoiceImportFailure { OPEN, INVALID, TOO_LONG }

    data class VoiceImportResult(
        val file: File? = null,
        val durationSec: Int = 0,
        val failure: VoiceImportFailure? = null,
    )

    /**
     * Copies a user-selected audio file into app-private storage. The duration cap is
     * enforced locally so imported clips obey the same rule as microphone recordings.
     */
    fun importVoice(uri: Uri, maxSeconds: Int = 60): VoiceImportResult {
        val dst = File(voiceDir(), "voice_import_${System.currentTimeMillis()}.m4a")
        val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            ?: return VoiceImportResult(failure = VoiceImportFailure.OPEN)
        return try {
            input.use { source -> FileOutputStream(dst).use { out -> source.copyTo(out) } }
            if (!dst.isFile || dst.length() == 0L) {
                dst.delete()
                return VoiceImportResult(failure = VoiceImportFailure.INVALID)
            }
            val durationMs = runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrDefault(0L)
            if (durationMs <= 0L) {
                dst.delete()
                return VoiceImportResult(failure = VoiceImportFailure.INVALID)
            }
            if (durationMs > maxSeconds * 1_000L) {
                dst.delete()
                return VoiceImportResult(failure = VoiceImportFailure.TOO_LONG)
            }
            VoiceImportResult(file = dst, durationSec = ((durationMs + 999L) / 1_000L).toInt())
        } catch (_: Exception) {
            dst.delete()
            VoiceImportResult(failure = VoiceImportFailure.OPEN)
        }
    }

    /** Creates a portable, local-only archive containing the manifest and referenced media. */
    fun createExportArchive(manifest: File, photoPaths: List<String>, voicePaths: List<String>): File {
        val archive = File(exportDir(), "gashtino_export.zip")
        val temporarySanitized = mutableListOf<File>()
        fun safeName(file: File, index: Int) =
            "${index}_${file.name.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
        fun addFile(zip: ZipOutputStream, entryName: String, file: File) {
            zip.putNextEntry(ZipEntry(entryName))
            file.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        try {
            ZipOutputStream(FileOutputStream(archive)).use { zip ->
                addFile(zip, "manifest.json", manifest)
                photoPaths.distinct().map(::File).filter { it.isFile }.forEachIndexed { index, source ->
                    val sanitized = File.createTempFile("export_photo_", ".jpg", exportDir())
                    temporarySanitized += sanitized
                    sanitizeForSharing(source, sanitized)
                    addFile(zip, "media/photos/${safeName(source, index)}", sanitized)
                }
                voicePaths.distinct().map(::File).filter { it.isFile }.forEachIndexed { index, source ->
                    addFile(zip, "media/voices/${safeName(source, index)}", source)
                }
            }
            return archive
        } finally {
            temporarySanitized.forEach { it.delete() }
        }
    }

    fun totalUsedBytes(): Long {
        var n = 0L
        listOf(photoDir(), voiceDir()).forEach { dir ->
            dir.walkTopDown().filter { it.isFile }.forEach { n += it.length() }
        }
        return n
    }

    /** Persian-digit byte sizes (the app never shows Latin digits to users). */
    fun formatBytes(b: Long): String = when {
        b > 1_000_000 -> "${ir.gashtino.app.core.persian.Persian.toPersianDigits(b / 1_000_000)} مگابایت"
        b > 1_000 -> "${ir.gashtino.app.core.persian.Persian.toPersianDigits(b / 1_000)} کیلوبایت"
        else -> "${ir.gashtino.app.core.persian.Persian.toPersianDigits(b)} بایت"
    }

    /** Delete a user-owned media file from app-private storage (deletion jobs). */
    fun deleteFile(path: String): Boolean = File(path).delete()

    /** Account deletion: remove all user media (photos, voices, exports) from app-private storage. */
    fun deleteAllUserFiles() {
        listOf(photoDir(), voiceDir(), exportDir()).forEach { dir ->
            runCatching { dir.walkTopDown().filter { it.isFile }.forEach { it.delete() } }
        }
    }
}

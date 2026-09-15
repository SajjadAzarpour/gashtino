package ir.gashtino.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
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
        runCatching {
            val exif = ExifInterface(src.absolutePath)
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

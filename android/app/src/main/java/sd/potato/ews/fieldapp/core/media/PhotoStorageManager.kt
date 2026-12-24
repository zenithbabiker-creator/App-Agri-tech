package sd.potato.ews.fieldapp.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import sd.potato.ews.fieldapp.domain.model.PhotoSlotType
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.max

data class StoredPhotoResult(
    val originalFile: File,
    val compressedFile: File?,
    val fileSizeBytes: Long,
    val sha256Checksum: String
)

data class LocalStorageUsage(
    val visitPhotosBytes: Long = 0L,
    val attachmentsBytes: Long = 0L,
    val followUpPhotosBytes: Long = 0L,
    val exportsBytes: Long = 0L,
    val tempPreviewCacheBytes: Long = 0L
) {
    val totalDurableBytes: Long
        get() = visitPhotosBytes + attachmentsBytes + followUpPhotosBytes + exportsBytes
}

/**
 * Manages durable, app-private storage for captured potato field photos.
 *
 * Contract rules:
 * - Saves originals inside [Context.getFilesDir] so images survive app closure and device reboot.
 * - Creates a separate compressed JPEG copy for future upload without modifying or removing the original.
 * - Computes SHA-256 checksum for integrity verification during Phase 6 upload.
 * - Original files are NEVER deleted automatically prior to confirmed remote upload.
 */
class PhotoStorageManager(context: Context) {

    private val appContext = context.applicationContext
    private val photosRootDir: File = File(appContext.filesDir, "visit_photos")
    private val compressedRootDir: File = File(appContext.filesDir, "visit_photos_compressed")
    private val tempCaptureDir: File = File(appContext.cacheDir, "camera_previews")

    fun createTempPreviewFile(slotType: PhotoSlotType): File {
        if (!tempCaptureDir.exists()) tempCaptureDir.mkdirs()
        return File(tempCaptureDir, "preview_${slotType.name}_${System.currentTimeMillis()}.jpg")
    }

    fun createTempAttachmentFile(requestId: String): File {
        if (!tempCaptureDir.exists()) tempCaptureDir.mkdirs()
        return File(tempCaptureDir, "attachment_${requestId}_${System.currentTimeMillis()}.jpg")
    }

    fun persistCapturedPhoto(
        tempFile: File,
        farmId: String,
        visitId: String,
        slotType: PhotoSlotType,
        photoId: String
    ): StoredPhotoResult {
        require(tempFile.exists() && tempFile.length() > 0L) {
            "تعذر العثور على ملف الصورة الملتقطة"
        }

        val visitDir = File(photosRootDir, "$farmId/$visitId").apply { mkdirs() }
        val originalDest = File(visitDir, "${slotType.slotOrder}_${slotType.name}_${photoId}.jpg")

        tempFile.copyTo(originalDest, overwrite = false)
        runCatching { tempFile.delete() }

        val checksum = computeSha256(originalDest)
        val compressed = runCatching {
            createCompressedCopy(
                sourceOriginal = originalDest,
                farmId = farmId,
                visitId = visitId,
                fileName = originalDest.name
            )
        }.getOrNull()

        return StoredPhotoResult(
            originalFile = originalDest,
            compressedFile = compressed,
            fileSizeBytes = originalDest.length(),
            sha256Checksum = checksum
        )
    }

    /**
     * Stores supplemental photos attached in response to an expert request inside a separate
     * app-private directory so original [visit_photos] are never overwritten or replaced.
     */
    fun persistRequestAttachment(
        tempFile: File,
        farmId: String,
        requestId: String,
        attachmentId: String
    ): StoredPhotoResult {
        require(tempFile.exists() && tempFile.length() > 0L) {
            "تعذر العثور على ملف المرفق الملتقط"
        }

        val attachmentsRootDir = File(appContext.filesDir, "request_attachments")
        val compressedAttachmentsRootDir = File(appContext.filesDir, "request_attachments_compressed")
        val requestDir = File(attachmentsRootDir, "$farmId/$requestId").apply { mkdirs() }
        val originalDest = File(requestDir, "ATT_${attachmentId}.jpg")

        tempFile.copyTo(originalDest, overwrite = false)
        runCatching { tempFile.delete() }

        val checksum = computeSha256(originalDest)
        val compressed = runCatching {
            val targetDir = File(compressedAttachmentsRootDir, "$farmId/$requestId").apply { mkdirs() }
            val compressedFile = File(targetDir, originalDest.name)
            val bitmap = decodeOrientedBitmap(originalDest.absolutePath, maxDimensionPx = 1600)
                ?: throw IllegalStateException("تعذر فك ترميز المرفق للضغط")
            try {
                FileOutputStream(compressedFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
                }
            } finally {
                bitmap.recycle()
            }
            compressedFile
        }.getOrNull()

        return StoredPhotoResult(
            originalFile = originalDest,
            compressedFile = compressed,
            fileSizeBytes = originalDest.length(),
            sha256Checksum = checksum
        )
    }

    fun createTempFollowUpPhotoFile(followUpId: String): File {
        if (!tempCaptureDir.exists()) tempCaptureDir.mkdirs()
        return File(tempCaptureDir, "followup_${followUpId}_${System.currentTimeMillis()}.jpg")
    }

    /**
     * Stores post-treatment follow-up photos inside a separate app-private directory
     * so original [visit_photos] and [request_attachments] are never overwritten.
     */
    fun persistFollowUpPhoto(
        tempFile: File,
        farmId: String,
        treatmentId: String,
        followUpId: String,
        photoId: String
    ): StoredPhotoResult {
        require(tempFile.exists() && tempFile.length() > 0L) {
            "تعذر العثور على ملف صورة المتابعة الملتقطة"
        }

        val followUpRootDir = File(appContext.filesDir, "followup_photos")
        val compressedFollowUpRootDir = File(appContext.filesDir, "followup_photos_compressed")
        val targetDir = File(followUpRootDir, "$farmId/$treatmentId/$followUpId").apply { mkdirs() }
        val originalDest = File(targetDir, "FU_${photoId}.jpg")

        tempFile.copyTo(originalDest, overwrite = false)
        runCatching { tempFile.delete() }

        val checksum = computeSha256(originalDest)
        val compressed = runCatching {
            val compDir = File(compressedFollowUpRootDir, "$farmId/$treatmentId/$followUpId").apply { mkdirs() }
            val compressedFile = File(compDir, originalDest.name)
            val bitmap = decodeOrientedBitmap(originalDest.absolutePath, maxDimensionPx = 1600)
                ?: throw IllegalStateException("تعذر فك ترميز صورة المتابعة للضغط")
            try {
                FileOutputStream(compressedFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
                }
            } finally {
                bitmap.recycle()
            }
            compressedFile
        }.getOrNull()

        return StoredPhotoResult(
            originalFile = originalDest,
            compressedFile = compressed,
            fileSizeBytes = originalDest.length(),
            sha256Checksum = checksum
        )
    }

    private fun createCompressedCopy(
        sourceOriginal: File,
        farmId: String,
        visitId: String,
        fileName: String
    ): File {
        val targetDir = File(compressedRootDir, "$farmId/$visitId").apply { mkdirs() }
        val compressedFile = File(targetDir, fileName)
        val bitmap = decodeOrientedBitmap(sourceOriginal.absolutePath, maxDimensionPx = 1600)
            ?: throw IllegalStateException("تعذر فك ترميز الصورة للضغط")
        try {
            FileOutputStream(compressedFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
        } finally {
            bitmap.recycle()
        }
        return compressedFile
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { String.format(java.util.Locale.US, "%02x", it) }
    }

    fun deleteFileSafely(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        runCatching {
            val file = File(filePath)
            if (file.exists()) file.delete()
        }
    }

    fun computeLocalStorageUsage(): LocalStorageUsage {
        return LocalStorageUsage(
            visitPhotosBytes = directorySizeBytes(photosRootDir) + directorySizeBytes(compressedRootDir),
            attachmentsBytes = directorySizeBytes(File(appContext.filesDir, "request_attachments")) +
                directorySizeBytes(File(appContext.filesDir, "request_attachments_compressed")),
            followUpPhotosBytes = directorySizeBytes(File(appContext.filesDir, "followup_photos")) +
                directorySizeBytes(File(appContext.filesDir, "followup_photos_compressed")),
            exportsBytes = directorySizeBytes(File(appContext.filesDir, "exports")),
            tempPreviewCacheBytes = directorySizeBytes(tempCaptureDir)
        )
    }

    /**
     * Clears ONLY temporary unconfirmed camera preview files in `cacheDir/camera_previews/`.
     * NEVER deletes durable original photos, attachments, follow-up photos, or exports.
     */
    fun clearTempPreviewCache(): Int {
        if (!tempCaptureDir.exists()) return 0
        var removed = 0
        tempCaptureDir.listFiles()?.forEach { file ->
            if (file.isFile && runCatching { file.delete() }.getOrDefault(false)) {
                removed++
            }
        }
        return removed
    }

    private fun directorySizeBytes(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { entry ->
            if (entry.isFile) total += entry.length()
        }
        return total
    }

    fun decodePreviewBitmap(filePath: String, maxDimensionPx: Int = 1024): Bitmap? {
        return runCatching { decodeOrientedBitmap(filePath, maxDimensionPx) }.getOrNull()
    }

    private fun decodeOrientedBitmap(filePath: String, maxDimensionPx: Int): Bitmap? {
        val file = File(filePath)
        if (!file.exists()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val maxSide = max(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxSide / sampleSize > maxDimensionPx) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(filePath, decodeOpts) ?: return null

        val rotationDegrees = runCatching {
            val exif = ExifInterface(filePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)

        if (rotationDegrees == 0f) return decoded

        val matrix = Matrix().apply { postRotate(rotationDegrees) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }
}

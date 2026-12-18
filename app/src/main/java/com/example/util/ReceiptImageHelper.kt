package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class ImageCompressionProfile(
    val maxSide: Int,
    val startQuality: Int,
    val minQuality: Int,
    val maxRawBytes: Int,
    val maxBase64Chars: Int,
    val maxOriginalBytes: Long
) {
    /**
     * Foto Menu: sisi terpanjang maks 600 px, JPEG kualitas 0.75 (75), hasil akhir < 150 KB.
     */
    MENU(
        maxSide = 600,
        startQuality = 75,
        minQuality = 30,
        maxRawBytes = 110 * 1024,
        maxBase64Chars = 150 * 1024,
        maxOriginalBytes = 15L * 1024L * 1024L
    ),

    /**
     * Bukti Makol & Foto Nota: sisi terpanjang maks 1280 px, JPEG kualitas 0.70 (70), hasil akhir < 400 KB
     * (Base64 < 540 KB agar dokumen koleksi "lampiran" tetap di bawah 700 KB).
     */
    ATTACHMENT(
        maxSide = 1280,
        startQuality = 70,
        minQuality = 28,
        maxRawBytes = 398 * 1024,
        maxBase64Chars = 545 * 1024,
        maxOriginalBytes = 15L * 1024L * 1024L
    )
}

data class CompressedImageResult(
    val base64: String,
    val jpegByteSize: Int,
    val width: Int,
    val height: Int,
    val mimeType: String = "image/jpeg"
)

object ReceiptImageHelper {
    const val ERROR_GENERIC = "Foto gagal diproses, coba foto lain"
    const val ERROR_TOO_LARGE_SOURCE = "Ukuran foto asli melebihi batas 15 MB, coba foto lain"

    fun createTempCameraUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, "receipts").apply {
            if (!exists()) mkdirs()
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val suffix = UUID.randomUUID().toString().take(6)
        val file = File(dir, "foto_${stamp}_$suffix.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return uri to file
    }

    fun compressUriToProfile(
        context: Context,
        uri: Uri,
        profile: ImageCompressionProfile
    ): CompressedImageResult {
        val resolver = context.contentResolver

        val sourceBytes = queryOriginalByteSize(context, uri)
        if (sourceBytes > profile.maxOriginalBytes) {
            throw IllegalStateException(ERROR_TOO_LARGE_SOURCE)
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: throw IllegalStateException(ERROR_GENERIC)

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalStateException(ERROR_GENERIC)
        }

        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > profile.maxSide * 2 ||
            bounds.outHeight / sampleSize > profile.maxSide * 2
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: throw IllegalStateException(ERROR_GENERIC)

        val exifOrientation = try {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        return try {
            compressBitmapToProfile(
                source = decoded,
                exifOrientation = exifOrientation,
                profile = profile,
                recycleSource = true
            )
        } catch (e: Exception) {
            if (!decoded.isRecycled) decoded.recycle()
            if (e is IllegalStateException && e.message?.isNotBlank() == true) {
                throw e
            }
            throw IllegalStateException(ERROR_GENERIC)
        }
    }

    fun compressBitmapToProfile(
        source: Bitmap,
        exifOrientation: Int = ExifInterface.ORIENTATION_NORMAL,
        profile: ImageCompressionProfile,
        recycleSource: Boolean = false
    ): CompressedImageResult {
        val oriented = applyExifOrientation(source, exifOrientation, recycleSource)
        var working = scaleDownIfNeeded(oriented, profile.maxSide)
        if (working != oriented && (recycleSource || oriented != source)) {
            oriented.recycle()
        }

        var bestResult: CompressedImageResult? = null
        var targetSide = profile.maxSide

        // Coba kompresi mulai dari kualitas target (0.75 menu / 0.70 lampiran), turunkan bertahap bila perlu
        for (scaleAttempt in 0..2) {
            if (scaleAttempt > 0) {
                targetSide = (targetSide * 0.8f).toInt().coerceAtLeast(320)
                val resized = scaleDownIfNeeded(working, targetSide)
                if (resized != working && (recycleSource || working != source)) {
                    working.recycle()
                }
                working = resized
            }

            var quality = profile.startQuality
            while (quality >= profile.minQuality) {
                val baos = ByteArrayOutputStream()
                val ok = working.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                if (!ok) break
                val jpegBytes = baos.toByteArray()
                val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                if (jpegBytes.size <= profile.maxRawBytes && encoded.length <= profile.maxBase64Chars) {
                    bestResult = CompressedImageResult(
                        base64 = encoded,
                        jpegByteSize = jpegBytes.size,
                        width = working.width,
                        height = working.height
                    )
                    break
                }
                quality -= 10
            }
            if (bestResult != null) break
        }

        if (recycleSource || working != source) {
            if (!working.isRecycled) working.recycle()
        }

        return bestResult ?: throw IllegalStateException(ERROR_GENERIC)
    }

    fun compressUriToBase64(
        context: Context,
        uri: Uri,
        profile: ImageCompressionProfile = ImageCompressionProfile.ATTACHMENT
    ): String = compressUriToProfile(context, uri, profile).base64

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    private fun queryOriginalByteSize(context: Context, uri: Uri): Long {
        val resolver = context.contentResolver
        try {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && cursor.moveToFirst()) {
                    val size = cursor.getLong(idx)
                    if (size > 0L) return size
                }
            }
        } catch (_: Exception) {
            // fallback ke AssetFileDescriptor
        }
        return try {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) afd.length else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun applyExifOrientation(
        bitmap: Bitmap,
        orientation: Int,
        recycleInput: Boolean
    ): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
        if (transformed != bitmap && recycleInput && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return transformed
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        val largest = maxOf(w, h)
        if (largest <= maxSide) return source
        val ratio = maxSide.toFloat() / largest.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }
}

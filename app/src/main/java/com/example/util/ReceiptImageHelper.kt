package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Base64
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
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
     * (Base64 < 545 KB agar dokumen koleksi "lampiran" tetap di bawah 700 KB).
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
    private const val TAG = "ReceiptImageHelper"
    const val ERROR_GENERIC = "Foto gagal diproses, coba foto lain"
    const val ERROR_TOO_LARGE_SOURCE = "Ukuran foto asli melebihi batas 15 MB, coba foto lain"
    const val ERROR_EMPTY_FILE = "File foto kosong atau belum tersimpan, coba ambil/pilih ulang"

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
        var tempFileToDelete: File? = null
        return try {
            val localFile = if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
                val direct = File(uri.path!!)
                if (!direct.exists() || !direct.isFile) {
                    throw IllegalStateException(ERROR_EMPTY_FILE)
                }
                val len = direct.length()
                if (len <= 0L) throw IllegalStateException(ERROR_EMPTY_FILE)
                if (len > profile.maxOriginalBytes) throw IllegalStateException(ERROR_TOO_LARGE_SOURCE)
                direct
            } else {
                copyUriToTempFile(context, uri, profile.maxOriginalBytes).also {
                    tempFileToDelete = it
                }
            }

            // 1. Coba decode dengan ImageDecoder (API 28+): mendukung HEIC/HEIF, AVIF, WebP, PNG, JPEG
            //    sekaligus otomatis menerapkan orientasi EXIF & memaksa bitmap software agar compress() sukses.
            val decodedWithExif: Pair<Bitmap, Int> = decodeFromLocalFile(localFile, profile)
            val decoded = decodedWithExif.first
            val exifOrientation = decodedWithExif.second

            try {
                compressBitmapToProfile(
                    source = decoded,
                    exifOrientation = exifOrientation,
                    profile = profile,
                    recycleSource = true
                )
            } catch (e: Throwable) {
                if (!decoded.isRecycled) decoded.recycle()
                if (e is IllegalStateException && !e.message.isNullOrBlank()) {
                    throw e
                }
                Log.w(TAG, "Gagal kompres bitmap dari URI=$uri", e)
                throw IllegalStateException(ERROR_GENERIC)
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Gagal proses URI=$uri: ${e.message}")
            throw e
        } catch (e: Throwable) {
            Log.w(TAG, "Error tak terduga saat proses URI=$uri", e)
            throw IllegalStateException(ERROR_GENERIC)
        } finally {
            try {
                tempFileToDelete?.delete()
            } catch (_: Exception) {
                // ignore cleanup failure
            }
        }
    }

    private fun copyUriToTempFile(
        context: Context,
        uri: Uri,
        maxOriginalBytes: Long
    ): File {
        val resolver = context.contentResolver
        val dir = File(context.cacheDir, "img_tmp").apply {
            if (!exists()) mkdirs()
        }
        val tmpFile = File(dir, "src_${UUID.randomUUID().toString().take(12)}.tmp")
        var success = false
        try {
            val stream: InputStream? = try {
                resolver.openInputStream(uri)
            } catch (e: Exception) {
                Log.w(TAG, "openInputStream gagal untuk $uri, coba openFileDescriptor", e)
                null
            }
            if (stream != null) {
                stream.use { input ->
                    copyStreamWithLimit(input, tmpFile, maxOriginalBytes)
                }
            } else {
                val pfd = resolver.openFileDescriptor(uri, "r")
                    ?: throw IllegalStateException(ERROR_EMPTY_FILE)
                ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
                    copyStreamWithLimit(input, tmpFile, maxOriginalBytes)
                }
            }
            if (tmpFile.length() <= 0L) {
                throw IllegalStateException(ERROR_EMPTY_FILE)
            }
            success = true
            return tmpFile
        } finally {
            if (!success) {
                try {
                    tmpFile.delete()
                } catch (_: Exception) {
                    // ignore
                }
            }
        }
    }

    private fun copyStreamWithLimit(
        input: InputStream,
        destination: File,
        maxOriginalBytes: Long
    ) {
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        FileOutputStream(destination).use { output ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxOriginalBytes) {
                    throw IllegalStateException(ERROR_TOO_LARGE_SOURCE)
                }
                output.write(buffer, 0, read)
            }
            output.flush()
        }
    }

    private fun decodeFromLocalFile(
        file: File,
        profile: ImageCompressionProfile
    ): Pair<Bitmap, Int> {
        // Primary on API 28+: ImageDecoder (handles HEIC/HEIF/AVIF/WebP/PNG/JPEG + auto EXIF)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val bitmap = decodeWithImageDecoder(file, profile.maxSide * 2)
                return bitmap to ExifInterface.ORIENTATION_NORMAL
            } catch (e: OutOfMemoryError) {
                Log.w(TAG, "ImageDecoder OOM, retry ukuran lebih kecil", e)
                try {
                    val bitmap = decodeWithImageDecoder(file, profile.maxSide)
                    return bitmap to ExifInterface.ORIENTATION_NORMAL
                } catch (retryErr: Throwable) {
                    Log.w(TAG, "ImageDecoder retry gagal, lanjut ke BitmapFactory", retryErr)
                }
            } catch (e: Throwable) {
                Log.w(TAG, "ImageDecoder gagal, lanjut ke BitmapFactory", e)
            }
        }

        // Fallback: BitmapFactory + ExifInterface
        val bmp = decodeWithBitmapFactory(file, profile.maxSide)
        val orientation = readExifOrientation(file)
        return bmp to orientation
    }

    private fun decodeWithImageDecoder(file: File, maxDecodeSide: Int): Bitmap {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            throw UnsupportedOperationException("ImageDecoder requires API 28+")
        }
        val source = ImageDecoder.createSource(file)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val w = info.size.width
            val h = info.size.height
            val largest = maxOf(w, h)
            if (largest > maxDecodeSide && w > 0 && h > 0) {
                val ratio = maxDecodeSide.toFloat() / largest.toFloat()
                val targetW = (w * ratio).toInt().coerceAtLeast(1)
                val targetH = (h * ratio).toInt().coerceAtLeast(1)
                decoder.setTargetSize(targetW, targetH)
            }
        }
    }

    private fun decodeWithBitmapFactory(file: File, maxSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalStateException(ERROR_GENERIC)
        }

        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > maxSide * 2 ||
            bounds.outHeight / sampleSize > maxSide * 2
        ) {
            sampleSize *= 2
        }

        // Coba ARGB_8888 dulu; jika OOM, naikkan sampleSize & pakai RGB_565
        for (attempt in 0..2) {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = if (attempt == 0) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
            }
            try {
                val decoded = BitmapFactory.decodeFile(file.absolutePath, opts)
                if (decoded != null) return decoded
            } catch (_: OutOfMemoryError) {
                // retry smaller
            }
            sampleSize *= 2
        }
        throw IllegalStateException(ERROR_GENERIC)
    }

    private fun readExifOrientation(file: File): Int = try {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    fun compressBitmapToProfile(
        source: Bitmap,
        exifOrientation: Int = ExifInterface.ORIENTATION_NORMAL,
        profile: ImageCompressionProfile,
        recycleSource: Boolean = false
    ): CompressedImageResult {
        var current: Bitmap = ensureCompressibleSoftwareBitmap(source, recycleSource)
        val oriented = applyExifOrientation(
            bitmap = current,
            orientation = exifOrientation,
            recycleInput = (recycleSource || current !== source)
        )
        current = oriented

        val initialScaled = scaleDownIfNeeded(current, profile.maxSide)
        if (initialScaled !== current && (recycleSource || current !== source)) {
            if (!current.isRecycled) current.recycle()
        }
        current = initialScaled

        val targetSides = buildList {
            add(profile.maxSide)
            add((profile.maxSide * 0.8f).toInt().coerceAtLeast(320))
            add((profile.maxSide * 0.64f).toInt().coerceAtLeast(280))
            add(240)
            add(180)
        }.distinct().filter { it <= maxOf(current.width, current.height) || it == profile.maxSide }

        var bestResult: CompressedImageResult? = null
        try {
            for ((idx, targetSide) in targetSides.withIndex()) {
                if (idx > 0) {
                    val resized = scaleDownIfNeeded(current, targetSide)
                    if (resized !== current && (recycleSource || current !== source)) {
                        if (!current.isRecycled) current.recycle()
                    }
                    current = resized
                }

                val floorQuality = if (idx >= targetSides.lastIndex - 1) {
                    minOf(profile.minQuality, 20)
                } else {
                    profile.minQuality
                }

                var quality = profile.startQuality
                while (quality >= floorQuality) {
                    val baos = ByteArrayOutputStream()
                    val ok = current.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    if (!ok) {
                        // Force-copy to fresh ARGB_8888 if compress returns false
                        val flattened = flattenOntoWhiteArgb(current)
                        val retryOk = flattened.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                        if (!flattened.isRecycled) flattened.recycle()
                        if (!retryOk) break
                    }
                    val jpegBytes = baos.toByteArray()
                    val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                    if (jpegBytes.size <= profile.maxRawBytes && encoded.length <= profile.maxBase64Chars) {
                        bestResult = CompressedImageResult(
                            base64 = encoded,
                            jpegByteSize = jpegBytes.size,
                            width = current.width,
                            height = current.height
                        )
                        break
                    }
                    if (quality == floorQuality) break
                    quality = (quality - 10).coerceAtLeast(floorQuality)
                }
                if (bestResult != null) break
            }
        } finally {
            if (recycleSource || current !== source) {
                if (!current.isRecycled) current.recycle()
            }
        }

        return bestResult ?: throw IllegalStateException(ERROR_GENERIC)
    }

    private fun ensureCompressibleSoftwareBitmap(
        source: Bitmap,
        recycleSource: Boolean
    ): Bitmap {
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            source.config == Bitmap.Config.HARDWARE
        val isUnsupportedConfig = source.config == null ||
            (source.config != Bitmap.Config.ARGB_8888 && source.config != Bitmap.Config.RGB_565)
        val needsFlatten = source.hasAlpha() || isHardware || isUnsupportedConfig
        if (!needsFlatten) return source

        val safeCopy = if (isHardware) {
            val copied = source.copy(Bitmap.Config.ARGB_8888, false)
            if (copied != null) {
                val flattened = if (copied.hasAlpha()) {
                    flattenOntoWhiteArgb(copied).also { if (!copied.isRecycled) copied.recycle() }
                } else {
                    copied
                }
                if (recycleSource && !source.isRecycled) source.recycle()
                return flattened
            }
            flattenOntoWhiteArgb(source)
        } else {
            flattenOntoWhiteArgb(source)
        }
        if (safeCopy !== source && recycleSource && !source.isRecycled) {
            source.recycle()
        }
        return safeCopy
    }

    private fun flattenOntoWhiteArgb(source: Bitmap): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val output = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, 0f, 0f, null)
        return output
    }

    fun compressUriToBase64(
        context: Context,
        uri: Uri,
        profile: ImageCompressionProfile = ImageCompressionProfile.ATTACHMENT
    ): String = compressUriToProfile(context, uri, profile).base64

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val cleaned = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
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
        if (transformed !== bitmap && recycleInput && !bitmap.isRecycled) {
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

package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Base64
import android.util.Log
import android.util.LruCache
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

class PhotoProcessingException(
    val userMessage: String,
    val rawDetail: String,
    cause: Throwable? = null
) : IllegalStateException(userMessage, cause)

enum class ImageCompressionProfile(
    val maxSide: Int,
    val startQuality: Int,
    val qualitySteps: List<Int>,
    val minQuality: Int,
    val maxRawBytes: Int,
    val maxBase64Chars: Int,
    val maxOriginalBytes: Long
) {
    /**
     * Foto Menu: sisi terpanjang maks 600 px, JPEG kualitas 0.75 -> 0.6 -> 0.5 -> 0.4, hasil akhir < 150 KB.
     */
    MENU(
        maxSide = 600,
        startQuality = 75,
        qualitySteps = listOf(75, 60, 50, 40),
        minQuality = 40,
        maxRawBytes = 110 * 1024,
        maxBase64Chars = 150 * 1024,
        maxOriginalBytes = 15L * 1024L * 1024L
    ),

    /**
     * Thumbnail Menu (Daftar Menu & Kasir): sisi terpanjang maks 200 px, hasil akhir < 20 KB JPEG.
     */
    MENU_THUMB(
        maxSide = 200,
        startQuality = 70,
        qualitySteps = listOf(70, 60, 50, 40, 30, 20),
        minQuality = 18,
        maxRawBytes = 19 * 1024,
        maxBase64Chars = 26 * 1024,
        maxOriginalBytes = 15L * 1024L * 1024L
    ),

    /**
     * Bukti Makol & Foto Nota: sisi terpanjang maks 1280 px, JPEG kualitas 0.70, hasil akhir < 400 KB
     * (Base64 < 545 KB agar dokumen koleksi "lampiran" tetap di bawah 700 KB).
     */
    ATTACHMENT(
        maxSide = 1280,
        startQuality = 70,
        qualitySteps = listOf(70, 60, 50, 40, 30),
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
    val mimeType: String = "image/jpeg",
    val isRawFallback: Boolean = false,
    val fallbackReason: String? = null
)

object ReceiptImageHelper {
    private const val TAG = "ReceiptImageHelper"
    const val ERROR_GENERIC = "Foto gagal diproses, coba foto lain"
    const val ERROR_TOO_LARGE_SOURCE = "Ukuran foto asli melebihi batas 15 MB, coba foto lain"
    const val ERROR_EMPTY_FILE = "File foto kosong atau belum tersimpan, coba ambil/pilih ulang"
    const val ERROR_UNSUPPORTED_FORMAT = "Format foto tidak didukung, gunakan JPG atau PNG. Coba gunakan screenshot atau foto biasa."
    const val MAX_RAW_FALLBACK_BYTES = 500 * 1024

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
        val errors = mutableListOf<String>()
        var detectedMime: String = try {
            context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
        } catch (e: Throwable) {
            errors.add("getType: ${describeThrowable(e)}")
            ""
        }

        return try {
            val localFile: File = if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
                val direct = File(uri.path!!)
                if (!direct.exists() || !direct.isFile) {
                    throw PhotoProcessingException(
                        userMessage = ERROR_EMPTY_FILE,
                        rawDetail = "File not found: ${direct.name}"
                    )
                }
                val len = direct.length()
                if (len <= 0L) {
                    throw PhotoProcessingException(
                        userMessage = ERROR_EMPTY_FILE,
                        rawDetail = "Empty file (0 bytes): ${direct.name}"
                    )
                }
                if (len > profile.maxOriginalBytes) {
                    throw PhotoProcessingException(
                        userMessage = ERROR_TOO_LARGE_SOURCE,
                        rawDetail = "File too large: ${len / 1024} KB"
                    )
                }
                direct
            } else {
                copyUriToTempFile(context, uri, profile.maxOriginalBytes).also {
                    tempFileToDelete = it
                }
            }

            // Deteksi MIME/format sebenarnya dari header byte + ekstensi + ContentResolver
            val headerBytes = readHeaderBytes(localFile)
            val magicMime = detectMimeFromMagicBytes(headerBytes)
            val extMime = detectMimeFromPath(uri.lastPathSegment.orEmpty().ifBlank { localFile.name })
            val resolvedMime = magicMime.ifBlank { detectedMime.ifBlank { extMime } }
            detectedMime = resolvedMime

            val isHeicOrAvif = isHeicOrUnsupportedMime(resolvedMime) ||
                isHeicOrAvifMagic(headerBytes) ||
                isHeicExtension(uri.lastPathSegment.orEmpty()) ||
                isHeicExtension(localFile.name)

            if (profile == ImageCompressionProfile.MENU && isHeicOrAvif) {
                throw PhotoProcessingException(
                    userMessage = ERROR_UNSUPPORTED_FORMAT,
                    rawDetail = "Unsupported format: ${resolvedMime.ifBlank { "heic/heif" }} (${localFile.name})"
                )
            }

            val rawBytes: ByteArray? = if (localFile.length() <= MAX_RAW_FALLBACK_BYTES) {
                try {
                    localFile.readBytes()
                } catch (e: Throwable) {
                    errors.add("readBytes: ${describeThrowable(e)}")
                    null
                }
            } else {
                null
            }

            // Decode paling kompatibel: BitmapFactory -> byteArray -> ImageDecoder (API 28+)
            val decodedPair = tryDecodeCompatible(localFile, rawBytes, profile, errors)

            if (decodedPair == null) {
                // Jika pengolahan gagal tapi file asli JPG/PNG/WebP/GIF < 500 KB, pakai fallback asli (disimpan ke foto_menu)
                if (profile == ImageCompressionProfile.MENU &&
                    rawBytes != null &&
                    rawBytes.isNotEmpty() &&
                    rawBytes.size <= MAX_RAW_FALLBACK_BYTES &&
                    isWebCompatibleRawImage(resolvedMime, headerBytes)
                ) {
                    val encodedRaw = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                    val reason = errors.joinToString(" | ").ifBlank { "Image decode failed" }
                    Log.w(TAG, "Decode gagal, memakai file asli fallback (${rawBytes.size} B, $resolvedMime): $reason")
                    return CompressedImageResult(
                        base64 = encodedRaw,
                        jpegByteSize = rawBytes.size,
                        width = 0,
                        height = 0,
                        mimeType = resolvedMime.ifBlank { "image/jpeg" },
                        isRawFallback = true,
                        fallbackReason = reason
                    )
                }

                val detail = errors.joinToString(" | ").ifBlank {
                    "Image load failed (mime=${resolvedMime.ifBlank { "unknown" }}, size=${localFile.length()} B)"
                }
                if (isHeicOrAvif) {
                    throw PhotoProcessingException(
                        userMessage = ERROR_UNSUPPORTED_FORMAT,
                        rawDetail = detail
                    )
                }
                throw PhotoProcessingException(
                    userMessage = ERROR_GENERIC,
                    rawDetail = detail
                )
            }

            val (decoded, exifOrientation) = decodedPair
            try {
                compressBitmapToProfile(
                    source = decoded,
                    exifOrientation = exifOrientation,
                    profile = profile,
                    recycleSource = true
                )
            } catch (e: Throwable) {
                if (!decoded.isRecycled) decoded.recycle()
                val reason = when (e) {
                    is PhotoProcessingException -> e.rawDetail
                    else -> describeThrowable(e)
                }
                errors.add("compress: $reason")

                // Jika kompresi canvas gagal namun file asli < 500 KB & JPG/PNG/WebP/GIF, simpan file asli ke foto_menu
                if (profile == ImageCompressionProfile.MENU &&
                    rawBytes != null &&
                    rawBytes.isNotEmpty() &&
                    rawBytes.size <= MAX_RAW_FALLBACK_BYTES &&
                    isWebCompatibleRawImage(resolvedMime, headerBytes)
                ) {
                    val encodedRaw = Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                    Log.w(TAG, "Kompresi gagal, memakai file asli fallback (${rawBytes.size} B): $reason")
                    return CompressedImageResult(
                        base64 = encodedRaw,
                        jpegByteSize = rawBytes.size,
                        width = 0,
                        height = 0,
                        mimeType = resolvedMime.ifBlank { "image/jpeg" },
                        isRawFallback = true,
                        fallbackReason = reason
                    )
                }

                Log.e(TAG, "Gagal kompres bitmap dari URI=$uri: $reason", e)
                if (e is PhotoProcessingException) throw e
                throw PhotoProcessingException(
                    userMessage = ERROR_GENERIC,
                    rawDetail = reason,
                    cause = e
                )
            }
        } catch (e: PhotoProcessingException) {
            Log.e(TAG, "Gagal proses URI=$uri | ${e.userMessage} | Detail: ${e.rawDetail}", e)
            throw e
        } catch (e: Throwable) {
            val detail = describeThrowable(e)
            Log.e(TAG, "Error tak terduga saat proses URI=$uri: $detail", e)
            throw PhotoProcessingException(
                userMessage = if (isHeicOrUnsupportedMime(detectedMime)) ERROR_UNSUPPORTED_FORMAT else ERROR_GENERIC,
                rawDetail = detail,
                cause = e
            )
        } finally {
            try {
                tempFileToDelete?.delete()
            } catch (_: Exception) {
                // ignore cleanup failure
            }
        }
    }

    private fun tryDecodeCompatible(
        file: File,
        rawBytes: ByteArray?,
        profile: ImageCompressionProfile,
        errors: MutableList<String>
    ): Pair<Bitmap, Int>? {
        val orientation = readExifOrientation(file)

        // 1. Paling kompatibel: BitmapFactory.decodeFile (bekerja di semua API & OEM tanpa bug hardware allocator)
        try {
            val bmp = decodeWithBitmapFactory(file, profile.maxSide)
            return bmp to orientation
        } catch (e: Throwable) {
            errors.add("BitmapFactory.decodeFile: ${describeThrowable(e)}")
        }

        // 2. Fallback in-memory: BitmapFactory.decodeByteArray (bila file < 500 KB)
        if (rawBytes != null && rawBytes.isNotEmpty()) {
            try {
                val bmp = decodeWithByteArray(rawBytes, profile.maxSide)
                if (bmp != null) return bmp to orientation
                errors.add("BitmapFactory.decodeByteArray returned null")
            } catch (e: Throwable) {
                errors.add("BitmapFactory.decodeByteArray: ${describeThrowable(e)}")
            }
        }

        // 3. Fallback modern (API 28+): ImageDecoder software allocator (membantu HEIC/AVIF/WebP pada Android yang mendukung)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val bmp = decodeWithImageDecoder(file, profile.maxSide * 2)
                return bmp to ExifInterface.ORIENTATION_NORMAL
            } catch (e: OutOfMemoryError) {
                errors.add("ImageDecoder OOM: ${describeThrowable(e)}")
                try {
                    val bmp = decodeWithImageDecoder(file, profile.maxSide)
                    return bmp to ExifInterface.ORIENTATION_NORMAL
                } catch (retryErr: Throwable) {
                    errors.add("ImageDecoder retry: ${describeThrowable(retryErr)}")
                }
            } catch (e: Throwable) {
                errors.add("ImageDecoder: ${describeThrowable(e)}")
            }
        }

        return null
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
        var openStreamError: String? = null
        try {
            val stream: InputStream? = try {
                resolver.openInputStream(uri)
            } catch (e: Throwable) {
                openStreamError = describeThrowable(e)
                Log.w(TAG, "openInputStream gagal untuk $uri, coba openFileDescriptor", e)
                null
            }
            if (stream != null) {
                stream.use { input ->
                    copyStreamWithLimit(input, tmpFile, maxOriginalBytes)
                }
            } else {
                val pfd = try {
                    resolver.openFileDescriptor(uri, "r")
                } catch (e: Throwable) {
                    throw PhotoProcessingException(
                        userMessage = ERROR_GENERIC,
                        rawDetail = "openFileDescriptor failed: ${describeThrowable(e)}" +
                            (openStreamError?.let { " (openInputStream: $it)" } ?: ""),
                        cause = e
                    )
                } ?: throw PhotoProcessingException(
                    userMessage = ERROR_EMPTY_FILE,
                    rawDetail = "ContentResolver returned null stream" +
                        (openStreamError?.let { " ($it)" } ?: "")
                )
                ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
                    copyStreamWithLimit(input, tmpFile, maxOriginalBytes)
                }
            }
            if (tmpFile.length() <= 0L) {
                throw PhotoProcessingException(
                    userMessage = ERROR_EMPTY_FILE,
                    rawDetail = "Copied stream is 0 bytes for $uri"
                )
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
                    throw PhotoProcessingException(
                        userMessage = ERROR_TOO_LARGE_SOURCE,
                        rawDetail = "Stream exceeded ${maxOriginalBytes / (1024 * 1024)} MB"
                    )
                }
                output.write(buffer, 0, read)
            }
            output.flush()
        }
    }

    private fun decodeWithImageDecoder(file: File, maxDecodeSide: Int): Bitmap {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            throw UnsupportedOperationException("ImageDecoder requires API 28+")
        }
        val source = ImageDecoder.createSource(file)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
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
            throw IllegalStateException(
                "BitmapFactory bounds invalid (${bounds.outWidth}x${bounds.outHeight}, mime=${bounds.outMimeType ?: "unknown"})"
            )
        }

        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > maxSide * 2 ||
            bounds.outHeight / sampleSize > maxSide * 2
        ) {
            sampleSize *= 2
        }

        var lastError: Throwable? = null
        for (attempt in 0..2) {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = if (attempt == 0) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
            }
            try {
                val decoded = BitmapFactory.decodeFile(file.absolutePath, opts)
                if (decoded != null) return decoded
            } catch (oom: OutOfMemoryError) {
                lastError = oom
            }
            sampleSize *= 2
        }
        throw IllegalStateException(
            "BitmapFactory decode returned null (mime=${bounds.outMimeType ?: "unknown"})",
            lastError
        )
    }

    private fun decodeWithByteArray(bytes: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            while (
                bounds.outWidth / sampleSize > maxSide * 2 ||
                bounds.outHeight / sampleSize > maxSide * 2
            ) {
                sampleSize *= 2
            }
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: OutOfMemoryError) {
            opts.inSampleSize = sampleSize * 2
            opts.inPreferredConfig = Bitmap.Config.RGB_565
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }
    }

    private fun readExifOrientation(file: File): Int = try {
        ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
    }

    /**
     * Meratakan ke kanvas ARGB_8888 berlatar PUTIH (supaya PNG transparan tidak menjadi hitam),
     * menerapkan orientasi EXIF, mengecilkan sisi terpanjang ke batas profil, lalu mengompres JPEG bertahap.
     */
    fun compressBitmapToProfile(
        source: Bitmap,
        exifOrientation: Int = ExifInterface.ORIENTATION_NORMAL,
        profile: ImageCompressionProfile,
        recycleSource: Boolean = false
    ): CompressedImageResult {
        var current: Bitmap = drawOntoWhiteSoftwareCanvas(source, exifOrientation, profile.maxSide)
        if (recycleSource && current !== source && !source.isRecycled) {
            source.recycle()
        }

        val targetSides = if (profile == ImageCompressionProfile.MENU_THUMB) {
            listOf(profile.maxSide, 160, 128, 96)
        } else {
            buildList {
                add(profile.maxSide)
                add((profile.maxSide * 0.8f).toInt().coerceAtLeast(320))
                add((profile.maxSide * 0.64f).toInt().coerceAtLeast(280))
                add(240)
                add(180)
            }
        }.distinct().filter { it <= maxOf(current.width, current.height) || it == profile.maxSide }

        var bestResult: CompressedImageResult? = null
        var lastSize = 0
        var lastCompressOk = true
        try {
            for ((idx, targetSide) in targetSides.withIndex()) {
                if (idx > 0) {
                    val resized = drawScaledOntoWhiteCanvas(current, targetSide)
                    if (resized !== current && !current.isRecycled) {
                        current.recycle()
                    }
                    current = resized
                }

                val qualities = if (idx >= targetSides.lastIndex - 1) {
                    (profile.qualitySteps + listOf(30, 20)).distinct().sortedDescending()
                } else {
                    profile.qualitySteps
                }

                for (quality in qualities) {
                    val baos = ByteArrayOutputStream()
                    val ok = current.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    lastCompressOk = ok
                    if (!ok) continue
                    val jpegBytes = baos.toByteArray()
                    lastSize = jpegBytes.size
                    val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                    if (jpegBytes.size <= profile.maxRawBytes && encoded.length <= profile.maxBase64Chars) {
                        bestResult = CompressedImageResult(
                            base64 = encoded,
                            jpegByteSize = jpegBytes.size,
                            width = current.width,
                            height = current.height,
                            mimeType = "image/jpeg"
                        )
                        break
                    }
                }
                if (bestResult != null) break
            }
        } finally {
            if (!current.isRecycled) {
                current.recycle()
            }
        }

        return bestResult ?: throw PhotoProcessingException(
            userMessage = ERROR_GENERIC,
            rawDetail = if (!lastCompressOk) {
                "Bitmap.compress(JPEG) returned false"
            } else {
                "Compressed image still too large (${lastSize / 1024} KB > ${profile.maxRawBytes / 1024} KB)"
            }
        )
    }

    private fun drawOntoWhiteSoftwareCanvas(
        source: Bitmap,
        orientation: Int,
        maxSide: Int
    ): Bitmap {
        val safeSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        } else {
            source
        }

        val srcW = safeSource.width.coerceAtLeast(1)
        val srcH = safeSource.height.coerceAtLeast(1)
        val swapsAxes = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE
        val orientedW = if (swapsAxes) srcH else srcW
        val orientedH = if (swapsAxes) srcW else srcH

        val largest = maxOf(orientedW, orientedH)
        val scale = if (largest > maxSide) maxSide.toFloat() / largest.toFloat() else 1f
        val targetW = (orientedW * scale).toInt().coerceAtLeast(1)
        val targetH = (orientedH * scale).toInt().coerceAtLeast(1)

        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        // Latar putih wajib supaya PNG transparan tidak menjadi hitam saat diubah ke JPEG
        output.eraseColor(Color.WHITE)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED) {
            val dst = android.graphics.Rect(0, 0, targetW, targetH)
            canvas.drawBitmap(safeSource, null, dst, paint)
        } else {
            val matrix = Matrix().apply {
                postTranslate(-srcW / 2f, -srcH / 2f)
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                        postRotate(90f)
                        postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                        postRotate(270f)
                        postScale(-1f, 1f)
                    }
                }
                if (scale < 1f) {
                    postScale(scale, scale)
                }
                postTranslate(targetW / 2f, targetH / 2f)
            }
            canvas.drawBitmap(safeSource, matrix, paint)
        }

        if (safeSource !== source && !safeSource.isRecycled) {
            safeSource.recycle()
        }
        return output
    }

    private fun drawScaledOntoWhiteCanvas(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val largest = maxOf(w, h)
        if (largest <= maxSide) return source
        val scale = maxSide.toFloat() / largest.toFloat()
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        val output = Bitmap.createBitmap(newW, newH, Bitmap.Config.ARGB_8888)
        output.eraseColor(Color.WHITE)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, null, android.graphics.Rect(0, 0, newW, newH), paint)
        return output
    }

    fun compressUriToBase64(
        context: Context,
        uri: Uri,
        profile: ImageCompressionProfile = ImageCompressionProfile.ATTACHMENT
    ): String = compressUriToProfile(context, uri, profile).base64

    private val decodedImageCache = object : LruCache<String, ImageBitmap>(48) {}

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val cleaned = base64.substringAfter("base64,", base64)
            val cacheKey = "${cleaned.length}:${cleaned.hashCode()}:${cleaned.take(24)}:${cleaned.takeLast(16)}"
            decodedImageCache.get(cacheKey)?.let { return it }
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            if (decoded != null) {
                decodedImageCache.put(cacheKey, decoded)
            }
            decoded
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Membuat thumbnail JPEG ringan (maks 200 px, < 20 KB) dari foto Base64/data URL yang ada.
     */
    fun createThumbnailFromBase64(base64OrDataUrl: String): CompressedImageResult? {
        if (base64OrDataUrl.isBlank()) return null
        return try {
            val cleaned = base64OrDataUrl.substringAfter("base64,", base64OrDataUrl).trim()
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            val bitmap = decodeWithByteArray(bytes, ImageCompressionProfile.MENU_THUMB.maxSide) ?: return null
            compressBitmapToProfile(
                source = bitmap,
                exifOrientation = ExifInterface.ORIENTATION_NORMAL,
                profile = ImageCompressionProfile.MENU_THUMB,
                recycleSource = true
            )
        } catch (e: Throwable) {
            Log.w(TAG, "Gagal membuat thumbnail menu: ${describeThrowable(e)}")
            null
        }
    }

    private fun readHeaderBytes(file: File): ByteArray {
        return try {
            val buf = ByteArray(32)
            file.inputStream().use { input ->
                val count = input.read(buf)
                if (count <= 0) ByteArray(0) else buf.copyOf(count)
            }
        } catch (_: Throwable) {
            ByteArray(0)
        }
    }

    private fun detectMimeFromMagicBytes(header: ByteArray): String {
        if (header.size >= 3 &&
            header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() &&
            header[2] == 0xFF.toByte()
        ) return "image/jpeg"

        if (header.size >= 8 &&
            header[0] == 0x89.toByte() &&
            header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() &&
            header[3] == 0x47.toByte()
        ) return "image/png"

        if (header.size >= 6 &&
            header[0] == 0x47.toByte() &&
            header[1] == 0x49.toByte() &&
            header[2] == 0x46.toByte()
        ) return "image/gif"

        if (header.size >= 12 &&
            header[0] == 0x52.toByte() &&
            header[1] == 0x49.toByte() &&
            header[2] == 0x46.toByte() &&
            header[3] == 0x46.toByte() &&
            header[8] == 0x57.toByte() &&
            header[9] == 0x45.toByte() &&
            header[10] == 0x42.toByte() &&
            header[11] == 0x50.toByte()
        ) return "image/webp"

        if (isHeicOrAvifMagic(header)) {
            val brand = if (header.size >= 12) String(header, 8, 4, Charsets.US_ASCII).lowercase(Locale.US) else ""
            return if (brand.startsWith("avif") || brand.startsWith("avis")) "image/avif" else "image/heic"
        }

        return ""
    }

    private fun isHeicOrAvifMagic(header: ByteArray): Boolean {
        if (header.size < 12) return false
        val boxType = String(header, 4, 4, Charsets.US_ASCII)
        if (boxType != "ftyp") return false
        val brand = String(header, 8, 4, Charsets.US_ASCII).lowercase(Locale.US)
        return brand in setOf("heic", "heix", "hevc", "hevx", "heim", "heis", "hevm", "hevs", "mif1", "msf1", "avif", "avis")
    }

    private fun detectMimeFromPath(name: String): String {
        val lower = name.lowercase(Locale.US)
        return when {
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".heic") || lower.endsWith(".heif") -> "image/heic"
            lower.endsWith(".avif") -> "image/avif"
            else -> ""
        }
    }

    private fun isHeicOrUnsupportedMime(mime: String): Boolean {
        val m = mime.lowercase(Locale.US)
        return m.contains("heic") || m.contains("heif") || m.contains("avif") || m.contains("tiff")
    }

    private fun isHeicExtension(name: String): Boolean {
        val lower = name.lowercase(Locale.US)
        return lower.endsWith(".heic") || lower.endsWith(".heif") || lower.endsWith(".avif")
    }

    private fun isWebCompatibleRawImage(mime: String, header: ByteArray): Boolean {
        val m = mime.lowercase(Locale.US)
        if (m in setOf("image/jpeg", "image/png", "image/webp", "image/gif")) return true
        val magic = detectMimeFromMagicBytes(header)
        return magic in setOf("image/jpeg", "image/png", "image/webp", "image/gif")
    }

    fun describeThrowable(t: Throwable): String {
        val cls = t::class.java.simpleName.ifBlank { "Error" }
        val msg = t.message?.trim().orEmpty()
        return if (msg.isNotBlank()) "$cls: $msg".take(180) else cls
    }
}

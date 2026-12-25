package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.model.MakolOrderItemLine
import com.example.model.MakolPlatformKey
import com.example.model.MakolScreenshotDraft
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.UUID

private const val TAG = "MakolScreenshotParser"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIM = 1280

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Membaca screenshot pesanan GrabFood / GoFood / ShopeeFood menggunakan Firebase AI Logic
 * (`gemini-4-hydrogen` + failover otomatis ke `gemini-3.5-flash-lite`) dengan output JSON terstruktur.
 */
object MakolScreenshotParser {

    private val orderSchema = Schema.obj(
        properties = mapOf(
            "platform" to Schema.enumeration(
                values = listOf("GrabFood", "GoFood", "ShopeeFood", "UNKNOWN"),
                description = "Platform aplikasi merchant pada screenshot"
            ),
            "orderNumber" to Schema.string(
                description = "Nomor pesanan/order ID tanpa spasi berlebih, atau string kosong jika tidak terlihat"
            ),
            "grossAmount" to Schema.integer(
                description = "Total nominal kotor pesanan dalam Rupiah (bilangan bulat tanpa titik/Rp). Isi 0 jika tidak terbaca."
            ),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Nama menu makanan/minuman"),
                        "qty" to Schema.integer(description = "Jumlah item"),
                        "price" to Schema.integer(description = "Harga subtotal atau satuan dalam Rupiah (0 jika tidak terlihat)")
                    )
                ),
                description = "Daftar menu yang dipesan pada screenshot"
            ),
            "platformConfidence" to Schema.enumeration(
                values = listOf("HIGH", "LOW"),
                description = "HIGH jika platform jelas terlihat, LOW jika ragu/terpotong"
            ),
            "orderNumberConfidence" to Schema.enumeration(
                values = listOf("HIGH", "LOW"),
                description = "HIGH jika nomor pesanan jelas, LOW jika kabur/kosong"
            ),
            "amountConfidence" to Schema.enumeration(
                values = listOf("HIGH", "LOW"),
                description = "HIGH jika total nominal sangat jelas, LOW jika kabur, terpotong, atau ambigu antara kotor/bersih"
            ),
            "warningNote" to Schema.string(
                description = "Pesan singkat bahasa Indonesia jika ada kolom yang kurang jelas atau perlu dicek ulang"
            )
        ),
        optionalProperties = listOf("warningNote")
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = orderSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun parseScreenshots(
        context: Context,
        uris: List<Uri>
    ): Result<List<MakolScreenshotDraft>> {
        if (uris.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tidak ada screenshot yang dipilih."))
        }
        return try {
            val drafts = mutableListOf<MakolScreenshotDraft>()
            for (uri in uris) {
                currentCoroutineContext().ensureActive()
                val draft = parseSingleScreenshot(context, uri)
                drafts.add(draft)
            }
            Result.success(drafts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Screenshot parsing timed out", e)
            Result.failure(Exception("Waktu baca screenshot habis. Coba lagi dengan koneksi stabil."))
        } catch (e: Exception) {
            Log.e(TAG, "Screenshot parsing failed", e)
            Result.failure(e)
        }
    }

    private suspend fun parseSingleScreenshot(
        context: Context,
        uri: Uri
    ): MakolScreenshotDraft {
        val bitmap = withContext(Dispatchers.IO) {
            decodeScaledBitmap(context, uri)
        } ?: throw IllegalStateException("Gagal membuka gambar screenshot.")

        return try {
            val prompt = content {
                image(bitmap)
                text(
                    """
                    Baca screenshot pesanan makanan online (GrabFood, GoFood, atau ShopeeFood) dari aplikasi merchant Indonesia.
                    Ekstrak:
                    - platform: GrabFood, GoFood, ShopeeFood, atau UNKNOWN
                    - orderNumber: nomor pesanan/kode order (misal GF-1234, F-123456)
                    - grossAmount: total harga kotor pesanan (subtotal menu sebelum potongan komisi platform), angka bulat Rupiah
                    - items: daftar menu yang dipesan (name, qty, price)
                    Jika tulisan kabur, terpotong, atau ragu apakah angka sudah dipotong komisi, isi confidence dengan LOW dan beri warningNote singkat dalam bahasa Indonesia.
                    """.trimIndent()
                )
            }

            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                throw IllegalStateException("AI tidak mengembalikan hasil pembacaan screenshot.")
            }

            parseDraftJson(rawJson, uri.toString())
        } finally {
            bitmap.recycle()
        }
    }

    private fun parseDraftJson(rawJson: String, uriString: String): MakolScreenshotDraft {
        val json = JSONObject(rawJson)
        val rawPlatform = json.optString("platform", "UNKNOWN")
        val resolvedPlatform = if (rawPlatform.equals("UNKNOWN", ignoreCase = true) || rawPlatform.isBlank()) {
            MakolPlatformKey.GRAB.canonicalName
        } else {
            MakolPlatformKey.canonicalize(rawPlatform)
        }

        val orderNumber = json.optString("orderNumber", "").trim()
        val grossAmount = json.optLong("grossAmount", 0L).coerceAtLeast(0L)

        val itemsList = mutableListOf<MakolOrderItemLine>()
        val itemsArray = json.optJSONArray("items")
        if (itemsArray != null) {
            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue
                val qty = obj.optInt("qty", 1).coerceIn(1, 999)
                val price = obj.optLong("price", 0L).coerceAtLeast(0L)
                itemsList.add(MakolOrderItemLine(name = name, qty = qty, price = price))
            }
        }

        val uncertain = mutableListOf<String>()
        val platformConf = json.optString("platformConfidence", "HIGH")
        val orderConf = json.optString("orderNumberConfidence", "HIGH")
        val amountConf = json.optString("amountConfidence", "HIGH")
        if (rawPlatform.equals("UNKNOWN", ignoreCase = true) || platformConf.equals("LOW", ignoreCase = true)) {
            uncertain.add("platform")
        }
        if (orderNumber.isNotBlank() && orderConf.equals("LOW", ignoreCase = true)) {
            uncertain.add("nomor_pesanan")
        }
        if (grossAmount <= 0L || amountConf.equals("LOW", ignoreCase = true)) {
            uncertain.add("nominal")
        }

        val warning = json.optString("warningNote", "").trim()
        val finalWarning = when {
            warning.isNotBlank() -> warning
            "nominal" in uncertain -> "Nominal kurang jelas, mohon periksa kembali sebelum disimpan."
            "platform" in uncertain -> "Platform belum yakin terdeteksi, mohon pilih Grab atau GoFood."
            "nomor_pesanan" in uncertain -> "Nomor pesanan kurang jelas, mohon pastikan sudah benar."
            else -> ""
        }

        return MakolScreenshotDraft(
            id = UUID.randomUUID().toString(),
            sourceUriString = uriString,
            platform = resolvedPlatform,
            orderNumber = orderNumber,
            grossAmount = grossAmount,
            items = itemsList,
            uncertainFields = uncertain,
            warningNote = finalWarning
        )
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        var sample = 1
        while (maxSide / sample > MAX_IMAGE_DIM * 2) {
            sample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val currentMax = maxOf(decoded.width, decoded.height)
        val scaled = if (currentMax > MAX_IMAGE_DIM && currentMax > 0) {
            val ratio = MAX_IMAGE_DIM.toFloat() / currentMax.toFloat()
            val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        // Re-compress ringan jika bitmap asli sangat besar agar payload inline tetap < 2MB
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        val bytes = baos.toByteArray()
        val finalBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        if (finalBitmap != null && finalBitmap !== scaled) {
            scaled.recycle()
            return finalBitmap
        }
        return scaled
    }
}

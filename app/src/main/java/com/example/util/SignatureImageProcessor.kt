package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A single finger-drawn stroke in normalized coordinates (0..1 relative to the drawing pad).
 */
data class SignatureStrokePoint(val x: Float, val y: Float)

data class SignatureStroke(
    val points: List<SignatureStrokePoint>,
    val strokeWidthRatio: Float = 0.012f
)

data class SavedSignatureItem(
    val id: String,
    val label: String,
    val base64: String,
    val defaultScale: Float = 1.0f,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Processes signature bitmaps so photographed signatures on white/off-white paper become
 * pure black (#000000) ink strokes on a fully transparent background, with trimmed margins.
 */
object SignatureImageProcessor {

    const val MAX_BASE64_LENGTH = 148_000
    const val DEFAULT_MAX_WIDTH_PX = 460

    /**
     * Converts white/light paper background to transparent alpha and ink strokes to solid pure black
     * (#000000) with smooth anti-aliased alpha transitions. Also trims excess empty margins.
     */
    fun processUploadedSignature(
        source: Bitmap,
        maxWidthPx: Int = DEFAULT_MAX_WIDTH_PX
    ): Bitmap {
        val scaled = scaleDownIfNeeded(source, 800)
        val w = scaled.width
        val h = scaled.height
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)

        // Estimate paper luminance from border samples + bright pixels (handles dim/warm paper photos)
        val borderLumas = ArrayList<Int>(min(w * 2 + h * 2, 1600))
        val stepX = max(1, w / 80)
        val stepY = max(1, h / 80)
        for (x in 0 until w step stepX) {
            addLumaIfOpaque(pixels[x], borderLumas)
            addLumaIfOpaque(pixels[(h - 1) * w + x], borderLumas)
        }
        for (y in 0 until h step stepY) {
            addLumaIfOpaque(pixels[y * w], borderLumas)
            addLumaIfOpaque(pixels[y * w + (w - 1)], borderLumas)
        }

        // Fallback to full image upper sample if image already has transparent border
        val hasOpaqueBorder = borderLumas.isNotEmpty()
        val paperRef = if (hasOpaqueBorder) {
            borderLumas.sort()
            borderLumas[(borderLumas.size * 0.70).toInt().coerceIn(0, borderLumas.lastIndex)]
        } else {
            245
        }

        // Adaptive thresholds relative to paper brightness
        val whiteCutoff = (paperRef - 24).coerceIn(140, 232)
        val blackCutoff = (whiteCutoff - 105).coerceIn(45, 130)
        val range = (whiteCutoff - blackCutoff).coerceAtLeast(1).toFloat()

        val outPixels = IntArray(w * h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val c = pixels[rowOffset + x]
                val srcA = Color.alpha(c)
                if (srcA < 24) {
                    outPixels[rowOffset + x] = Color.TRANSPARENT
                    continue
                }
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                val luma = (0.299f * r + 0.587f * g + 0.114f * b)

                // Saturation bonus keeps blue/red pen ink crisp even if moderately bright
                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                val sat = maxCh - minCh
                val adjustedLuma = if (sat > 35 && luma < whiteCutoff + 20) {
                    luma - sat * 0.55f
                } else {
                    luma
                }

                val outAlpha = when {
                    adjustedLuma >= whiteCutoff -> 0
                    adjustedLuma <= blackCutoff -> srcA
                    else -> {
                        val t = ((whiteCutoff - adjustedLuma) / range).coerceIn(0f, 1f)
                        // Slightly boost contrast so ink looks crisp & solid black
                        val boosted = (t * t * (3f - 2f * t) * 1.18f).coerceIn(0f, 1f)
                        (boosted * srcA).roundToInt().coerceIn(0, 255)
                    }
                }

                if (outAlpha > 16) {
                    outPixels[rowOffset + x] = Color.argb(outAlpha, 0, 0, 0)
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                } else {
                    outPixels[rowOffset + x] = Color.TRANSPARENT
                }
            }
        }

        val processed = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        processed.setPixels(outPixels, 0, w, 0, 0, w, h)
        if (scaled !== source && !scaled.isRecycled) {
            scaled.recycle()
        }

        val cropped = if (maxX >= minX && maxY >= minY) {
            cropWithPadding(processed, minX, minY, maxX, maxY, padPx = 8)
        } else {
            processed
        }
        val finalBmp = scaleDownIfNeeded(cropped, maxWidthPx)
        if (finalBmp !== cropped && !cropped.isRecycled) cropped.recycle()
        if (cropped !== processed && !processed.isRecycled) processed.recycle()
        return finalBmp
    }

    private fun addLumaIfOpaque(pixel: Int, out: MutableList<Int>) {
        if (Color.alpha(pixel) >= 180) {
            val luma = (0.299f * Color.red(pixel) + 0.587f * Color.green(pixel) + 0.114f * Color.blue(pixel)).roundToInt()
            out.add(luma)
        }
    }

    /**
     * Renders finger-drawn strokes onto a transparent ARGB_8888 bitmap with smooth pure-black ink,
     * crops empty margins, and scales cleanly.
     */
    fun renderDrawnSignature(
        strokes: List<SignatureStroke>,
        widthPx: Int = 640,
        heightPx: Int = 280,
        maxWidthPx: Int = DEFAULT_MAX_WIDTH_PX
    ): Bitmap? {
        val valid = strokes.filter { it.points.isNotEmpty() }
        if (valid.isEmpty()) return null

        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }

        val minDim = min(widthPx, heightPx).toFloat()
        valid.forEach { stroke ->
            val sw = (stroke.strokeWidthRatio * minDim).coerceIn(2.5f, 18f)
            paint.strokeWidth = sw
            if (stroke.points.size == 1) {
                val p = stroke.points.first()
                canvas.drawCircle(p.x * widthPx, p.y * heightPx, sw * 0.55f, dotPaint)
            } else {
                val path = Path()
                val first = stroke.points.first()
                path.moveTo(first.x * widthPx, first.y * heightPx)
                for (i in 1 until stroke.points.size) {
                    val prev = stroke.points[i - 1]
                    val curr = stroke.points[i]
                    val mx = (prev.x + curr.x) * 0.5f * widthPx
                    val my = (prev.y + curr.y) * 0.5f * heightPx
                    path.quadTo(prev.x * widthPx, prev.y * heightPx, mx, my)
                }
                val last = stroke.points.last()
                path.lineTo(last.x * widthPx, last.y * heightPx)
                canvas.drawPath(path, paint)
            }
        }

        val trimmed = trimTransparentMargins(bmp, padPx = 8)
        val finalBmp = scaleDownIfNeeded(trimmed, maxWidthPx)
        if (trimmed !== bmp && !bmp.isRecycled) bmp.recycle()
        if (finalBmp !== trimmed && !trimmed.isRecycled) trimmed.recycle()
        return finalBmp
    }

    /**
     * Encodes a transparent bitmap as lossless PNG Base64, progressively downscaling if needed
     * to guarantee the output fits comfortably under Firestore's field limit.
     */
    fun encodeToPngBase64(bitmap: Bitmap, maxBase64Len: Int = MAX_BASE64_LENGTH): String {
        var current = bitmap
        var targetMaxDim = max(bitmap.width, bitmap.height).coerceAtMost(DEFAULT_MAX_WIDTH_PX)
        while (true) {
            val scaled = scaleDownIfNeeded(current, targetMaxDim)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 100, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            if (scaled !== bitmap && scaled !== current && !scaled.isRecycled) scaled.recycle()
            if (b64.length <= maxBase64Len || targetMaxDim <= 140) {
                return b64
            }
            targetMaxDim = (targetMaxDim * 0.78f).roundToInt().coerceAtLeast(140)
        }
    }

    fun decodeSignatureBitmap(rawBase64: String): Bitmap? {
        val raw = rawBase64.trim()
        if (raw.isBlank()) return null
        return try {
            val cleaned = raw.substringAfter("base64,", raw).trim()
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Throwable) {
            null
        }
    }

    fun decodeUriAndProcess(context: Context, uri: android.net.Uri): Bitmap {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth.coerceAtLeast(1)
        val rawH = boundsOpts.outHeight.coerceAtLeast(1)
        var sample = 1
        while (max(rawW / sample, rawH / sample) > 1200) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: throw IllegalStateException("Tidak dapat membaca gambar tanda tangan.")
        val result = processUploadedSignature(decoded, DEFAULT_MAX_WIDTH_PX)
        if (result !== decoded && !decoded.isRecycled) decoded.recycle()
        return result
    }

    private fun trimTransparentMargins(bmp: Bitmap, padPx: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val ro = y * w
            for (x in 0 until w) {
                if (Color.alpha(px[ro + x]) > 12) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        return if (maxX >= minX && maxY >= minY) cropWithPadding(bmp, minX, minY, maxX, maxY, padPx) else bmp
    }

    private fun cropWithPadding(bmp: Bitmap, minX: Int, minY: Int, maxX: Int, maxY: Int, padPx: Int): Bitmap {
        val l = (minX - padPx).coerceAtLeast(0)
        val t = (minY - padPx).coerceAtLeast(0)
        val r = (maxX + padPx).coerceAtMost(bmp.width - 1)
        val b = (maxY + padPx).coerceAtMost(bmp.height - 1)
        val cw = (r - l + 1).coerceAtLeast(1)
        val ch = (b - t + 1).coerceAtLeast(1)
        return Bitmap.createBitmap(bmp, l, t, cw, ch)
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val curMax = max(bmp.width, bmp.height)
        if (curMax <= maxDim) return bmp
        val ratio = maxDim.toFloat() / curMax.toFloat()
        val nw = (bmp.width * ratio).roundToInt().coerceAtLeast(1)
        val nh = (bmp.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, nw, nh, true)
    }
}

/**
 * Local device library of saved signatures so owners/staff can quickly pick from
 * previously drawn or uploaded transparent signatures on any bon.
 */
object SavedSignatureStore {
    private const val PREFS = "warung_saved_signatures_v1"
    private const val KEY_LIST = "signatures_json"
    private const val MAX_ITEMS = 10

    fun loadAll(context: Context): List<SavedSignatureItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LIST, "[]").orEmpty()
        return decodeList(raw)
    }

    fun save(context: Context, label: String, base64: String, defaultScale: Float = 1.0f): SavedSignatureItem {
        val cleanB64 = base64.trim()
        val current = loadAll(context).toMutableList()
        val item = SavedSignatureItem(
            id = "sig_${UUID.randomUUID().toString().take(8)}",
            label = label.trim().ifBlank { "TTD ${current.size + 1}" }.take(40),
            base64 = cleanB64,
            defaultScale = defaultScale.coerceIn(0.20f, 2.00f),
            createdAtMillis = System.currentTimeMillis()
        )
        // Deduplicate identical images
        current.removeAll { it.base64 == cleanB64 }
        current.add(0, item)
        val trimmed = current.take(MAX_ITEMS)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, encodeList(trimmed))
            .apply()
        return item
    }

    fun delete(context: Context, id: String) {
        val updated = loadAll(context).filterNot { it.id == id }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, encodeList(updated))
            .apply()
    }

    internal fun encodeList(items: List<SavedSignatureItem>): String {
        val arr = JSONArray()
        items.forEach { it ->
            arr.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("label", it.label)
                    put("base64", it.base64)
                    put("defaultScale", it.defaultScale.toDouble())
                    put("createdAtMillis", it.createdAtMillis)
                }
            )
        }
        return arr.toString()
    }

    internal fun decodeList(raw: String): List<SavedSignatureItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val b64 = o.optString("base64", "")
                    if (b64.isBlank()) continue
                    add(
                        SavedSignatureItem(
                            id = o.optString("id", "sig_$i"),
                            label = o.optString("label", "TTD ${i + 1}"),
                            base64 = b64,
                            defaultScale = o.optDouble("defaultScale", 1.0).toFloat().coerceIn(0.20f, 2.00f),
                            createdAtMillis = o.optLong("createdAtMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }
}

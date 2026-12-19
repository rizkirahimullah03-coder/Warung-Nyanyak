package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap
import java.util.Locale

data class QrisMetadata(
    val merchantName: String = "",
    val acquirerLabel: String = "",
    val isShopeePartner: Boolean = false,
    val isDynamicOriginally: Boolean = false
)

object QrisDynamicHelper {
    private val SHOPEE_PACKAGE_CANDIDATES = listOf(
        "com.shopee.merchant.id",
        "id.co.shopee.partner",
        "com.shopee.id"
    )

    fun sanitizePayload(raw: String?): String =
        raw.orEmpty().replace(Regex("[\\r\\n\\t]+"), "").trim()

    fun parseTlv(payload: String): List<Pair<String, String>> {
        val clean = sanitizePayload(payload)
        val result = mutableListOf<Pair<String, String>>()
        var index = 0
        while (index + 4 <= clean.length) {
            val tag = clean.substring(index, index + 2)
            val lenStr = clean.substring(index + 2, index + 4)
            val len = lenStr.toIntOrNull() ?: return emptyList()
            if (len < 0 || index + 4 + len > clean.length) return emptyList()
            val value = clean.substring(index + 4, index + 4 + len)
            result.add(tag to value)
            index += 4 + len
        }
        return if (index == clean.length) result else emptyList()
    }

    fun crc16CcittFalse(input: String): String {
        var crc = 0xFFFF
        val bytes = input.toByteArray(Charsets.UTF_8)
        for (b in bytes) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor 0x1021) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        return String.format(Locale.US, "%04X", crc and 0xFFFF)
    }

    fun isValidQrisPayload(rawPayload: String?): Boolean {
        val payload = sanitizePayload(rawPayload)
        if (payload.length < 30 || !payload.startsWith("000201")) return false
        val crcTagPos = payload.lastIndexOf("6304")
        if (crcTagPos < 0 || crcTagPos + 8 != payload.length) return false
        val expectedCrc = payload.substring(crcTagPos + 4).uppercase(Locale.US)
        val actualCrc = crc16CcittFalse(payload.substring(0, crcTagPos + 4))
        if (expectedCrc != actualCrc) return false
        val tags = parseTlv(payload)
        return tags.any { it.first == "58" && it.second.equals("ID", ignoreCase = true) }
    }

    fun extractMetadata(rawPayload: String?): QrisMetadata {
        val payload = sanitizePayload(rawPayload)
        val tags = parseTlv(payload)
        if (tags.isEmpty()) return QrisMetadata()
        val merchantName = tags.firstOrNull { it.first == "59" }?.second.orEmpty().trim()
        val isDynamic = tags.firstOrNull { it.first == "01" }?.second == "12"
        val merchantInfo = tags
            .filter { it.first.toIntOrNull() in 26..51 }
            .joinToString(" ") { it.second.uppercase(Locale.US) }
        val (acquirer, isShopee) = when {
            merchantInfo.contains("SHOPEE") || merchantInfo.contains("AIRPAY") ->
                "Shopee Partner / ShopeePay" to true
            merchantInfo.contains("GOPAY") || merchantInfo.contains("GOJEK") ->
                "GoPay Merchant" to false
            merchantInfo.contains("DANA") -> "DANA Bisnis" to false
            merchantInfo.contains("OVO") -> "OVO Merchant" to false
            merchantInfo.contains("BCA") -> "BCA QRIS" to false
            merchantInfo.contains("BRI") -> "BRImo / BRI QRIS" to false
            merchantInfo.contains("MANDIRI") -> "Livin' / Mandiri QRIS" to false
            merchantInfo.contains("BNI") -> "BNI QRIS" to false
            merchantInfo.contains("LINKAJA") -> "LinkAja QRIS" to false
            else -> "QRIS Standar Indonesia" to false
        }
        return QrisMetadata(
            merchantName = merchantName,
            acquirerLabel = acquirer,
            isShopeePartner = isShopee,
            isDynamicOriginally = isDynamic
        )
    }

    /**
     * Mengubah QRIS statis (mis. dari Shopee Partner / ShopeePay Merchant) menjadi QRIS dinamis
     * dengan nominal Rupiah terkunci sesuai standar EMVCo / ASPI Bank Indonesia (CRC-16/CCITT-FALSE).
     */
    fun buildDynamicQris(rawStaticPayload: String, amountRupiah: Long): String {
        val payload = sanitizePayload(rawStaticPayload)
        require(isValidQrisPayload(payload)) {
            "Kode QRIS tidak valid. Pastikan memakai QRIS asli (diawali 000201)."
        }
        require(amountRupiah > 0L) {
            "Nominal pembayaran harus lebih dari Rp 0."
        }
        val tags = parseTlv(payload)
            .filter { it.first != "63" && it.first != "54" }
            .map { (tag, value) ->
                if (tag == "01") tag to "12" else tag to value
            }

        val amountStr = amountRupiah.toString()
        val rebuilt = StringBuilder()
        var amountInserted = false
        for ((tag, value) in tags) {
            rebuilt.append(formatTlv(tag, value))
            if (tag == "53" && !amountInserted) {
                rebuilt.append(formatTlv("54", amountStr))
                amountInserted = true
            }
        }
        if (!amountInserted) {
            // Fallback jika tag 53 tidak ada (jarang terjadi)
            val fallback = StringBuilder()
            var inserted = false
            for ((tag, value) in tags) {
                if (!inserted && (tag == "58" || tag == "59")) {
                    fallback.append(formatTlv("54", amountStr))
                    inserted = true
                }
                fallback.append(formatTlv(tag, value))
            }
            if (!inserted) fallback.append(formatTlv("54", amountStr))
            val body = fallback.append("6304").toString()
            return body + crc16CcittFalse(body)
        }
        val bodyWithCrcTag = rebuilt.append("6304").toString()
        val crc = crc16CcittFalse(bodyWithCrcTag)
        return bodyWithCrcTag + crc
    }

    private fun formatTlv(tag: String, value: String): String {
        val len = value.length.toString().padStart(2, '0')
        return "$tag$len$value"
    }

    fun decodeQrFromBitmap(source: Bitmap): String? {
        val candidates = buildList {
            add(source)
            val maxSide = maxOf(source.width, source.height)
            if (maxSide > 1000) {
                val scale = 1000f / maxSide.toFloat()
                add(
                    Bitmap.createScaledBitmap(
                        source,
                        (source.width * scale).toInt().coerceAtLeast(1),
                        (source.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                )
            }
        }
        val hints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
            put(DecodeHintType.TRY_HARDER, true)
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
        }
        val reader = MultiFormatReader().apply { setHints(hints) }

        for (bmp in candidates) {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val lum = RGBLuminanceSource(w, h, pixels)
            val decoded = try {
                reader.decodeWithState(BinaryBitmap(HybridBinarizer(lum)))?.text
            } catch (_: Throwable) {
                reader.reset()
                try {
                    reader.decodeWithState(BinaryBitmap(GlobalHistogramBinarizer(lum)))?.text
                } catch (_: Throwable) {
                    null
                }
            } finally {
                reader.reset()
            }
            if (bmp !== source && !bmp.isRecycled) bmp.recycle()
            if (!decoded.isNullOrBlank()) {
                return sanitizePayload(decoded)
            }
        }
        return null
    }

    fun encodeQrBitmap(content: String, sizePx: Int = 720): Bitmap {
        val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
            put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
            put(EncodeHintType.MARGIN, 2)
            put(EncodeHintType.CHARACTER_SET, "UTF-8")
        }
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                pixels[rowOffset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    fun openShopeePartnerApp(context: Context): Boolean {
        val pm = context.packageManager
        for (pkg in SHOPEE_PACKAGE_CANDIDATES) {
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return try {
                    context.startActivity(launch)
                    true
                } catch (_: Throwable) {
                    false
                }
            }
        }
        return try {
            val storeIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=com.shopee.merchant.id")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(storeIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }
}

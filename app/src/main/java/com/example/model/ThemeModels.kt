package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class ThemeMode(val value: String, val label: String) {
    TERANG("TERANG", "Terang"),
    GELAP("GELAP", "Gelap"),
    OTOMATIS("OTOMATIS", "Otomatis");

    companion object {
        fun fromRaw(raw: String): ThemeMode =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: TERANG
    }
}

data class PresetColorOption(
    val id: String,
    val label: String,
    val hex: String
)

object WarungThemePresets {
    const val DEFAULT_PRIMARY_HEX = "#B3342F"
    const val DEFAULT_ACCENT_HEX = "#E3B04B"

    val primaryPresets = listOf(
        PresetColorOption("merah_bata", "Merah Bata", "#B3342F"),
        PresetColorOption("marun", "Marun", "#6E1B1F"),
        PresetColorOption("emas", "Emas", "#C48B22"),
        PresetColorOption("cokelat", "Cokelat", "#6B4423"),
        PresetColorOption("hijau_daun", "Hijau Daun", "#2E7D32"),
        PresetColorOption("biru_laut", "Biru Laut", "#1E6091"),
        PresetColorOption("ungu", "Ungu", "#6A3E9E"),
        PresetColorOption("hitam", "Hitam", "#222222"),
        PresetColorOption("putih", "Putih", "#F5F5F5")
    )

    val accentPresets = listOf(
        PresetColorOption("emas_lembut", "Emas", "#E3B04B"),
        PresetColorOption("merah_bata", "Merah Bata", "#B3342F"),
        PresetColorOption("marun", "Marun", "#6E1B1F"),
        PresetColorOption("cokelat", "Cokelat", "#8D5B34"),
        PresetColorOption("hijau_daun", "Hijau Daun", "#2E7D32"),
        PresetColorOption("biru_laut", "Biru Laut", "#1E6091"),
        PresetColorOption("ungu", "Ungu", "#7E57C2"),
        PresetColorOption("hitam", "Hitam", "#2B2220"),
        PresetColorOption("putih", "Putih", "#F5F5F5")
    )
}

@Keep
@IgnoreExtraProperties
data class AppThemeSettings(
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val primaryHex: String = WarungThemePresets.DEFAULT_PRIMARY_HEX,
    val accentHex: String = WarungThemePresets.DEFAULT_ACCENT_HEX,
    val mode: String = ThemeMode.TERANG.value,
    val applyToAllBranches: Boolean = true,
    val spreadsheetWebhookUrl: String = "",
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val themeModeEnum: ThemeMode get() = ThemeMode.fromRaw(mode)
    val safePrimaryHex: String get() = ThemeColorMath.normalizeHex(primaryHex) ?: WarungThemePresets.DEFAULT_PRIMARY_HEX
    val safeAccentHex: String get() = ThemeColorMath.normalizeHex(accentHex) ?: WarungThemePresets.DEFAULT_ACCENT_HEX

    fun resolveIsDark(systemIsDark: Boolean): Boolean = when (themeModeEnum) {
        ThemeMode.TERANG -> false
        ThemeMode.GELAP -> true
        ThemeMode.OTOMATIS -> systemIsDark
    }

    fun toFirestoreMap(updatedByEmail: String, nowMillis: Long): Map<String, Any> = mapOf(
        "warungId" to WARUNG_ID,
        "cabangId" to cabangId.ifBlank { DEFAULT_CABANG_ID },
        "primaryHex" to safePrimaryHex,
        "accentHex" to safeAccentHex,
        "mode" to themeModeEnum.value,
        "applyToAllBranches" to applyToAllBranches,
        "spreadsheetWebhookUrl" to spreadsheetWebhookUrl.trim().take(500),
        "updatedByEmail" to updatedByEmail.trim().lowercase(),
        "updatedAtMillis" to nowMillis
    )

    companion object {
        fun defaults(cabangId: String = DEFAULT_CABANG_ID): AppThemeSettings = AppThemeSettings(
            cabangId = cabangId.ifBlank { DEFAULT_CABANG_ID },
            primaryHex = WarungThemePresets.DEFAULT_PRIMARY_HEX,
            accentHex = WarungThemePresets.DEFAULT_ACCENT_HEX,
            mode = ThemeMode.TERANG.value,
            applyToAllBranches = true,
            spreadsheetWebhookUrl = ""
        )
    }
}

object ThemeColorMath {
    private val HEX_REGEX = Regex("^#?([0-9a-fA-F]{6})$")
    private val HEX_SHORT_REGEX = Regex("^#?([0-9a-fA-F]{3})$")

    fun normalizeHex(raw: String): String? {
        val trimmed = raw.trim()
        val match6 = HEX_REGEX.matchEntire(trimmed)
        if (match6 != null) return "#${match6.groupValues[1].uppercase()}"
        val match3 = HEX_SHORT_REGEX.matchEntire(trimmed)
        if (match3 != null) {
            val s = match3.groupValues[1].uppercase()
            return "#${s[0]}${s[0]}${s[1]}${s[1]}${s[2]}${s[2]}"
        }
        return null
    }

    fun parseColor(hex: String, fallback: Color = Color(0xFFB3342F)): Color {
        val clean = normalizeHex(hex) ?: return fallback
        val rgb = clean.removePrefix("#").toIntOrNull(16) ?: return fallback
        return Color(
            red = ((rgb shr 16) and 0xFF) / 255f,
            green = ((rgb shr 8) and 0xFF) / 255f,
            blue = (rgb and 0xFF) / 255f,
            alpha = 1f
        )
    }

    fun toHex(color: Color): String {
        val argb = color.toArgb()
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return String.format("#%02X%02X%02X", r, g, b)
    }

    fun hsvToColor(hue: Float, saturation: Float, value: Float): Color {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    fun colorToHsv(color: Color): Triple<Float, Float, Float> {
        val r = color.red.coerceIn(0f, 1f)
        val g = color.green.coerceIn(0f, 1f)
        val b = color.blue.coerceIn(0f, 1f)
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC

        val hue = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val sat = if (maxC == 0f) 0f else delta / maxC
        return Triple(hue, sat, maxC)
    }

    fun blend(colorA: Color, colorB: Color, fractionB: Float): Color {
        val t = fractionB.coerceIn(0f, 1f)
        val inv = 1f - t
        return Color(
            red = (colorA.red * inv + colorB.red * t).coerceIn(0f, 1f),
            green = (colorA.green * inv + colorB.green * t).coerceIn(0f, 1f),
            blue = (colorA.blue * inv + colorB.blue * t).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    fun darken(color: Color, factor: Float = 0.28f): Color = blend(color, Color.Black, factor)

    fun lighten(color: Color, factor: Float = 0.28f): Color = blend(color, Color.White, factor)

    fun softContainer(color: Color, isDark: Boolean): Color =
        if (isDark) blend(color, Color(0xFF1B1615), 0.72f)
        else blend(color, Color.White, 0.88f)

    fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble().coerceIn(0.0, 1.0)
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val bright = max(l1, l2)
        val dark = min(l1, l2)
        return (bright + 0.05) / (dark + 0.05)
    }

    fun pickOnColor(background: Color): Color {
        val whiteContrast = contrastRatio(Color.White, background)
        val darkInk = Color(0xFF2B2220)
        val darkContrast = contrastRatio(darkInk, background)
        return if (whiteContrast >= darkContrast) Color.White else darkInk
    }

    /**
     * Peringatan bila warna utama sulit dibaca di atas latar halaman/kartu
     * (misalnya warna putih di atas mode terang, atau warna terlalu gelap di atas mode gelap).
     */
    fun isLowContrastForTheme(primary: Color, isDark: Boolean): Boolean {
        val pageBg = if (isDark) Color(0xFF1B1615) else Color(0xFFFAF6F0)
        val cardBg = if (isDark) Color(0xFF261F1D) else Color.White
        val onPrimary = pickOnColor(primary)
        val contrastOnPage = contrastRatio(primary, pageBg)
        val contrastOnCard = contrastRatio(primary, cardBg)
        val contrastText = contrastRatio(onPrimary, primary)
        return contrastOnPage < 2.2 || contrastOnCard < 2.2 || contrastText < 3.0
    }
}

data class DashboardKpiSummary(
    val ordersTodayCount: Int = 0,
    val averageOrderValue: Long = 0L,
    val bestSellerName: String = "-",
    val bestSellerQty: Int = 0,
    val scheduledTodayCount: Int = 0
) {
    companion object {
        fun compute(
            todayKey: String,
            salesOrders: List<SalesOrder>,
            scheduledOrders: List<ScheduledOrder>,
            menus: List<MenuItem>
        ): DashboardKpiSummary {
            val todayPaidOrders = salesOrders.filter {
                it.dateKey == todayKey && it.orderStatusEnum == OrderStatus.PAID
            }
            val ordersCount = todayPaidOrders.size
            val totalRevenue = todayPaidOrders.sumOf { it.finalTotal.coerceAtLeast(0L) }
            val avgValue = if (ordersCount > 0) totalRevenue / ordersCount else 0L

            val qtyMap = mutableMapOf<String, Int>()
            val labelMap = mutableMapOf<String, String>()
            todayPaidOrders.forEach { order ->
                order.parseItems().forEach { line ->
                    val key = line.menuName.trim().lowercase()
                    if (key.isNotBlank()) {
                        labelMap.putIfAbsent(key, line.menuName.trim())
                        qtyMap[key] = (qtyMap[key] ?: 0) + line.qty.coerceAtLeast(0)
                    }
                }
            }
            val topToday = qtyMap.maxByOrNull { it.value }
            val fallbackBest = menus.firstOrNull { it.bestSeller && it.available }?.name ?: "-"

            val scheduledCount = scheduledOrders.count {
                it.dateKey == todayKey && it.statusEnum != ScheduledOrderStatus.BATAL
            }

            return DashboardKpiSummary(
                ordersTodayCount = ordersCount,
                averageOrderValue = avgValue,
                bestSellerName = topToday?.let { labelMap[it.key] } ?: fallbackBest,
                bestSellerQty = topToday?.value ?: 0,
                scheduledTodayCount = scheduledCount
            )
        }
    }
}

object SpreadsheetWebhookHelper {
    fun isValidWebhookUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.isEmpty() ||
            trimmed.startsWith("https://script.google.com/") ||
            trimmed.startsWith("https://")
    }

    suspend fun postTransactionBestEffort(
        webhookUrl: String,
        cabangId: String,
        cabangName: String,
        txId: String,
        type: String,
        category: String,
        paymentMethod: String,
        amount: Long,
        note: String,
        dateKey: String,
        actorName: String,
        actorRole: String
    ): Boolean = withContext(Dispatchers.IO) {
        val target = webhookUrl.trim()
        if (target.isBlank() || !target.startsWith("https://")) return@withContext false
        var conn: HttpURLConnection? = null
        try {
            val payload = JSONObject().apply {
                put("source", "kas_warung_nyanyak")
                put("id", txId)
                put("cabangId", cabangId)
                put("cabangName", cabangName)
                put("dateKey", dateKey)
                put("type", type)
                put("category", category)
                put("paymentMethod", paymentMethod)
                put("amount", amount)
                put("note", note)
                put("actorName", actorName)
                put("actorRole", actorRole)
                put("timestampMillis", System.currentTimeMillis())
            }.toString()

            conn = (URL(target).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 5000
                doOutput = true
                instanceFollowRedirects = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }
            conn.responseCode in 200..399
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }
}

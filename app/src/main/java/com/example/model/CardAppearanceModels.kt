package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.util.Formatters
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CardAppearanceTarget(
    val globalDocId: String,
    val docPrefix: String,
    val sheetTitle: String
) {
    WARUNG_PHOTO(
        globalDocId = "warung_photo_card",
        docPrefix = "warung_photo_card_",
        sheetTitle = "Foto & Tema Kartu Warung"
    ),
    SUMMARY_CARD(
        globalDocId = "summary_card_theme",
        docPrefix = "summary_card_theme_",
        sheetTitle = "Tema & Foto Ringkasan"
    );

    fun docIdFor(cabangId: String, applyToAllBranches: Boolean): String {
        val clean = if (cabangId == ALL_CABANG_ID || cabangId.isBlank()) DEFAULT_CABANG_ID else cabangId.trim()
        return if (applyToAllBranches) globalDocId else "$docPrefix$clean"
    }

    fun branchDocId(cabangId: String): String {
        val clean = if (cabangId == ALL_CABANG_ID || cabangId.isBlank()) DEFAULT_CABANG_ID else cabangId.trim()
        return "$docPrefix$clean"
    }
}

enum class CardThemePreset(
    val id: String,
    val label: String,
    val startHex: String,
    val endHex: String
) {
    HIJAU_HUTAN("hijau_hutan", "Hijau Hutan", "#3A664F", "#2B4D3B"),
    MARUN_WARUNG("marun_warung", "Marun Warung", "#6E1B1F", "#471114"),
    COKELAT("cokelat", "Cokelat", "#6B4423", "#462C16"),
    BIRU_MALAM("biru_malam", "Biru Malam", "#1D3B5E", "#102238"),
    HITAM("hitam", "Hitam", "#262626", "#121212");

    companion object {
        const val CUSTOM_ID = "custom"

        fun fromId(raw: String): CardThemePreset? =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) }
    }
}

@Keep
@IgnoreExtraProperties
data class CardAppearanceSetting(
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val presetId: String = CardThemePreset.HIJAU_HUTAN.id,
    val customHex: String = CardThemePreset.HIJAU_HUTAN.startHex,
    val photoBase64: String = "",
    val photoMimeType: String = "image/jpeg",
    val photoByteSize: Int = 0,
    val photoCropOffsetX: Double = 0.0,
    val photoCropOffsetY: Double = 0.0,
    val photoZoom: Double = 1.0,
    val dimPercent: Int = DEFAULT_DIM_PERCENT,
    val applyToAllBranches: Boolean = true,
    val updatedByEmail: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasPhoto: Boolean get() = photoBase64.isNotBlank()
    val safeDimPercent: Int get() = dimPercent.coerceIn(MIN_DIM_PERCENT, MAX_DIM_PERCENT)
    val safeZoom: Float get() = photoZoom.toFloat().coerceIn(1f, 3f)
    val safeOffsetX: Float get() = photoCropOffsetX.toFloat().coerceIn(-1f, 1f)
    val safeOffsetY: Float get() = photoCropOffsetY.toFloat().coerceIn(-1f, 1f)
    val safeCustomHex: String
        get() = ThemeColorMath.normalizeHex(customHex) ?: CardThemePreset.HIJAU_HUTAN.startHex

    val resolvedStartColor: Color
        get() {
            val preset = CardThemePreset.fromId(presetId)
            return if (preset != null && presetId != CardThemePreset.CUSTOM_ID) {
                ThemeColorMath.parseColor(preset.startHex, Color(0xFF3A664F))
            } else {
                ThemeColorMath.parseColor(safeCustomHex, Color(0xFF3A664F))
            }
        }

    val resolvedEndColor: Color
        get() {
            val preset = CardThemePreset.fromId(presetId)
            return if (preset != null && presetId != CardThemePreset.CUSTOM_ID) {
                ThemeColorMath.parseColor(preset.endHex, Color(0xFF2B4D3B))
            } else {
                ThemeColorMath.darken(resolvedStartColor, 0.28f)
            }
        }

    val isLightSolidBackground: Boolean
        get() = !hasPhoto && ThemeColorMath.relativeLuminance(resolvedStartColor) > 0.45 &&
            ThemeColorMath.relativeLuminance(resolvedEndColor) > 0.40

    val primaryTextColor: Color
        get() = if (isLightSolidBackground) Color(0xFF1F1A17) else Color.White

    val secondaryTextColor: Color
        get() = if (isLightSolidBackground) Color(0xFF1F1A17).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.65f)

    val subtleTextColor: Color
        get() = if (isLightSolidBackground) Color(0xFF1F1A17).copy(alpha = 0.80f) else Color.White.copy(alpha = 0.82f)

    fun subCardFillColor(lowPower: Boolean): Color = when {
        isLightSolidBackground && lowPower -> ThemeColorMath.darken(resolvedStartColor, 0.08f)
        isLightSolidBackground -> Color(0xFF1F1A17).copy(alpha = 0.08f)
        lowPower -> ThemeColorMath.blend(resolvedStartColor, Color.White, 0.14f)
        else -> Color.White.copy(alpha = 0.12f)
    }

    fun subCardBorderColor(lowPower: Boolean): Color = when {
        isLightSolidBackground -> Color(0xFF1F1A17).copy(alpha = 0.18f)
        lowPower -> Color.White.copy(alpha = 0.22f)
        else -> Color.White.copy(alpha = 0.18f)
    }

    fun positiveDeltaColor(): Color =
        if (isLightSolidBackground) Color(0xFF145A32) else Color(0xFF9BE6B8)

    fun negativeDeltaColor(): Color =
        if (isLightSolidBackground) Color(0xFF922B21) else Color(0xFFFFB4A9)

    fun effectivePhotoScrimAlpha(): Float {
        // Selalu jaga minimum 30% agar angka tetap terbaca jelas bahkan pada foto terang
        return (safeDimPercent / 100f).coerceIn(0.30f, 0.80f)
    }

    fun toFirestoreMap(updatedByEmail: String, nowMillis: Long): Map<String, Any> = mapOf(
        "warungId" to WARUNG_ID,
        "cabangId" to if (cabangId == ALL_CABANG_ID || cabangId.isBlank()) DEFAULT_CABANG_ID else cabangId.trim(),
        "presetId" to (CardThemePreset.fromId(presetId)?.id ?: CardThemePreset.CUSTOM_ID),
        "customHex" to safeCustomHex,
        "photoBase64" to photoBase64,
        "photoMimeType" to photoMimeType.ifBlank { "image/jpeg" },
        "photoByteSize" to photoByteSize.coerceAtLeast(0),
        "photoCropOffsetX" to safeOffsetX.toDouble(),
        "photoCropOffsetY" to safeOffsetY.toDouble(),
        "photoZoom" to safeZoom.toDouble(),
        "dimPercent" to safeDimPercent,
        "applyToAllBranches" to applyToAllBranches,
        "updatedByEmail" to updatedByEmail.trim().lowercase(),
        "updatedAtMillis" to nowMillis
    )

    companion object {
        const val MIN_DIM_PERCENT = 30
        const val MAX_DIM_PERCENT = 80
        const val DEFAULT_DIM_PERCENT = 52
        const val MAX_PHOTO_BASE64_LENGTH = 560_000

        fun defaults(
            cabangId: String = DEFAULT_CABANG_ID,
            target: CardAppearanceTarget = CardAppearanceTarget.SUMMARY_CARD
        ): CardAppearanceSetting = CardAppearanceSetting(
            cabangId = if (cabangId == ALL_CABANG_ID || cabangId.isBlank()) DEFAULT_CABANG_ID else cabangId.trim(),
            presetId = CardThemePreset.HIJAU_HUTAN.id,
            customHex = CardThemePreset.HIJAU_HUTAN.startHex,
            dimPercent = if (target == CardAppearanceTarget.WARUNG_PHOTO) 48 else DEFAULT_DIM_PERCENT,
            applyToAllBranches = true
        )
    }
}

data class PercentDelta(
    val percent: Int,
    val isNegative: Boolean,
    val label: String
)

object DeltaPercentHelper {
    fun computeVsYesterday(today: Long, yesterday: Long): PercentDelta? {
        if (yesterday == 0L) return null
        val rawPct = ((today - yesterday) * 100.0 / abs(yesterday)).roundToInt()
        return if (rawPct >= 0) {
            PercentDelta(
                percent = rawPct,
                isNegative = false,
                label = "▲ ${rawPct}% vs kemarin"
            )
        } else {
            PercentDelta(
                percent = abs(rawPct),
                isNegative = true,
                label = "▼ ${abs(rawPct)}% vs kemarin"
            )
        }
    }
}

data class PeakDayBucket(
    val calendarDayOfWeek: Int,
    val shortLabel: String,
    val fullLabel: String,
    val txCount: Int,
    val revenue: Long
)

data class PeakDaySummary(
    val peakBucket: PeakDayBucket?,
    val buckets: List<PeakDayBucket>,
    val totalTxCount: Int,
    val totalRevenue: Long,
    val peakSharePercent: Int
) {
    val hasData: Boolean get() = totalTxCount > 0 && peakBucket != null
}

object PeakDayAnalytics {
    private val jakartaTz: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val orderedDays = listOf(
        Triple(Calendar.MONDAY, "Sen", "Senin"),
        Triple(Calendar.TUESDAY, "Sel", "Selasa"),
        Triple(Calendar.WEDNESDAY, "Rab", "Rabu"),
        Triple(Calendar.THURSDAY, "Kam", "Kamis"),
        Triple(Calendar.FRIDAY, "Jum", "Jumat"),
        Triple(Calendar.SATURDAY, "Sab", "Sabtu"),
        Triple(Calendar.SUNDAY, "Min", "Minggu")
    )

    fun compute(
        transactions: List<WarungTransaction>,
        salesOrders: List<SalesOrder> = emptyList(),
        todayDateKey: String = Formatters.todayDateKey(),
        lookbackDays: Int = 30
    ): PeakDaySummary {
        val startDateKey = Formatters.shiftDateKey(todayDateKey, -(lookbackDays - 1).coerceAtLeast(0))
        val ymd = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = jakartaTz }
        val cal = Calendar.getInstance(jakartaTz)

        val countMap = mutableMapOf<Int, Int>()
        val revenueMap = mutableMapOf<Int, Long>()

        fun dayOfWeekOf(dateKey: String): Int? = try {
            val parsed = ymd.parse(dateKey) ?: return null
            cal.time = parsed
            cal.get(Calendar.DAY_OF_WEEK)
        } catch (_: Exception) {
            null
        }

        val activeIncomeTx = transactions.filter {
            !it.softDeleted &&
                it.entryKindEnum == EntryKind.OPERASIONAL &&
                it.transactionType == TransactionType.PEMASUKAN &&
                it.dateKey in startDateKey..todayDateKey
        }

        if (activeIncomeTx.isNotEmpty()) {
            activeIncomeTx.forEach { tx ->
                val dow = dayOfWeekOf(tx.dateKey) ?: return@forEach
                countMap[dow] = (countMap[dow] ?: 0) + 1
                revenueMap[dow] = (revenueMap[dow] ?: 0L) + tx.amount.coerceAtLeast(0L)
            }
        } else {
            salesOrders.filter {
                it.orderStatusEnum == OrderStatus.PAID &&
                    it.dateKey in startDateKey..todayDateKey
            }.forEach { order ->
                val dow = dayOfWeekOf(order.dateKey) ?: return@forEach
                countMap[dow] = (countMap[dow] ?: 0) + 1
                revenueMap[dow] = (revenueMap[dow] ?: 0L) + order.finalTotal.coerceAtLeast(0L)
            }
        }

        val buckets = orderedDays.map { (dow, shortLabel, fullLabel) ->
            PeakDayBucket(
                calendarDayOfWeek = dow,
                shortLabel = shortLabel,
                fullLabel = fullLabel,
                txCount = countMap[dow] ?: 0,
                revenue = revenueMap[dow] ?: 0L
            )
        }

        val totalTx = buckets.sumOf { it.txCount }
        val totalRevenue = buckets.sumOf { it.revenue }
        val peak = buckets
            .filter { it.txCount > 0 || it.revenue > 0L }
            .maxWithOrNull(compareBy<PeakDayBucket> { it.revenue }.thenBy { it.txCount })

        val share = if (peak != null && totalRevenue > 0L) {
            ((peak.revenue * 100.0) / totalRevenue).roundToInt().coerceIn(0, 100)
        } else if (peak != null && totalTx > 0) {
            ((peak.txCount * 100.0) / totalTx).roundToInt().coerceIn(0, 100)
        } else {
            0
        }

        return PeakDaySummary(
            peakBucket = peak,
            buckets = buckets,
            totalTxCount = totalTx,
            totalRevenue = totalRevenue,
            peakSharePercent = share
        )
    }
}

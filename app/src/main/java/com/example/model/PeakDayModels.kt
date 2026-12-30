package com.example.model

import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class PeakDayMetric(val label: String, val unitShort: String) {
    JUMLAH_PESANAN("Jumlah Pesanan", "pesanan"),
    JUMLAH_ITEM("Jumlah Item", "item"),
    OMZET("Omzet", "omzet")
}

enum class PeakDayPeriod(val label: String, val lookbackDays: Int?) {
    EMPAT_MINGGU("4 Minggu", 28),
    TIGA_BULAN("3 Bulan", 90),
    DUA_BELAS_BULAN("12 Bulan", 365),
    SEMUA("Semua", null)
}

data class WeekdayAnalyticsBucket(
    val calendarDayOfWeek: Int,
    val shortLabel: String,
    val fullLabel: String,
    val dayOccurrences: Int,
    val totalOrders: Int,
    val totalItems: Int,
    val totalRevenue: Long,
    val peakHour: Int?,
    val peakHourCount: Int
) {
    val avgOrders: Double
        get() = if (dayOccurrences > 0) totalOrders.toDouble() / dayOccurrences else 0.0

    val avgItems: Double
        get() = if (dayOccurrences > 0) totalItems.toDouble() / dayOccurrences else 0.0

    val avgRevenue: Long
        get() = if (dayOccurrences > 0) (totalRevenue.toDouble() / dayOccurrences).roundToLong() else 0L

    fun avgValueFor(metric: PeakDayMetric): Double = when (metric) {
        PeakDayMetric.JUMLAH_PESANAN -> avgOrders
        PeakDayMetric.JUMLAH_ITEM -> avgItems
        PeakDayMetric.OMZET -> avgRevenue.toDouble()
    }

    fun formattedAvg(metric: PeakDayMetric): String = when (metric) {
        PeakDayMetric.JUMLAH_PESANAN -> formatOneDecimal(avgOrders) + " pesanan/hari"
        PeakDayMetric.JUMLAH_ITEM -> formatOneDecimal(avgItems) + " item/hari"
        PeakDayMetric.OMZET -> Formatters.formatRupiah(avgRevenue) + "/hari"
    }

    fun formattedAvgCompact(metric: PeakDayMetric): String = when (metric) {
        PeakDayMetric.JUMLAH_PESANAN -> formatOneDecimal(avgOrders)
        PeakDayMetric.JUMLAH_ITEM -> formatOneDecimal(avgItems)
        PeakDayMetric.OMZET -> Formatters.formatCompactRupiah(avgRevenue)
    }

    private fun formatOneDecimal(v: Double): String {
        val rounded = (v * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            String.format(Locale.forLanguageTag("id-ID"), "%.1f", rounded)
        }
    }
}

data class PeakHourInfo(
    val hourStart: Int,
    val eventCount: Int
) {
    val label: String
        get() {
            val start = String.format(Locale.US, "%02d:00", hourStart.coerceIn(0, 23))
            val end = String.format(Locale.US, "%02d:00", (hourStart + 1) % 24)
            return "$start – $end WIB"
        }
}

data class FullPeakDayReport(
    val metric: PeakDayMetric,
    val period: PeakDayPeriod,
    val startDateKey: String,
    val endDateKey: String,
    val buckets: List<WeekdayAnalyticsBucket>,
    val busiestDay: WeekdayAnalyticsBucket?,
    val quietestDay: WeekdayAnalyticsBucket?,
    val peakHourOverall: PeakHourInfo?,
    val totalOrders: Int,
    val totalItems: Int,
    val totalRevenue: Long,
    val usesSalesOrders: Boolean
) {
    val hasData: Boolean
        get() = busiestDay != null && busiestDay.avgValueFor(metric) > 0.0
}

object FullPeakDayAnalytics {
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
        salesOrders: List<SalesOrder>,
        transactions: List<WarungTransaction>,
        metric: PeakDayMetric,
        period: PeakDayPeriod,
        todayDateKey: String = Formatters.todayDateKey()
    ): FullPeakDayReport {
        val ymd = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = jakartaTz
            isLenient = false
        }
        val cal = Calendar.getInstance(jakartaTz)

        fun parseDateKey(dateKey: String): Calendar? = try {
            val d = ymd.parse(dateKey) ?: return null
            Calendar.getInstance(jakartaTz).apply {
                time = d
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        } catch (_: Exception) {
            null
        }

        // Pesanan valid: hanya PAID (tanpa CANCELLED, RETURNED, DRAFT)
        val validOrders = salesOrders.filter {
            it.orderStatusEnum == OrderStatus.PAID &&
                it.dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) &&
                it.dateKey <= todayDateKey
        }

        // Transaksi operasional pemasukan valid (tanpa soft delete, pindah dana, pribadi)
        val validIncomeTx = transactions.filter {
            !it.softDeleted &&
                it.entryKindEnum == EntryKind.OPERASIONAL &&
                it.transactionType == TransactionType.PEMASUKAN &&
                it.dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) &&
                it.dateKey <= todayDateKey
        }

        val lookback = period.lookbackDays
        val startDateKey = if (lookback != null) {
            Formatters.shiftDateKey(todayDateKey, -(lookback - 1).coerceAtLeast(0))
        } else {
            val earliestOrder = validOrders.minOfOrNull { it.dateKey }
            val earliestTx = validIncomeTx.minOfOrNull { it.dateKey }
            listOfNotNull(earliestOrder, earliestTx).minOrNull() ?: Formatters.shiftDateKey(todayDateKey, -27)
        }

        val ordersInRange = validOrders.filter { it.dateKey in startDateKey..todayDateKey }
        val txInRange = validIncomeTx.filter { it.dateKey in startDateKey..todayDateKey }
        val usesSalesOrders = ordersInRange.isNotEmpty()

        // Hitung berapa kali tiap hari (Sen..Min) muncul di rentang tanggal agar rata-rata adil
        val occurrenceMap = mutableMapOf<Int, Int>()
        val startCal = parseDateKey(startDateKey)
        val endCal = parseDateKey(todayDateKey)
        if (startCal != null && endCal != null && !startCal.after(endCal)) {
            val cursor = startCal.clone() as Calendar
            while (!cursor.after(endCal)) {
                val dow = cursor.get(Calendar.DAY_OF_WEEK)
                occurrenceMap[dow] = (occurrenceMap[dow] ?: 0) + 1
                cursor.add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val orderCountMap = mutableMapOf<Int, Int>()
        val itemCountMap = mutableMapOf<Int, Int>()
        val revenueMap = mutableMapOf<Int, Long>()
        val hourByDayMap = mutableMapOf<Int, MutableMap<Int, Int>>()
        val overallHourMap = mutableMapOf<Int, Int>()

        fun dowOf(dateKey: String): Int? = try {
            val d = ymd.parse(dateKey) ?: return null
            cal.time = d
            cal.get(Calendar.DAY_OF_WEEK)
        } catch (_: Exception) {
            null
        }

        fun hourOfJakarta(millis: Long): Int? {
            if (millis <= 0L) return null
            cal.timeInMillis = millis
            return cal.get(Calendar.HOUR_OF_DAY)
        }

        if (usesSalesOrders) {
            ordersInRange.forEach { order ->
                val dow = dowOf(order.dateKey) ?: return@forEach
                val itemsQty = order.parseItems().sumOf { it.qty.coerceAtLeast(0) }
                orderCountMap[dow] = (orderCountMap[dow] ?: 0) + 1
                itemCountMap[dow] = (itemCountMap[dow] ?: 0) + itemsQty
                revenueMap[dow] = (revenueMap[dow] ?: 0L) + order.finalTotal.coerceAtLeast(0L)

                val hour = hourOfJakarta(order.orderAtMillis)
                if (hour != null) {
                    overallHourMap[hour] = (overallHourMap[hour] ?: 0) + 1
                    val dayHours = hourByDayMap.getOrPut(dow) { mutableMapOf() }
                    dayHours[hour] = (dayHours[hour] ?: 0) + 1
                }
            }
        } else {
            txInRange.forEach { tx ->
                val dow = dowOf(tx.dateKey) ?: return@forEach
                orderCountMap[dow] = (orderCountMap[dow] ?: 0) + 1
                revenueMap[dow] = (revenueMap[dow] ?: 0L) + tx.amount.coerceAtLeast(0L)

                val hour = hourOfJakarta(tx.transactionAtMillis)
                if (hour != null) {
                    overallHourMap[hour] = (overallHourMap[hour] ?: 0) + 1
                    val dayHours = hourByDayMap.getOrPut(dow) { mutableMapOf() }
                    dayHours[hour] = (dayHours[hour] ?: 0) + 1
                }
            }
        }

        val buckets = orderedDays.map { (dow, shortLabel, fullLabel) ->
            val topHourEntry = hourByDayMap[dow]?.maxByOrNull { it.value }
            WeekdayAnalyticsBucket(
                calendarDayOfWeek = dow,
                shortLabel = shortLabel,
                fullLabel = fullLabel,
                dayOccurrences = occurrenceMap[dow] ?: 0,
                totalOrders = orderCountMap[dow] ?: 0,
                totalItems = itemCountMap[dow] ?: 0,
                totalRevenue = revenueMap[dow] ?: 0L,
                peakHour = topHourEntry?.key,
                peakHourCount = topHourEntry?.value ?: 0
            )
        }

        val activeBuckets = buckets.filter { it.dayOccurrences > 0 }
        val nonZeroBuckets = activeBuckets.filter { it.avgValueFor(metric) > 0.0 }
        val busiest = nonZeroBuckets.maxWithOrNull(
            compareBy<WeekdayAnalyticsBucket> { it.avgValueFor(metric) }
                .thenBy { it.totalRevenue }
                .thenBy { it.totalOrders }
        )
        val quietest = if (activeBuckets.size >= 2 && busiest != null) {
            activeBuckets.minWithOrNull(
                compareBy<WeekdayAnalyticsBucket> { it.avgValueFor(metric) }
                    .thenBy { it.totalRevenue }
                    .thenBy { it.totalOrders }
            )
        } else {
            null
        }

        val topOverallHour = overallHourMap.maxByOrNull { it.value }?.let { (hour, count) ->
            PeakHourInfo(hourStart = hour, eventCount = count)
        }

        return FullPeakDayReport(
            metric = metric,
            period = period,
            startDateKey = startDateKey,
            endDateKey = todayDateKey,
            buckets = buckets,
            busiestDay = busiest,
            quietestDay = quietest,
            peakHourOverall = topOverallHour,
            totalOrders = buckets.sumOf { it.totalOrders },
            totalItems = buckets.sumOf { it.totalItems },
            totalRevenue = buckets.sumOf { it.totalRevenue },
            usesSalesOrders = usesSalesOrders
        )
    }
}

package com.example.viewmodel

import com.example.model.EntryKind
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.util.Formatters
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

enum class DateRangePreset(val label: String) {
    HARI_INI("Hari Ini"),
    KEMARIN("Kemarin"),
    TUJUH_HARI("7 Hari Terakhir"),
    TIGA_PULUH_HARI("30 Hari Terakhir"),
    BULAN_INI("Bulan Ini"),
    BULAN_LALU("Bulan Lalu"),
    TAHUN_INI("Tahun Ini")
}

data class DateRangeValidationResult(
    val isValid: Boolean,
    val dayCountInclusive: Int,
    val errorMessage: String?
)

data class MetricComparison(
    val current: Long,
    val previous: Long,
    val deltaAmount: Long,
    val deltaPercent: Float?
) {
    /**
     * Format ringkas lencana perbandingan, mis. "▲ 12% vs periode sebelumnya".
     */
    fun badgeLabel(invertPositiveColor: Boolean = false): String {
        val pct = deltaPercent
        return when {
            previous == 0L && current == 0L -> "— Sama dgn periode sebelumnya"
            previous == 0L && current > 0L -> "Baru vs periode sebelumnya (Rp 0)"
            pct == null -> "— Sama dgn periode sebelumnya"
            abs(pct) < 0.5f -> "— 0% vs periode sebelumnya"
            pct > 0f -> "▲ ${pct.roundToInt()}% vs periode sebelumnya"
            else -> "▼ ${abs(pct).roundToInt()}% vs periode sebelumnya"
        }
    }

    val isPositive: Boolean get() = deltaAmount > 0L
    val isNegative: Boolean get() = deltaAmount < 0L
}

data class ReportFinancialComparison(
    val previousStartDateKey: String,
    val previousEndDateKey: String,
    val pemasukan: MetricComparison,
    val pengeluaran: MetricComparison,
    val laba: MetricComparison
)

object ReportDateRangeHelper {
    const val MAX_RANGE_DAYS = 366
    private val jakartaTz: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val dateKeyRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun validate(startDateKey: String, endDateKey: String): DateRangeValidationResult {
        if (!dateKeyRegex.matches(startDateKey) || !dateKeyRegex.matches(endDateKey)) {
            return DateRangeValidationResult(
                isValid = false,
                dayCountInclusive = 0,
                errorMessage = "Format tanggal tidak valid."
            )
        }
        if (startDateKey > endDateKey) {
            return DateRangeValidationResult(
                isValid = false,
                dayCountInclusive = 0,
                errorMessage = "Tanggal 'Dari' tidak boleh setelah tanggal 'Sampai'."
            )
        }
        val dayCount = Formatters.daysBetween(startDateKey, endDateKey) + 1
        if (dayCount > MAX_RANGE_DAYS) {
            return DateRangeValidationResult(
                isValid = false,
                dayCountInclusive = dayCount,
                errorMessage = "Rentang maksimal $MAX_RANGE_DAYS hari (dipilih $dayCount hari)."
            )
        }
        return DateRangeValidationResult(
            isValid = true,
            dayCountInclusive = dayCount.coerceAtLeast(1),
            errorMessage = null
        )
    }

    fun presetRange(
        preset: DateRangePreset,
        todayKey: String = Formatters.todayDateKey()
    ): Pair<String, String> {
        return when (preset) {
            DateRangePreset.HARI_INI -> todayKey to todayKey
            DateRangePreset.KEMARIN -> {
                val y = Formatters.shiftDateKey(todayKey, -1)
                y to y
            }
            DateRangePreset.TUJUH_HARI -> Formatters.shiftDateKey(todayKey, -6) to todayKey
            DateRangePreset.TIGA_PULUH_HARI -> Formatters.shiftDateKey(todayKey, -29) to todayKey
            DateRangePreset.BULAN_INI -> {
                val prefix = todayKey.take(7)
                "$prefix-01" to todayKey
            }
            DateRangePreset.BULAN_LALU -> {
                val year = todayKey.substring(0, 4).toIntOrNull() ?: Formatters.currentYear()
                val month = (todayKey.substring(5, 7).toIntOrNull() ?: 1) - 1
                val cal = Calendar.getInstance(jakartaTz).apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -1)
                }
                val prevYear = cal.get(Calendar.YEAR)
                val prevMonth = cal.get(Calendar.MONTH)
                val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val prefix = Formatters.monthPrefix(prevYear, prevMonth)
                "$prefix-01" to String.format(Locale.US, "%s-%02d", prefix, lastDay)
            }
            DateRangePreset.TAHUN_INI -> {
                val year = todayKey.take(4)
                "$year-01-01" to todayKey
            }
        }
    }

    fun resolveEffectiveRange(
        period: ReportPeriod,
        selectedDateKey: String,
        selectedMonthYear: Pair<Int, Int>,
        selectedYear: Int,
        customStart: String,
        customEnd: String
    ): Pair<String, String> {
        return when (period) {
            ReportPeriod.HARIAN -> selectedDateKey to selectedDateKey
            ReportPeriod.BULANAN -> {
                val (y, m) = selectedMonthYear
                val prefix = Formatters.monthPrefix(y, m)
                val cal = Calendar.getInstance(jakartaTz).apply {
                    set(Calendar.YEAR, y)
                    set(Calendar.MONTH, m)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                "$prefix-01" to String.format(Locale.US, "%s-%02d", prefix, lastDay)
            }
            ReportPeriod.TAHUNAN -> "$selectedYear-01-01" to "$selectedYear-12-31"
            ReportPeriod.RENTANG -> {
                val check = validate(customStart, customEnd)
                if (check.isValid) customStart to customEnd else customStart to customStart
            }
        }
    }

    fun previousEquivalentRange(startDateKey: String, endDateKey: String): Pair<String, String> {
        val days = (Formatters.daysBetween(startDateKey, endDateKey) + 1).coerceAtLeast(1)
        val prevEnd = Formatters.shiftDateKey(startDateKey, -1)
        val prevStart = Formatters.shiftDateKey(startDateKey, -days)
        return prevStart to prevEnd
    }

    fun formatSingleIndonesianShort(dateKey: String): String {
        val parts = dateKey.split("-")
        if (parts.size != 3) return dateKey
        val year = parts[0].toIntOrNull() ?: return dateKey
        val monthZero = (parts[1].toIntOrNull() ?: return dateKey) - 1
        val day = parts[2].toIntOrNull() ?: return dateKey
        val monthLabel = Formatters.shortMonthLabel(monthZero).replace(".", "")
        return "$day $monthLabel $year"
    }

    /**
     * Format judul rentang tanggal, contoh: "1 Des 2026 - 31 Des 2026".
     */
    fun formatRangeTitle(startDateKey: String, endDateKey: String): String {
        if (startDateKey == endDateKey) return formatSingleIndonesianShort(startDateKey)
        return "${formatSingleIndonesianShort(startDateKey)} - ${formatSingleIndonesianShort(endDateKey)}"
    }

    fun matchesDateRange(dateKey: String, startDateKey: String, endDateKey: String): Boolean {
        return dateKey.length == 10 && dateKey >= startDateKey && dateKey <= endDateKey
    }

    fun buildComparison(
        allTransactions: List<WarungTransaction>,
        startDateKey: String,
        endDateKey: String
    ): ReportFinancialComparison {
        val op = allTransactions.filter { !it.softDeleted && it.entryKindEnum == EntryKind.OPERASIONAL }
        val (prevStart, prevEnd) = previousEquivalentRange(startDateKey, endDateKey)

        val currentTx = op.filter { matchesDateRange(it.dateKey, startDateKey, endDateKey) }
        val prevTx = op.filter { matchesDateRange(it.dateKey, prevStart, prevEnd) }

        val curIn = currentTx.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val curOut = currentTx.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
        val curProfit = curIn - curOut

        val prevIn = prevTx.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val prevOut = prevTx.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
        val prevProfit = prevIn - prevOut

        return ReportFinancialComparison(
            previousStartDateKey = prevStart,
            previousEndDateKey = prevEnd,
            pemasukan = makeMetricComparison(curIn, prevIn),
            pengeluaran = makeMetricComparison(curOut, prevOut),
            laba = makeMetricComparison(curProfit, prevProfit)
        )
    }

    private fun makeMetricComparison(current: Long, previous: Long): MetricComparison {
        val delta = current - previous
        val pct = if (previous != 0L) {
            (delta.toFloat() / abs(previous).toFloat()) * 100f
        } else {
            null
        }
        return MetricComparison(
            current = current,
            previous = previous,
            deltaAmount = delta,
            deltaPercent = pct
        )
    }

    /**
     * Grafik adaptif untuk rentang tanggal:
     * - <= 14 hari: per hari
     * - 15..92 hari: per minggu (bucket 7 hari)
     * - > 92 hari: per bulan
     */
    fun buildRangeChartPoints(
        allTransactions: List<WarungTransaction>,
        startDateKey: String,
        endDateKey: String
    ): Pair<String, List<ChartBarPoint>> {
        val validation = validate(startDateKey, endDateKey)
        if (!validation.isValid) return "Grafik Rentang Tanggal" to emptyList()

        val op = allTransactions.filter {
            !it.softDeleted &&
                it.entryKindEnum == EntryKind.OPERASIONAL &&
                matchesDateRange(it.dateKey, startDateKey, endDateKey)
        }
        val dayCount = validation.dayCountInclusive

        return when {
            dayCount <= 14 -> {
                val points = (0 until dayCount).map { offset ->
                    val dk = Formatters.shiftDateKey(startDateKey, offset)
                    val label = "${dk.substring(8, 10)}/${dk.substring(5, 7)}"
                    val dayTx = op.filter { it.dateKey == dk }
                    ChartBarPoint(
                        label = label,
                        pemasukan = dayTx.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount },
                        pengeluaran = dayTx.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
                    )
                }
                "Grafik Harian ($dayCount hari)" to points
            }
            dayCount <= 92 -> {
                val points = mutableListOf<ChartBarPoint>()
                var offset = 0
                while (offset < dayCount) {
                    val bStart = Formatters.shiftDateKey(startDateKey, offset)
                    val bEndOffset = (offset + 6).coerceAtMost(dayCount - 1)
                    val bEnd = Formatters.shiftDateKey(startDateKey, bEndOffset)
                    val startDay = bStart.substring(8, 10).toIntOrNull() ?: 1
                    val endDay = bEnd.substring(8, 10).toIntOrNull() ?: startDay
                    val endMonth = Formatters.shortMonthLabel((bEnd.substring(5, 7).toIntOrNull() ?: 1) - 1).replace(".", "")
                    val label = if (bStart == bEnd) "$startDay $endMonth" else "$startDay-$endDay $endMonth"
                    val bucketTx = op.filter { matchesDateRange(it.dateKey, bStart, bEnd) }
                    points.add(
                        ChartBarPoint(
                            label = label,
                            pemasukan = bucketTx.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount },
                            pengeluaran = bucketTx.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
                        )
                    )
                    offset += 7
                }
                "Grafik Mingguan" to points
            }
            else -> {
                val points = mutableListOf<ChartBarPoint>()
                val startYear = startDateKey.substring(0, 4).toInt()
                val startMonth = startDateKey.substring(5, 7).toInt() - 1
                val endYear = endDateKey.substring(0, 4).toInt()
                val endMonth = endDateKey.substring(5, 7).toInt() - 1

                val cal = Calendar.getInstance(jakartaTz).apply {
                    set(Calendar.YEAR, startYear)
                    set(Calendar.MONTH, startMonth)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                while (true) {
                    val y = cal.get(Calendar.YEAR)
                    val m = cal.get(Calendar.MONTH)
                    val prefix = Formatters.monthPrefix(y, m)
                    val shortM = Formatters.shortMonthLabel(m).replace(".", "")
                    val label = "$shortM ${y % 100}"
                    val monthTx = op.filter { it.dateKey.startsWith(prefix) }
                    points.add(
                        ChartBarPoint(
                            label = label,
                            pemasukan = monthTx.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount },
                            pengeluaran = monthTx.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
                        )
                    )
                    if (y > endYear || (y == endYear && m >= endMonth)) break
                    cal.add(Calendar.MONTH, 1)
                }
                "Grafik Bulanan" to points
            }
        }
    }
}

package com.example.model

import com.example.util.Formatters
import java.util.Calendar
import java.util.TimeZone

enum class SalesSummaryPeriod(val label: String) {
    HARIAN("Harian"),
    MINGGUAN("Mingguan"),
    BULANAN("Bulanan"),
    TAHUNAN("Tahunan")
}

data class SalesSummaryPoint(
    val label: String,
    val amount: Long,
    val count: Int = 0
)

data class SalesSummaryStats(
    val period: SalesSummaryPeriod,
    val points: List<SalesSummaryPoint>,
    val totalTransactions: Int,
    val totalOmzet: Long,
    val totalItemsSold: Int
)

enum class MenuStockStatus(val label: String) {
    TERSEDIA("Tersedia"),
    MENIPIS("Menipis"),
    HABIS("Habis")
}

data class MenuPerformanceItem(
    val rank: Int,
    val menu: MenuItem,
    val soldQty: Int,
    val revenue: Long,
    val status: MenuStockStatus
)

object CashierPanelCalculations {

    private val jakartaTz: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val shortMonths = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )
    private val shortDays = mapOf(
        Calendar.SUNDAY to "Min",
        Calendar.MONDAY to "Sen",
        Calendar.TUESDAY to "Sel",
        Calendar.WEDNESDAY to "Rab",
        Calendar.THURSDAY to "Kam",
        Calendar.FRIDAY to "Jum",
        Calendar.SATURDAY to "Sab"
    )

    fun parseRupiahInput(raw: String): Long {
        val digits = raw.filter { it.isDigit() }
        return digits.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    }

    fun formatThousands(amount: Long): String =
        Formatters.formatRupiah(amount, withPrefix = false)

    fun computeChange(received: Long, total: Long): Long = received - total

    fun resolveStockStatus(menu: MenuItem): MenuStockStatus {
        return when {
            !menu.available || (menu.trackStock && menu.stockQty <= 0) -> MenuStockStatus.HABIS
            menu.trackStock && menu.stockQty <= menu.lowStockThreshold -> MenuStockStatus.MENIPIS
            else -> MenuStockStatus.TERSEDIA
        }
    }

    /**
     * Menghitung peringkat performa menu terlaris dari `SalesOrder` yang sudah dibayar.
     * Jika `dateKeyPrefix` diisi (mis. "2026-12-26" atau "2026-12"), hanya pesanan yang cocok dihitung.
     */
    fun computeMenuPerformance(
        menus: List<MenuItem>,
        salesOrders: List<SalesOrder>,
        dateKeyPrefix: String? = null,
        limit: Int = 3
    ): List<MenuPerformanceItem> {
        val soldQtyByMenuId = mutableMapOf<String, Int>()
        val soldQtyByName = mutableMapOf<String, Int>()
        val revenueByMenuId = mutableMapOf<String, Long>()
        val revenueByName = mutableMapOf<String, Long>()

        salesOrders.asSequence()
            .filter {
                val st = it.orderStatusEnum
                st == OrderStatus.PAID
            }
            .filter {
                dateKeyPrefix.isNullOrBlank() || it.dateKey.startsWith(dateKeyPrefix)
            }
            .forEach { order ->
                order.parseItems().forEach { line ->
                    val qty = line.qty.coerceAtLeast(0)
                    val rev = line.lineTotal
                    if (line.menuId.isNotBlank()) {
                        soldQtyByMenuId[line.menuId] = (soldQtyByMenuId[line.menuId] ?: 0) + qty
                        revenueByMenuId[line.menuId] = (revenueByMenuId[line.menuId] ?: 0L) + rev
                    }
                    val normName = line.menuName.trim().lowercase()
                    if (normName.isNotBlank()) {
                        soldQtyByName[normName] = (soldQtyByName[normName] ?: 0) + qty
                        revenueByName[normName] = (revenueByName[normName] ?: 0L) + rev
                    }
                }
            }

        return menus.map { menu ->
            val byId = soldQtyByMenuId[menu.id]
            val normName = menu.name.trim().lowercase()
            val qty = byId ?: soldQtyByName[normName] ?: 0
            val rev = revenueByMenuId[menu.id] ?: revenueByName[normName] ?: 0L
            Triple(menu, qty, rev)
        }
            .sortedWith(
                compareByDescending<Triple<MenuItem, Int, Long>> { it.second }
                    .thenByDescending { it.first.bestSeller }
                    .thenBy { it.first.name.lowercase() }
            )
            .take(limit)
            .mapIndexed { idx, (menu, qty, rev) ->
                MenuPerformanceItem(
                    rank = idx + 1,
                    menu = menu,
                    soldQty = qty,
                    revenue = rev,
                    status = resolveStockStatus(menu)
                )
            }
    }

    /**
     * Menghitung ringkasan penjualan ringan untuk kartu "Ringkasan Penjualan".
     * Memanfaatkan dokumen `ringkasan_harian` jika tersedia untuk periode Harian.
     */
    fun computeSalesSummary(
        period: SalesSummaryPeriod,
        todayKey: String,
        dailySummary: DailySummaryRecord?,
        transactions: List<WarungTransaction>,
        salesOrders: List<SalesOrder>
    ): SalesSummaryStats {
        val opIncomeTx = transactions.filter {
            !it.softDeleted &&
                it.entryKindEnum == EntryKind.OPERASIONAL &&
                it.transactionType == TransactionType.PEMASUKAN
        }
        val paidOrders = salesOrders.filter { it.orderStatusEnum == OrderStatus.PAID }

        return when (period) {
            SalesSummaryPeriod.HARIAN -> {
                val buckets = listOf(8, 10, 12, 14, 16, 18, 20, 22)
                val bucketSums = LongArray(buckets.size)
                val bucketCounts = IntArray(buckets.size)
                val todayTx = opIncomeTx.filter { it.dateKey == todayKey }
                val todayOrders = paidOrders.filter { it.dateKey == todayKey }

                todayTx.forEach { tx ->
                    val hour = hourJakarta(tx.transactionAtMillis)
                    val idx = bucketIndexForHour(hour, buckets)
                    bucketSums[idx] += tx.amount
                    bucketCounts[idx] += 1
                }
                val points = buckets.mapIndexed { idx, h ->
                    SalesSummaryPoint(
                        label = "%02d".format(h),
                        amount = bucketSums[idx],
                        count = bucketCounts[idx]
                    )
                }

                val summaryMatchesToday = dailySummary != null && dailySummary.dateKey == todayKey
                val txTotalOmzet = todayTx.sumOf { it.amount }
                val txTotalCount = todayTx.size
                val totalOmzet = if (summaryMatchesToday && dailySummary!!.totalMasuk >= txTotalOmzet && dailySummary.totalMasuk > 0L) {
                    dailySummary.totalMasuk
                } else {
                    txTotalOmzet
                }
                val totalTransactions = if (summaryMatchesToday && dailySummary!!.txCount.toInt() >= txTotalCount && dailySummary.txCount > 0L) {
                    dailySummary.txCount.toInt()
                } else {
                    txTotalCount
                }
                val totalItemsSold = todayOrders.sumOf { order ->
                    order.parseItems().sumOf { it.qty.coerceAtLeast(0) }
                }
                SalesSummaryStats(period, points, totalTransactions, totalOmzet, totalItemsSold)
            }

            SalesSummaryPeriod.MINGGUAN -> {
                val days = (-6..0).map { Formatters.shiftDateKey(todayKey, it) }
                val daySet = days.toSet()
                val amountByDay = mutableMapOf<String, Long>()
                val countByDay = mutableMapOf<String, Int>()
                opIncomeTx.filter { it.dateKey in daySet }.forEach { tx ->
                    amountByDay[tx.dateKey] = (amountByDay[tx.dateKey] ?: 0L) + tx.amount
                    countByDay[tx.dateKey] = (countByDay[tx.dateKey] ?: 0) + 1
                }
                val points = days.map { key ->
                    SalesSummaryPoint(
                        label = shortDayLabel(key),
                        amount = amountByDay[key] ?: 0L,
                        count = countByDay[key] ?: 0
                    )
                }
                val totalOmzet = points.sumOf { it.amount }
                val totalTx = points.sumOf { it.count }
                val totalItems = paidOrders.filter { it.dateKey in daySet }
                    .sumOf { order -> order.parseItems().sumOf { it.qty.coerceAtLeast(0) } }
                SalesSummaryStats(period, points, totalTx, totalOmzet, totalItems)
            }

            SalesSummaryPeriod.BULANAN -> {
                val monthPrefix = todayKey.take(7)
                val weekSums = LongArray(4)
                val weekCounts = IntArray(4)
                val monthTx = opIncomeTx.filter { it.dateKey.startsWith(monthPrefix) }
                monthTx.forEach { tx ->
                    val day = tx.dateKey.takeLast(2).toIntOrNull() ?: 1
                    val idx = ((day - 1) / 7).coerceIn(0, 3)
                    weekSums[idx] += tx.amount
                    weekCounts[idx] += 1
                }
                val points = (0..3).map { i ->
                    SalesSummaryPoint(
                        label = "M${i + 1}",
                        amount = weekSums[i],
                        count = weekCounts[i]
                    )
                }
                val totalOmzet = monthTx.sumOf { it.amount }
                val totalTx = monthTx.size
                val totalItems = paidOrders.filter { it.dateKey.startsWith(monthPrefix) }
                    .sumOf { order -> order.parseItems().sumOf { it.qty.coerceAtLeast(0) } }
                SalesSummaryStats(period, points, totalTx, totalOmzet, totalItems)
            }

            SalesSummaryPeriod.TAHUNAN -> {
                val yearPrefix = todayKey.take(4)
                val monthSums = LongArray(12)
                val monthCounts = IntArray(12)
                val yearTx = opIncomeTx.filter { it.dateKey.startsWith(yearPrefix) }
                yearTx.forEach { tx ->
                    val m = tx.dateKey.substringOrNull(5, 7)?.toIntOrNull() ?: 1
                    val idx = (m - 1).coerceIn(0, 11)
                    monthSums[idx] += tx.amount
                    monthCounts[idx] += 1
                }
                val points = (0..11).map { i ->
                    SalesSummaryPoint(
                        label = shortMonths[i],
                        amount = monthSums[i],
                        count = monthCounts[i]
                    )
                }
                val totalOmzet = yearTx.sumOf { it.amount }
                val totalTx = yearTx.size
                val totalItems = paidOrders.filter { it.dateKey.startsWith(yearPrefix) }
                    .sumOf { order -> order.parseItems().sumOf { it.qty.coerceAtLeast(0) } }
                SalesSummaryStats(period, points, totalTx, totalOmzet, totalItems)
            }
        }
    }

    private fun String.substringOrNull(start: Int, end: Int): String? =
        if (length >= end && start >= 0) substring(start, end) else null

    private fun hourJakarta(millis: Long): Int {
        if (millis <= 0L) return 12
        val cal = Calendar.getInstance(jakartaTz).apply { timeInMillis = millis }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    private fun bucketIndexForHour(hour: Int, buckets: List<Int>): Int {
        var bestIdx = 0
        for (i in buckets.indices) {
            if (hour >= buckets[i]) bestIdx = i
        }
        return bestIdx
    }

    private fun shortDayLabel(dateKey: String): String {
        return try {
            val parts = dateKey.split("-")
            if (parts.size != 3) return dateKey.takeLast(2)
            val cal = Calendar.getInstance(jakartaTz).apply {
                set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt(), 12, 0, 0)
            }
            shortDays[cal.get(Calendar.DAY_OF_WEEK)] ?: dateKey.takeLast(2)
        } catch (_: Exception) {
            dateKey.takeLast(2)
        }
    }
}

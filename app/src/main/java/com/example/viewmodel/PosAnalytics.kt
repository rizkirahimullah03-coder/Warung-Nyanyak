package com.example.viewmodel

import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.util.Formatters

data class MenuSalesRow(
    val menuId: String,
    val menuName: String,
    val category: String,
    val qtySold: Int,
    val netRevenue: Long,
    val totalCost: Long,
    val grossProfit: Long
)

data class MenuCategorySalesRow(
    val category: String,
    val qtySold: Int,
    val netRevenue: Long,
    val totalCost: Long,
    val grossProfit: Long
)

data class HourlySalesPoint(
    val hour: Int,
    val label: String,
    val revenue: Long,
    val orderCount: Int
)

data class SalesReportSummary(
    val paidOrdersCount: Int,
    val cancelledOrReturnedCount: Int,
    val totalItemsSold: Int,
    val grossOmzet: Long,
    val platformFeeTotal: Long,
    val netRevenue: Long,
    val totalCost: Long,
    val grossProfit: Long,
    val profitMarginPercent: Float,
    val menuRows: List<MenuSalesRow>,
    val categoryRows: List<MenuCategorySalesRow>,
    val hourlyPoints: List<HourlySalesPoint>,
    val periodOrders: List<SalesOrder>
)

object PosAnalytics {

    fun buildSalesReport(
        orders: List<SalesOrder>,
        menuCosts: Map<String, Long>,
        period: ReportPeriod,
        selectedDateKey: String,
        selectedMonthYear: Pair<Int, Int>,
        selectedYear: Int,
        rangeStartKey: String = selectedDateKey,
        rangeEndKey: String = selectedDateKey
    ): SalesReportSummary {
        val periodOrders = orders.filter { order ->
            when (period) {
                ReportPeriod.HARIAN -> order.dateKey == selectedDateKey
                ReportPeriod.BULANAN -> {
                    val (y, m) = selectedMonthYear
                    order.dateKey.startsWith(Formatters.monthPrefix(y, m))
                }
                ReportPeriod.TAHUNAN -> order.dateKey.startsWith("$selectedYear-")
                ReportPeriod.RENTANG -> ReportDateRangeHelper.matchesDateRange(
                    order.dateKey, rangeStartKey, rangeEndKey
                )
            }
        }

        val paidOrders = periodOrders.filter { it.orderStatusEnum == OrderStatus.PAID }
        val cancelledCount = periodOrders.count {
            it.orderStatusEnum == OrderStatus.CANCELLED || it.orderStatusEnum == OrderStatus.RETURNED
        }

        val menuMap = mutableMapOf<String, MutableMenuAgg>()
        val categoryMap = mutableMapOf<String, MutableCatAgg>()
        val hourRevenue = LongArray(24)
        val hourCount = IntArray(24)

        var totalItemsSold = 0
        var grossOmzet = 0L
        var platformFeeTotal = 0L
        var netRevenueTotal = 0L
        var totalCost = 0L

        paidOrders.forEach { order ->
            val orderNet = order.netAfterPlatformFee
            grossOmzet += order.finalTotal
            platformFeeTotal += order.platformFee
            netRevenueTotal += orderNet

            val hour = order.hourOfDayJakarta().coerceIn(0, 23)
            hourRevenue[hour] += orderNet
            hourCount[hour] += 1

            val lines = order.parseItems()
            val linesSubtotal = lines.sumOf { it.lineTotal }.coerceAtLeast(1L)
            lines.forEach { line ->
                totalItemsSold += line.qty
                val unitCost = line.unitCostSnapshot?.takeIf { it > 0L }
                    ?: (menuCosts[line.menuId] ?: 0L)
                val lineCost = unitCost * line.qty
                val proratedRevenue = if (order.subtotal > 0L) {
                    (line.lineTotal * orderNet) / linesSubtotal
                } else {
                    line.lineTotal
                }
                totalCost += lineCost

                val mKey = line.menuId.ifBlank { line.menuName.lowercase() }
                val mAgg = menuMap.getOrPut(mKey) {
                    MutableMenuAgg(
                        menuId = line.menuId,
                        menuName = line.menuName,
                        category = line.category
                    )
                }
                mAgg.qty += line.qty
                mAgg.revenue += proratedRevenue
                mAgg.cost += lineCost

                val cAgg = categoryMap.getOrPut(line.category.ifBlank { "Lainnya" }) {
                    MutableCatAgg(line.category.ifBlank { "Lainnya" })
                }
                cAgg.qty += line.qty
                cAgg.revenue += proratedRevenue
                cAgg.cost += lineCost
            }
        }

        val menuRows = menuMap.values
            .map {
                MenuSalesRow(
                    menuId = it.menuId,
                    menuName = it.menuName,
                    category = it.category,
                    qtySold = it.qty,
                    netRevenue = it.revenue,
                    totalCost = it.cost,
                    grossProfit = it.revenue - it.cost
                )
            }
            .sortedWith(compareByDescending<MenuSalesRow> { it.qtySold }.thenByDescending { it.netRevenue })

        val categoryRows = categoryMap.values
            .map {
                MenuCategorySalesRow(
                    category = it.category,
                    qtySold = it.qty,
                    netRevenue = it.revenue,
                    totalCost = it.cost,
                    grossProfit = it.revenue - it.cost
                )
            }
            .sortedByDescending { it.netRevenue }

        val activeHours = (0..23).filter { h -> hourCount[h] > 0 || h in 7..21 }
        val hourlyPoints = activeHours.map { h ->
            HourlySalesPoint(
                hour = h,
                label = String.format("%02d:00", h),
                revenue = hourRevenue[h],
                orderCount = hourCount[h]
            )
        }

        val grossProfit = netRevenueTotal - totalCost
        val marginPct = if (netRevenueTotal > 0L) (grossProfit.toFloat() / netRevenueTotal.toFloat()) * 100f else 0f

        return SalesReportSummary(
            paidOrdersCount = paidOrders.size,
            cancelledOrReturnedCount = cancelledCount,
            totalItemsSold = totalItemsSold,
            grossOmzet = grossOmzet,
            platformFeeTotal = platformFeeTotal,
            netRevenue = netRevenueTotal,
            totalCost = totalCost,
            grossProfit = grossProfit,
            profitMarginPercent = marginPct,
            menuRows = menuRows,
            categoryRows = categoryRows,
            hourlyPoints = hourlyPoints,
            periodOrders = periodOrders.sortedByDescending { it.orderAtMillis }
        )
    }

    private data class MutableMenuAgg(
        val menuId: String,
        val menuName: String,
        val category: String,
        var qty: Int = 0,
        var revenue: Long = 0L,
        var cost: Long = 0L
    )

    private data class MutableCatAgg(
        val category: String,
        var qty: Int = 0,
        var revenue: Long = 0L,
        var cost: Long = 0L
    )
}

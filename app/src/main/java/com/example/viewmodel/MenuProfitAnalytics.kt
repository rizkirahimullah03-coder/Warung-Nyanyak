package com.example.viewmodel

import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder

enum class MenuProfitSort(val label: String) {
    LABA_TERBESAR("Laba Terbesar"),
    QTY_TERJUAL("Jumlah Terjual"),
    MARGIN("Margin %"),
    NAMA("Nama A-Z")
}

data class MenuProfitBreakdownItem(
    val label: String,
    val qty: Int,
    val netSales: Long,
    val totalCost: Long,
    val grossProfit: Long,
    val missingCostQty: Int
)

data class MenuProfitRow(
    val menuId: String,
    val menuName: String,
    val category: String,
    val qtySold: Int,
    val grossSales: Long,
    val proratedDiscount: Long,
    val proratedMakolFee: Long,
    val netSales: Long,
    val totalCost: Long,
    val costedNetSales: Long,
    val grossProfit: Long,
    val marginPercent: Float?,
    val missingCostQty: Int,
    val isTopThreeProfit: Boolean,
    val dailyBreakdown: List<MenuProfitBreakdownItem>,
    val orderTypeBreakdown: List<MenuProfitBreakdownItem>
) {
    val hasMissingCost: Boolean get() = missingCostQty > 0
    val isFullyMissingCost: Boolean get() = qtySold > 0 && missingCostQty >= qtySold
    val isLoss: Boolean get() = !isFullyMissingCost && grossProfit < 0L
    val isLowMargin: Boolean
        get() = !isFullyMissingCost && !isLoss && marginPercent != null && marginPercent < 10f
}

data class MenuProfitSummary(
    val rows: List<MenuProfitRow>,
    val totalQtySold: Int,
    val totalGrossSales: Long,
    val totalDiscount: Long,
    val totalMakolFeeApplied: Long,
    val totalNetSales: Long,
    val totalCost: Long,
    val totalCostedNetSales: Long,
    val totalGrossProfit: Long,
    val totalMarginPercent: Float?,
    val missingCostMenuCount: Int
)

object MenuProfitAnalytics {

    fun buildMenuProfitReport(
        orders: List<SalesOrder>,
        currentMenuCosts: Map<String, Long>,
        startDateKey: String,
        endDateKey: String,
        deductMakolFee: Boolean,
        sort: MenuProfitSort = MenuProfitSort.LABA_TERBESAR,
        searchQuery: String = ""
    ): MenuProfitSummary {
        // Hanya pesanan sah (PAID) pada rentang tanggal; tanpa DRAFT/CANCELLED/RETURNED
        val validOrders = orders.filter { order ->
            order.orderStatusEnum == OrderStatus.PAID &&
                ReportDateRangeHelper.matchesDateRange(order.dateKey, startDateKey, endDateKey)
        }

        val aggMap = linkedMapOf<String, MutableMenuProfitAgg>()
        var totalQty = 0
        var totalGross = 0L
        var totalDisc = 0L
        var totalMakolFee = 0L
        var totalNet = 0L
        var totalCost = 0L
        var totalCostedNet = 0L

        for (order in validOrders) {
            val lines = order.parseItems()
            if (lines.isEmpty()) continue
            val linesSubtotal = lines.sumOf { it.lineTotal }.coerceAtLeast(1L)
            val orderDiscount = order.discountAmount.coerceAtLeast(0L)
            val orderMakolFee = if (deductMakolFee && order.orderTypeEnum == OrderType.MAKOL) {
                order.platformFee.coerceAtLeast(0L)
            } else {
                0L
            }

            var remainingDiscount = orderDiscount
            var remainingMakolFee = orderMakolFee

            lines.forEachIndexed { idx, line ->
                val isLast = idx == lines.lastIndex
                val lineDiscount = if (isLast) {
                    remainingDiscount.coerceAtLeast(0L)
                } else {
                    ((line.lineTotal * orderDiscount) / linesSubtotal).coerceAtLeast(0L).also {
                        remainingDiscount -= it
                    }
                }
                val lineMakolFee = if (isLast) {
                    remainingMakolFee.coerceAtLeast(0L)
                } else {
                    ((line.lineTotal * orderMakolFee) / linesSubtotal).coerceAtLeast(0L).also {
                        remainingMakolFee -= it
                    }
                }
                val lineNetSales = (line.lineTotal - lineDiscount - lineMakolFee).coerceAtLeast(0L)

                // Prioritas harga modal:
                // 1) Snapshot saat transaksi terjadi (tidak berubah walau harga modal menu diedit kemudian)
                // 2) Fallback harga modal saat ini hanya untuk pesanan lama/Staf tanpa snapshot
                val resolvedUnitCost: Long? = line.unitCostSnapshot?.takeIf { it > 0L }
                    ?: currentMenuCosts[line.menuId]?.takeIf { it > 0L }

                val lineCost = if (resolvedUnitCost != null) resolvedUnitCost * line.qty else 0L
                val lineMissingQty = if (resolvedUnitCost == null) line.qty else 0
                val lineCostedNet = if (resolvedUnitCost != null) lineNetSales else 0L
                val lineProfit = if (resolvedUnitCost != null) lineNetSales - lineCost else 0L

                val key = line.menuId.ifBlank { line.menuName.trim().lowercase() }
                val agg = aggMap.getOrPut(key) {
                    MutableMenuProfitAgg(
                        menuId = line.menuId,
                        menuName = line.menuName.ifBlank { "Menu" },
                        category = line.category.ifBlank { "Lainnya" }
                    )
                }
                agg.qtySold += line.qty
                agg.grossSales += line.lineTotal
                agg.proratedDiscount += lineDiscount
                agg.proratedMakolFee += lineMakolFee
                agg.netSales += lineNetSales
                agg.totalCost += lineCost
                agg.costedNetSales += lineCostedNet
                agg.missingCostQty += lineMissingQty

                val dayAgg = agg.daily.getOrPut(order.dateKey) { MutableBreakdownAgg(order.dateKey) }
                dayAgg.qty += line.qty
                dayAgg.netSales += lineNetSales
                dayAgg.cost += lineCost
                dayAgg.profit += lineProfit
                dayAgg.missingCostQty += lineMissingQty

                val typeLabel = order.orderTypeEnum.label
                val typeAgg = agg.byType.getOrPut(typeLabel) { MutableBreakdownAgg(typeLabel) }
                typeAgg.qty += line.qty
                typeAgg.netSales += lineNetSales
                typeAgg.cost += lineCost
                typeAgg.profit += lineProfit
                typeAgg.missingCostQty += lineMissingQty

                totalQty += line.qty
                totalGross += line.lineTotal
                totalDisc += lineDiscount
                totalMakolFee += lineMakolFee
                totalNet += lineNetSales
                totalCost += lineCost
                totalCostedNet += lineCostedNet
            }
        }

        val rawRows = aggMap.values.map { agg ->
            val hasCostedData = agg.costedNetSales > 0L || agg.totalCost > 0L
            val profit = if (hasCostedData) agg.costedNetSales - agg.totalCost else 0L
            val margin = if (agg.costedNetSales > 0L) {
                (profit.toFloat() / agg.costedNetSales.toFloat()) * 100f
            } else {
                null
            }
            MenuProfitRow(
                menuId = agg.menuId,
                menuName = agg.menuName,
                category = agg.category,
                qtySold = agg.qtySold,
                grossSales = agg.grossSales,
                proratedDiscount = agg.proratedDiscount,
                proratedMakolFee = agg.proratedMakolFee,
                netSales = agg.netSales,
                totalCost = agg.totalCost,
                costedNetSales = agg.costedNetSales,
                grossProfit = profit,
                marginPercent = margin,
                missingCostQty = agg.missingCostQty,
                isTopThreeProfit = false,
                dailyBreakdown = agg.daily.values
                    .sortedByDescending { it.label }
                    .map {
                        MenuProfitBreakdownItem(
                            label = ReportDateRangeHelper.formatSingleIndonesianShort(it.label),
                            qty = it.qty,
                            netSales = it.netSales,
                            totalCost = it.cost,
                            grossProfit = it.profit,
                            missingCostQty = it.missingCostQty
                        )
                    },
                orderTypeBreakdown = agg.byType.values
                    .sortedByDescending { it.netSales }
                    .map {
                        MenuProfitBreakdownItem(
                            label = it.label,
                            qty = it.qty,
                            netSales = it.netSales,
                            totalCost = it.cost,
                            grossProfit = it.profit,
                            missingCostQty = it.missingCostQty
                        )
                    }
            )
        }

        // Tentukan 3 menu paling untung dari seluruh menu dengan modal terisi & laba positif
        val topThreeKeys = rawRows
            .filter { !it.isFullyMissingCost && it.grossProfit > 0L }
            .sortedByDescending { it.grossProfit }
            .take(3)
            .map { it.menuId.ifBlank { it.menuName.lowercase() } }
            .toSet()

        val flaggedRows = rawRows.map { row ->
            val key = row.menuId.ifBlank { row.menuName.lowercase() }
            row.copy(isTopThreeProfit = key in topThreeKeys)
        }

        val query = searchQuery.trim().lowercase()
        val filteredRows = if (query.isEmpty()) {
            flaggedRows
        } else {
            flaggedRows.filter {
                it.menuName.lowercase().contains(query) ||
                    it.category.lowercase().contains(query)
            }
        }

        val sortedRows = when (sort) {
            MenuProfitSort.LABA_TERBESAR -> filteredRows.sortedWith(
                compareBy<MenuProfitRow> { it.isFullyMissingCost }
                    .thenByDescending { it.grossProfit }
                    .thenByDescending { it.qtySold }
            )
            MenuProfitSort.QTY_TERJUAL -> filteredRows.sortedWith(
                compareByDescending<MenuProfitRow> { it.qtySold }
                    .thenByDescending { it.grossProfit }
            )
            MenuProfitSort.MARGIN -> filteredRows.sortedWith(
                compareBy<MenuProfitRow> { it.marginPercent == null }
                    .thenByDescending { it.marginPercent ?: Float.NEGATIVE_INFINITY }
            )
            MenuProfitSort.NAMA -> filteredRows.sortedBy { it.menuName.lowercase() }
        }

        val totalProfit = totalCostedNet - totalCost
        val totalMargin = if (totalCostedNet > 0L) {
            (totalProfit.toFloat() / totalCostedNet.toFloat()) * 100f
        } else {
            null
        }

        return MenuProfitSummary(
            rows = sortedRows,
            totalQtySold = totalQty,
            totalGrossSales = totalGross,
            totalDiscount = totalDisc,
            totalMakolFeeApplied = totalMakolFee,
            totalNetSales = totalNet,
            totalCost = totalCost,
            totalCostedNetSales = totalCostedNet,
            totalGrossProfit = totalProfit,
            totalMarginPercent = totalMargin,
            missingCostMenuCount = flaggedRows.count { it.hasMissingCost }
        )
    }

    private data class MutableBreakdownAgg(
        val label: String,
        var qty: Int = 0,
        var netSales: Long = 0L,
        var cost: Long = 0L,
        var profit: Long = 0L,
        var missingCostQty: Int = 0
    )

    private data class MutableMenuProfitAgg(
        val menuId: String,
        val menuName: String,
        val category: String,
        var qtySold: Int = 0,
        var grossSales: Long = 0L,
        var proratedDiscount: Long = 0L,
        var proratedMakolFee: Long = 0L,
        var netSales: Long = 0L,
        var totalCost: Long = 0L,
        var costedNetSales: Long = 0L,
        var missingCostQty: Int = 0,
        val daily: LinkedHashMap<String, MutableBreakdownAgg> = linkedMapOf(),
        val byType: LinkedHashMap<String, MutableBreakdownAgg> = linkedMapOf()
    )
}

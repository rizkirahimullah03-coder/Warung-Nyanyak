package com.example.viewmodel

import com.example.model.Cabang
import com.example.model.EntryKind
import com.example.model.InterBranchTransfer
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.util.Formatters

data class BranchReportComparison(
    val cabangId: String,
    val cabangName: String,
    val aktif: Boolean,
    val pemasukan: Long,
    val pengeluaran: Long,
    val laba: Long,
    val paidOrdersCount: Int,
    val makolGross: Long,
    val makolFee: Long,
    val makolNet: Long,
    val topMenuName: String,
    val topMenuQty: Int,
    val wallets: WalletBalances,
    val uangLaci: Long
)

data class MultiBranchReportSummary(
    val combinedPemasukan: Long,
    val combinedPengeluaran: Long,
    val combinedLaba: Long,
    val combinedOrdersCount: Int,
    val combinedMakolNet: Long,
    val comparisons: List<BranchReportComparison>,
    val unsettledTransfers: List<InterBranchTransfer>,
    val unsettledTransferTotal: Long
)

object BranchAnalytics {

    fun buildMultiBranchSummary(
        cabangList: List<Cabang>,
        allTransactions: List<WarungTransaction>,
        allSalesOrders: List<SalesOrder>,
        interBranchTransfers: List<InterBranchTransfer>,
        period: ReportPeriod,
        selectedDateKey: String,
        selectedMonthYear: Pair<Int, Int>,
        selectedYear: Int,
        rangeStartKey: String = selectedDateKey,
        rangeEndKey: String = selectedDateKey
    ): MultiBranchReportSummary {
        fun matchesPeriod(dateKey: String): Boolean = when (period) {
            ReportPeriod.HARIAN -> dateKey == selectedDateKey
            ReportPeriod.BULANAN -> {
                val (y, m) = selectedMonthYear
                dateKey.startsWith(Formatters.monthPrefix(y, m))
            }
            ReportPeriod.TAHUNAN -> dateKey.startsWith("$selectedYear-")
            ReportPeriod.RENTANG -> ReportDateRangeHelper.matchesDateRange(
                dateKey, rangeStartKey, rangeEndKey
            )
        }

        val activeTxAll = allTransactions.filter { !it.softDeleted }
        val periodOpTx = activeTxAll.filter {
            it.entryKindEnum == EntryKind.OPERASIONAL && matchesPeriod(it.dateKey)
        }
        val periodPaidOrders = allSalesOrders.filter {
            it.orderStatusEnum == OrderStatus.PAID && matchesPeriod(it.dateKey)
        }

        val branches = cabangList.ifEmpty {
            allTransactions.map { it.effectiveCabangId }.distinct().map { id ->
                Cabang(id = id, nama = id, aktif = true)
            }
        }

        val comparisons = branches.map { cabang ->
            val branchAllTx = activeTxAll.filter { it.effectiveCabangId == cabang.id }
            val branchOpTx = periodOpTx.filter { it.effectiveCabangId == cabang.id }
            val branchOrders = periodPaidOrders.filter { it.effectiveCabangId == cabang.id }

            val pemasukan = branchOpTx
                .filter { it.transactionType == TransactionType.PEMASUKAN }
                .sumOf { it.amount }
            val pengeluaran = branchOpTx
                .filter { it.transactionType == TransactionType.PENGELUARAN }
                .sumOf { it.amount }
            val makolTx = branchOpTx.filter {
                it.transactionType == TransactionType.PEMASUKAN && it.isMakol
            }
            val makolGross = makolTx.sumOf { it.effectiveGrossAmount }
            val makolFee = makolTx.sumOf { it.platformFee }
            val makolNet = makolTx.sumOf { it.amount }

            val menuQtyMap = mutableMapOf<String, Int>()
            branchOrders.forEach { order ->
                order.parseItems().forEach { line ->
                    val key = line.menuName.ifBlank { line.menuId }
                    menuQtyMap[key] = (menuQtyMap[key] ?: 0) + line.qty
                }
            }
            val topEntry = menuQtyMap.maxByOrNull { it.value }
            val wallets = WarungViewModel.calculateWalletBalances(branchAllTx)

            BranchReportComparison(
                cabangId = cabang.id,
                cabangName = cabang.nama,
                aktif = cabang.aktif,
                pemasukan = pemasukan,
                pengeluaran = pengeluaran,
                laba = pemasukan - pengeluaran,
                paidOrdersCount = branchOrders.size,
                makolGross = makolGross,
                makolFee = makolFee,
                makolNet = makolNet,
                topMenuName = topEntry?.key.orEmpty(),
                topMenuQty = topEntry?.value ?: 0,
                wallets = wallets,
                uangLaci = wallets.uangLaci
            )
        }

        val unsettled = interBranchTransfers.filter { !it.settled && it.remainingAmount > 0L }

        return MultiBranchReportSummary(
            combinedPemasukan = comparisons.sumOf { it.pemasukan },
            combinedPengeluaran = comparisons.sumOf { it.pengeluaran },
            combinedLaba = comparisons.sumOf { it.laba },
            combinedOrdersCount = comparisons.sumOf { it.paidOrdersCount },
            combinedMakolNet = comparisons.sumOf { it.makolNet },
            comparisons = comparisons,
            unsettledTransfers = unsettled,
            unsettledTransferTotal = unsettled.sumOf { it.remainingAmount }
        )
    }
}

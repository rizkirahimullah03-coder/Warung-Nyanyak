package com.example.viewmodel

import com.example.model.DrawerMovement
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.util.Formatters

data class DailyWalletSnapshot(
    val dateKey: String,
    val openingBalance: Long,
    val cashIn: Long,
    val cashOut: Long,
    val closingBalance: Long,
    val wallets: WalletBalances,
    val uangLaci: Long,
    val transactionCount: Int
)

object DailyWalletAnalytics {

    /**
     * Menghitung snapshot Saldo Dompet sampai akhir [dateKey]:
     * - openingBalance: total saldo operasional semua transaksi aktif dengan dateKey < [dateKey]
     * - cashIn / cashOut: semua uang masuk/keluar operasional dompet (termasuk penjualan Kasir,
     *   pengeluaran, pindah dana lintas Uang Laci, kasbon, pribadi, dan transfer antar cabang)
     * - closingBalance: openingBalance + cashIn - cashOut (selalu identik dengan wallets.total)
     * - uangLaci: modal awal + mutasi laci + transaksi/pindah dana menyentuh Uang Laci s.d. akhir [dateKey],
     *   terpisah dan TIDAK dihitung sebagai pemasukan/pengeluaran harian maupun closingBalance.
     */
    fun calculateSnapshotForDate(
        dateKey: String,
        allTransactions: List<WarungTransaction>,
        drawerInitialAmount: Long = 0L,
        drawerMovements: List<DrawerMovement> = emptyList()
    ): DailyWalletSnapshot {
        val activeTx = allTransactions.filter { !it.softDeleted && it.dateKey.isNotBlank() }
        val priorTx = activeTx.filter { it.dateKey < dateKey }
        val dayTx = activeTx.filter { it.dateKey == dateKey }
        val upToDayTx = activeTx.filter { it.dateKey <= dateKey }

        val openingWallets = WarungViewModel.calculateWalletBalances(priorTx)
        val closingWallets = WarungViewModel.calculateWalletBalances(upToDayTx)

        var cashIn = 0L
        var cashOut = 0L
        dayTx.forEach { tx ->
            if (tx.entryKindEnum == EntryKind.PINDAH_DANA) {
                val srcOp = tx.paymentMethodEnum != PaymentMethod.UANG_LACI
                val dstOp = tx.targetPaymentMethodEnum != null && tx.targetPaymentMethodEnum != PaymentMethod.UANG_LACI
                when {
                    srcOp && !dstOp -> cashOut += tx.amount
                    !srcOp && dstOp -> cashIn += tx.amount
                }
            } else if (tx.paymentMethodEnum != PaymentMethod.UANG_LACI) {
                if (tx.transactionType == TransactionType.PEMASUKAN) {
                    cashIn += tx.amount
                } else {
                    cashOut += tx.amount
                }
            }
        }

        val movementsUpToDay = drawerMovements.filter { it.dateKey.isNotBlank() && it.dateKey <= dateKey }
        val uangLaci = WarungViewModel.calculateUangLaciBalance(
            initialAmount = drawerInitialAmount,
            movements = movementsUpToDay,
            transactions = upToDayTx
        )

        return DailyWalletSnapshot(
            dateKey = dateKey,
            openingBalance = openingWallets.total,
            cashIn = cashIn,
            cashOut = cashOut,
            closingBalance = closingWallets.total,
            wallets = closingWallets.copy(uangLaci = uangLaci),
            uangLaci = uangLaci,
            transactionCount = dayTx.size
        )
    }

    /**
     * Daftar tanggal [Hari Ini, Kemarin, ...] berurutan dari terbaru (indeks 0) ke terlama,
     * memastikan tidak pernah berisi tanggal masa depan.
     */
    fun buildAvailableDateKeys(
        allTransactions: List<WarungTransaction>,
        todayKey: String = Formatters.todayDateKey(),
        minDays: Int = 30
    ): List<String> {
        val oldestTxDate = allTransactions
            .filter { !it.softDeleted && it.dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) && it.dateKey <= todayKey }
            .minOfOrNull { it.dateKey }
        val diffFromOldest = if (oldestTxDate != null) {
            Formatters.daysBetween(oldestTxDate, todayKey).coerceAtLeast(0) + 1
        } else {
            minDays
        }
        val totalDays = maxOf(minDays, diffFromOldest).coerceAtMost(730)
        return List(totalDays) { offset ->
            Formatters.shiftDateKey(todayKey, -offset)
        }
    }
}

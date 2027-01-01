package com.example.viewmodel

import com.example.model.DrawerMovement
import com.example.model.DrawerMovementKind
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.util.Formatters

data class DailyWalletFlow(
    val method: PaymentMethod,
    val label: String,
    val masuk: Long,
    val keluar: Long,
    val transactionCount: Int,
    val isSeparateFromDailyIncome: Boolean = false
) {
    /** Saldo bersih dompet pada hari tersebut (Masuk - Keluar). */
    val saldo: Long
        get() = masuk - keluar
}

data class DailyWalletSnapshot(
    val dateKey: String,
    val tunai: DailyWalletFlow,
    val qris: DailyWalletFlow,
    val transfer: DailyWalletFlow,
    val saldoPlatform: DailyWalletFlow,
    val uangLaci: DailyWalletFlow,
    val pindahDanaItems: List<WarungTransaction>,
    val transactionCount: Int,
    val cumulativeWallets: WalletBalances = WalletBalances()
) {
    val operationalRows: List<DailyWalletFlow>
        get() = listOf(tunai, qris, transfer, saldoPlatform)

    val walletRows: List<DailyWalletFlow>
        get() = listOf(tunai, qris, transfer, saldoPlatform, uangLaci)

    /** Total seluruh uang masuk operasional hari itu (Tunai + QRIS + Transfer + Saldo Platform), tanpa Uang Laci & Pindah Dana. */
    val totalUangMasuk: Long
        get() = tunai.masuk + qris.masuk + transfer.masuk + saldoPlatform.masuk

    /** Gabungan saldo kumulatif semua dompet operasional (Tunai + QRIS + Transfer + Saldo Platform) s.d. akhir hari itu, tanpa Uang Laci. */
    val totalUang: Long
        get() = cumulativeWallets.total

    fun flowFor(method: PaymentMethod): DailyWalletFlow = when (method) {
        PaymentMethod.TUNAI -> tunai
        PaymentMethod.QRIS -> qris
        PaymentMethod.TRANSFER -> transfer
        PaymentMethod.SALDO_PLATFORM -> saldoPlatform
        PaymentMethod.UANG_LACI -> uangLaci
    }
}

object DailyWalletAnalytics {

    /**
     * Menghitung arus Masuk dan Keluar HANYA pada [dateKey], dipisah per metode bayar:
     * - Tidak menjumlahkan total gabungan lintas dompet.
     * - Tidak membawa saldo kumulatif dari hari-hari sebelumnya.
     * - Transaksi PINDAH_DANA dipisahkan ke [DailyWalletSnapshot.pindahDanaItems]
     *   dan TIDAK dihitung sebagai pemasukan atau pengeluaran.
     * - Uang Laci tetap terpisah dari pemasukan harian.
     */
    fun calculateSnapshotForDate(
        dateKey: String,
        allTransactions: List<WarungTransaction>,
        drawerMovements: List<DrawerMovement> = emptyList()
    ): DailyWalletSnapshot {
        val activeTx = allTransactions.filter { !it.softDeleted && it.dateKey.isNotBlank() }
        val upToDayTx = activeTx.filter { it.dateKey <= dateKey }
        val cumulativeWallets = WarungViewModel.calculateWalletBalances(upToDayTx)

        val dayTx = activeTx.filter { it.dateKey == dateKey }
        val dayDrawerMoves = drawerMovements.filter { it.dateKey == dateKey }

        val pindahDanaItems = dayTx
            .filter { it.entryKindEnum == EntryKind.PINDAH_DANA }
            .sortedByDescending { it.transactionAtMillis }

        val flowTx = dayTx.filter {
            it.entryKindEnum == EntryKind.OPERASIONAL &&
                it.paymentMethodEnum != PaymentMethod.UANG_LACI
        }
        val laciTx = dayTx.filter {
            it.entryKindEnum != EntryKind.PINDAH_DANA &&
                it.paymentMethodEnum == PaymentMethod.UANG_LACI
        }

        val masukMap = mutableMapOf<PaymentMethod, Long>()
        val keluarMap = mutableMapOf<PaymentMethod, Long>()
        val countMap = mutableMapOf<PaymentMethod, Int>()

        flowTx.forEach { tx ->
            val method = tx.paymentMethodEnum
            if (tx.transactionType == TransactionType.PEMASUKAN) {
                masukMap[method] = (masukMap[method] ?: 0L) + tx.amount
            } else {
                keluarMap[method] = (keluarMap[method] ?: 0L) + tx.amount
            }
            countMap[method] = (countMap[method] ?: 0) + 1
        }

        laciTx.forEach { tx ->
            if (tx.transactionType == TransactionType.PEMASUKAN) {
                masukMap[PaymentMethod.UANG_LACI] = (masukMap[PaymentMethod.UANG_LACI] ?: 0L) + tx.amount
            } else {
                keluarMap[PaymentMethod.UANG_LACI] = (keluarMap[PaymentMethod.UANG_LACI] ?: 0L) + tx.amount
            }
            countMap[PaymentMethod.UANG_LACI] = (countMap[PaymentMethod.UANG_LACI] ?: 0) + 1
        }

        dayDrawerMoves.forEach { move ->
            if (move.kindEnum == DrawerMovementKind.TAMBAH) {
                masukMap[PaymentMethod.UANG_LACI] = (masukMap[PaymentMethod.UANG_LACI] ?: 0L) + move.amount
            } else {
                keluarMap[PaymentMethod.UANG_LACI] = (keluarMap[PaymentMethod.UANG_LACI] ?: 0L) + move.amount
            }
            countMap[PaymentMethod.UANG_LACI] = (countMap[PaymentMethod.UANG_LACI] ?: 0) + 1
        }

        fun buildFlow(
            method: PaymentMethod,
            label: String,
            isSeparate: Boolean = false
        ) = DailyWalletFlow(
            method = method,
            label = label,
            masuk = masukMap[method] ?: 0L,
            keluar = keluarMap[method] ?: 0L,
            transactionCount = countMap[method] ?: 0,
            isSeparateFromDailyIncome = isSeparate
        )

        return DailyWalletSnapshot(
            dateKey = dateKey,
            tunai = buildFlow(PaymentMethod.TUNAI, "Tunai"),
            qris = buildFlow(PaymentMethod.QRIS, "QRIS"),
            transfer = buildFlow(PaymentMethod.TRANSFER, "Transfer (Rekening)"),
            saldoPlatform = buildFlow(PaymentMethod.SALDO_PLATFORM, "Saldo Platform (Makol)"),
            uangLaci = buildFlow(PaymentMethod.UANG_LACI, "Uang Laci", isSeparate = true),
            pindahDanaItems = pindahDanaItems,
            transactionCount = flowTx.size,
            cumulativeWallets = cumulativeWallets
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

    /**
     * Menggabungkan riwayat transaksi lama (di luar batas listener real-time 180 transaksi)
     * dengan transaksi terbaru real-time tanpa duplikasi ID. Data dari [recentTransactions]
     * selalu menang saat ID bentrok agar edit/hapus langsung tercermin pada Total Uang dan Per Dompet.
     */
    fun mergeFullTransactions(
        olderTransactions: List<WarungTransaction>,
        recentTransactions: List<WarungTransaction>
    ): List<WarungTransaction> {
        if (olderTransactions.isEmpty()) return recentTransactions
        if (recentTransactions.isEmpty()) return olderTransactions
        val merged = LinkedHashMap<String, WarungTransaction>(
            olderTransactions.size + recentTransactions.size
        )
        val blankIdItems = mutableListOf<WarungTransaction>()
        for (tx in recentTransactions) {
            if (tx.id.isNotBlank()) merged[tx.id] = tx else blankIdItems.add(tx)
        }
        for (tx in olderTransactions) {
            if (tx.id.isNotBlank()) {
                if (tx.id !in merged) merged[tx.id] = tx
            } else {
                blankIdItems.add(tx)
            }
        }
        val combined = if (blankIdItems.isEmpty()) {
            merged.values.toList()
        } else {
            merged.values.toList() + blankIdItems
        }
        return combined.sortedWith(
            compareByDescending<WarungTransaction> { it.dateKey }
                .thenByDescending { it.transactionAtMillis }
        )
    }
}

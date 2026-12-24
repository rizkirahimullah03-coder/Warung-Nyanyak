package com.example.model

import androidx.annotation.Keep
import com.example.viewmodel.DailyWalletFlow
import com.example.viewmodel.DailyWalletSnapshot
import com.example.viewmodel.WalletBalances
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Ringkasan harian teragregasi per cabang dan tanggal di koleksi `ringkasan_harian`.
 * ID dokumen: `{cabangId}__{dateKey}` (misal `cabang_1__2026-12-23`).
 * Memungkinkan kartu Beranda membaca 1 dokumen (O(1)) alih-alih memindai ribuan transaksi.
 */
@Keep
@IgnoreExtraProperties
data class DailySummaryRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val dateKey: String = "",
    val monthKey: String = "",
    val masukTunai: Long = 0L,
    val keluarTunai: Long = 0L,
    val masukQris: Long = 0L,
    val keluarQris: Long = 0L,
    val masukTransfer: Long = 0L,
    val keluarTransfer: Long = 0L,
    val masukPlatform: Long = 0L,
    val keluarPlatform: Long = 0L,
    val totalMasuk: Long = 0L,
    val totalKeluar: Long = 0L,
    val laba: Long = 0L,
    val txCount: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /** Saldo bersih harian untuk semua dompet operasional (tidak termasuk Uang Laci). */
    val totalUangHarian: Long
        get() = totalMasuk - totalKeluar

    fun toDailyWalletSnapshot(
        cumulativeWallets: WalletBalances? = null
    ): DailyWalletSnapshot {
        val tunai = DailyWalletFlow(
            method = PaymentMethod.TUNAI,
            label = "Tunai",
            masuk = masukTunai,
            keluar = keluarTunai,
            transactionCount = 0
        )
        val qris = DailyWalletFlow(
            method = PaymentMethod.QRIS,
            label = "QRIS",
            masuk = masukQris,
            keluar = keluarQris,
            transactionCount = 0
        )
        val transfer = DailyWalletFlow(
            method = PaymentMethod.TRANSFER,
            label = "Transfer (Rekening)",
            masuk = masukTransfer,
            keluar = keluarTransfer,
            transactionCount = 0
        )
        val platform = DailyWalletFlow(
            method = PaymentMethod.SALDO_PLATFORM,
            label = "Saldo Platform (Makol)",
            masuk = masukPlatform,
            keluar = keluarPlatform,
            transactionCount = 0
        )
        val laci = DailyWalletFlow(
            method = PaymentMethod.UANG_LACI,
            label = "Uang Laci",
            masuk = 0L,
            keluar = 0L,
            transactionCount = 0,
            isSeparateFromDailyIncome = true
        )
        val wallets = cumulativeWallets ?: WalletBalances(
            tunai = masukTunai - keluarTunai,
            qris = masukQris - keluarQris,
            rekening = masukTransfer - keluarTransfer,
            saldoPlatform = masukPlatform - keluarPlatform
        )
        return DailyWalletSnapshot(
            dateKey = dateKey,
            tunai = tunai,
            qris = qris,
            transfer = transfer,
            saldoPlatform = platform,
            uangLaci = laci,
            pindahDanaItems = emptyList(),
            transactionCount = txCount.toInt().coerceAtLeast(0),
            cumulativeWallets = wallets
        )
    }

    companion object {
        fun docId(cabangId: String, dateKey: String): String {
            val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
            return "${safeCabang}__${dateKey}"
        }

        fun monthKeyOf(dateKey: String): String =
            if (dateKey.length >= 7) dateKey.substring(0, 7) else dateKey
    }
}

/**
 * Ringkasan bulanan teragregasi per cabang di koleksi `ringkasan_bulanan`.
 * ID dokumen: `{cabangId}__{yyyy-MM}`.
 */
@Keep
@IgnoreExtraProperties
data class MonthlySummaryRecord(
    @DocumentId val id: String = "",
    val warungId: String = WARUNG_ID,
    val cabangId: String = DEFAULT_CABANG_ID,
    val monthKey: String = "",
    val masukTunai: Long = 0L,
    val keluarTunai: Long = 0L,
    val masukQris: Long = 0L,
    val keluarQris: Long = 0L,
    val masukTransfer: Long = 0L,
    val keluarTransfer: Long = 0L,
    val masukPlatform: Long = 0L,
    val keluarPlatform: Long = 0L,
    val totalMasuk: Long = 0L,
    val totalKeluar: Long = 0L,
    val laba: Long = 0L,
    val txCount: Long = 0L,
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun docId(cabangId: String, monthKey: String): String {
            val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
            return "${safeCabang}__${monthKey}"
        }
    }
}

data class SummaryDelta(
    val masukTunai: Long = 0L,
    val keluarTunai: Long = 0L,
    val masukQris: Long = 0L,
    val keluarQris: Long = 0L,
    val masukTransfer: Long = 0L,
    val keluarTransfer: Long = 0L,
    val masukPlatform: Long = 0L,
    val keluarPlatform: Long = 0L,
    val totalMasuk: Long = 0L,
    val totalKeluar: Long = 0L,
    val laba: Long = 0L,
    val txCount: Long = 0L
) {
    val isZero: Boolean
        get() = masukTunai == 0L && keluarTunai == 0L &&
            masukQris == 0L && keluarQris == 0L &&
            masukTransfer == 0L && keluarTransfer == 0L &&
            masukPlatform == 0L && keluarPlatform == 0L &&
            totalMasuk == 0L && totalKeluar == 0L &&
            laba == 0L && txCount == 0L

    fun toDailyFirestoreUpdates(cabangId: String, dateKey: String, nowMillis: Long): Map<String, Any> {
        val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        return mapOf(
            "warungId" to WARUNG_ID,
            "cabangId" to safeCabang,
            "dateKey" to dateKey,
            "monthKey" to DailySummaryRecord.monthKeyOf(dateKey),
            "masukTunai" to FieldValue.increment(masukTunai),
            "keluarTunai" to FieldValue.increment(keluarTunai),
            "masukQris" to FieldValue.increment(masukQris),
            "keluarQris" to FieldValue.increment(keluarQris),
            "masukTransfer" to FieldValue.increment(masukTransfer),
            "keluarTransfer" to FieldValue.increment(keluarTransfer),
            "masukPlatform" to FieldValue.increment(masukPlatform),
            "keluarPlatform" to FieldValue.increment(keluarPlatform),
            "totalMasuk" to FieldValue.increment(totalMasuk),
            "totalKeluar" to FieldValue.increment(totalKeluar),
            "laba" to FieldValue.increment(laba),
            "txCount" to FieldValue.increment(txCount),
            "updatedAtMillis" to nowMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toMonthlyFirestoreUpdates(cabangId: String, monthKey: String, nowMillis: Long): Map<String, Any> {
        val safeCabang = cabangId.ifBlank { DEFAULT_CABANG_ID }
        return mapOf(
            "warungId" to WARUNG_ID,
            "cabangId" to safeCabang,
            "monthKey" to monthKey,
            "masukTunai" to FieldValue.increment(masukTunai),
            "keluarTunai" to FieldValue.increment(keluarTunai),
            "masukQris" to FieldValue.increment(masukQris),
            "keluarQris" to FieldValue.increment(keluarQris),
            "masukTransfer" to FieldValue.increment(masukTransfer),
            "keluarTransfer" to FieldValue.increment(keluarTransfer),
            "masukPlatform" to FieldValue.increment(masukPlatform),
            "keluarPlatform" to FieldValue.increment(keluarPlatform),
            "totalMasuk" to FieldValue.increment(totalMasuk),
            "totalKeluar" to FieldValue.increment(totalKeluar),
            "laba" to FieldValue.increment(laba),
            "txCount" to FieldValue.increment(txCount),
            "updatedAtMillis" to nowMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun applyTo(record: DailySummaryRecord): DailySummaryRecord = record.copy(
        masukTunai = record.masukTunai + masukTunai,
        keluarTunai = record.keluarTunai + keluarTunai,
        masukQris = record.masukQris + masukQris,
        keluarQris = record.keluarQris + keluarQris,
        masukTransfer = record.masukTransfer + masukTransfer,
        keluarTransfer = record.keluarTransfer + keluarTransfer,
        masukPlatform = record.masukPlatform + masukPlatform,
        keluarPlatform = record.keluarPlatform + keluarPlatform,
        totalMasuk = record.totalMasuk + totalMasuk,
        totalKeluar = record.totalKeluar + totalKeluar,
        laba = record.laba + laba,
        txCount = (record.txCount + txCount).coerceAtLeast(0L)
    )
}

/**
 * Menghitung delta inkremental untuk `ringkasan_harian` dan `ringkasan_bulanan`.
 * Aturan konsisten dengan [DailyWalletAnalytics] dan Laba Hari Ini:
 * - Hanya transaksi aktif (`!softDeleted`) yang dihitung.
 * - `PINDAH_DANA` dan `UANG_LACI` TIDAK masuk total pemasukan/pengeluaran/laba.
 * - `totalMasuk`/`totalKeluar`/`laba` mengikuti seluruh transaksi operasional non-pindah-dana
 *   (dan konsisten dengan rumus Laba Hari Ini).
 */
object SummaryDeltaCalculator {

    fun deltaFor(
        entryKind: EntryKind,
        type: TransactionType,
        paymentMethod: PaymentMethod,
        amount: Long,
        sign: Long = 1L
    ): SummaryDelta {
        if (amount <= 0L || sign == 0L) return SummaryDelta()
        if (entryKind == EntryKind.PINDAH_DANA) return SummaryDelta()
        if (paymentMethod == PaymentMethod.UANG_LACI) return SummaryDelta()

        val signed = amount * sign
        val isIncome = type == TransactionType.PEMASUKAN
        val countDelta = sign

        return when (paymentMethod) {
            PaymentMethod.TUNAI -> SummaryDelta(
                masukTunai = if (isIncome) signed else 0L,
                keluarTunai = if (!isIncome) signed else 0L,
                totalMasuk = if (isIncome) signed else 0L,
                totalKeluar = if (!isIncome) signed else 0L,
                laba = if (isIncome) signed else -signed,
                txCount = countDelta
            )
            PaymentMethod.QRIS -> SummaryDelta(
                masukQris = if (isIncome) signed else 0L,
                keluarQris = if (!isIncome) signed else 0L,
                totalMasuk = if (isIncome) signed else 0L,
                totalKeluar = if (!isIncome) signed else 0L,
                laba = if (isIncome) signed else -signed,
                txCount = countDelta
            )
            PaymentMethod.TRANSFER -> SummaryDelta(
                masukTransfer = if (isIncome) signed else 0L,
                keluarTransfer = if (!isIncome) signed else 0L,
                totalMasuk = if (isIncome) signed else 0L,
                totalKeluar = if (!isIncome) signed else 0L,
                laba = if (isIncome) signed else -signed,
                txCount = countDelta
            )
            PaymentMethod.SALDO_PLATFORM -> SummaryDelta(
                masukPlatform = if (isIncome) signed else 0L,
                keluarPlatform = if (!isIncome) signed else 0L,
                totalMasuk = if (isIncome) signed else 0L,
                totalKeluar = if (!isIncome) signed else 0L,
                laba = if (isIncome) signed else -signed,
                txCount = countDelta
            )
            PaymentMethod.UANG_LACI -> SummaryDelta()
        }
    }

    fun deltaForTransaction(tx: WarungTransaction, sign: Long = 1L): SummaryDelta {
        if (tx.softDeleted) return SummaryDelta()
        return deltaFor(
            entryKind = tx.entryKindEnum,
            type = tx.transactionType,
            paymentMethod = tx.paymentMethodEnum,
            amount = tx.amount,
            sign = sign
        )
    }

    fun aggregateDay(
        cabangId: String,
        dateKey: String,
        transactions: List<WarungTransaction>
    ): DailySummaryRecord {
        var acc = DailySummaryRecord(
            id = DailySummaryRecord.docId(cabangId, dateKey),
            cabangId = cabangId.ifBlank { DEFAULT_CABANG_ID },
            dateKey = dateKey,
            monthKey = DailySummaryRecord.monthKeyOf(dateKey)
        )
        for (tx in transactions) {
            if (tx.softDeleted || tx.dateKey != dateKey) continue
            val delta = deltaForTransaction(tx, sign = 1L)
            if (!delta.isZero) acc = delta.applyTo(acc)
        }
        return acc
    }

    fun mergeDailySummaries(summaries: List<DailySummaryRecord>, dateKey: String): DailySummaryRecord {
        var acc = DailySummaryRecord(
            id = DailySummaryRecord.docId(ALL_CABANG_ID, dateKey),
            cabangId = ALL_CABANG_ID,
            dateKey = dateKey,
            monthKey = DailySummaryRecord.monthKeyOf(dateKey)
        )
        for (s in summaries) {
            if (s.dateKey != dateKey) continue
            acc = acc.copy(
                masukTunai = acc.masukTunai + s.masukTunai,
                keluarTunai = acc.keluarTunai + s.keluarTunai,
                masukQris = acc.masukQris + s.masukQris,
                keluarQris = acc.keluarQris + s.keluarQris,
                masukTransfer = acc.masukTransfer + s.masukTransfer,
                keluarTransfer = acc.keluarTransfer + s.keluarTransfer,
                masukPlatform = acc.masukPlatform + s.masukPlatform,
                keluarPlatform = acc.keluarPlatform + s.keluarPlatform,
                totalMasuk = acc.totalMasuk + s.totalMasuk,
                totalKeluar = acc.totalKeluar + s.totalKeluar,
                laba = acc.laba + s.laba,
                txCount = acc.txCount + s.txCount
            )
        }
        return acc
    }
}

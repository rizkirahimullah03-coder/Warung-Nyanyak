package com.example

import com.example.model.DEFAULT_CABANG_ID
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.SummaryDeltaCalculator
import com.example.model.TransactionParsing
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.util.Formatters
import com.example.viewmodel.DailyWalletAnalytics
import com.example.viewmodel.WarungViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LabaHariIniTest {

    private val todayKey = "2026-12-25"

    private fun tx(
        id: String,
        type: String = TransactionType.PEMASUKAN.value,
        entryKind: String = EntryKind.OPERASIONAL.value,
        amount: Long,
        method: String = PaymentMethod.TUNAI.label,
        category: String = "Makanan",
        dateKey: String = todayKey,
        cabangId: String = DEFAULT_CABANG_ID,
        deletedAtMillis: Long = 0L,
        createdByRole: String = UserRole.CEO.value
    ) = WarungTransaction(
        id = id,
        cabangId = cabangId,
        type = type,
        entryKind = entryKind,
        amount = amount,
        paymentMethod = method,
        category = category,
        dateKey = dateKey,
        deletedAtMillis = deletedAtMillis,
        createdByRole = createdByRole
    )

    @Test
    fun pemasukanDanPengeluaranTunai_menghasilkanLabaDanKonsisten() {
        val list = listOf(
            tx("1", type = TransactionType.PEMASUKAN.value, amount = 1_000_000L),
            tx("2", type = TransactionType.PENGELUARAN.value, amount = 300_000L, category = "Bahan Baku")
        )

        val summary = WarungViewModel.calculateDashboardSummary(list, todayKey)
        val dailySnap = DailyWalletAnalytics.calculateSnapshotForDate(todayKey, list)
        val agg = SummaryDeltaCalculator.aggregateDay(DEFAULT_CABANG_ID, todayKey, list)

        assertEquals(1_000_000L, summary.pemasukanHariIni)
        assertEquals(300_000L, summary.pengeluaranHariIni)
        assertEquals(700_000L, summary.labaHariIni)
        assertEquals(summary.pemasukanHariIni, dailySnap.totalUangMasuk)
        assertEquals(summary.labaHariIni, agg.laba)
        assertEquals(summary.pemasukanHariIni, agg.totalMasuk)
        assertEquals(summary.pengeluaranHariIni, agg.totalKeluar)
    }

    @Test
    fun labaNegatif_formatMinusRupiah() {
        val list = listOf(
            tx("1", type = TransactionType.PEMASUKAN.value, amount = 150_000L),
            tx("2", type = TransactionType.PENGELUARAN.value, amount = 350_000L, category = "Gas")
        )
        val summary = WarungViewModel.calculateDashboardSummary(list, todayKey)
        assertEquals(-200_000L, summary.labaHariIni)
        assertEquals("-Rp 200.000", Formatters.formatRupiah(summary.labaHariIni))
    }

    @Test
    fun kasirMakolPesananBonDanNonOperasional_rumusTepat() {
        val list = listOf(
            // Penjualan Kasir 2 item
            tx("k1", amount = 25_000L, method = PaymentMethod.TUNAI.label, category = "Makanan"),
            tx("k2", amount = 15_000L, method = PaymentMethod.QRIS.label, category = "Minuman"),
            // Makol net
            tx("m1", amount = 80_000L, method = PaymentMethod.SALDO_PLATFORM.label, category = "Makol"),
            // Pesanan Terjadwal DP & Bon Lunas
            tx("p1", amount = 200_000L, method = PaymentMethod.TRANSFER.label, category = "Pesanan"),
            // Biaya pencairan platform (pengeluaran)
            tx("f1", type = TransactionType.PENGELUARAN.value, amount = 5_000L, method = PaymentMethod.SALDO_PLATFORM.label, category = "Lainnya"),
            // Yang TIDAK boleh masuk Laba:
            tx("pd1", type = TransactionType.PEMASUKAN.value, entryKind = EntryKind.PINDAH_DANA.value, amount = 500_000L),
            tx("ul1", type = TransactionType.PEMASUKAN.value, method = PaymentMethod.UANG_LACI.label, amount = 100_000L),
            tx("pr1", type = TransactionType.PEMASUKAN.value, entryKind = EntryKind.PRIBADI.value, amount = 999_000L),
            tx("tc1", type = TransactionType.PENGELUARAN.value, entryKind = EntryKind.TRANSFER_CABANG.value, amount = 400_000L),
            tx("kb1", type = TransactionType.PENGELUARAN.value, entryKind = EntryKind.KASBON_MUTASI.value, amount = 250_000L),
            tx("del1", type = TransactionType.PEMASUKAN.value, amount = 777_000L, deletedAtMillis = 123456L)
        )

        val summary = WarungViewModel.calculateDashboardSummary(list, todayKey)
        val dailySnap = DailyWalletAnalytics.calculateSnapshotForDate(todayKey, list)
        val agg = SummaryDeltaCalculator.aggregateDay(DEFAULT_CABANG_ID, todayKey, list)

        val expectedMasuk = 25_000L + 15_000L + 80_000L + 200_000L
        val expectedKeluar = 5_000L
        val expectedLaba = expectedMasuk - expectedKeluar

        assertEquals(expectedMasuk, summary.pemasukanHariIni)
        assertEquals(expectedKeluar, summary.pengeluaranHariIni)
        assertEquals(expectedLaba, summary.labaHariIni)
        assertEquals(5, summary.transaksiHariIniCount)

        // Konsistensi penuh dengan Uang Masuk dan ringkasan_harian
        assertEquals(expectedMasuk, dailySnap.totalUangMasuk)
        assertEquals(expectedMasuk, agg.totalMasuk)
        assertEquals(expectedKeluar, agg.totalKeluar)
        assertEquals(expectedLaba, agg.laba)
        assertEquals(5L, agg.txCount)
    }

    @Test
    fun editTransaksiDanPindahDana_deltaSinkronDenganAgregasiUlang() {
        val original = tx("t1", type = TransactionType.PEMASUKAN.value, amount = 100_000L)
        val edited = original.copy(amount = 180_000L)
        val pindahDana = tx("pd", entryKind = EntryKind.PINDAH_DANA.value, amount = 50_000L)

        var agg = SummaryDeltaCalculator.aggregateDay(DEFAULT_CABANG_ID, todayKey, listOf(original))
        assertEquals(100_000L, agg.laba)

        // Simulasi pindah dana: tidak mengubah laba
        val pdDelta = SummaryDeltaCalculator.deltaForTransaction(pindahDana, sign = 1L)
        assertTrue(pdDelta.isZero)
        agg = pdDelta.applyTo(agg)
        assertEquals(100_000L, agg.laba)

        // Simulasi edit transaksi: kurangi nilai lama, tambah nilai baru
        agg = SummaryDeltaCalculator.deltaForTransaction(original, sign = -1L).applyTo(agg)
        agg = SummaryDeltaCalculator.deltaForTransaction(edited, sign = 1L).applyTo(agg)

        val recomputed = SummaryDeltaCalculator.aggregateDay(DEFAULT_CABANG_ID, todayKey, listOf(edited, pindahDana))
        assertEquals(180_000L, agg.laba)
        assertEquals(recomputed.laba, agg.laba)
        assertEquals(recomputed.txCount, agg.txCount)
    }

    @Test
    fun parsingJenisCaseInsensitive_danNominalTeks_danCabangKosong() {
        assertEquals(TransactionType.PENGELUARAN, TransactionType.fromRaw("Pengeluaran"))
        assertEquals(TransactionType.PENGELUARAN, TransactionType.fromRaw("  pengeluaran  "))
        assertEquals(TransactionType.PEMASUKAN, TransactionType.fromRaw("Pemasukan"))
        assertEquals(EntryKind.PINDAH_DANA, EntryKind.fromRaw("pindah dana"))
        assertEquals(PaymentMethod.SALDO_PLATFORM, PaymentMethod.fromRaw("saldo platform"))

        assertEquals(1_000_000L, TransactionParsing.parseAmountLong("1.000.000"))
        assertEquals(300_000L, TransactionParsing.parseAmountLong("Rp 300 000"))
        assertEquals(0L, TransactionParsing.parseAmountLong("   "))
        assertEquals(0L, TransactionParsing.parseAmountLong(null))
        assertEquals(250_000L, TransactionParsing.parseAmountLong(250_000.0))
        assertEquals(DEFAULT_CABANG_ID, TransactionParsing.normalizeCabangId(""))
        assertEquals(DEFAULT_CABANG_ID, TransactionParsing.normalizeCabangId(null))

        val mixedCaseTx = listOf(
            tx("1", type = "Pemasukan", amount = 500_000L, cabangId = ""),
            tx("2", type = "pengeluaran ", amount = 200_000L, cabangId = "")
        )
        val summary = WarungViewModel.calculateDashboardSummary(mixedCaseTx, todayKey)
        assertEquals(300_000L, summary.labaHariIni)
        val agg = SummaryDeltaCalculator.aggregateDay(DEFAULT_CABANG_ID, todayKey, mixedCaseTx)
        assertEquals(300_000L, agg.laba)
    }

    @Test
    fun tanggalAsiaJakarta_bukanUtc() {
        // 2026-12-24 18:30:00 UTC = 2026-12-25 01:30:00 WIB (Asia/Jakarta)
        val calUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 24, 18, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals("2026-12-25", Formatters.dateKeyFromMillis(calUtc.timeInMillis))
        assertEquals("2026-12-25", TransactionParsing.normalizeDateKey("", calUtc.timeInMillis))
    }

    @Test
    fun stafHanyaLihatCabangDanHariIni_tetapMenampilkanLaba() {
        val list = listOf(
            tx("s1", amount = 250_000L, cabangId = DEFAULT_CABANG_ID, createdByRole = UserRole.STAF.value),
            tx("s2", type = TransactionType.PENGELUARAN.value, amount = 50_000L, cabangId = DEFAULT_CABANG_ID, createdByRole = UserRole.STAF.value),
            tx("otherBranch", amount = 900_000L, cabangId = "cabang_2"),
            tx("yesterday", amount = 400_000L, dateKey = "2026-12-24", cabangId = DEFAULT_CABANG_ID)
        )
        val aggBranch1 = SummaryDeltaCalculator.aggregateDay(DEFAULT_CABANG_ID, todayKey, list)
        assertEquals(200_000L, aggBranch1.laba)
        assertEquals(2L, aggBranch1.txCount)
    }
}

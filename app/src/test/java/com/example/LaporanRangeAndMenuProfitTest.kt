package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.EntryKind
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.util.ReportExporter
import com.example.viewmodel.DateRangePreset
import com.example.viewmodel.MenuProfitAnalytics
import com.example.viewmodel.MenuProfitSort
import com.example.viewmodel.ReportDateRangeHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LaporanRangeAndMenuProfitTest {

    @Test
    fun dateRangeValidation_rejectsInvertedAndOver366Days_accepts366Days() {
        val inverted = ReportDateRangeHelper.validate("2026-12-31", "2026-12-01")
        assertFalse(inverted.isValid)
        assertNotNull(inverted.errorMessage)

        val tooLong = ReportDateRangeHelper.validate("2025-01-01", "2026-01-02") // 367 hari
        assertFalse(tooLong.isValid)
        assertTrue(tooLong.errorMessage!!.contains("366"))

        val exactMax = ReportDateRangeHelper.validate("2026-01-01", "2027-01-01") // 366 hari inklusif
        assertTrue(exactMax.isValid)
        assertEquals(366, exactMax.dayCountInclusive)

        val dec = ReportDateRangeHelper.validate("2026-12-01", "2026-12-31")
        assertTrue(dec.isValid)
        assertEquals(31, dec.dayCountInclusive)
    }

    @Test
    fun rangeSummaryAndComparison_dec1ToDec31_excludesNonOperationalAndMatchesTotals() {
        val txList = listOf(
            // Desember (dalam rentang)
            WarungTransaction(
                id = "1",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 100_000L,
                dateKey = "2026-12-01"
            ),
            WarungTransaction(
                id = "2",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 124_000L,
                dateKey = "2026-12-31"
            ),
            WarungTransaction(
                id = "3",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PENGELUARAN.value,
                amount = 80_000L,
                dateKey = "2026-12-15"
            ),
            // Harus diabaikan: Pindah Dana, Pribadi, SoftDeleted, di luar rentang
            WarungTransaction(
                id = "4",
                entryKind = EntryKind.PINDAH_DANA.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 500_000L,
                dateKey = "2026-12-10"
            ),
            WarungTransaction(
                id = "5",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 999_000L,
                dateKey = "2026-12-10",
                deletedAtMillis = 123456L
            ),
            // Periode sebelumnya (31 Okt - 30 Nov = 31 hari)
            WarungTransaction(
                id = "6",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 200_000L,
                dateKey = "2026-11-10"
            ),
            WarungTransaction(
                id = "7",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PENGELUARAN.value,
                amount = 100_000L,
                dateKey = "2026-11-20"
            )
        )

        val comparison = ReportDateRangeHelper.buildComparison(txList, "2026-12-01", "2026-12-31")
        assertEquals("2026-10-31", comparison.previousStartDateKey)
        assertEquals("2026-11-30", comparison.previousEndDateKey)
        assertEquals(224_000L, comparison.pemasukan.current)
        assertEquals(80_000L, comparison.pengeluaran.current)
        assertEquals(144_000L, comparison.laba.current)
        assertEquals(12f, comparison.pemasukan.deltaPercent!!, 0.01f)
        assertTrue(comparison.pemasukan.badgeLabel().contains("12%"))

        val rangeTitle = ReportDateRangeHelper.formatRangeTitle("2026-12-01", "2026-12-31")
        assertEquals("1 Des 2026 - 31 Des 2026", rangeTitle)
    }

    @Test
    fun adaptiveChartBucketing_shortDaily_mediumWeekly_longMonthly() {
        val sample = listOf(
            WarungTransaction(
                id = "a",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 50_000L,
                dateKey = "2026-12-05"
            )
        )
        val daily = ReportDateRangeHelper.buildRangeChartPoints(sample, "2026-12-01", "2026-12-07")
        assertEquals(7, daily.second.size)

        val weekly = ReportDateRangeHelper.buildRangeChartPoints(sample, "2026-12-01", "2026-12-31")
        assertEquals(5, weekly.second.size)

        val monthly = ReportDateRangeHelper.buildRangeChartPoints(sample, "2026-01-01", "2026-12-31")
        assertEquals(12, monthly.second.size)
    }

    @Test
    fun menuProfit_usesImmutableCostSnapshot_evenAfterCostChanges() {
        val items = listOf(
            OrderItemLine(
                menuId = "m1",
                menuName = "Ayam Geprek",
                category = "Makanan",
                qty = 3,
                unitSellPrice = 20_000L,
                unitCostSnapshot = 12_000L // Snapshot saat transaksi terjadi
            )
        )
        val order = SalesOrder(
            id = "o1",
            status = OrderStatus.PAID.value,
            orderType = OrderType.MAKAN_DI_TEMPAT.value,
            dateKey = "2026-12-10",
            subtotal = 60_000L,
            discountAmount = 0L,
            finalTotal = 60_000L,
            itemsJson = SalesOrder.encodeOrderItems(items)
        )
        // Harga modal menu diubah kemudian jadi Rp 18.000
        val reportAfterCostChange = MenuProfitAnalytics.buildMenuProfitReport(
            orders = listOf(order),
            currentMenuCosts = mapOf("m1" to 18_000L),
            startDateKey = "2026-12-01",
            endDateKey = "2026-12-31",
            deductMakolFee = false
        )

        val row = reportAfterCostChange.rows.single()
        assertEquals(3, row.qtySold)
        assertEquals(60_000L, row.netSales)
        assertEquals(36_000L, row.totalCost) // Tetap 3 x 12.000
        assertEquals(24_000L, row.grossProfit) // Tetap 3 x (20.000 - 12.000)
        assertEquals(40f, row.marginPercent!!, 0.1f)
        assertTrue(row.isTopThreeProfit)
        assertFalse(row.hasMissingCost)
    }

    @Test
    fun menuProfit_proratesDiscountAndMakolFee_flagsMissingCostAndLoss_excludesCancelled() {
        val orderMakol = SalesOrder(
            id = "o_makol",
            status = OrderStatus.PAID.value,
            orderType = OrderType.MAKOL.value,
            platformFee = 10_000L,
            dateKey = "2026-12-15",
            subtotal = 100_000L,
            discountAmount = 20_000L,
            finalTotal = 80_000L,
            itemsJson = SalesOrder.encodeOrderItems(
                listOf(
                    OrderItemLine(
                        menuId = "m_good",
                        menuName = "Nasi Ayam",
                        qty = 2,
                        unitSellPrice = 30_000L, // 60k (60%)
                        unitCostSnapshot = 15_000L // cost 30k
                    ),
                    OrderItemLine(
                        menuId = "m_missing",
                        menuName = "Es Campur Baru",
                        qty = 2,
                        unitSellPrice = 20_000L, // 40k (40%)
                        unitCostSnapshot = null // Modal belum diisi!
                    )
                )
            )
        )
        val cancelledOrder = SalesOrder(
            id = "o_cancel",
            status = OrderStatus.CANCELLED.value,
            dateKey = "2026-12-16",
            subtotal = 50_000L,
            finalTotal = 50_000L,
            itemsJson = SalesOrder.encodeOrderItems(
                listOf(OrderItemLine(menuId = "m_good", menuName = "Nasi Ayam", qty = 5, unitSellPrice = 10_000L))
            )
        )

        val withoutMakolFee = MenuProfitAnalytics.buildMenuProfitReport(
            orders = listOf(orderMakol, cancelledOrder),
            currentMenuCosts = emptyMap(),
            startDateKey = "2026-12-01",
            endDateKey = "2026-12-31",
            deductMakolFee = false,
            sort = MenuProfitSort.LABA_TERBESAR
        )
        val goodNoFee = withoutMakolFee.rows.first { it.menuId == "m_good" }
        assertEquals(2, goodNoFee.qtySold) // Cancelled tidak dihitung
        assertEquals(12_000L, goodNoFee.proratedDiscount) // 60% dari 20k
        assertEquals(48_000L, goodNoFee.netSales)
        assertEquals(18_000L, goodNoFee.grossProfit) // 48k - 30k

        val missingRow = withoutMakolFee.rows.first { it.menuId == "m_missing" }
        assertTrue(missingRow.hasMissingCost)
        assertTrue(missingRow.isFullyMissingCost)
        assertEquals(0L, missingRow.grossProfit) // Tidak dihitung sebagai laba penuh!
        assertNull(missingRow.marginPercent)

        val withMakolFee = MenuProfitAnalytics.buildMenuProfitReport(
            orders = listOf(orderMakol),
            currentMenuCosts = emptyMap(),
            startDateKey = "2026-12-01",
            endDateKey = "2026-12-31",
            deductMakolFee = true
        )
        val goodWithFee = withMakolFee.rows.first { it.menuId == "m_good" }
        assertEquals(6_000L, goodWithFee.proratedMakolFee) // 60% dari 10k
        assertEquals(42_000L, goodWithFee.netSales)
        assertEquals(12_000L, goodWithFee.grossProfit) // 42k - 30k
        assertEquals(10_000L, withMakolFee.totalMakolFeeApplied)
    }

    @Test
    fun exportWithCustomRange_includesRangeSubtitleInHeaderAndWorkbook() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rangeSubtitle = ReportDateRangeHelper.formatRangeTitle("2026-12-01", "2026-12-31")
        assertEquals("1 Des 2026 - 31 Des 2026", rangeSubtitle)

        val pdfHeader = ReportExporter.buildHeaderSubtitle(
            branchLabel = "Cabang Pusat",
            periodTitle = "Rentang Tanggal",
            periodSubtitle = rangeSubtitle
        )
        assertTrue(pdfHeader.contains("Cabang Pusat"))
        assertTrue(pdfHeader.contains("Rentang Tanggal"))
        assertTrue(pdfHeader.contains("1 Des 2026 - 31 Des 2026"))

        val sampleTx = listOf(
            WarungTransaction(
                id = "tx1",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                category = "Kasir",
                paymentMethod = "Tunai",
                amount = 75_000L,
                dateKey = "2026-12-12"
            )
        )
        val xlsxFile = ReportExporter.exportToExcelXlsx(
            context = context,
            periodTitle = "Rentang Tanggal",
            periodSubtitle = rangeSubtitle,
            transactions = sampleTx,
            branchLabel = "Cabang Pusat"
        )
        assertTrue(xlsxFile.exists())
        assertTrue(xlsxFile.length() > 100L)
        val xmlCombined = ZipFile(xlsxFile).use { zip ->
            zip.entries().asSequence()
                .filter { it.name.endsWith(".xml") }
                .joinToString("\n") { entry ->
                    zip.getInputStream(entry).bufferedReader().use { it.readText() }
                }
        }
        assertTrue(
            "XLSX export must include the selected date range subtitle",
            xmlCombined.contains("1 Des 2026 - 31 Des 2026")
        )
    }

    @Test
    fun presets_returnAccurateJakartaRanges() {
        val today = "2026-12-31"
        assertEquals("2026-12-31" to "2026-12-31", ReportDateRangeHelper.presetRange(DateRangePreset.HARI_INI, today))
        assertEquals("2026-12-30" to "2026-12-30", ReportDateRangeHelper.presetRange(DateRangePreset.KEMARIN, today))
        assertEquals("2026-12-25" to "2026-12-31", ReportDateRangeHelper.presetRange(DateRangePreset.TUJUH_HARI, today))
        assertEquals("2026-12-02" to "2026-12-31", ReportDateRangeHelper.presetRange(DateRangePreset.TIGA_PULUH_HARI, today))
        assertEquals("2026-12-01" to "2026-12-31", ReportDateRangeHelper.presetRange(DateRangePreset.BULAN_INI, today))
        assertEquals("2026-11-01" to "2026-11-30", ReportDateRangeHelper.presetRange(DateRangePreset.BULAN_LALU, today))
        assertEquals("2026-01-01" to "2026-12-31", ReportDateRangeHelper.presetRange(DateRangePreset.TAHUN_INI, today))
    }
}

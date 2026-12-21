package com.example

import com.example.model.Cabang
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.EntryKind
import com.example.model.InterBranchTransfer
import com.example.model.MenuCabangOverride
import com.example.model.MenuItem
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.SECOND_CABANG_ID
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.TransferItemKind
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.model.WarungUser
import com.example.viewmodel.BranchAnalytics
import com.example.viewmodel.ReportPeriod
import com.example.viewmodel.WarungViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MultiCabangTest {

    private val cabang1 = Cabang(id = DEFAULT_CABANG_ID, nama = "Cabang 1", aktif = true)
    private val cabang2 = Cabang(id = SECOND_CABANG_ID, nama = "Cabang 2", aktif = true)

    @Test
    fun branchWalletBalances_areStrictlyIsolated() {
        val txList = listOf(
            WarungTransaction(
                id = "tx1",
                cabangId = DEFAULT_CABANG_ID,
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 150_000L,
                paymentMethod = PaymentMethod.TUNAI.label,
                dateKey = "2026-12-21"
            ),
            WarungTransaction(
                id = "tx2",
                cabangId = DEFAULT_CABANG_ID,
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 80_000L,
                paymentMethod = PaymentMethod.QRIS.label,
                dateKey = "2026-12-21"
            ),
            WarungTransaction(
                id = "tx3",
                cabangId = SECOND_CABANG_ID,
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 60_000L,
                paymentMethod = PaymentMethod.TUNAI.label,
                dateKey = "2026-12-21"
            ),
            WarungTransaction(
                id = "tx4",
                cabangId = SECOND_CABANG_ID,
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PENGELUARAN.value,
                amount = 20_000L,
                paymentMethod = PaymentMethod.TUNAI.label,
                dateKey = "2026-12-21"
            )
        )

        val w1 = WarungViewModel.calculateWalletBalances(txList.filter { it.effectiveCabangId == DEFAULT_CABANG_ID })
        val w2 = WarungViewModel.calculateWalletBalances(txList.filter { it.effectiveCabangId == SECOND_CABANG_ID })

        assertEquals(150_000L, w1.tunai)
        assertEquals(80_000L, w1.qris)
        assertEquals(230_000L, w1.total)

        assertEquals(40_000L, w2.tunai)
        assertEquals(0L, w2.qris)
        assertEquals(40_000L, w2.total)
    }

    @Test
    fun transferAntarCabang_updatesWalletsWithoutAffectingProfitLoss() {
        val txList = listOf(
            // Saldo awal Cabang 1: Rp 200.000 Tunai
            WarungTransaction(
                id = "c1_income",
                cabangId = DEFAULT_CABANG_ID,
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 200_000L,
                paymentMethod = PaymentMethod.TUNAI.label,
                dateKey = "2026-12-21"
            ),
            // Saldo awal Cabang 2: Rp 50.000 Tunai
            WarungTransaction(
                id = "c2_income",
                cabangId = SECOND_CABANG_ID,
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 50_000L,
                paymentMethod = PaymentMethod.TUNAI.label,
                dateKey = "2026-12-21"
            ),
            // Transfer antar cabang keluar dari Cabang 1 Rp 75.000
            WarungTransaction(
                id = "tf_out",
                cabangId = DEFAULT_CABANG_ID,
                entryKind = EntryKind.TRANSFER_CABANG.value,
                type = TransactionType.PENGELUARAN.value,
                amount = 75_000L,
                paymentMethod = PaymentMethod.TUNAI.label,
                dateKey = "2026-12-21"
            ),
            // Transfer antar cabang masuk ke Cabang 2 Rp 75.000
            WarungTransaction(
                id = "tf_in",
                cabangId = SECOND_CABANG_ID,
                entryKind = EntryKind.TRANSFER_CABANG.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 75_000L,
                paymentMethod = PaymentMethod.TUNAI.label,
                dateKey = "2026-12-21"
            )
        )

        val unsettledTransfer = InterBranchTransfer(
            id = "ibt_1",
            fromCabangId = DEFAULT_CABANG_ID,
            fromCabangName = "Cabang 1",
            toCabangId = SECOND_CABANG_ID,
            toCabangName = "Cabang 2",
            fromWallet = PaymentMethod.TUNAI.label,
            toWallet = PaymentMethod.TUNAI.label,
            itemKind = TransferItemKind.UANG.value,
            amount = 75_000L,
            reason = "Pinjam modal kembalian",
            settled = false,
            dateKey = "2026-12-21"
        )

        val summary = BranchAnalytics.buildMultiBranchSummary(
            cabangList = listOf(cabang1, cabang2),
            allTransactions = txList,
            allSalesOrders = emptyList(),
            interBranchTransfers = listOf(unsettledTransfer),
            period = ReportPeriod.HARIAN,
            selectedDateKey = "2026-12-21",
            selectedMonthYear = 2026 to 12,
            selectedYear = 2026
        )

        // Pemasukan/pengeluaran/laba tidak boleh terpengaruh transfer antar cabang
        assertEquals(250_000L, summary.combinedPemasukan)
        assertEquals(0L, summary.combinedPengeluaran)
        assertEquals(250_000L, summary.combinedLaba)

        val c1 = summary.comparisons.first { it.cabangId == DEFAULT_CABANG_ID }
        val c2 = summary.comparisons.first { it.cabangId == SECOND_CABANG_ID }
        assertEquals(200_000L, c1.pemasukan)
        assertEquals(0L, c1.pengeluaran)
        assertEquals(125_000L, c1.wallets.tunai) // 200k - 75k

        assertEquals(50_000L, c2.pemasukan)
        assertEquals(0L, c2.pengeluaran)
        assertEquals(125_000L, c2.wallets.tunai) // 50k + 75k

        // Pinjaman belum lunas terhitung
        assertEquals(1, summary.unsettledTransfers.size)
        assertEquals(75_000L, summary.unsettledTransferTotal)
    }

    @Test
    fun menuItem_withBranchOverride_overridesPriceStockAndAvailability() {
        val baseMenu = MenuItem(
            id = "m_geprek",
            name = "Ayam Geprek",
            category = "Makanan",
            sellPrice = 15_000L,
            available = true,
            trackStock = false,
            stockQty = 0,
            lowStockThreshold = 5
        )
        val override = MenuCabangOverride(
            id = "m_geprek__$SECOND_CABANG_ID",
            menuId = "m_geprek",
            cabangId = SECOND_CABANG_ID,
            enabled = true,
            sellPriceOverride = 18_000L,
            available = false,
            trackStock = true,
            stockQty = 7,
            lowStockThreshold = 3
        )

        val overridden = baseMenu.withBranchOverride(override)
        assertEquals(18_000L, overridden.sellPrice)
        assertFalse(overridden.available)
        assertTrue(overridden.trackStock)
        assertEquals(7, overridden.stockQty)
        assertEquals(3, overridden.lowStockThreshold)

        // Harga 0 pada override berarti pakai harga umum
        val fallbackOverride = override.copy(sellPriceOverride = 0L, available = true)
        val fallbackMenu = baseMenu.withBranchOverride(fallbackOverride)
        assertEquals(15_000L, fallbackMenu.sellPrice)
        assertTrue(fallbackMenu.available)
    }

    @Test
    fun branchAccessHelpers_enforceRoleAndBranchAssignment() {
        val ceo = WarungUser(email = "ceo@warung.id", role = UserRole.CEO.value, cabangIds = emptyList())
        val ownerSingle = WarungUser(email = "o1@warung.id", role = UserRole.OWNER.value, cabangIds = listOf(DEFAULT_CABANG_ID))
        val ownerDual = WarungUser(email = "o2@warung.id", role = UserRole.OWNER.value, cabangIds = listOf(DEFAULT_CABANG_ID, SECOND_CABANG_ID))
        val stafC2 = WarungUser(email = "s2@warung.id", role = UserRole.STAF.value, cabangIds = listOf(SECOND_CABANG_ID))

        assertTrue(ceo.canAccessCabang(DEFAULT_CABANG_ID))
        assertTrue(ceo.canAccessCabang(SECOND_CABANG_ID))

        assertTrue(ownerSingle.canAccessCabang(DEFAULT_CABANG_ID))
        assertFalse(ownerSingle.canAccessCabang(SECOND_CABANG_ID))

        assertTrue(ownerDual.canAccessCabang(DEFAULT_CABANG_ID))
        assertTrue(ownerDual.canAccessCabang(SECOND_CABANG_ID))

        assertFalse(stafC2.canAccessCabang(DEFAULT_CABANG_ID))
        assertTrue(stafC2.canAccessCabang(SECOND_CABANG_ID))
    }

    @Test
    fun multiBranchSummary_computesTopMenuAndMakolPerBranch() {
        val orderC1 = SalesOrder(
            id = "o1",
            cabangId = DEFAULT_CABANG_ID,
            status = OrderStatus.PAID.value,
            dateKey = "2026-12-21",
            itemsJson = SalesOrder.encodeOrderItems(
                listOf(OrderItemLine(menuId = "m1", menuName = "Ayam Geprek", qty = 5, unitSellPrice = 15_000L))
            )
        )
        val orderC2 = SalesOrder(
            id = "o2",
            cabangId = SECOND_CABANG_ID,
            status = OrderStatus.PAID.value,
            dateKey = "2026-12-21",
            itemsJson = SalesOrder.encodeOrderItems(
                listOf(OrderItemLine(menuId = "m2", menuName = "Es Teh Manis", qty = 9, unitSellPrice = 5_000L))
            )
        )
        val txList = listOf(
            WarungTransaction(
                id = "m_c1",
                cabangId = DEFAULT_CABANG_ID,
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                category = "Makol",
                platformName = "GoFood",
                grossAmount = 100_000L,
                platformFee = 20_000L,
                amount = 80_000L,
                paymentMethod = PaymentMethod.SALDO_PLATFORM.label,
                dateKey = "2026-12-21"
            ),
            WarungTransaction(
                id = "m_c2",
                cabangId = SECOND_CABANG_ID,
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                category = "Makanan",
                amount = 45_000L,
                paymentMethod = PaymentMethod.TUNAI.label,
                dateKey = "2026-12-21"
            )
        )

        val summary = BranchAnalytics.buildMultiBranchSummary(
            cabangList = listOf(cabang1, cabang2),
            allTransactions = txList,
            allSalesOrders = listOf(orderC1, orderC2),
            interBranchTransfers = emptyList(),
            period = ReportPeriod.HARIAN,
            selectedDateKey = "2026-12-21",
            selectedMonthYear = 2026 to 12,
            selectedYear = 2026
        )

        val c1 = summary.comparisons.first { it.cabangId == DEFAULT_CABANG_ID }
        val c2 = summary.comparisons.first { it.cabangId == SECOND_CABANG_ID }

        assertEquals("Ayam Geprek", c1.topMenuName)
        assertEquals(5, c1.topMenuQty)
        assertEquals(100_000L, c1.makolGross)
        assertEquals(20_000L, c1.makolFee)
        assertEquals(80_000L, c1.makolNet)

        assertEquals("Es Teh Manis", c2.topMenuName)
        assertEquals(9, c2.topMenuQty)
        assertEquals(0L, c2.makolNet)

        assertEquals(125_000L, summary.combinedPemasukan)
        assertEquals(80_000L, summary.combinedMakolNet)
        assertEquals(2, summary.combinedOrdersCount)
    }
}

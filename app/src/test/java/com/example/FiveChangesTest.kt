package com.example

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.AnnotatedString
import com.example.model.EntryKind
import com.example.model.MenuItem
import com.example.model.OrderItemLine
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.components.KasirOrderPanel
import com.example.ui.components.QuickAddQuantityDialog
import com.example.ui.components.RupiahVisualTransformation
import com.example.ui.screens.BerandaScreen
import com.example.ui.screens.RiwayatScreen
import com.example.ui.theme.KasWarungTheme
import com.example.util.Formatters
import com.example.viewmodel.DailyWalletAnalytics
import com.example.viewmodel.HistoryTypeFilter
import com.example.viewmodel.WarungViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FiveChangesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun makeTx(
        id: String,
        dateKey: String,
        type: TransactionType,
        amount: Long,
        method: PaymentMethod,
        category: String = if (type == TransactionType.PEMASUKAN) "Penjualan Kasir" else "Belanja Bahan",
        entryKind: EntryKind = EntryKind.OPERASIONAL,
        recorder: String = "Budi Staf"
    ) = WarungTransaction(
        id = id,
        dateKey = dateKey,
        transactionAtMillis = System.currentTimeMillis(),
        type = type.value,
        entryKind = entryKind.value,
        category = category,
        amount = amount,
        paymentMethod = method.label,
        createdByName = recorder,
        cabangId = "cabang_1"
    )

    @Test
    fun rupiahVisualTransformation_formatsDotsAndMapsCursorAccurately() {
        val tf = RupiahVisualTransformation()
        val result = tf.filter(AnnotatedString("1500000"))
        assertEquals("1.500.000", result.text.text)

        // End of string maps to end
        assertEquals(9, result.offsetMapping.originalToTransformed(7))
        assertEquals(7, result.offsetMapping.transformedToOriginal(9))

        // Start of string maps to start
        assertEquals(0, result.offsetMapping.originalToTransformed(0))
        assertEquals(0, result.offsetMapping.transformedToOriginal(0))

        // Every original offset round-trips cleanly
        for (orig in 0..7) {
            val trans = result.offsetMapping.originalToTransformed(orig)
            assertTrue("transformed offset $trans out of bounds", trans in 0..9)
            assertEquals("round-trip failed for offset $orig", orig, result.offsetMapping.transformedToOriginal(trans))
        }

        // Indonesian words (terbilang)
        assertEquals("Satu juta lima ratus ribu rupiah", Formatters.numberToIndonesianWords(1_500_000L))
        assertEquals("Lima puluh ribu rupiah", Formatters.numberToIndonesianWords(50_000L))
        assertEquals("Seribu rupiah", Formatters.numberToIndonesianWords(1_000L))
        assertEquals("", Formatters.numberToIndonesianWords(0L))
    }

    @Test
    fun expenses_reduceOnlyTheirSelectedWalletAndUpdateTotalUang() {
        val today = Formatters.todayDateKey()
        val txs = listOf(
            makeTx("inc_tunai", today, TransactionType.PEMASUKAN, 300_000L, PaymentMethod.TUNAI),
            makeTx("inc_transfer", today, TransactionType.PEMASUKAN, 500_000L, PaymentMethod.TRANSFER),
            makeTx("exp_tunai", today, TransactionType.PENGELUARAN, 50_000L, PaymentMethod.TUNAI),
            makeTx("exp_transfer", today, TransactionType.PENGELUARAN, 100_000L, PaymentMethod.TRANSFER),
            makeTx("laci_only", today, TransactionType.PEMASUKAN, 200_000L, PaymentMethod.UANG_LACI)
        )

        val wallets = WarungViewModel.calculateWalletBalances(txs)
        assertEquals(250_000L, wallets.tunai)
        assertEquals(400_000L, wallets.rekening)
        assertEquals(0L, wallets.qris)
        assertEquals(0L, wallets.saldoPlatform)

        val snapshot = DailyWalletAnalytics.calculateSnapshotForDate(today, txs)
        assertEquals(50_000L, snapshot.flowFor(PaymentMethod.TUNAI).keluar)
        assertEquals(100_000L, snapshot.flowFor(PaymentMethod.TRANSFER).keluar)
        assertEquals(650_000L, snapshot.totalUang) // 250k + 400k (excl. Uang Laci 200k)

        val summary = WarungViewModel.calculateDashboardSummary(txs, today)
        assertEquals(800_000L, summary.pemasukanHariIni)
        assertEquals(150_000L, summary.pengeluaranHariIni)
        assertEquals(650_000L, summary.labaHariIni)
    }

    @Test
    fun kasirOrderPanel_typedQtyUpdatesSubtotalWithoutPlusButton() {
        val initialItem = OrderItemLine(
            cartKey = "m1||",
            menuId = "m1",
            menuName = "Ayam Penyet",
            category = "Makanan",
            qty = 1,
            unitSellPrice = 15_000L
        )
        composeRule.setContent {
            KasWarungTheme {
                var items by remember { mutableStateOf(listOf(initialItem)) }
                val count = items.sumOf { it.qty }
                val subtotal = items.sumOf { it.lineTotal }
                KasirOrderPanel(
                    cartItems = items,
                    totalCartCount = count,
                    cartSubtotal = subtotal,
                    onUpdateQty = { key, delta ->
                        items = items.mapNotNull { line ->
                            if (line.cartKey != key) line
                            else {
                                val next = line.qty + delta
                                if (next <= 0) null else line.copy(qty = next)
                            }
                        }
                    },
                    onSetQty = { key, newQty ->
                        items = items.map { if (it.cartKey == key) it.copy(qty = newQty) else it }
                    },
                    onUpdateItemNote = { _, _ -> },
                    onClearCart = { items = emptyList() },
                    onHoldOrDraft = {},
                    onCheckout = {}
                )
            }
        }

        // Replace qty with "8" directly without tapping "+"
        composeRule.onNodeWithTag("kasir_split_qty_input_m1").performTextReplacement("8")
        composeRule.waitForIdle()

        // Subtotal recalculates immediately: 8 x 15.000 = Rp 120.000
        assertTrue(composeRule.onAllNodesWithText("Rp 120.000", substring = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun quickAddQuantityDialog_addsMultiplePortionsDirectly() {
        val menu = MenuItem(id = "m2", name = "Es Teh Manis", sellPrice = 5_000L, available = true)
        var confirmedQty = -1

        composeRule.setContent {
            KasWarungTheme {
                QuickAddQuantityDialog(
                    menu = menu,
                    onConfirm = { confirmedQty = it },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("quick_add_qty_input").performTextReplacement("8")
        composeRule.onNodeWithTag("quick_add_qty_confirm_button").performClick()
        assertEquals(8, confirmedQty)
    }

    @Test
    fun stafBeranda_showsMaskedLabaHariIniAndRevealsOnEyeTap() {
        val today = Formatters.todayDateKey()
        val txs = listOf(
            makeTx("inc1", today, TransactionType.PEMASUKAN, 250_000L, PaymentMethod.TUNAI),
            makeTx("exp1", today, TransactionType.PENGELUARAN, 50_000L, PaymentMethod.TUNAI),
            makeTx("pindah", today, TransactionType.PEMASUKAN, 999_000L, PaymentMethod.TRANSFER, entryKind = EntryKind.PINDAH_DANA),
            makeTx("laci", today, TransactionType.PEMASUKAN, 100_000L, PaymentMethod.UANG_LACI)
        )
        val summary = WarungViewModel.calculateDashboardSummary(txs, today)

        composeRule.setContent {
            KasWarungTheme {
                var visible by remember { mutableStateOf(false) }
                BerandaScreen(
                    userRole = UserRole.STAF,
                    summary = summary,
                    balancesVisible = visible,
                    balanceCountdownSeconds = if (visible) 10 else 0,
                    onToggleBalances = { visible = !visible },
                    onHideBalances = { visible = false },
                    onAddPemasukan = {},
                    onAddPengeluaran = {},
                    onEditTransaction = {},
                    onSoftDeleteTransaction = {},
                    onPrintTransaction = {},
                    onViewPhoto = {},
                    onSeeAllHistory = {},
                    onOpenKasir = {},
                    onOpenKelolaTab = {},
                    allTransactions = txs
                )
            }
        }

        composeRule.onNodeWithTag("beranda_list")
            .performScrollToNode(hasTestTag("laba_hari_ini_card"))
        composeRule.onNodeWithTag("laba_hari_ini_value", useUnmergedTree = true)
            .assertTextEquals("Rp •••••••")

        composeRule.onNodeWithTag("laba_hari_ini_value", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("laba_hari_ini_value", useUnmergedTree = true)
            .assertTextContains("200.000", substring = true)
    }

    @Test
    fun stafRiwayat_showsTodayOnlyReadOnlyWithAddButtons() {
        val today = Formatters.todayDateKey()
        val yesterday = Formatters.shiftDateKey(today, -1)
        val txs = listOf(
            makeTx("t_today", today, TransactionType.PEMASUKAN, 75_000L, PaymentMethod.QRIS, category = "Penjualan Kasir", recorder = "Siti"),
            makeTx("t_yest", yesterday, TransactionType.PEMASUKAN, 88_000L, PaymentMethod.TUNAI, category = "Penjualan Kemarin", recorder = "Siti"),
            makeTx("t_pindah", today, TransactionType.PEMASUKAN, 50_000L, PaymentMethod.TRANSFER, category = "Pindah Dana", entryKind = EntryKind.PINDAH_DANA)
        )

        composeRule.setContent {
            KasWarungTheme {
                RiwayatScreen(
                    userRole = UserRole.STAF,
                    transactions = txs,
                    deletedCount = 0,
                    allCategories = emptyList(),
                    searchQuery = "",
                    typeFilter = HistoryTypeFilter.SEMUA,
                    paymentFilter = null,
                    categoryFilter = null,
                    onAddPemasukan = {},
                    onAddPengeluaran = {},
                    onSearchQueryChange = {},
                    onTypeFilterChange = {},
                    onPaymentFilterChange = {},
                    onCategoryFilterChange = {},
                    onEditTransaction = {},
                    onSoftDeleteTransaction = {},
                    onRestoreTransaction = {},
                    onDeletePermanentTransaction = {},
                    onPrintTransaction = {},
                    onViewPhoto = {}
                )
            }
        }

        // + Pemasukan and - Pengeluaran buttons remain available
        composeRule.onNodeWithTag("staf_add_income_button").assertIsDisplayed()
        composeRule.onNodeWithTag("staf_add_expense_button").assertIsDisplayed()

        // Today operational transaction is displayed with recorder name & method
        assertTrue(composeRule.onAllNodesWithText("Penjualan Kasir", substring = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Siti", substring = true).fetchSemanticsNodes().isNotEmpty())

        // Yesterday & Pindah Dana are hidden
        assertEquals(0, composeRule.onAllNodesWithText("Penjualan Kemarin", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Pindah Dana", substring = true).fetchSemanticsNodes().size)

        // Read-only: no Edit or Hapus buttons
        assertEquals(0, composeRule.onAllNodesWithContentDescription("Edit").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithContentDescription("Hapus").fetchSemanticsNodes().size)
    }
}

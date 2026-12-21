package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.Cabang
import com.example.model.DrawerMovement
import com.example.model.DrawerMovementKind
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.components.SwipeableWalletCard
import com.example.ui.screens.BerandaScreen
import com.example.ui.screens.KelolaSubTab
import com.example.ui.theme.KasWarungTheme
import com.example.util.Formatters
import com.example.viewmodel.DailyWalletAnalytics
import com.example.viewmodel.DashboardSummary
import com.example.viewmodel.WalletBalances
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class DailyWalletCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun tx(
        id: String,
        dateKey: String,
        type: TransactionType,
        amount: Long,
        payment: PaymentMethod = PaymentMethod.TUNAI,
        targetPayment: PaymentMethod? = null,
        entryKind: EntryKind = EntryKind.OPERASIONAL,
        cabangId: String = "cabang_1",
        deletedAtMillis: Long = 0L
    ): WarungTransaction = WarungTransaction(
        id = id,
        cabangId = cabangId,
        dateKey = dateKey,
        entryKind = entryKind.value,
        type = type.value,
        amount = amount,
        grossAmount = amount,
        paymentMethod = payment.label,
        targetPaymentMethod = targetPayment?.label ?: "",
        deletedAtMillis = deletedAtMillis
    )

    @Test
    fun dailySnapshot_computesOpeningInOutClosingAndWalletsAccurately() {
        val d1 = "2026-12-19"
        val d2 = "2026-12-20"
        val d3 = "2026-12-21"

        val list = listOf(
            // Hari 1: modal/pemasukan awal di beberapa dompet
            tx("1", d1, TransactionType.PEMASUKAN, 100_000L, PaymentMethod.TUNAI),
            tx("2", d1, TransactionType.PEMASUKAN, 50_000L, PaymentMethod.QRIS),
            tx("3", d1, TransactionType.PENGELUARAN, 20_000L, PaymentMethod.TUNAI),
            // Hari 2 (Kemarin): jualan Kasir, rekening, platform, dan pengeluaran
            tx("4", d2, TransactionType.PEMASUKAN, 75_000L, PaymentMethod.TRANSFER),
            tx("5", d2, TransactionType.PEMASUKAN, 40_000L, PaymentMethod.SALDO_PLATFORM),
            tx("6", d2, TransactionType.PENGELUARAN, 15_000L, PaymentMethod.QRIS),
            // Hari 3 (Hari Ini): pemasukan tunai & pengeluaran rekening
            tx("7", d3, TransactionType.PEMASUKAN, 60_000L, PaymentMethod.TUNAI),
            tx("8", d3, TransactionType.PENGELUARAN, 25_000L, PaymentMethod.TRANSFER)
        )

        val snapD2 = DailyWalletAnalytics.calculateSnapshotForDate(d2, list)
        assertEquals(130_000L, snapD2.openingBalance)
        assertEquals(115_000L, snapD2.cashIn)
        assertEquals(15_000L, snapD2.cashOut)
        assertEquals(230_000L, snapD2.closingBalance)
        assertEquals(snapD2.closingBalance, snapD2.wallets.total)
        assertEquals(80_000L, snapD2.wallets.tunai)
        assertEquals(35_000L, snapD2.wallets.qris)
        assertEquals(75_000L, snapD2.wallets.rekening)
        assertEquals(40_000L, snapD2.wallets.saldoPlatform)
        assertEquals(3, snapD2.transactionCount)

        val snapD3 = DailyWalletAnalytics.calculateSnapshotForDate(d3, list)
        assertEquals(230_000L, snapD3.openingBalance)
        assertEquals(60_000L, snapD3.cashIn)
        assertEquals(25_000L, snapD3.cashOut)
        assertEquals(265_000L, snapD3.closingBalance)
        assertEquals(snapD3.closingBalance, snapD3.wallets.total)
        assertEquals(140_000L, snapD3.wallets.tunai)
        assertEquals(50_000L, snapD3.wallets.rekening)
    }

    @Test
    fun editAndSoftDeleteYesterdayTransaction_recalculatesYesterdayAndToday() {
        val yesterday = "2026-12-20"
        val today = "2026-12-21"

        val base = listOf(
            tx("y1", yesterday, TransactionType.PEMASUKAN, 200_000L, PaymentMethod.TUNAI),
            tx("t1", today, TransactionType.PEMASUKAN, 50_000L, PaymentMethod.QRIS)
        )
        assertEquals(200_000L, DailyWalletAnalytics.calculateSnapshotForDate(yesterday, base).closingBalance)
        assertEquals(250_000L, DailyWalletAnalytics.calculateSnapshotForDate(today, base).closingBalance)

        // Ubah nominal transaksi kemarin menjadi 120.000
        val edited = base.map {
            if (it.id == "y1") it.copy(amount = 120_000L, grossAmount = 120_000L) else it
        }
        val editedYesterday = DailyWalletAnalytics.calculateSnapshotForDate(yesterday, edited)
        val editedToday = DailyWalletAnalytics.calculateSnapshotForDate(today, edited)
        assertEquals(120_000L, editedYesterday.closingBalance)
        assertEquals(120_000L, editedToday.openingBalance)
        assertEquals(170_000L, editedToday.closingBalance)

        // Hapus (soft-delete) transaksi kemarin
        val deleted = edited.map {
            if (it.id == "y1") it.copy(deletedAtMillis = 1_700_000_000_000L) else it
        }
        val deletedYesterday = DailyWalletAnalytics.calculateSnapshotForDate(yesterday, deleted)
        val deletedToday = DailyWalletAnalytics.calculateSnapshotForDate(today, deleted)
        assertEquals(0L, deletedYesterday.closingBalance)
        assertEquals(0, deletedYesterday.transactionCount)
        assertEquals(0L, deletedToday.openingBalance)
        assertEquals(50_000L, deletedToday.closingBalance)
    }

    @Test
    fun transfersKasbonAndUangLaci_keepUangLaciExcludedFromDailyIncomeAndClosing() {
        val d = "2026-12-21"
        val drawerMoves = listOf(
            DrawerMovement(
                id = "dm1",
                cabangId = "cabang_1",
                kind = DrawerMovementKind.TAMBAH.value,
                amount = 50_000L,
                dateKey = d
            )
        )
        val list = listOf(
            tx("1", d, TransactionType.PEMASUKAN, 100_000L, PaymentMethod.TUNAI),
            // Pindah dana operasional -> operasional: net 0 pada cashIn/cashOut
            tx("2", d, TransactionType.PENGELUARAN, 30_000L, PaymentMethod.TUNAI, PaymentMethod.TRANSFER, EntryKind.PINDAH_DANA),
            // Pindah dana operasional -> Uang Laci: mengurangi saldo operasional, menambah Uang Laci
            tx("3", d, TransactionType.PENGELUARAN, 20_000L, PaymentMethod.TUNAI, PaymentMethod.UANG_LACI, EntryKind.PINDAH_DANA),
            // Mutasi kasbon keluar dari QRIS
            tx("4", d, TransactionType.PENGELUARAN, 10_000L, PaymentMethod.QRIS, null, EntryKind.KASBON_MUTASI),
            // Transfer antar cabang masuk ke rekening
            tx("5", d, TransactionType.PEMASUKAN, 40_000L, PaymentMethod.TRANSFER, null, EntryKind.TRANSFER_CABANG),
            // Pemasukan pribadi ke rekening
            tx("6", d, TransactionType.PEMASUKAN, 15_000L, PaymentMethod.TRANSFER, null, EntryKind.PRIBADI)
        )

        val snap = DailyWalletAnalytics.calculateSnapshotForDate(
            dateKey = d,
            allTransactions = list,
            drawerInitialAmount = 200_000L,
            drawerMovements = drawerMoves
        )

        // Uang masuk operasional: 100k + 40k + 15k = 155k (tidak termasuk 200k/50k Uang Laci)
        assertEquals(155_000L, snap.cashIn)
        // Uang keluar operasional: 20k (ke laci) + 10k (kasbon) = 30k
        assertEquals(30_000L, snap.cashOut)
        assertEquals(125_000L, snap.closingBalance)
        assertEquals(50_000L, snap.wallets.tunai)
        assertEquals(-10_000L, snap.wallets.qris)
        assertEquals(85_000L, snap.wallets.rekening)
        assertEquals(snap.closingBalance, snap.wallets.total)
        // Uang Laci = 200k (modal awal) + 50k (tambah laci) + 20k (pindah dana ke laci) = 270k
        assertEquals(270_000L, snap.uangLaci)
        assertEquals(270_000L, snap.wallets.uangLaci)
    }

    @Test
    fun dateLabelsAndAvailableDates_neverIncludeFutureDates() {
        val today = "2026-12-21"
        val yesterday = "2026-12-20"
        val older = "2026-12-18"
        val future = "2026-12-25"

        assertEquals("Hari Ini", Formatters.formatCardDateLabel(today, today))
        assertEquals("Kemarin", Formatters.formatCardDateLabel(yesterday, today))
        val olderLabel = Formatters.formatCardDateLabel(older, today)
        assertTrue(olderLabel.contains("18") && olderLabel.contains("2026"))

        val dates = DailyWalletAnalytics.buildAvailableDateKeys(
            allTransactions = listOf(
                tx("f", future, TransactionType.PEMASUKAN, 10_000L),
                tx("o", "2026-12-01", TransactionType.PEMASUKAN, 10_000L)
            ),
            todayKey = today,
            minDays = 10
        )
        assertEquals(today, dates.first())
        assertFalse(dates.any { it > today })
        assertTrue(dates.contains("2026-12-01"))
    }

    @Test
    fun stafRole_cannotSwipeOrSeeCalendarOrDetailButton() {
        var toggled = 0
        composeRule.setContent {
            KasWarungTheme {
                SwipeableWalletCard(
                    allTransactions = listOf(
                        tx("1", Formatters.todayDateKey(), TransactionType.PEMASUKAN, 100_000L)
                    ),
                    drawerInitialAmount = 50_000L,
                    drawerMovements = emptyList(),
                    balancesVisible = false,
                    balanceCountdownSeconds = 0,
                    canSwipeHistory = false,
                    onToggleBalances = { toggled++ },
                    onHideBalances = {},
                    onOpenDayTransactions = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Saldo Dompet").assertIsDisplayed()
        composeRule.onAllNodesWithText("Saldo Dompet Terpisah").assertCountEquals(0)
        composeRule.onNodeWithTag("wallet_card_date_label").assertIsDisplayed()
        composeRule.onNodeWithText("Hari Ini").assertIsDisplayed()
        composeRule.onAllNodesWithTag("wallet_card_dots").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_calendar_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_detail_button").assertCountEquals(0)

        composeRule.onNodeWithTag("wallet_card_eye_toggle").performClick()
        assertEquals(1, toggled)
    }

    @Test
    fun ceoAllBranches_rendersSeparateCardsPerBranchWithoutSumming() {
        val today = Formatters.todayDateKey()
        val c1 = Cabang(id = "cabang_1", nama = "Cabang 1")
        val c2 = Cabang(id = "cabang_2", nama = "Cabang 2")
        val mixedTx = listOf(
            tx("1", today, TransactionType.PEMASUKAN, 150_000L, PaymentMethod.TUNAI, cabangId = "cabang_1"),
            tx("2", today, TransactionType.PEMASUKAN, 250_000L, PaymentMethod.TUNAI, cabangId = "cabang_2")
        )

        composeRule.setContent {
            KasWarungTheme {
                BerandaScreen(
                    userRole = UserRole.CEO,
                    summary = DashboardSummary(
                        wallets = WalletBalances(tunai = 400_000L),
                        todayWallets = WalletBalances(tunai = 400_000L),
                        pemasukanHariIni = 400_000L,
                        pengeluaranHariIni = 0L,
                        labaHariIni = 400_000L,
                        transaksiHariIniCount = 2,
                        transaksiTerbaru = mixedTx
                    ),
                    balancesVisible = true,
                    balanceCountdownSeconds = 10,
                    onToggleBalances = {},
                    onAddPemasukan = {},
                    onAddPengeluaran = {},
                    onEditTransaction = {},
                    onSoftDeleteTransaction = {},
                    onPrintTransaction = {},
                    onViewPhoto = {},
                    onSeeAllHistory = {},
                    onOpenKasir = {},
                    onOpenKelolaTab = { _: KelolaSubTab -> },
                    allTransactions = mixedTx,
                    cabangList = listOf(c1, c2),
                    isAllCabangSelected = true,
                    drawerInitialByCabang = mapOf("cabang_1" to 20_000L, "cabang_2" to 30_000L),
                    onOpenDayTransactions = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallet_card_cabang_1_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_cabang_2_pager").assertIsDisplayed()
        composeRule.onNodeWithText("Cabang 1").assertIsDisplayed()
        composeRule.onNodeWithText("Cabang 2").assertIsDisplayed()
        // Total gabungan 400.000 tidak boleh muncul di kartu saldo per cabang
        composeRule.onAllNodesWithText("Rp 400.000").assertCountEquals(0)
        // Saldo masing-masing cabang tetap terpisah (150.000 dan 250.000)
        assertTrue(composeRule.onAllNodesWithText("Rp 150.000").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Rp 250.000").fetchSemanticsNodes().isNotEmpty())
        // Tombol dots, kalender, dan lihat rincian tampil untuk CEO
        composeRule.onNodeWithTag("wallet_card_cabang_1_dots").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_cabang_1_calendar_button").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_cabang_1_detail_button").assertIsDisplayed()
    }
}

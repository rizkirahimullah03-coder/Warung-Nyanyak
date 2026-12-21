package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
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
import com.example.ui.screens.UangLaciSection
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
        note: String = "",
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
        note = note,
        deletedAtMillis = deletedAtMillis
    )

    @Test
    fun dailyFlow_totalUangMasukEqualsOperationalSumOnly_withNoCarryover() {
        val yesterday = "2026-12-20"
        val today = "2026-12-21"

        val list = listOf(
            // Kemarin
            tx("y1", yesterday, TransactionType.PEMASUKAN, 100_000L, PaymentMethod.TUNAI),
            tx("y2", yesterday, TransactionType.PEMASUKAN, 50_000L, PaymentMethod.QRIS),
            tx("y3", yesterday, TransactionType.PEMASUKAN, 75_000L, PaymentMethod.TRANSFER),
            tx("y4", yesterday, TransactionType.PENGELUARAN, 20_000L, PaymentMethod.TUNAI),
            // Hari Ini
            tx("t1", today, TransactionType.PEMASUKAN, 60_000L, PaymentMethod.TUNAI),
            tx("t2", today, TransactionType.PEMASUKAN, 40_000L, PaymentMethod.QRIS),
            tx("t3", today, TransactionType.PEMASUKAN, 90_000L, PaymentMethod.TRANSFER),
            tx("t4", today, TransactionType.PEMASUKAN, 35_000L, PaymentMethod.SALDO_PLATFORM),
            tx("t5", today, TransactionType.PENGELUARAN, 15_000L, PaymentMethod.QRIS),
            // Uang Laci & Pindah Dana tidak ikut totalUangMasuk
            tx("t6", today, TransactionType.PEMASUKAN, 500_000L, PaymentMethod.UANG_LACI),
            tx("t7", today, TransactionType.PENGELUARAN, 25_000L, PaymentMethod.TUNAI, PaymentMethod.TRANSFER, EntryKind.PINDAH_DANA)
        )

        val snapYesterday = DailyWalletAnalytics.calculateSnapshotForDate(yesterday, list)
        assertEquals(225_000L, snapYesterday.totalUangMasuk)
        assertEquals(100_000L, snapYesterday.tunai.masuk)
        assertEquals(20_000L, snapYesterday.tunai.keluar)
        assertEquals(50_000L, snapYesterday.qris.masuk)
        assertEquals(75_000L, snapYesterday.transfer.masuk)

        val snapToday = DailyWalletAnalytics.calculateSnapshotForDate(today, list)
        assertEquals(225_000L, snapToday.totalUangMasuk) // 60 + 40 + 90 + 35
        assertEquals(60_000L, snapToday.tunai.masuk)
        assertEquals(40_000L, snapToday.qris.masuk)
        assertEquals(15_000L, snapToday.qris.keluar)
        assertEquals(90_000L, snapToday.transfer.masuk)
        assertEquals(35_000L, snapToday.saldoPlatform.masuk)
        assertEquals(1, snapToday.pindahDanaItems.size)
        assertEquals(4, snapToday.operationalRows.size)
    }

    @Test
    fun editAndSoftDeleteYesterday_recalculatesOnlyYesterday() {
        val yesterday = "2026-12-20"
        val today = "2026-12-21"

        val base = listOf(
            tx("y1", yesterday, TransactionType.PEMASUKAN, 200_000L, PaymentMethod.TUNAI),
            tx("t1", today, TransactionType.PEMASUKAN, 50_000L, PaymentMethod.QRIS)
        )

        val edited = base.map {
            if (it.id == "y1") it.copy(amount = 120_000L, grossAmount = 120_000L) else it
        }
        assertEquals(120_000L, DailyWalletAnalytics.calculateSnapshotForDate(yesterday, edited).totalUangMasuk)
        assertEquals(50_000L, DailyWalletAnalytics.calculateSnapshotForDate(today, edited).totalUangMasuk)

        val deleted = edited.map {
            if (it.id == "y1") it.copy(deletedAtMillis = 1_700_000_000_000L) else it
        }
        assertEquals(0L, DailyWalletAnalytics.calculateSnapshotForDate(yesterday, deleted).totalUangMasuk)
        assertEquals(50_000L, DailyWalletAnalytics.calculateSnapshotForDate(today, deleted).totalUangMasuk)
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
    fun ceoCards_uangMasukEqualsSum_noUangLaciInSaldoDompet_andBothFollowSwipe() {
        val today = Formatters.todayDateKey()
        val yesterday = Formatters.shiftDateKey(today, -1)
        var tappedFilter: Pair<String, PaymentMethod?>? = null
        var hideCount = 0

        val list = listOf(
            tx("t1", today, TransactionType.PEMASUKAN, 110_000L, PaymentMethod.TUNAI),
            tx("t2", today, TransactionType.PEMASUKAN, 55_000L, PaymentMethod.QRIS),
            tx("t3", today, TransactionType.PEMASUKAN, 85_000L, PaymentMethod.TRANSFER),
            tx("t4", today, TransactionType.PENGELUARAN, 20_000L, PaymentMethod.TUNAI, PaymentMethod.TRANSFER, EntryKind.PINDAH_DANA, note = "Setor BCA"),
            tx("y1", yesterday, TransactionType.PEMASUKAN, 220_000L, PaymentMethod.TUNAI),
            tx("y2", yesterday, TransactionType.PEMASUKAN, 45_000L, PaymentMethod.QRIS)
        )

        composeRule.setContent {
            KasWarungTheme {
                SwipeableWalletCard(
                    allTransactions = list,
                    drawerMovements = emptyList(),
                    balancesVisible = true,
                    balanceCountdownSeconds = 10,
                    canSwipeHistory = true,
                    showUangMasukCard = true,
                    onToggleBalances = {},
                    onHideBalances = { hideCount++ },
                    onOpenWalletDayTransactions = { dateKey, method ->
                        tappedFilter = dateKey to method
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Kartu Uang Masuk tampil di atas Saldo Dompet dengan jumlah gabungan Tunai + QRIS + Transfer = 250.000
        composeRule.onNodeWithTag("wallet_card_uang_masuk_card").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_uang_masuk_total", useUnmergedTree = true).assertTextEquals("Rp 250.000")
        composeRule.onNodeWithTag("wallet_card_uang_masuk_date", useUnmergedTree = true).assertTextContains("Hari Ini", substring = true)

        // Kartu Saldo Dompet memisahkan per metode tanpa baris Uang Laci & tanpa total gabungan
        composeRule.onAllNodesWithText("Uang Laci").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_row_uang_laci").assertCountEquals(0)
        composeRule.onAllNodes(
            hasText("Rp 250.000") and hasAnyAncestor(hasTestTag("wallet_card_day_$today")),
            useUnmergedTree = true
        ).assertCountEquals(0)
        composeRule.onNodeWithTag("wallet_card_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 110.000")
        composeRule.onNodeWithTag("wallet_card_qris_masuk", useUnmergedTree = true).assertTextEquals("Rp 55.000")
        composeRule.onNodeWithTag("wallet_card_transfer_masuk", useUnmergedTree = true).assertTextEquals("Rp 85.000")

        // Pindah Dana tetap di bawah kartu
        composeRule.onNodeWithTag("wallet_card_pindah_dana_section").assertIsDisplayed()
        composeRule.onNodeWithText("Setor BCA").assertIsDisplayed()

        // Ketuk baris QRIS -> buka filter tanggal hari ini & QRIS
        composeRule.onNodeWithTag("wallet_card_row_qris").performClick()
        assertEquals(today to PaymentMethod.QRIS, tappedFilter)

        // Geser ke Kemarin -> KEDUA kartu (Uang Masuk & Saldo Dompet) ikut berubah!
        composeRule.onNodeWithTag("wallet_card_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_card_uang_masuk_date", useUnmergedTree = true).assertTextContains("Kemarin", substring = true)
        composeRule.onNodeWithTag("wallet_card_uang_masuk_total", useUnmergedTree = true).assertTextEquals("Rp 265.000")
        composeRule.onNodeWithTag("wallet_card_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 220.000")
        composeRule.onNodeWithTag("wallet_card_qris_masuk", useUnmergedTree = true).assertTextEquals("Rp 45.000")
        assertTrue(hideCount > 0)
    }

    @Test
    fun stafRole_hidesUangMasukCard_cannotSwipeOrSeeUangLaci() {
        val today = Formatters.todayDateKey()
        val yesterday = Formatters.shiftDateKey(today, -1)
        var toggled = 0

        composeRule.setContent {
            KasWarungTheme {
                SwipeableWalletCard(
                    allTransactions = listOf(
                        tx("t1", today, TransactionType.PEMASUKAN, 100_000L, PaymentMethod.TUNAI),
                        tx("y1", yesterday, TransactionType.PEMASUKAN, 999_000L, PaymentMethod.TUNAI)
                    ),
                    drawerMovements = emptyList(),
                    balancesVisible = false,
                    balanceCountdownSeconds = 0,
                    canSwipeHistory = false,
                    showUangMasukCard = false,
                    onToggleBalances = { toggled++ },
                    onHideBalances = {},
                    onOpenWalletDayTransactions = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // Staf tidak melihat kartu Uang Masuk, Uang Laci, titik posisi, ataupun tombol kalender
        composeRule.onAllNodesWithTag("wallet_card_uang_masuk_card").assertCountEquals(0)
        composeRule.onAllNodesWithText("Uang Laci").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_dots").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_calendar_button").assertCountEquals(0)
        composeRule.onNodeWithText("Saldo Dompet").assertIsDisplayed()
        composeRule.onNodeWithText("Hari Ini").assertIsDisplayed()

        // Geser kanan -> tetap di Hari Ini
        composeRule.onNodeWithTag("wallet_card_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hari Ini").assertIsDisplayed()
        composeRule.onAllNodesWithText("Kemarin").assertCountEquals(0)

        composeRule.onNodeWithTag("wallet_card_eye_toggle").performClick()
        assertEquals(1, toggled)
    }

    @Test
    fun ceoAllBranches_rendersSeparateUangMasukAndSaldoDompetPerBranch_andNoUangLaciOnBeranda() {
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
                    onOpenWalletDayTransactions = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // Tidak ada kartu Uang Laci di Beranda
        composeRule.onAllNodesWithTag("uang_laci_card").assertCountEquals(0)
        // Masing-masing cabang punya kartu Uang Masuk dan Saldo Dompet sendiri tanpa digabung
        composeRule.onNodeWithTag("wallet_card_cabang_1_uang_masuk_card").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_cabang_2_uang_masuk_card").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_cabang_1_uang_masuk_total", useUnmergedTree = true).assertTextEquals("Rp 150.000")
        composeRule.onNodeWithTag("wallet_card_cabang_2_uang_masuk_total", useUnmergedTree = true).assertTextEquals("Rp 250.000")
        composeRule.onNodeWithTag("wallet_card_cabang_1_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 150.000")
        composeRule.onNodeWithTag("wallet_card_cabang_2_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 250.000")
    }

    @Test
    fun lainnyaUangLaciSection_displaysControlsAndLinkToTutupKas() {
        var openedTutupKas = false
        composeRule.setContent {
            KasWarungTheme {
                UangLaciSection(
                    uangLaciBalance = 250_000L,
                    drawerInitialAmount = 200_000L,
                    drawerMovements = listOf(
                        DrawerMovement(
                            id = "dm1",
                            kind = DrawerMovementKind.TAMBAH.value,
                            amount = 50_000L,
                            reason = "Receh tambahan",
                            dateKey = Formatters.todayDateKey(),
                            actorName = "Rizki",
                            actorRole = "CEO"
                        )
                    ),
                    balancesVisible = true,
                    onToggleBalances = {},
                    canManageDrawer = true,
                    canDeleteDrawerMovement = true,
                    onEditDrawerInitial = {},
                    onAddToDrawer = {},
                    onTakeFromDrawer = {},
                    onDeleteDrawerMovement = {},
                    onOpenTutupKas = { openedTutupKas = true },
                    branchName = "Cabang 1"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("uang_laci_card").assertIsDisplayed()
        composeRule.onNodeWithTag("uang_laci_add_button").assertIsDisplayed()
        composeRule.onNodeWithTag("uang_laci_take_button").assertIsDisplayed()
        composeRule.onNodeWithTag("uang_laci_set_modal_button").assertIsDisplayed()
        composeRule.onNodeWithText("Tambah ke Laci: Receh tambahan").assertIsDisplayed()
        composeRule.onNodeWithTag("uang_laci_open_tutup_kas_button").performClick()
        assertTrue(openedTutupKas)
    }
}

package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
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
    fun dailyFlow_separatesByDayAndPaymentMethod_withNoCumulativeCarryover() {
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
            tx("t5", today, TransactionType.PENGELUARAN, 15_000L, PaymentMethod.QRIS)
        )

        val snapYesterday = DailyWalletAnalytics.calculateSnapshotForDate(yesterday, list)
        assertEquals(100_000L, snapYesterday.tunai.masuk)
        assertEquals(20_000L, snapYesterday.tunai.keluar)
        assertEquals(50_000L, snapYesterday.qris.masuk)
        assertEquals(0L, snapYesterday.qris.keluar)
        assertEquals(75_000L, snapYesterday.transfer.masuk)
        assertEquals(0L, snapYesterday.saldoPlatform.masuk)

        val snapToday = DailyWalletAnalytics.calculateSnapshotForDate(today, list)
        // Tidak membawa angka dari kemarin!
        assertEquals(60_000L, snapToday.tunai.masuk)
        assertEquals(0L, snapToday.tunai.keluar)
        assertEquals(40_000L, snapToday.qris.masuk)
        assertEquals(15_000L, snapToday.qris.keluar)
        assertEquals(90_000L, snapToday.transfer.masuk)
        assertEquals(35_000L, snapToday.saldoPlatform.masuk)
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
        assertEquals(120_000L, DailyWalletAnalytics.calculateSnapshotForDate(yesterday, edited).tunai.masuk)
        assertEquals(50_000L, DailyWalletAnalytics.calculateSnapshotForDate(today, edited).qris.masuk)
        assertEquals(0L, DailyWalletAnalytics.calculateSnapshotForDate(today, edited).tunai.masuk)

        val deleted = edited.map {
            if (it.id == "y1") it.copy(deletedAtMillis = 1_700_000_000_000L) else it
        }
        assertEquals(0L, DailyWalletAnalytics.calculateSnapshotForDate(yesterday, deleted).tunai.masuk)
        assertEquals(0, DailyWalletAnalytics.calculateSnapshotForDate(yesterday, deleted).transactionCount)
        assertEquals(50_000L, DailyWalletAnalytics.calculateSnapshotForDate(today, deleted).qris.masuk)
    }

    @Test
    fun pindahDana_excludedFromMasukKeluar_andUangLaciRemainsSeparate() {
        val d = "2026-12-21"
        val drawerMoves = listOf(
            DrawerMovement(
                id = "dm1",
                cabangId = "cabang_1",
                kind = DrawerMovementKind.TAMBAH.value,
                amount = 50_000L,
                dateKey = d
            ),
            DrawerMovement(
                id = "dm2",
                cabangId = "cabang_1",
                kind = DrawerMovementKind.AMBIL.value,
                amount = 15_000L,
                dateKey = d
            )
        )
        val list = listOf(
            tx("1", d, TransactionType.PEMASUKAN, 100_000L, PaymentMethod.TUNAI),
            tx("2", d, TransactionType.PENGELUARAN, 30_000L, PaymentMethod.TUNAI, PaymentMethod.TRANSFER, EntryKind.PINDAH_DANA, note = "Setor bank"),
            tx("3", d, TransactionType.PENGELUARAN, 25_000L, PaymentMethod.SALDO_PLATFORM, PaymentMethod.TRANSFER, EntryKind.PINDAH_DANA, note = "Cair Makol"),
            tx("4", d, TransactionType.PEMASUKAN, 40_000L, PaymentMethod.QRIS, null, EntryKind.KASBON_MUTASI),
            tx("5", d, TransactionType.PEMASUKAN, 10_000L, PaymentMethod.UANG_LACI)
        )

        val snap = DailyWalletAnalytics.calculateSnapshotForDate(
            dateKey = d,
            allTransactions = list,
            drawerMovements = drawerMoves
        )

        // PINDAH_DANA tidak dihitung sebagai pemasukan atau pengeluaran!
        assertEquals(100_000L, snap.tunai.masuk)
        assertEquals(0L, snap.tunai.keluar)
        assertEquals(0L, snap.transfer.masuk)
        assertEquals(0L, snap.transfer.keluar)
        assertEquals(0L, snap.saldoPlatform.keluar)
        assertEquals(40_000L, snap.qris.masuk)
        assertEquals(2, snap.pindahDanaItems.size)

        // Uang Laci berdiri sendiri (10k transaksi + 50k tambah laci = 60k masuk, 15k ambil laci keluar)
        assertTrue(snap.uangLaci.isSeparateFromDailyIncome)
        assertEquals(60_000L, snap.uangLaci.masuk)
        assertEquals(15_000L, snap.uangLaci.keluar)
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
    fun ceoCard_showsPerWalletNoTotal_pindahDanaBelow_tapFilters_andSwipeChangesDay() {
        val today = Formatters.todayDateKey()
        val yesterday = Formatters.shiftDateKey(today, -1)
        var tappedFilter: Pair<String, PaymentMethod?>? = null
        var hideCount = 0

        val list = listOf(
            tx("t1", today, TransactionType.PEMASUKAN, 110_000L, PaymentMethod.TUNAI),
            tx("t2", today, TransactionType.PEMASUKAN, 55_000L, PaymentMethod.QRIS),
            tx("t3", today, TransactionType.PEMASUKAN, 85_000L, PaymentMethod.TRANSFER),
            tx("t4", today, TransactionType.PENGELUARAN, 20_000L, PaymentMethod.TUNAI, PaymentMethod.TRANSFER, EntryKind.PINDAH_DANA, note = "Setor BCA"),
            tx("y1", yesterday, TransactionType.PEMASUKAN, 220_000L, PaymentMethod.TUNAI)
        )

        composeRule.setContent {
            KasWarungTheme {
                SwipeableWalletCard(
                    allTransactions = list,
                    drawerMovements = emptyList(),
                    balancesVisible = true,
                    balanceCountdownSeconds = 10,
                    canSwipeHistory = true,
                    onToggleBalances = {},
                    onHideBalances = { hideCount++ },
                    onOpenWalletDayTransactions = { dateKey, method ->
                        tappedFilter = dateKey to method
                    }
                )
            }
        }
        composeRule.waitForIdle()

        // Pastikan tidak ada total gabungan atau saldo kumulatif
        composeRule.onAllNodesWithText("Total Saldo Akhir").assertCountEquals(0)
        composeRule.onAllNodesWithText("Saldo Awal").assertCountEquals(0)
        composeRule.onAllNodesWithText("Saldo Akhir").assertCountEquals(0)
        composeRule.onAllNodesWithText("Rp 250.000").assertCountEquals(0) // 110k + 55k + 85k tidak boleh dijumlahkan

        // Angka masuk tampil di dompet masing-masing
        composeRule.onNodeWithTag("wallet_card_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 110.000")
        composeRule.onNodeWithTag("wallet_card_qris_masuk", useUnmergedTree = true).assertTextEquals("Rp 55.000")
        composeRule.onNodeWithTag("wallet_card_transfer_masuk", useUnmergedTree = true).assertTextEquals("Rp 85.000")
        composeRule.onNodeWithTag("wallet_card_tunai_keluar", useUnmergedTree = true).assertTextEquals("Rp 0")

        // Bagian Pindah Dana tampil di bawah kartu
        composeRule.onNodeWithTag("wallet_card_pindah_dana_section").assertIsDisplayed()
        composeRule.onNodeWithText("Setor BCA").assertIsDisplayed()

        // Ketuk baris QRIS -> buka filter tanggal hari ini & QRIS
        composeRule.onNodeWithTag("wallet_card_row_qris").performClick()
        assertEquals(today to PaymentMethod.QRIS, tappedFilter)

        // Geser kanan ke Kemarin -> angka berubah ke transaksi kemarin dan saldo disembunyikan otomatis
        composeRule.onNodeWithTag("wallet_card_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Kemarin").assertIsDisplayed()
        assertTrue(hideCount > 0)
        composeRule.onNodeWithTag("wallet_card_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 220.000")
    }

    @Test
    fun stafRole_cannotSwipeOrSeeCalendar() {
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
                    onToggleBalances = { toggled++ },
                    onHideBalances = {},
                    onOpenWalletDayTransactions = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Saldo Dompet").assertIsDisplayed()
        composeRule.onAllNodesWithText("Saldo Dompet Terpisah").assertCountEquals(0)
        composeRule.onNodeWithText("Hari Ini").assertIsDisplayed()
        composeRule.onAllNodesWithTag("wallet_card_dots").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_calendar_button").assertCountEquals(0)

        // Coba geser kanan -> tetap di Hari Ini
        composeRule.onNodeWithTag("wallet_card_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hari Ini").assertIsDisplayed()
        composeRule.onAllNodesWithText("Kemarin").assertCountEquals(0)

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
                    onOpenWalletDayTransactions = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallet_card_cabang_1_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_cabang_2_pager").assertIsDisplayed()
        composeRule.onNodeWithText("Cabang 1").assertIsDisplayed()
        composeRule.onNodeWithText("Cabang 2").assertIsDisplayed()
        // Total gabungan 400.000 tidak muncul di dalam kartu saldo cabang mana pun
        composeRule.onAllNodes(
            hasText("Rp 400.000") and hasAnyAncestor(hasTestTag("wallet_card_cabang_1_pager")),
            useUnmergedTree = true
        ).assertCountEquals(0)
        composeRule.onAllNodes(
            hasText("Rp 400.000") and hasAnyAncestor(hasTestTag("wallet_card_cabang_2_pager")),
            useUnmergedTree = true
        ).assertCountEquals(0)
        composeRule.onNodeWithTag("wallet_card_cabang_1_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 150.000")
        composeRule.onNodeWithTag("wallet_card_cabang_2_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 250.000")
        composeRule.onNodeWithTag("wallet_card_cabang_1_dots").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_cabang_1_calendar_button").assertIsDisplayed()
    }
}

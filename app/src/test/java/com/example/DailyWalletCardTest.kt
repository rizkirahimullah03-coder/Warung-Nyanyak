package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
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
import com.example.viewmodel.WarungViewModel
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
    fun totalUang_equalsSumOfAllFourOperationalWallets_excludesUangLaci_andTracksEndOfDay() {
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
            // Uang Laci tidak dihitung dalam Total Uang maupun Uang Masuk
            tx("t6", today, TransactionType.PEMASUKAN, 500_000L, PaymentMethod.UANG_LACI),
            // Pindah dana operasional -> operasional net 0 pada Total Uang
            tx("t7", today, TransactionType.PENGELUARAN, 25_000L, PaymentMethod.TUNAI, PaymentMethod.TRANSFER, EntryKind.PINDAH_DANA)
        )

        val snapYesterday = DailyWalletAnalytics.calculateSnapshotForDate(yesterday, list)
        assertEquals(205_000L, snapYesterday.totalUang) // 80k tunai + 50k qris + 75k transfer
        assertEquals(
            snapYesterday.cumulativeWallets.tunai +
                snapYesterday.cumulativeWallets.qris +
                snapYesterday.cumulativeWallets.rekening +
                snapYesterday.cumulativeWallets.saldoPlatform,
            snapYesterday.totalUang
        )
        assertEquals(225_000L, snapYesterday.totalUangMasuk)

        val snapToday = DailyWalletAnalytics.calculateSnapshotForDate(today, list)
        assertEquals(415_000L, snapToday.totalUang) // 205k kemarin + (225k masuk - 15k keluar)
        assertEquals(
            snapToday.cumulativeWallets.tunai +
                snapToday.cumulativeWallets.qris +
                snapToday.cumulativeWallets.rekening +
                snapToday.cumulativeWallets.saldoPlatform,
            snapToday.totalUang
        )
        assertEquals(225_000L, snapToday.totalUangMasuk)
        assertEquals(1, snapToday.pindahDanaItems.size)
        assertEquals(4, snapToday.operationalRows.size)
    }

    @Test
    fun editAndSoftDeleteYesterday_recalculatesYesterdayAndTodayTotalUang() {
        val yesterday = "2026-12-20"
        val today = "2026-12-21"

        val base = listOf(
            tx("y1", yesterday, TransactionType.PEMASUKAN, 200_000L, PaymentMethod.TUNAI),
            tx("t1", today, TransactionType.PEMASUKAN, 50_000L, PaymentMethod.QRIS)
        )

        val edited = base.map {
            if (it.id == "y1") it.copy(amount = 120_000L, grossAmount = 120_000L) else it
        }
        assertEquals(120_000L, DailyWalletAnalytics.calculateSnapshotForDate(yesterday, edited).totalUang)
        assertEquals(170_000L, DailyWalletAnalytics.calculateSnapshotForDate(today, edited).totalUang)
        assertEquals(50_000L, DailyWalletAnalytics.calculateSnapshotForDate(today, edited).totalUangMasuk)

        val deleted = edited.map {
            if (it.id == "y1") it.copy(deletedAtMillis = 1_700_000_000_000L) else it
        }
        assertEquals(0L, DailyWalletAnalytics.calculateSnapshotForDate(yesterday, deleted).totalUang)
        assertEquals(50_000L, DailyWalletAnalytics.calculateSnapshotForDate(today, deleted).totalUang)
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
    fun ceoCards_orderIsTotalUang_UangMasuk_SaldoDompet_oneEyeOpensAll_andSwipeUpdatesAllThree() {
        val today = Formatters.todayDateKey()
        val yesterday = Formatters.shiftDateKey(today, -1)
        var visible by mutableStateOf(false)
        var hideCount = 0

        val list = listOf(
            tx("y1", yesterday, TransactionType.PEMASUKAN, 220_000L, PaymentMethod.TUNAI),
            tx("y2", yesterday, TransactionType.PEMASUKAN, 45_000L, PaymentMethod.QRIS),
            tx("t1", today, TransactionType.PEMASUKAN, 110_000L, PaymentMethod.TUNAI),
            tx("t2", today, TransactionType.PEMASUKAN, 55_000L, PaymentMethod.QRIS),
            tx("t3", today, TransactionType.PEMASUKAN, 85_000L, PaymentMethod.TRANSFER),
            tx("t4", today, TransactionType.PENGELUARAN, 20_000L, PaymentMethod.TUNAI, PaymentMethod.TRANSFER, EntryKind.PINDAH_DANA, note = "Setor BCA"),
            tx("t5", today, TransactionType.PEMASUKAN, 900_000L, PaymentMethod.UANG_LACI)
        )

        composeRule.setContent {
            KasWarungTheme {
                SwipeableWalletCard(
                    allTransactions = list,
                    drawerMovements = emptyList(),
                    balancesVisible = visible,
                    balanceCountdownSeconds = if (visible) 10 else 0,
                    canSwipeHistory = true,
                    showTotalUangCard = true,
                    showUangMasukCard = true,
                    onToggleBalances = { visible = !visible },
                    onHideBalances = {
                        hideCount++
                        visible = false
                    },
                    onOpenWalletDayTransactions = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        // Verifikasi urutan dari atas ke bawah: Total Uang -> Uang Masuk -> Saldo Dompet
        val totalUangBounds = composeRule.onNodeWithTag("wallet_card_total_uang_card").getUnclippedBoundsInRoot()
        val uangMasukBounds = composeRule.onNodeWithTag("wallet_card_uang_masuk_card").getUnclippedBoundsInRoot()
        val saldoDompetBounds = composeRule.onNodeWithTag("wallet_card_day_$today").getUnclippedBoundsInRoot()
        assertTrue(totalUangBounds.bottom <= uangMasukBounds.top)
        assertTrue(uangMasukBounds.bottom <= saldoDompetBounds.top)

        // Awalnya semua tersembunyi; satu ketukan ikon mata di Total Uang membuka ketiga kartu sekaligus!
        composeRule.onNodeWithTag("wallet_card_total_uang_value", useUnmergedTree = true).assertTextEquals("Rp •••••••")
        composeRule.onNodeWithTag("wallet_card_uang_masuk_total", useUnmergedTree = true).assertTextEquals("Rp •••••••")
        composeRule.onNodeWithTag("wallet_card_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp •••••••")

        composeRule.onNodeWithTag("wallet_card_total_uang_value", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        // Total Uang = kemarin (265k) + hari ini (250k) = 515k (TANPA Uang Laci 900k!)
        composeRule.onNodeWithText("Gabungan semua dompet").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_total_uang_value", useUnmergedTree = true).assertTextEquals("Rp 515.000")
        composeRule.onNodeWithTag("wallet_card_uang_masuk_total", useUnmergedTree = true).assertTextEquals("Rp 250.000")
        composeRule.onNodeWithTag("wallet_card_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 110.000")
        composeRule.onNodeWithTag("wallet_card_qris_masuk", useUnmergedTree = true).assertTextEquals("Rp 55.000")
        composeRule.onNodeWithTag("wallet_card_transfer_masuk", useUnmergedTree = true).assertTextEquals("Rp 85.000")
        // Uang Laci tetap tampil di kartu Saldo Dompet secara terpisah
        composeRule.onNodeWithTag("wallet_card_row_uang_laci").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_uang_laci_masuk", useUnmergedTree = true).assertTextEquals("Rp 900.000")

        // Geser kanan ke Kemarin -> otomatis tersembunyi & ketiga kartu berubah ke posisi akhir kemarin!
        composeRule.onNodeWithTag("wallet_card_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        assertTrue(hideCount > 0)
        composeRule.onNodeWithTag("wallet_card_total_uang_value", useUnmergedTree = true).assertTextEquals("Rp •••••••")

        // Buka mata lagi di Kemarin -> cek semua angka sesuai akhir hari kemarin
        composeRule.onNodeWithTag("wallet_card_total_uang_value", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_card_total_uang_date", useUnmergedTree = true).assertTextContains("Kemarin", substring = true)
        composeRule.onNodeWithTag("wallet_card_copy_summary_button", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("wallet_card_total_uang_value", useUnmergedTree = true).assertTextEquals("Rp 265.000")
        composeRule.onNodeWithTag("wallet_card_uang_masuk_date", useUnmergedTree = true).assertTextContains("Kemarin", substring = true)
        composeRule.onNodeWithTag("wallet_card_uang_masuk_total", useUnmergedTree = true).assertTextEquals("Rp 265.000")
        composeRule.onNodeWithTag("wallet_card_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 220.000")
        composeRule.onNodeWithTag("wallet_card_qris_masuk", useUnmergedTree = true).assertTextEquals("Rp 45.000")
    }

    @Test
    fun stafRole_hidesTotalUangAndUangMasuk_onlyShowsTodaySaldoDompetWithoutSwipe() {
        val today = Formatters.todayDateKey()
        val yesterday = Formatters.shiftDateKey(today, -1)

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
                    showTotalUangCard = false,
                    showUangMasukCard = false,
                    onToggleBalances = {},
                    onHideBalances = {},
                    onOpenWalletDayTransactions = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithTag("wallet_card_total_uang_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_uang_masuk_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_dots").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_calendar_button").assertCountEquals(0)
        composeRule.onNodeWithText("Saldo Dompet").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet_card_date_label", useUnmergedTree = true).assertTextContains("Hari Ini", substring = true)

        composeRule.onNodeWithTag("wallet_card_pager").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_card_date_label", useUnmergedTree = true).assertTextContains("Hari Ini", substring = true)
        composeRule.onAllNodesWithText("Kemarin", substring = true).assertCountEquals(0)
    }

    @Test
    fun stafBeranda_showsTodayIncomeAndExpenseTotals() {
        val today = Formatters.todayDateKey()
        val list = listOf(
            tx("t1", today, TransactionType.PEMASUKAN, 120_000L, PaymentMethod.TUNAI),
            tx("t2", today, TransactionType.PEMASUKAN, 55_000L, PaymentMethod.QRIS),
            tx("t3", today, TransactionType.PENGELUARAN, 30_000L, PaymentMethod.TUNAI)
        )

        composeRule.setContent {
            KasWarungTheme {
                BerandaScreen(
                    userRole = UserRole.STAF,
                    summary = DashboardSummary(
                        wallets = WalletBalances(tunai = 90_000L, qris = 55_000L),
                        todayWallets = WalletBalances(tunai = 90_000L, qris = 55_000L),
                        pemasukanHariIni = 175_000L,
                        pengeluaranHariIni = 30_000L,
                        labaHariIni = 145_000L,
                        transaksiHariIniCount = 3,
                        transaksiTerbaru = list
                    ),
                    balancesVisible = false,
                    balanceCountdownSeconds = 0,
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
                    allTransactions = list,
                    hideRecentHistory = true
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithTag("wallet_card_total_uang_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("today_income_stat_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("laba_hari_ini_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("peak_day_hero_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("hero_total_uang_value", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onAllNodesWithTag("hero_uang_masuk_value", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithTag("hero_laba_hari_ini_value", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithTag("beranda_list").performScrollToNode(hasTestTag("today_expense_stat_card"))
        composeRule.onNodeWithTag("today_expense_stat_card").assertIsDisplayed()
        composeRule.onNodeWithText("Uang Keluar Hari Ini").assertIsDisplayed()
        composeRule.onNodeWithTag("today_expense_stat_value", useUnmergedTree = true).assertTextEquals("Rp 30.000")
    }

    @Test
    fun ceoAllBranches_rendersSeparateTotalUangPerBranch_andOneCombinedRowBelow() {
        val today = Formatters.todayDateKey()
        val c1 = Cabang(id = "cabang_1", nama = "Cabang 1")
        val c2 = Cabang(id = "cabang_2", nama = "Cabang 2")
        val mixedTx = listOf(
            tx("1", today, TransactionType.PEMASUKAN, 150_000L, PaymentMethod.TUNAI, cabangId = "cabang_1"),
            tx("2", today, TransactionType.PEMASUKAN, 250_000L, PaymentMethod.QRIS, cabangId = "cabang_2"),
            tx("3", today, TransactionType.PEMASUKAN, 700_000L, PaymentMethod.UANG_LACI, cabangId = "cabang_1")
        )

        composeRule.setContent {
            KasWarungTheme {
                BerandaScreen(
                    userRole = UserRole.CEO,
                    summary = DashboardSummary(
                        wallets = WalletBalances(tunai = 150_000L, qris = 250_000L),
                        todayWallets = WalletBalances(tunai = 150_000L, qris = 250_000L),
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

        // Total Uang, Uang Masuk, dan Laba Hari Ini hanya tampil SATU kali di kartu Ringkasan Keuangan
        composeRule.onAllNodesWithTag("hero_total_uang_value", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithTag("hero_uang_masuk_value", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithTag("hero_laba_hari_ini_value", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onNodeWithTag("hero_total_uang_value", useUnmergedTree = true).assertTextEquals("Rp 400.000")
        composeRule.onNodeWithTag("hero_uang_masuk_value", useUnmergedTree = true).assertTextEquals("Rp 400.000")
        composeRule.onNodeWithTag("hero_laba_hari_ini_value", useUnmergedTree = true).assertTextEquals("Rp 400.000")

        // Kartu lama dan baris gabungan lama tidak ada lagi di Beranda
        composeRule.onAllNodesWithTag("gabungan_semua_cabang_row").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_cabang_1_total_uang_value").assertCountEquals(0)
        composeRule.onAllNodesWithTag("wallet_card_cabang_2_total_uang_value").assertCountEquals(0)
        composeRule.onAllNodesWithTag("laba_hari_ini_card").assertCountEquals(0)
        composeRule.onAllNodesWithTag("peak_day_hero_card").assertCountEquals(0)

        // Mengetuk sub-kartu Laba Hari Ini membuka lembar rincian laba
        composeRule.onNodeWithTag("hero_laba_hari_ini_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("laba_detail_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("laba_breakdown_pemasukan", useUnmergedTree = true).assertTextEquals("Rp 400.000")
        composeRule.onNodeWithTag("laba_breakdown_laba", useUnmergedTree = true).assertTextEquals("Rp 400.000")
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
        composeRule.onNodeWithTag("uang_laci_open_tutup_kas_button").performClick()
        assertTrue(openedTutupKas)
    }

    @Test
    fun saldoDompet_showsNetBalanceAfterExpenses_forTunaiAndTransfer_andUpdatesTotalUang() {
        val today = Formatters.todayDateKey()
        val list = listOf(
            tx("inc_tunai", today, TransactionType.PEMASUKAN, 1_396_000L, PaymentMethod.TUNAI),
            tx("exp_tunai", today, TransactionType.PENGELUARAN, 600_000L, PaymentMethod.TUNAI),
            // Pindah Dana tidak boleh memengaruhi Masuk, Keluar, ataupun Laba Hari Ini
            tx("pindah", today, TransactionType.PENGELUARAN, 100_000L, PaymentMethod.TUNAI, PaymentMethod.QRIS, EntryKind.PINDAH_DANA)
        )

        // 1. Cek Tunai: Masuk 1.396.000, Keluar 600.000, Saldo utama 796.000
        val snapTunai = DailyWalletAnalytics.calculateSnapshotForDate(today, list)
        assertEquals(1_396_000L, snapTunai.tunai.masuk)
        assertEquals(600_000L, snapTunai.tunai.keluar)
        assertEquals(796_000L, snapTunai.tunai.saldo)
        assertEquals(796_000L, snapTunai.totalUang)
        assertEquals(1_396_000L, snapTunai.totalUangMasuk)
        assertEquals(796_000L, WarungViewModel.calculateDashboardSummary(list, today).labaHariIni)

        // 2. Ulangi dengan pengeluaran Transfer Rp250.000 (negatif -> -Rp 250.000)
        val withTransferExp = list + tx("exp_tf", today, TransactionType.PENGELUARAN, 250_000L, PaymentMethod.TRANSFER)
        val snapTf = DailyWalletAnalytics.calculateSnapshotForDate(today, withTransferExp)
        assertEquals(796_000L, snapTf.tunai.saldo)
        assertEquals(0L, snapTf.transfer.masuk)
        assertEquals(250_000L, snapTf.transfer.keluar)
        assertEquals(-250_000L, snapTf.transfer.saldo)
        assertEquals(546_000L, snapTf.totalUang)
        assertEquals(1_396_000L, snapTf.totalUangMasuk)
        assertEquals(546_000L, WarungViewModel.calculateDashboardSummary(withTransferExp, today).labaHariIni)

        // 3. Cek tampilan kartu di Compose UI
        composeRule.setContent {
            KasWarungTheme {
                SwipeableWalletCard(
                    allTransactions = withTransferExp,
                    drawerMovements = emptyList(),
                    balancesVisible = true,
                    balanceCountdownSeconds = 10,
                    canSwipeHistory = true,
                    showTotalUangCard = true,
                    showUangMasukCard = true,
                    onToggleBalances = {},
                    onHideBalances = {},
                    onOpenWalletDayTransactions = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallet_card_total_uang_value", useUnmergedTree = true).assertTextEquals("Rp 546.000")
        composeRule.onNodeWithTag("wallet_card_uang_masuk_total", useUnmergedTree = true).assertTextEquals("Rp 1.396.000")
        composeRule.onNodeWithTag("wallet_card_tunai_saldo", useUnmergedTree = true).assertTextEquals("Rp 796.000")
        composeRule.onNodeWithTag("wallet_card_tunai_masuk", useUnmergedTree = true).assertTextEquals("Rp 1.396.000")
        composeRule.onNodeWithTag("wallet_card_tunai_keluar", useUnmergedTree = true).assertTextEquals("Rp 600.000")
        composeRule.onNodeWithTag("wallet_card_transfer_saldo", useUnmergedTree = true).assertTextEquals("-Rp 250.000")
        composeRule.onNodeWithTag("wallet_card_transfer_keluar", useUnmergedTree = true).assertTextEquals("Rp 250.000")
    }

    @Test
    fun midnightRollover_resetsLabaHariIniAndDailyWalletsToZero() {
        val day1 = "2026-12-22"
        val day2 = "2026-12-23"
        val transactions = listOf(
            tx("inc1", day1, TransactionType.PEMASUKAN, 500_000L, PaymentMethod.TUNAI),
            tx("exp1", day1, TransactionType.PENGELUARAN, 150_000L, PaymentMethod.TUNAI)
        )

        // 1. Cek kalkulasi tepat sebelum & sesudah 00:00 WIB
        val summaryDay1 = WarungViewModel.calculateDashboardSummary(transactions, day1)
        val summaryDay2 = WarungViewModel.calculateDashboardSummary(transactions, day2)
        assertEquals(350_000L, summaryDay1.labaHariIni)
        assertEquals(0L, summaryDay2.labaHariIni)
        assertEquals(0L, summaryDay2.pemasukanHariIni)
        assertEquals(0L, summaryDay2.pengeluaranHariIni)
        assertEquals(0, summaryDay2.transaksiHariIniCount)

        val snapDay2 = DailyWalletAnalytics.calculateSnapshotForDate(day2, transactions)
        assertEquals(0L, snapDay2.tunai.saldo)
        assertEquals(0L, snapDay2.totalUangMasuk)
        assertEquals(350_000L, snapDay2.totalUang)

        // 2. Cek timer Jakarta midnight tepat di 23:59:00 WIB -> tunggu ~60 detik (+50ms buffer)
        val tz = java.util.TimeZone.getTimeZone("Asia/Jakarta")
        val cal = java.util.Calendar.getInstance(tz).apply {
            set(2026, java.util.Calendar.DECEMBER, 22, 23, 59, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val waitMs = Formatters.millisUntilNextJakartaMidnight(cal.timeInMillis)
        assertEquals(60_050L, waitMs)

        // 3. Cek tampilan Beranda langsung tereset saat todayDateKey berganti ke day2
        val activeDateState = androidx.compose.runtime.mutableStateOf(day1)
        composeRule.setContent {
            val activeToday = activeDateState.value
            val summary = WarungViewModel.calculateDashboardSummary(transactions, activeToday)
            KasWarungTheme {
                BerandaScreen(
                    userRole = UserRole.STAF,
                    summary = summary,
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
                    allTransactions = transactions,
                    todayDateKey = activeToday
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("beranda_list").performScrollToNode(hasTestTag("hero_laba_hari_ini_card"))
        composeRule.onNodeWithTag("hero_laba_hari_ini_value", useUnmergedTree = true).assertTextEquals("Rp 350.000")
        composeRule.onNodeWithTag("beranda_list").performScrollToNode(hasTestTag("wallet_card_pager"))
        composeRule.onNodeWithTag("wallet_card_tunai_saldo", useUnmergedTree = true).assertTextEquals("Rp 350.000")

        // Jam 00:00 WIB lewat -> ganti hari ke day2
        composeRule.runOnIdle { activeDateState.value = day2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("beranda_list").performScrollToNode(hasTestTag("hero_laba_hari_ini_card"))
        composeRule.onNodeWithTag("hero_laba_hari_ini_value", useUnmergedTree = true).assertTextEquals("Rp 0")
        composeRule.onNodeWithTag("beranda_list").performScrollToNode(hasTestTag("wallet_card_pager"))
        composeRule.onNodeWithTag("wallet_card_tunai_saldo", useUnmergedTree = true).assertTextEquals("Rp 0")
    }

    @Test
    fun mergeFullTransactions_preservesOlderIncomeBeyond180Window_andRecentEditsWin() {
        val olderDate = "2026-12-01"
        val newerDate = "2026-12-25"
        // Simulasi 220 transaksi: 40 transaksi awal berpendapatan besar + 180 transaksi baru lebih kecil
        val older = (1..40).map { i ->
            tx(
                id = "old_$i",
                dateKey = olderDate,
                type = TransactionType.PEMASUKAN,
                amount = 50_000L,
                payment = PaymentMethod.TUNAI
            ).copy(transactionAtMillis = 1_000L + i)
        }
        val recent = (1..180).map { i ->
            tx(
                id = "new_$i",
                dateKey = newerDate,
                type = TransactionType.PEMASUKAN,
                amount = 10_000L,
                payment = PaymentMethod.QRIS
            ).copy(transactionAtMillis = 5_000L + i)
        }
        // Tambahkan 1 ID overlap yang diedit di recent (dari 50_000 -> 75_000)
        val editedOverlap = older.last().copy(amount = 75_000L, grossAmount = 75_000L)
        val recentWithOverlap = recent + editedOverlap

        // Jika hanya memakai 180 transaksi terbaru, Total Uang kehilangan Rp 1.950.000!
        val truncatedTotal = DailyWalletAnalytics.calculateSnapshotForDate(newerDate, recent).totalUang
        assertEquals(1_800_000L, truncatedTotal)

        // Setelah digabung dengan ledger riwayat lama, seluruh saldo terjaga tanpa duplikasi ID
        val merged = DailyWalletAnalytics.mergeFullTransactions(older, recentWithOverlap)
        assertEquals(220, merged.size)
        val fullSnap = DailyWalletAnalytics.calculateSnapshotForDate(newerDate, merged)
        val expectedTunai = (39 * 50_000L) + 75_000L
        val expectedQris = 180 * 10_000L
        assertEquals(expectedTunai, fullSnap.cumulativeWallets.tunai)
        assertEquals(expectedQris, fullSnap.cumulativeWallets.qris)
        assertEquals(expectedTunai + expectedQris, fullSnap.totalUang)
    }

    @Test
    fun calculateWalletBalances_ignoresMalformedPindahDanaWithoutTarget() {
        val list = listOf(
            tx("inc", "2026-12-25", TransactionType.PEMASUKAN, 500_000L, PaymentMethod.TUNAI),
            // PINDAH_DANA rusak tanpa targetPaymentMethod tidak boleh menghilangkan uang
            tx(
                id = "bad_move",
                dateKey = "2026-12-25",
                type = TransactionType.PENGELUARAN,
                amount = 200_000L,
                payment = PaymentMethod.TUNAI,
                targetPayment = null,
                entryKind = EntryKind.PINDAH_DANA
            ),
            // PINDAH_DANA normal tetap memindahkan antar dompet dengan total tetap
            tx(
                id = "good_move",
                dateKey = "2026-12-25",
                type = TransactionType.PENGELUARAN,
                amount = 100_000L,
                payment = PaymentMethod.TUNAI,
                targetPayment = PaymentMethod.TRANSFER,
                entryKind = EntryKind.PINDAH_DANA
            )
        )
        val wallets = WarungViewModel.calculateWalletBalances(list)
        assertEquals(400_000L, wallets.tunai)
        assertEquals(100_000L, wallets.rekening)
        assertEquals(500_000L, wallets.total)
    }
}

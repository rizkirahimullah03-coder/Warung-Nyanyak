package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.auth.PinVerifyResult
import com.example.auth.StaffModeManager
import com.example.auth.StaffModeState
import com.example.model.CashClosingRecord
import com.example.model.EntryKind
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.model.WarungUser
import com.example.ui.components.AccessManagerSheet
import com.example.ui.components.KasirOrdersSheet
import com.example.ui.components.StaffModeBadgePill
import com.example.ui.components.StaffModePinSetupDialog
import com.example.ui.components.StaffModeUnlockDialog
import com.example.ui.components.TransactionRowCard
import com.example.ui.screens.BerandaScreen
import com.example.ui.screens.KelolaScreen
import com.example.ui.screens.KelolaSubTab
import com.example.ui.screens.TutupKasSection
import com.example.ui.theme.KasWarungTheme
import com.example.util.Formatters
import com.example.viewmodel.DashboardSummary
import com.example.viewmodel.WalletBalances
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class StaffModeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun staffModeManager_hashesPin_locksAfterFiveFailures_andPersistsAcrossRestart() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsName = "test_staff_mode_prefs_1"
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().commit()

        var fakeNow = 1_700_000_000_000L
        val manager = StaffModeManager(
            context = context,
            userEmail = "ceo@warung.test",
            clockMillis = { fakeNow },
            prefsName = prefsName
        )

        assertFalse(manager.state.value.hasPin)
        assertFalse(manager.activateStaffMode())

        // PIN bukan 6 angka ditolak
        assertTrue(manager.setPin("12345").isFailure)
        assertTrue(manager.setPin("12ab56").isFailure)

        // PIN valid disimpan dalam bentuk hash (tidak pernah plaintext)
        assertTrue(manager.setPin("482910").isSuccess)
        val rawHash = manager.rawStoredHashForVerification()
        assertNotNull(rawHash)
        assertFalse(rawHash!!.contains("482910"))

        val allPrefsValues = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).all.values.joinToString("|")
        assertFalse(allPrefsValues.contains("482910"))

        // Aktifkan Mode Staf dan pastikan tetap aktif jika aplikasi ditutup lalu dibuka lagi
        assertTrue(manager.activateStaffMode())
        val reopened = StaffModeManager(
            context = context,
            userEmail = "ceo@warung.test",
            clockMillis = { fakeNow },
            prefsName = prefsName
        )
        assertTrue(reopened.state.value.hasPin)
        assertTrue(reopened.state.value.isActive)

        // Salah 4 kali mengurangi sisa percobaan
        for (i in 1..4) {
            val res = reopened.verifyPinAndExitStaffMode("000000")
            assertTrue(res is PinVerifyResult.Invalid)
            assertEquals(5 - i, (res as PinVerifyResult.Invalid).remainingAttempts)
        }

        // Salah ke-5 mengunci 5 menit secara persisten
        val lockRes = reopened.verifyPinAndExitStaffMode("000000")
        assertTrue(lockRes is PinVerifyResult.LockedOut)
        assertEquals(300L, (lockRes as PinVerifyResult.LockedOut).remainingSeconds)

        // Buka ulang instance saat terkunci -> tetap terkunci, PIN benar pun ditolak
        val reopenedWhileLocked = StaffModeManager(
            context = context,
            userEmail = "ceo@warung.test",
            clockMillis = { fakeNow + 60_000L },
            prefsName = prefsName
        )
        assertTrue(reopenedWhileLocked.state.value.isLockedOut(fakeNow + 60_000L))
        assertTrue(reopenedWhileLocked.verifyPinAndExitStaffMode("482910") is PinVerifyResult.LockedOut)

        // Setelah 5 menit berlalu, lockout otomatis terbuka dan PIN benar keluar dari Mode Staf
        fakeNow += StaffModeManager.LOCKOUT_DURATION_MILLIS + 1_000L
        assertEquals(PinVerifyResult.Success, reopenedWhileLocked.verifyPinAndExitStaffMode("482910"))
        assertFalse(reopenedWhileLocked.state.value.isActive)

        // Ganti PIN memvalidasi PIN lama dan memperbarui hash
        assertTrue(reopenedWhileLocked.changePin("111111", "654321") is PinVerifyResult.Invalid)
        assertEquals(PinVerifyResult.Success, reopenedWhileLocked.changePin("482910", "654321"))
        val updatedHash = reopenedWhileLocked.rawStoredHashForVerification()
        assertFalse(updatedHash!!.contains("654321"))
        assertFalse(updatedHash == rawHash)

        // Pengaturan "Selalu mulai di Mode Staf" otomatis mengaktifkan Mode Staf saat app dibuka
        assertTrue(reopenedWhileLocked.setAlwaysStartInStaffMode(true))
        val alwaysStartReopen = StaffModeManager(
            context = context,
            userEmail = "ceo@warung.test",
            clockMillis = { fakeNow },
            prefsName = prefsName
        )
        assertTrue(alwaysStartReopen.state.value.alwaysStartInStaffMode)
        assertTrue(alwaysStartReopen.state.value.isActive)
        assertEquals(PinVerifyResult.Success, alwaysStartReopen.verifyPinAndExitStaffMode("654321"))
        assertFalse(alwaysStartReopen.state.value.isActive)
    }

    @Test
    fun pinSetupDialog_validatesMismatch_andSavesSixDigitPin() {
        var savedPin: String? = null
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            KasWarungTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    StaffModePinSetupDialog(
                        onSavePin = { savedPin = it },
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("staff_pin_setup_input").performTextInput("123456")
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("staff_pin_setup_confirm_input").performTextInput("654321")
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("staff_pin_setup_save_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("staff_pin_setup_error").assertIsDisplayed()
        composeRule.onNodeWithText("Konfirmasi PIN tidak sama.").assertIsDisplayed()

        composeRule.onNodeWithTag("staff_pin_setup_input").performTextReplacement("246810")
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("staff_pin_setup_confirm_input").performTextReplacement("246810")
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.onNodeWithTag("staff_pin_setup_save_button").performClick()
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals("246810", savedPin)
    }

    @Test
    fun unlockDialog_showsLockoutBanner_andDisablesSubmitWhenLocked() {
        val futureLock = System.currentTimeMillis() + 180_000L
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            KasWarungTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    StaffModeUnlockDialog(
                        targetRoleLabel = "CEO",
                        state = StaffModeState(
                            hasPin = true,
                            isActive = true,
                            failedAttempts = 5,
                            lockoutUntilMillis = futureLock
                        ),
                        biometricAvailable = true,
                        onVerifyPin = { PinVerifyResult.LockedOut(futureLock, 180L) },
                        onRequestBiometric = {},
                        onRefreshLockout = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithTag("staff_pin_lockout_banner").assertIsDisplayed()
        composeRule.onNodeWithText("PIN terkunci sementara").assertIsDisplayed()
        composeRule.onNodeWithTag("staff_unlock_submit_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("staff_unlock_biometric_button").assertDoesNotExist()
    }

    @Test
    fun badges_andViaStaffMode_appearOnHeaderTransactionOrderAndClosing() {
        val today = Formatters.todayDateKey()
        val tx = WarungTransaction(
            id = "tx_staff_mode_1",
            entryKind = EntryKind.OPERASIONAL.value,
            type = TransactionType.PEMASUKAN.value,
            amount = 25_000L,
            grossAmount = 25_000L,
            category = "Makanan",
            paymentMethod = "Tunai",
            createdByName = "Rizki CEO",
            createdByRole = UserRole.CEO.value,
            viaStaffMode = true,
            dateKey = today,
            transactionAtMillis = System.currentTimeMillis()
        )
        val order = SalesOrder(
            id = "ord_staff_mode_1",
            receiptNumber = "WN-900",
            status = OrderStatus.DRAFT.value,
            orderType = OrderType.MAKAN_DI_TEMPAT.value,
            tableNumber = "2",
            subtotal = 25_000L,
            finalTotal = 25_000L,
            cashierName = "Rizki CEO",
            cashierRole = UserRole.CEO.value,
            viaStaffMode = true,
            dateKey = today,
            orderAtMillis = System.currentTimeMillis()
        )
        val closing = CashClosingRecord(
            id = "cls_staff_mode_1",
            dateKey = today,
            openingCash = 100_000L,
            cashInToday = 50_000L,
            cashOutToday = 0L,
            expectedCash = 150_000L,
            actualCash = 150_000L,
            difference = 0L,
            createdByName = "Rizki CEO",
            viaStaffMode = true,
            recordedAtMillis = System.currentTimeMillis()
        )
        val step = mutableIntStateOf(0)

        composeRule.setContent {
            val current by step
            KasWarungTheme {
                when (current) {
                    0 -> Column {
                        StaffModeBadgePill()
                        TransactionRowCard(
                            transaction = tx,
                            canEditOrDelete = true
                        )
                    }
                    1 -> KasirOrdersSheet(
                        userRole = UserRole.CEO,
                        orders = listOf(order),
                        onResumeDraft = {},
                        onPrintOrder = {},
                        onCancelOrReturnOrder = { _, _, _ -> },
                        onDismiss = {}
                    )
                    else -> TutupKasSection(
                        canViewFullHistory = true,
                        todayDateKey = today,
                        cashInToday = 50_000L,
                        cashOutToday = 0L,
                        history = listOf(closing),
                        isSaving = false,
                        onSaveClosing = { _, _, _, _, _, _, _ -> },
                        onPrintClosing = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("header_staff_mode_badge").assertIsDisplayed()
        composeRule.onNodeWithText("Mode Staf").assertIsDisplayed()
        composeRule.onNodeWithText("via Mode Staf").assertIsDisplayed()

        composeRule.runOnIdle { step.intValue = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("via Mode Staf").assertIsDisplayed()

        composeRule.runOnIdle { step.intValue = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("via Mode Staf").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun kelolaScreen_andBeranda_andSettings_enforceStaffModeVisibility() {
        var enterClicked = false
        var exitClicked = false
        var alwaysStartToggled: Boolean? = null
        val step = mutableIntStateOf(0)

        val tx = WarungTransaction(
            id = "tx_hidden_1",
            entryKind = EntryKind.OPERASIONAL.value,
            type = TransactionType.PEMASUKAN.value,
            amount = 15_000L,
            category = "Makanan",
            paymentMethod = "Tunai",
            note = "Rahasia Riwayat",
            dateKey = Formatters.todayDateKey(),
            transactionAtMillis = System.currentTimeMillis()
        )

        composeRule.setContent {
            val current by step
            KasWarungTheme {
                when (current) {
                    0 -> KelolaScreen(
                        userRole = UserRole.CEO,
                        darkMode = false,
                        selectedTab = KelolaSubTab.TUTUP_KAS,
                        onSelectTab = {},
                        onToggleDarkMode = {},
                        onOpenAccountManager = {},
                        todayTunaiInOut = 0L to 0L,
                        cashClosings = emptyList(),
                        debts = emptyList(),
                        allTransactions = emptyList(),
                        categories = emptyList(),
                        platforms = emptyList(),
                        activityLogs = emptyList(),
                        isSaving = false,
                        onSaveCashClosing = { _, _, _, _, _, _, _ -> },
                        onPrintCashClosing = {},
                        onAddDebt = { _, _, _, _, _, _, _, _, _ -> },
                        onRecordDebtPayment = { _, _, _, _, _ -> },
                        onDeleteDebt = {},
                        onPrintDebt = {},
                        onTransfer = { _, _, _, _, _, _ -> },
                        onPersonalCash = { _, _, _, _, _, _ -> },
                        onPrintTransaction = {},
                        onDeleteTransaction = {},
                        onAddCategory = { _, _ -> },
                        onUpdateCategory = { _, _, _ -> },
                        onAddPlatform = {},
                        onUpdatePlatform = { _, _, _ -> },
                        menus = emptyList(),
                        menuCosts = emptyMap(),
                        menuCategories = emptyList(),
                        visibleMenuCategories = emptyList(),
                        onAddMenuCategory = { _, _ -> },
                        onUpdateMenuCategory = { _, _, _ -> },
                        onSaveMenu = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                        onToggleMenuAvailability = {},
                        onToggleMenuFavorite = {},
                        onToggleMenuBestSeller = {},
                        onDeleteMenu = {},
                        canUseStaffMode = true,
                        isStaffModeActive = false,
                        realRoleLabel = "CEO",
                        onEnterStaffMode = { enterClicked = true },
                        onExitStaffMode = { exitClicked = true }
                    )
                    1 -> KelolaScreen(
                        userRole = UserRole.STAF,
                        darkMode = false,
                        selectedTab = KelolaSubTab.TUTUP_KAS,
                        onSelectTab = {},
                        onToggleDarkMode = {},
                        onOpenAccountManager = {},
                        todayTunaiInOut = 0L to 0L,
                        cashClosings = emptyList(),
                        debts = emptyList(),
                        allTransactions = emptyList(),
                        categories = emptyList(),
                        platforms = emptyList(),
                        activityLogs = emptyList(),
                        isSaving = false,
                        onSaveCashClosing = { _, _, _, _, _, _, _ -> },
                        onPrintCashClosing = {},
                        onAddDebt = { _, _, _, _, _, _, _, _, _ -> },
                        onRecordDebtPayment = { _, _, _, _, _ -> },
                        onDeleteDebt = {},
                        onPrintDebt = {},
                        onTransfer = { _, _, _, _, _, _ -> },
                        onPersonalCash = { _, _, _, _, _, _ -> },
                        onPrintTransaction = {},
                        onDeleteTransaction = {},
                        onAddCategory = { _, _ -> },
                        onUpdateCategory = { _, _, _ -> },
                        onAddPlatform = {},
                        onUpdatePlatform = { _, _, _ -> },
                        menus = emptyList(),
                        menuCosts = emptyMap(),
                        menuCategories = emptyList(),
                        visibleMenuCategories = emptyList(),
                        onAddMenuCategory = { _, _ -> },
                        onUpdateMenuCategory = { _, _, _ -> },
                        onSaveMenu = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                        onToggleMenuAvailability = {},
                        onToggleMenuFavorite = {},
                        onToggleMenuBestSeller = {},
                        onDeleteMenu = {},
                        canUseStaffMode = true,
                        isStaffModeActive = true,
                        realRoleLabel = "CEO",
                        onEnterStaffMode = { enterClicked = true },
                        onExitStaffMode = { exitClicked = true }
                    )
                    2 -> BerandaScreen(
                        userRole = UserRole.STAF,
                        summary = DashboardSummary(
                            wallets = WalletBalances(tunai = 15_000L),
                            todayWallets = WalletBalances(tunai = 15_000L),
                            pemasukanHariIni = 15_000L,
                            pengeluaranHariIni = 0L,
                            labaHariIni = 15_000L,
                            transaksiHariIniCount = 1,
                            transaksiTerbaru = listOf(tx)
                        ),
                        balancesVisible = true,
                        balanceCountdownSeconds = 60,
                        onToggleBalances = {},
                        onAddPemasukan = {},
                        onAddPengeluaran = {},
                        onEditTransaction = {},
                        onSoftDeleteTransaction = {},
                        onPrintTransaction = {},
                        onViewPhoto = {},
                        onSeeAllHistory = {},
                        onOpenKasir = {},
                        onOpenKelolaTab = {},
                        hideRecentHistory = true
                    )
                    else -> AccessManagerSheet(
                        currentUserName = "Rizki CEO",
                        currentUserEmail = "ceo@warung.test",
                        currentRole = UserRole.CEO,
                        users = listOf(
                            WarungUser(
                                id = "ceo@warung.test",
                                email = "ceo@warung.test",
                                role = UserRole.CEO.value,
                                displayName = "Rizki CEO",
                                active = true
                            )
                        ),
                        darkMode = false,
                        isSaving = false,
                        onToggleDarkMode = {},
                        onSaveUserRole = { _, _, _, _ -> },
                        onRemoveUser = {},
                        onSignOut = {},
                        staffModeState = StaffModeState(hasPin = true, isActive = false, alwaysStartInStaffMode = false),
                        onEnterStaffMode = {},
                        onManageStaffPin = {},
                        onToggleAlwaysStartStaffMode = { alwaysStartToggled = it },
                        onDismiss = {}
                    )
                }
            }
        }

        // 0: CEO normal -> tombol "Ganti ke Mode Staf" tampil di Lainnya
        composeRule.onNodeWithTag("lainnya_staff_mode_button").assertIsDisplayed().performClick()
        assertTrue(enterClicked)

        // 1: Saat Mode Staf aktif -> tombol kembali ke CEO tampil, tab Menu Produk tidak ada
        composeRule.runOnIdle { step.intValue = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lainnya_exit_staff_mode_button").assertIsDisplayed().performClick()
        assertTrue(exitClicked)
        composeRule.onNodeWithTag("kelola_tab_menu_produk").assertDoesNotExist()
        assertEquals(0, composeRule.onAllNodesWithText("Kelola Akun & Peran").fetchSemanticsNodes().size)

        // 2: Beranda dengan hideRecentHistory = true menyembunyikan riwayat transaksi hari ini
        composeRule.runOnIdle { step.intValue = 2 }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithText("Catatan Hari Ini").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("Rahasia Riwayat").fetchSemanticsNodes().size)

        // 3: Pengaturan CEO menampilkan toggle "Selalu mulai di Mode Staf" & tombol PIN
        composeRule.runOnIdle { step.intValue = 3 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("always_start_staff_mode_switch").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(true, alwaysStartToggled)
        composeRule.onNodeWithTag("manage_staff_mode_pin_button").performScrollTo().assertIsDisplayed()
    }
}

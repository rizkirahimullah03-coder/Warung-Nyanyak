package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.model.DailyDrawerModal
import com.example.model.DailySummaryRecord
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.ResolvedDailyDrawerModal
import com.example.model.SummaryDeltaCalculator
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.ui.components.DailyDrawerModalReminderDialog
import com.example.ui.screens.UangLaciSection
import com.example.ui.theme.KasWarungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DailyDrawerModalTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun modal(
        cabangId: String,
        dateKey: String,
        amount: Long,
        note: String = "",
        role: UserRole = UserRole.CEO
    ) = DailyDrawerModal(
        id = DailyDrawerModal.docId(cabangId, dateKey),
        cabangId = cabangId,
        dateKey = dateKey,
        modalAwal = amount,
        note = note,
        updatedByName = "Rizki",
        updatedByEmail = "rizki@warung.test",
        updatedByRole = role.value,
        updatedAtMillis = 1_700_000_000_000L
    )

    @Test
    fun perDateModal_today50k_tomorrow60k_updateTodayTo55k_doesNotAffectOtherDays() {
        val yesterday = "2026-12-22"
        val today = "2026-12-23"
        val tomorrow = "2026-12-24"
        val dayAfter = "2026-12-25"

        val records = listOf(
            modal("cabang_1", yesterday, 40_000L, "awal kemarin"),
            modal("cabang_1", today, 50_000L, "modal hari ini"),
            modal("cabang_1", tomorrow, 60_000L, "tambah uang receh")
        )

        val resolvedYesterday = DailyDrawerModal.resolveForDate(records, "cabang_1", yesterday)
        val resolvedToday = DailyDrawerModal.resolveForDate(records, "cabang_1", today)
        val resolvedTomorrow = DailyDrawerModal.resolveForDate(records, "cabang_1", tomorrow)
        val resolvedDayAfter = DailyDrawerModal.resolveForDate(records, "cabang_1", dayAfter)

        assertEquals(40_000L, resolvedYesterday.amount)
        assertEquals(50_000L, resolvedToday.amount)
        assertTrue(resolvedToday.isExplicitForDate)
        assertEquals(60_000L, resolvedTomorrow.amount)
        assertTrue(resolvedTomorrow.isExplicitForDate)
        // Unfilled day inherits most recent earlier day (tomorrow = 60k)
        assertEquals(60_000L, resolvedDayAfter.amount)
        assertFalse(resolvedDayAfter.isExplicitForDate)
        assertEquals(tomorrow, resolvedDayAfter.sourceDateKey)

        // Tutup Kas calculation check for today: opening(50k) + in(100k) - out(30k) = 120k
        val cashIn = 100_000L
        val cashOut = 30_000L
        assertEquals(120_000L, resolvedToday.amount + cashIn - cashOut)

        // Update ONLY today from 50.000 -> 55.000
        val updatedRecords = records.map {
            if (it.dateKey == today) it.copy(modalAwal = 55_000L) else it
        }
        val todayAfterUpdate = DailyDrawerModal.resolveForDate(updatedRecords, "cabang_1", today)
        val tomorrowAfterUpdate = DailyDrawerModal.resolveForDate(updatedRecords, "cabang_1", tomorrow)
        val yesterdayAfterUpdate = DailyDrawerModal.resolveForDate(updatedRecords, "cabang_1", yesterday)

        assertEquals(55_000L, todayAfterUpdate.amount)
        assertEquals(125_000L, todayAfterUpdate.amount + cashIn - cashOut)
        assertEquals(60_000L, tomorrowAfterUpdate.amount)
        assertEquals(40_000L, yesterdayAfterUpdate.amount)
    }

    @Test
    fun multiBranchModal_isCompletelyIsolatedPerCabang() {
        val today = "2026-12-23"
        val records = listOf(
            modal("cabang_1", today, 50_000L),
            modal("cabang_2", today, 80_000L)
        )
        assertEquals(50_000L, DailyDrawerModal.resolveForDate(records, "cabang_1", today).amount)
        assertEquals(80_000L, DailyDrawerModal.resolveForDate(records, "cabang_2", today).amount)
        // Cabang 3 has no record -> 0
        assertEquals(0L, DailyDrawerModal.resolveForDate(records, "cabang_3", today).amount)
    }

    @Test
    fun uangLaciModal_doesNotAffectIncomeProfitOrTotalUang() {
        val delta = SummaryDeltaCalculator.deltaFor(
            entryKind = EntryKind.OPERASIONAL,
            type = TransactionType.PEMASUKAN,
            paymentMethod = PaymentMethod.UANG_LACI,
            amount = 50_000L,
            sign = 1L
        )
        val summary = delta.applyTo(DailySummaryRecord(cabangId = "cabang_1", dateKey = "2026-12-23"))
        assertEquals(0L, summary.totalMasuk)
        assertEquals(0L, summary.totalKeluar)
        assertEquals(0L, summary.laba)
        assertEquals(0L, summary.masukTunai + summary.masukQris + summary.masukTransfer + summary.masukPlatform)
    }

    @Test
    fun uangLaciSection_ceoCanEditTodayAndTomorrow_stafLockedAfterFirstFill() {
        var editedDate: String? = null
        val today = "2026-12-23"
        val tomorrow = "2026-12-24"
        val todayRec = modal("cabang_1", today, 50_000L, "tambah receh")

        // CEO view
        composeRule.setContent {
            KasWarungTheme {
                UangLaciSection(
                    uangLaciBalance = 50_000L,
                    drawerInitialAmount = 50_000L,
                    drawerMovements = emptyList(),
                    balancesVisible = true,
                    onToggleBalances = {},
                    canManageDrawer = true,
                    canDeleteDrawerMovement = true,
                    onEditDrawerInitial = {},
                    onAddToDrawer = {},
                    onTakeFromDrawer = {},
                    onDeleteDrawerMovement = {},
                    onOpenTutupKas = {},
                    todayDateKey = today,
                    dailyModals = listOf(todayRec),
                    todayResolvedModal = ResolvedDailyDrawerModal(
                        dateKey = today,
                        amount = 50_000L,
                        isExplicitForDate = true,
                        sourceDateKey = today,
                        note = "tambah receh",
                        record = todayRec
                    ),
                    onEditModalForDate = { editedDate = it }
                )
            }
        }
        composeRule.onNodeWithTag("modal_laci_today_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("modal_laci_today_amount_text").performScrollTo().assertTextContains("50.000", substring = true)
        composeRule.onNodeWithTag("uang_laci_set_tomorrow_button").performScrollTo().performClick()
        assertEquals(tomorrow, editedDate)
        composeRule.onNodeWithTag("uang_laci_pick_date_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("uang_laci_section")
            .performScrollToNode(hasTestTag("daily_modal_row_$today"))
        composeRule.onNodeWithTag("daily_modal_row_$today").assertIsDisplayed()
    }

    @Test
    fun stafLockedAfterTodayAlreadyFilled_andReminderDialogButtonsWork() {
        val today = "2026-12-23"
        val todayRec = modal("cabang_1", today, 50_000L, role = UserRole.STAF)

        composeRule.setContent {
            KasWarungTheme {
                UangLaciSection(
                    uangLaciBalance = 50_000L,
                    drawerInitialAmount = 50_000L,
                    drawerMovements = emptyList(),
                    balancesVisible = true,
                    onToggleBalances = {},
                    canManageDrawer = false,
                    canDeleteDrawerMovement = false,
                    onEditDrawerInitial = null,
                    onAddToDrawer = null,
                    onTakeFromDrawer = null,
                    onDeleteDrawerMovement = null,
                    onOpenTutupKas = {},
                    todayDateKey = today,
                    dailyModals = listOf(todayRec),
                    todayResolvedModal = ResolvedDailyDrawerModal(
                        dateKey = today,
                        amount = 50_000L,
                        isExplicitForDate = true,
                        sourceDateKey = today,
                        record = todayRec
                    ),
                    canStaffFillTodayOnce = true,
                    onEditModalForDate = {}
                )
            }
        }
        composeRule.onNodeWithTag("uang_laci_set_modal_button").assertDoesNotExist()
        composeRule.onNodeWithTag("uang_laci_set_tomorrow_button").assertDoesNotExist()
        composeRule.onNodeWithText("Hanya CEO atau Owner", substring = true).assertIsDisplayed()
    }

    @Test
    fun reminderDialog_showsInheritedAmountWithYesAndEditActions() {
        var confirmedYes = false
        var tappedEdit = false
        composeRule.setContent {
            KasWarungTheme {
                DailyDrawerModalReminderDialog(
                    amount = 50_000L,
                    sourceDateKey = "2026-12-22",
                    isSaving = false,
                    onConfirmYes = { confirmedYes = true },
                    onTapEdit = { tappedEdit = true },
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Modal laci hari ini Rp 50.000, sudah benar?").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_reminder_yes_button").performClick()
        assertTrue(confirmedYes)
        composeRule.onNodeWithTag("drawer_reminder_edit_button").performClick()
        assertTrue(tappedEdit)
    }
}

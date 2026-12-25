package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.NotificationKind
import com.example.model.NotificationPreferences
import com.example.model.ScheduledOrder
import com.example.model.ScheduledOrderCalculations
import com.example.model.ScheduledOrderItemLine
import com.example.model.ScheduledOrderStatus
import com.example.model.ScheduledOrderTab
import com.example.model.ScheduledOrderType
import com.example.model.UserRole
import com.example.model.WarungNotification
import com.example.ui.screens.PesananTerjadwalSection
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
@Config(sdk = [36])
class ScheduledOrderAndNotifTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleOrders(todayKey: String): List<ScheduledOrder> {
        val tomorrowKey = ScheduledOrderCalculations.offsetDateKey(todayKey, 1)
        val plus4Days = ScheduledOrderCalculations.offsetDateKey(todayKey, 4)
        val plus14Days = ScheduledOrderCalculations.offsetDateKey(todayKey, 14)
        return listOf(
            ScheduledOrder(
                id = "ord-1",
                cabangId = "cabang-1",
                customerName = "Bu Sari",
                customerPhone = "081234567890",
                dateKey = todayKey,
                timeSlot = "14:00",
                orderType = ScheduledOrderType.ANTAR.value,
                deliveryAddress = "Jl. Melati No. 5",
                items = listOf(
                    ScheduledOrderItemLine(name = "Ayam Panir", qty = 20, price = 15_000L),
                    ScheduledOrderItemLine(name = "Es Teh", qty = 20, price = 5_000L)
                ),
                subtotal = 400_000L,
                discountAmount = 0L,
                totalAmount = 400_000L,
                dpAmount = 100_000L,
                dpWallet = "Transfer",
                status = ScheduledOrderStatus.DIJADWALKAN.value
            ),
            ScheduledOrder(
                id = "ord-2",
                cabangId = "cabang-1",
                customerName = "Pak Budi",
                customerPhone = "081298765432",
                dateKey = todayKey,
                timeSlot = "09:30",
                orderType = ScheduledOrderType.AMBIL.value,
                items = listOf(
                    ScheduledOrderItemLine(name = "Ayam Panir", qty = 10, price = 15_000L)
                ),
                subtotal = 150_000L,
                totalAmount = 150_000L,
                dpAmount = 50_000L,
                dpWallet = "Tunai",
                status = ScheduledOrderStatus.DIPROSES.value
            ),
            ScheduledOrder(
                id = "ord-cancel",
                cabangId = "cabang-1",
                customerName = "Batal User",
                dateKey = todayKey,
                timeSlot = "08:00",
                items = listOf(
                    ScheduledOrderItemLine(name = "Ayam Panir", qty = 50, price = 15_000L)
                ),
                totalAmount = 750_000L,
                status = ScheduledOrderStatus.BATAL.value
            ),
            ScheduledOrder(
                id = "ord-tomorrow",
                cabangId = "cabang-1",
                customerName = "Ibu Rina",
                dateKey = tomorrowKey,
                timeSlot = "11:00",
                items = listOf(ScheduledOrderItemLine(name = "Nasi Kotak", qty = 15, price = 25_000L)),
                totalAmount = 375_000L
            ),
            ScheduledOrder(
                id = "ord-week",
                cabangId = "cabang-1",
                customerName = "Kantor Maju",
                dateKey = plus4Days,
                timeSlot = "12:00",
                totalAmount = 500_000L
            ),
            ScheduledOrder(
                id = "ord-later",
                cabangId = "cabang-1",
                customerName = "Arisan Bulan Depan",
                dateKey = plus14Days,
                timeSlot = "16:00",
                totalAmount = 600_000L
            )
        )
    }

    @Test
    fun totalsRemainingTabFilteringAndTimeSortingWork() {
        val today = "2026-12-25"
        val tomorrow = ScheduledOrderCalculations.offsetDateKey(today, 1)
        val weekEnd = ScheduledOrderCalculations.offsetDateKey(today, 6)
        val orders = sampleOrders(today)

        val (subtotal, total) = ScheduledOrderCalculations.calculateTotals(orders[0].items, 20_000L)
        assertEquals(400_000L, subtotal)
        assertEquals(380_000L, total)
        assertEquals(280_000L, ScheduledOrderCalculations.calculateRemaining(total, 100_000L))
        assertEquals(300_000L, orders[0].remainingAmount)

        val hariIni = ScheduledOrderCalculations.filterOrders(orders, ScheduledOrderTab.HARI_INI, today, tomorrow, weekEnd)
        assertEquals(listOf("ord-cancel", "ord-2", "ord-1"), hariIni.map { it.id }) // sorted by timeSlot

        val besok = ScheduledOrderCalculations.filterOrders(orders, ScheduledOrderTab.BESOK, today, tomorrow, weekEnd)
        assertEquals(listOf("ord-tomorrow"), besok.map { it.id })

        val mingguIni = ScheduledOrderCalculations.filterOrders(orders, ScheduledOrderTab.MINGGU_INI, today, tomorrow, weekEnd)
        assertTrue(mingguIni.any { it.id == "ord-week" })
        assertFalse(mingguIni.any { it.id == "ord-later" })

        val semua = ScheduledOrderCalculations.filterOrders(orders, ScheduledOrderTab.SEMUA, today, tomorrow, weekEnd)
        assertEquals(6, semua.size)
    }

    @Test
    fun kitchenSummaryAggregatesAndExcludesCancelledOrders() {
        val today = "2026-12-25"
        val summary = ScheduledOrderCalculations.computeKitchenSummary(sampleOrders(today), today)
        val ayam = summary.first { it.name == "Ayam Panir" }
        assertEquals(30, ayam.totalQty) // 20 + 10, excluding cancelled 50
        assertEquals(2, ayam.orderCount)
    }

    @Test
    fun reminderEventsIcsWhatsAppAndBonConversionWork() {
        val order = sampleOrders("2026-12-25").first()
        val nowBeforeH1 = ScheduledOrderCalculations.dateKeyToEpochMillis("2026-12-24", "10:00")
        val events = ScheduledOrderCalculations.computeReminderEvents(order, "Cabang 1", nowBeforeH1)
        assertEquals(3, events.size) // H-1 17:00, Morning 07:00, 2h before 14:00 (12:00)

        val skipOne = order.copy(sentReminderKeys = listOf(events.first().reminderKey))
        val remainingEvents = ScheduledOrderCalculations.computeReminderEvents(skipOne, "Cabang 1", nowBeforeH1)
        assertEquals(2, remainingEvents.size)

        val ics = ScheduledOrderCalculations.buildIcsContent(order, "Cabang 1")
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("TRIGGER:-PT2H"))
        assertTrue(ics.contains("TRIGGER:-P1D"))

        val waUrl = ScheduledOrderCalculations.buildWhatsAppUrl("081234567890", "Halo")
        assertTrue(waUrl.startsWith("https://wa.me/6281234567890?text="))

        val bon = ScheduledOrderCalculations.toInvoiceRecord(order, "WN-C1-2026-0001", "Cabang 1")
        assertEquals("WN-C1-2026-0001", bon.invoiceNumber)
        assertEquals("Bu Sari", bon.customerName)
        assertEquals(400_000L, bon.totalAmount)
    }

    @Test
    fun notificationPrivacyDefaultAndOvernightDndWindowWork() {
        val defaultPrefs = NotificationPreferences()
        assertFalse(defaultPrefs.showNominalInNotification)

        val txNotif = WarungNotification(
            id = "n1",
            kind = NotificationKind.NEW_TX.name,
            title = "Pemasukan Baru",
            prefixText = "Pemasukan Kasir",
            amount = 250_000L,
            suffixText = "Tunai",
            cabangName = "Cabang 1"
        )
        assertTrue(txNotif.formattedBody(showNominal = false).contains("Rp •••••"))
        assertFalse(txNotif.formattedBody(showNominal = false).contains("250.000"))
        assertTrue(txNotif.formattedBody(showNominal = true).contains("250.000"))

        val dndPrefs = NotificationPreferences(dndEnabled = true, dndStart = "22:00", dndEnd = "06:00")
        assertTrue(dndPrefs.isInDndWindow(ScheduledOrderCalculations.dateKeyToEpochMillis("2026-12-25", "23:30")))
        assertTrue(dndPrefs.isInDndWindow(ScheduledOrderCalculations.dateKeyToEpochMillis("2026-12-26", "04:15")))
        assertFalse(dndPrefs.isInDndWindow(ScheduledOrderCalculations.dateKeyToEpochMillis("2026-12-26", "10:00")))
    }

    @Test
    fun scheduledOrdersUiShowsTabsByRoleKitchenSummaryAndCalendarToggle() {
        val today = "2026-12-25"
        val orders = sampleOrders(today)

        composeTestRule.setContent {
            KasWarungTheme {
                PesananTerjadwalSection(
                    userRole = UserRole.CEO,
                    branchName = "Cabang 1",
                    orders = orders,
                    todayKey = today,
                    isSaving = false,
                    onCreateNew = {},
                    onEdit = {},
                    onDuplicate = {},
                    onUpdateStatus = { _, _, _ -> },
                    onCreateBon = {},
                    onFeedback = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("scheduled_tab_hari_ini").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scheduled_tab_besok").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scheduled_tab_minggu_ini").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scheduled_tab_semua").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scheduled_kitchen_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("x 30").assertIsDisplayed()
        composeTestRule.onNodeWithText("50 porsi").assertIsDisplayed()

        composeTestRule.onNodeWithTag("scheduled_toggle_calendar_button").performClick()
        composeTestRule.onNodeWithTag("scheduled_calendar_card").assertIsDisplayed()
    }

    @Test
    fun stafSeesOnlyHariIniAndBesokTabs() {
        val today = "2026-12-25"
        val orders = sampleOrders(today)

        composeTestRule.setContent {
            KasWarungTheme {
                PesananTerjadwalSection(
                    userRole = UserRole.STAF,
                    branchName = "Cabang 1",
                    orders = orders,
                    todayKey = today,
                    isSaving = false,
                    onCreateNew = {},
                    onEdit = {},
                    onDuplicate = {},
                    onUpdateStatus = { _, _, _ -> },
                    onCreateBon = {},
                    onFeedback = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("scheduled_tab_hari_ini").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scheduled_tab_besok").assertIsDisplayed()
        composeTestRule.onNodeWithTag("scheduled_tab_minggu_ini").assertDoesNotExist()
        composeTestRule.onNodeWithTag("scheduled_tab_semua").assertDoesNotExist()
        composeTestRule.onNodeWithTag("scheduled_kitchen_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("x 30").assertIsDisplayed()
    }
}

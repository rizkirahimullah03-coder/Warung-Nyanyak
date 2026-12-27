package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.model.AppThemeSettings
import com.example.model.DashboardKpiSummary
import com.example.model.DiscountMode
import com.example.model.DiscountPromo
import com.example.model.MenuItem
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.model.ScheduledOrder
import com.example.model.ScheduledOrderStatus
import com.example.model.SpreadsheetWebhookHelper
import com.example.model.StockItem
import com.example.model.ThemeColorMath
import com.example.model.UserRole
import com.example.model.WarungThemePresets
import com.example.ui.components.WarungDrawerMenu
import com.example.ui.screens.PengaturanSection
import com.example.ui.theme.KasWarungTheme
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
@Config(sdk = [36])
class ThemeDrawerAndOpsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun themeColorMath_normalizesAndDetectsLowContrast() {
        assertEquals("#1E6091", ThemeColorMath.normalizeHex("1e6091"))
        assertEquals("#FF0000", ThemeColorMath.normalizeHex("#f00"))

        val whiteBg = ThemeColorMath.parseColor("#F5F5F5")
        val bluePrimary = ThemeColorMath.parseColor("#1E6091")

        assertTrue(
            "Putih di mode terang harus memicu peringatan kontras rendah",
            ThemeColorMath.isLowContrastForTheme(whiteBg, isDark = false)
        )
        assertFalse(
            "Biru Laut di mode terang harus lulus kontras",
            ThemeColorMath.isLowContrastForTheme(bluePrimary, isDark = false)
        )
    }

    @Test
    fun drawerMenu_strictlySeparatesCeoOwnerAndStaf() {
        val ceoIds = WarungDrawerMenu.itemsForRole(UserRole.CEO).map { it.id }
        val ownerIds = WarungDrawerMenu.itemsForRole(UserRole.OWNER).map { it.id }
        val stafIds = WarungDrawerMenu.itemsForRole(UserRole.STAF).map { it.id }

        assertEquals(16, ceoIds.size)
        assertEquals(ceoIds, ownerIds)
        assertTrue(ceoIds.containsAll(listOf("transaksi", "pengaturan", "pelanggan", "supplier", "stok", "retur", "diskon", "bon")))

        assertEquals(
            listOf("dasbor", "kasir", "makol", "transaksi", "terjadwal", "closing"),
            stafIds
        )
        assertFalse(stafIds.contains("pengaturan"))
        assertFalse(stafIds.contains("pelanggan"))
        assertFalse(stafIds.contains("stok"))
        assertFalse(stafIds.contains("laporan"))
    }

    @Test
    fun dashboardKpiSummary_computesPaidOrdersAverageTopMenuAndScheduled() {
        val today = "2026-12-25"
        val itemsJson1 = SalesOrder.encodeOrderItems(
            listOf(OrderItemLine(menuId = "m1", menuName = "Ayam Panir", unitSellPrice = 20_000L, qty = 3))
        )
        val itemsJson2 = SalesOrder.encodeOrderItems(
            listOf(
                OrderItemLine(menuId = "m1", menuName = "Ayam Panir", unitSellPrice = 20_000L, qty = 1),
                OrderItemLine(menuId = "m2", menuName = "Es Teh", unitSellPrice = 5_000L, qty = 2)
            )
        )
        val orders = listOf(
            SalesOrder(id = "o1", dateKey = today, status = OrderStatus.PAID.value, finalTotal = 60_000L, itemsJson = itemsJson1),
            SalesOrder(id = "o2", dateKey = today, status = OrderStatus.PAID.value, finalTotal = 30_000L, itemsJson = itemsJson2),
            SalesOrder(id = "o3", dateKey = today, status = OrderStatus.DRAFT.value, finalTotal = 50_000L, itemsJson = itemsJson1)
        )
        val scheduled = listOf(
            ScheduledOrder(id = "s1", dateKey = today, status = ScheduledOrderStatus.DIJADWALKAN.value),
            ScheduledOrder(id = "s2", dateKey = today, status = ScheduledOrderStatus.BATAL.value),
            ScheduledOrder(id = "s3", dateKey = "2026-12-26", status = ScheduledOrderStatus.DIJADWALKAN.value)
        )
        val kpi = DashboardKpiSummary.compute(today, orders, scheduled, listOf(MenuItem(id = "m1", name = "Ayam Panir")))

        assertEquals(2, kpi.ordersTodayCount)
        assertEquals(45_000L, kpi.averageOrderValue)
        assertEquals("Ayam Panir", kpi.bestSellerName)
        assertEquals(4, kpi.bestSellerQty)
        assertEquals(1, kpi.scheduledTodayCount)
    }

    @Test
    fun discountPromo_andStockLowFlag_workCorrectly() {
        val pct = DiscountPromo(name = "Promo 10%", mode = DiscountMode.PERSEN.value, value = 10L)
        val nom = DiscountPromo(name = "Potong 5rb", mode = DiscountMode.NOMINAL.value, value = 5_000L)
        assertEquals(5_000L, pct.calculateDiscount(50_000L))
        assertEquals(5_000L, nom.calculateDiscount(50_000L))
        assertEquals(3_000L, nom.calculateDiscount(3_000L))

        assertTrue(StockItem(name = "Minyak", qty = 2, minQty = 5).isLow)
        assertFalse(StockItem(name = "Beras", qty = 10, minQty = 5).isLow)

        assertTrue(SpreadsheetWebhookHelper.isValidWebhookUrl(""))
        assertTrue(SpreadsheetWebhookHelper.isValidWebhookUrl("https://script.google.com/macros/s/abc/exec"))
        assertFalse(SpreadsheetWebhookHelper.isValidWebhookUrl("http://insecure.example.com"))
    }

    @Test
    fun pengaturanSection_selectBlue_warningOnWhite_resetAndWipeRequiresHapus() {
        var savedTheme: AppThemeSettings? = null
        var resetCalled = false
        var wiped = false

        composeRule.setContent {
            KasWarungTheme(darkTheme = false, themeSettings = AppThemeSettings.defaults()) {
                PengaturanSection(
                    userRole = UserRole.CEO,
                    cabangId = "cabang_1",
                    currentTheme = AppThemeSettings.defaults(),
                    lowPowerMode = false,
                    lowPowerNote = "Uji mode hemat",
                    isSaving = false,
                    onSaveTheme = { savedTheme = it },
                    onResetTheme = { resetCalled = true },
                    onToggleLowPowerMode = {},
                    onLoadSampleData = {},
                    onDownloadBackup = {},
                    onWipeAllData = { wiped = true }
                )
            }
        }

        // Pilih Biru Laut -> simpan membawa hex #1E6091
        composeRule.onNodeWithTag("primary_color_preset_biru_laut").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_save_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(savedTheme)
        assertEquals("#1E6091", savedTheme?.primaryHex)

        // Reset Warna -> memanggil callback reset
        composeRule.onNodeWithTag("theme_reset_button").performScrollTo().performClick()
        assertTrue(resetCalled)

        // Kosongkan Data 2 langkah -> wajib ketik HAPUS
        composeRule.onNodeWithTag("pengaturan_section").performScrollToNode(hasTestTag("wipe_all_data_button"))
        composeRule.onNodeWithTag("wipe_all_data_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Lanjutkan").performClick()
        composeRule.onNodeWithTag("wipe_confirm_execute_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("wipe_confirm_input").performTextInput("HAPUS")
        composeRule.onNodeWithTag("wipe_confirm_execute_button").assertIsEnabled().performClick()
        assertTrue(wiped)
    }

    @Test
    fun pengaturanSection_showsLowContrastWarningForWhitePrimary() {
        composeRule.setContent {
            KasWarungTheme(darkTheme = false, themeSettings = AppThemeSettings.defaults()) {
                PengaturanSection(
                    userRole = UserRole.CEO,
                    cabangId = "cabang_1",
                    currentTheme = AppThemeSettings(
                        primaryHex = "#F5F5F5",
                        accentHex = WarungThemePresets.DEFAULT_ACCENT_HEX
                    ),
                    lowPowerMode = false,
                    lowPowerNote = "",
                    isSaving = false,
                    onSaveTheme = {},
                    onResetTheme = {},
                    onToggleLowPowerMode = {},
                    onLoadSampleData = {},
                    onDownloadBackup = {},
                    onWipeAllData = {}
                )
            }
        }

        composeRule.onNodeWithTag("theme_contrast_warning").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Warna ini sulit dibaca").assertIsDisplayed()
    }

    @Test
    fun pengaturanSection_blocksStaf() {
        composeRule.setContent {
            KasWarungTheme(darkTheme = false, themeSettings = AppThemeSettings.defaults()) {
                PengaturanSection(
                    userRole = UserRole.STAF,
                    cabangId = "cabang_1",
                    currentTheme = AppThemeSettings(
                        primaryHex = WarungThemePresets.DEFAULT_PRIMARY_HEX,
                        accentHex = WarungThemePresets.DEFAULT_ACCENT_HEX
                    ),
                    lowPowerMode = false,
                    lowPowerNote = "",
                    isSaving = false,
                    onSaveTheme = {},
                    onResetTheme = {},
                    onToggleLowPowerMode = {},
                    onLoadSampleData = {},
                    onDownloadBackup = {},
                    onWipeAllData = {}
                )
            }
        }

        composeRule.onNodeWithText("Pengaturan khusus CEO dan Owner.").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_save_button").assertDoesNotExist()
    }
}

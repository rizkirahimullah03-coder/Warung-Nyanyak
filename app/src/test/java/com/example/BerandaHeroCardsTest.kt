package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.model.CardAppearanceSetting
import com.example.model.CardAppearanceTarget
import com.example.model.CardThemePreset
import com.example.model.DeltaPercentHelper
import com.example.model.EntryKind
import com.example.model.FullPeakDayAnalytics
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.PeakDayMetric
import com.example.model.PeakDayPeriod
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.components.CardThemeAndPhotoSheet
import com.example.ui.components.FinancialSummaryHeroCard
import com.example.ui.components.LabaHariIniDetailSheet
import com.example.ui.components.WarungDrawerMenu
import com.example.ui.components.WarungPhotoBannerCard
import com.example.ui.screens.HariPalingRamaiScreen
import com.example.ui.theme.KasWarungTheme
import com.example.viewmodel.WalletBalances
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class BerandaHeroCardsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun deltaPercentHelper_handlesIncreaseDecreaseAndZeroBaseline() {
        assertNull(DeltaPercentHelper.computeVsYesterday(today = 100_000L, yesterday = 0L))

        val up = DeltaPercentHelper.computeVsYesterday(today = 112_000L, yesterday = 100_000L)
        assertNotNull(up)
        assertFalse(up!!.isNegative)
        assertEquals("▲ 12% vs kemarin", up.label)

        val down = DeltaPercentHelper.computeVsYesterday(today = 92_000L, yesterday = 100_000L)
        assertNotNull(down)
        assertTrue(down!!.isNegative)
        assertEquals("▼ 8% vs kemarin", down.label)
    }

    @Test
    fun cardAppearanceDefaults_useHijauHutanAndSafeDimRange() {
        val def = CardAppearanceSetting.defaults(target = CardAppearanceTarget.SUMMARY_CARD)
        assertEquals(CardThemePreset.HIJAU_HUTAN.id, def.presetId)
        assertEquals("#3A664F", def.safeCustomHex)
        assertTrue(def.safeDimPercent in 30..80)

        val clampedLow = def.copy(dimPercent = 5)
        assertEquals(30, clampedLow.safeDimPercent)
        val clampedHigh = def.copy(dimPercent = 99)
        assertEquals(80, clampedHigh.safeDimPercent)
    }

    @Test
    fun fullPeakDayAnalytics_excludesInvalidOrdersAndFindsPeakHourInJakarta() {
        val jakartaTz = TimeZone.getTimeZone("Asia/Jakarta")
        fun millisAt(year: Int, month: Int, day: Int, hour: Int): Long =
            Calendar.getInstance(jakartaTz).apply {
                set(year, month, day, hour, 15, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        // 2026-12-26 = Saturday, 2026-12-25 = Friday, 2026-12-24 = Thursday
        val orders = listOf(
            SalesOrder(
                id = "o1",
                dateKey = "2026-12-26",
                status = OrderStatus.PAID.value,
                itemsJson = SalesOrder.encodeOrderItems(listOf(OrderItemLine(menuName = "Mie", qty = 3, unitSellPrice = 20_000L))),
                finalTotal = 60_000L,
                orderAtMillis = millisAt(2026, Calendar.DECEMBER, 26, 19)
            ),
            SalesOrder(
                id = "o2",
                dateKey = "2026-12-26",
                status = OrderStatus.PAID.value,
                itemsJson = SalesOrder.encodeOrderItems(listOf(OrderItemLine(menuName = "Es Teh", qty = 2, unitSellPrice = 5_000L))),
                finalTotal = 10_000L,
                orderAtMillis = millisAt(2026, Calendar.DECEMBER, 26, 19)
            ),
            SalesOrder(
                id = "o_cancel",
                dateKey = "2026-12-24",
                status = OrderStatus.CANCELLED.value,
                itemsJson = SalesOrder.encodeOrderItems(listOf(OrderItemLine(menuName = "Batal", qty = 10, unitSellPrice = 50_000L))),
                finalTotal = 500_000L,
                orderAtMillis = millisAt(2026, Calendar.DECEMBER, 24, 12)
            ),
            SalesOrder(
                id = "o_return",
                dateKey = "2026-12-25",
                status = OrderStatus.RETURNED.value,
                itemsJson = SalesOrder.encodeOrderItems(listOf(OrderItemLine(menuName = "Retur", qty = 5, unitSellPrice = 30_000L))),
                finalTotal = 150_000L,
                orderAtMillis = millisAt(2026, Calendar.DECEMBER, 25, 13)
            ),
            SalesOrder(
                id = "o_draft",
                dateKey = "2026-12-25",
                status = OrderStatus.DRAFT.value,
                itemsJson = SalesOrder.encodeOrderItems(listOf(OrderItemLine(menuName = "Draft", qty = 4, unitSellPrice = 10_000L))),
                finalTotal = 40_000L,
                orderAtMillis = millisAt(2026, Calendar.DECEMBER, 25, 14)
            )
        )

        val report = FullPeakDayAnalytics.compute(
            salesOrders = orders,
            transactions = emptyList(),
            metric = PeakDayMetric.JUMLAH_PESANAN,
            period = PeakDayPeriod.EMPAT_MINGGU,
            todayDateKey = "2026-12-26"
        )
        assertTrue(report.hasData)
        assertTrue(report.usesSalesOrders)
        assertEquals("Sabtu", report.busiestDay?.fullLabel)
        assertEquals(2, report.busiestDay?.totalOrders)
        assertEquals(5, report.busiestDay?.totalItems)
        assertEquals(70_000L, report.busiestDay?.totalRevenue)
        assertEquals(4, report.busiestDay?.dayOccurrences)
        assertEquals(0.5, report.busiestDay?.avgOrders ?: 0.0, 0.001)
        assertEquals("19:00 – 20:00 WIB", report.peakHourOverall?.label)
    }

    @Test
    fun drawerMenu_showsHariPalingRamaiUnderLaporanOnlyForCeoAndOwner() {
        val ceoItems = WarungDrawerMenu.itemsForRole(UserRole.CEO)
        val ownerItems = WarungDrawerMenu.itemsForRole(UserRole.OWNER)
        val stafItems = WarungDrawerMenu.itemsForRole(UserRole.STAF)

        assertTrue(ceoItems.any { it.id == "hari_paling_ramai" })
        assertTrue(ownerItems.any { it.id == "hari_paling_ramai" })
        assertFalse(stafItems.any { it.id == "hari_paling_ramai" })
        assertEquals("LAPORAN", ceoItems.first { it.id == "laporan" }.sectionHeader)
        assertEquals("LAPORAN", ownerItems.first { it.id == "laporan" }.sectionHeader)
    }

    @Test
    fun stafRole_hidesChangePhotoThemeAndTotalUang() {
        composeRule.setContent {
            KasWarungTheme {
                androidx.compose.foundation.layout.Column {
                    WarungPhotoBannerCard(
                        warungName = "Warung Nyanyak",
                        branchName = "Cabang 1",
                        branchAddress = "Jl. Merdeka No. 10",
                        setting = CardAppearanceSetting.defaults(target = CardAppearanceTarget.WARUNG_PHOTO),
                        canEditPhoto = false,
                        onClickChangePhoto = {}
                    )
                    FinancialSummaryHeroCard(
                        todayDateKey = "2026-12-30",
                        totalUang = 9_999_000L,
                        uangMasukToday = 500_000L,
                        uangMasukYesterday = 400_000L,
                        labaToday = 250_000L,
                        labaYesterday = 200_000L,
                        walletBalances = WalletBalances(tunai = 500_000L),
                        balancesVisible = true,
                        isStaf = true,
                        setting = CardAppearanceSetting.defaults(target = CardAppearanceTarget.SUMMARY_CARD),
                        canCustomizeTheme = false,
                        onToggleBalances = {},
                        onClickTheme = {},
                        onClickSeeDetails = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onAllNodesWithTag("warung_photo_change_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("summary_card_theme_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("hero_total_uang_value").assertCountEquals(0)
        composeRule.onAllNodesWithTag("hero_per_dompet_section").assertCountEquals(0)
        composeRule.onAllNodesWithTag("warung_photo_empty_hint").assertCountEquals(0)
        composeRule.onNodeWithTag("warung_photo_address").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_uang_masuk_delta", useUnmergedTree = true).assertTextEquals("-")
    }

    @Test
    fun ownerCards_showEmptyHintChangePhotoThemeAndTapToReveal() {
        var visible = false
        var openedPhoto = false
        var openedTheme = false

        var openedLaba = false

        composeRule.setContent {
            KasWarungTheme {
                androidx.compose.foundation.layout.Column {
                    WarungPhotoBannerCard(
                        warungName = "Warung Nyanyak",
                        branchName = "Cabang 1",
                        branchAddress = "Jl. Sudirman 5",
                        setting = CardAppearanceSetting.defaults(target = CardAppearanceTarget.WARUNG_PHOTO),
                        canEditPhoto = true,
                        onClickChangePhoto = { openedPhoto = true }
                    )
                    FinancialSummaryHeroCard(
                        todayDateKey = "2026-12-30",
                        totalUang = 5_000_000L,
                        uangMasukToday = 1_120_000L,
                        uangMasukYesterday = 1_000_000L,
                        labaToday = 460_000L,
                        labaYesterday = 500_000L,
                        walletBalances = WalletBalances(tunai = 1_000_000L, qris = 2_000_000L, rekening = 1_500_000L, saldoPlatform = 500_000L),
                        balancesVisible = visible,
                        isStaf = false,
                        setting = CardAppearanceSetting.defaults(target = CardAppearanceTarget.SUMMARY_CARD),
                        canCustomizeTheme = true,
                        onToggleBalances = { visible = !visible },
                        onClickLabaDetail = { openedLaba = true },
                        onClickTheme = { openedTheme = true },
                        onClickSeeDetails = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Ketuk Ganti foto untuk memasang foto warung").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_total_uang_value", useUnmergedTree = true).assertTextEquals("Rp •••••••")
        composeRule.onNodeWithTag("hero_tap_hint").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_uang_masuk_delta", useUnmergedTree = true).assertTextEquals("▲ 12% vs kemarin")
        composeRule.onNodeWithTag("hero_laba_hari_ini_delta", useUnmergedTree = true).assertTextEquals("▼ 8% vs kemarin")
        composeRule.onNodeWithTag("hero_per_dompet_section").assertIsDisplayed()

        composeRule.onNodeWithTag("warung_photo_change_button").performClick()
        assertTrue(openedPhoto)
        composeRule.onNodeWithTag("summary_card_theme_button").performClick()
        assertTrue(openedTheme)
        composeRule.onNodeWithTag("hero_laba_hari_ini_card").performClick()
        assertTrue(openedLaba)
    }

    @Test
    fun labaDetailSheet_showsBreakdownAndSupportsToggle() {
        var toggled = false
        composeRule.setContent {
            KasWarungTheme {
                LabaHariIniDetailSheet(
                    dateLabel = "Rabu, 30 Des 2026",
                    pemasukanHariIni = 650_000L,
                    pengeluaranHariIni = 190_000L,
                    labaHariIni = 460_000L,
                    transaksiHariIniCount = 14,
                    balancesVisible = true,
                    errorMessage = null,
                    onToggleBalances = { toggled = true },
                    onRetry = null,
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("laba_detail_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("laba_breakdown_pemasukan", useUnmergedTree = true).assertTextEquals("Rp 650.000")
        composeRule.onNodeWithTag("laba_breakdown_pengeluaran", useUnmergedTree = true).assertTextEquals("Rp 190.000")
        composeRule.onNodeWithTag("laba_breakdown_laba", useUnmergedTree = true).assertTextEquals("Rp 460.000")
        composeRule.onNodeWithTag("laba_breakdown_pemasukan", useUnmergedTree = true).performClick()
        assertTrue(toggled)
    }

    @Test
    fun hariPalingRamaiScreen_rendersChartPeakLabelAndSelectedDayDetail() {
        val txs = listOf(
            WarungTransaction(
                id = "t1",
                dateKey = "2026-12-26",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 300_000L
            ),
            WarungTransaction(
                id = "t2",
                dateKey = "2026-12-24",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 100_000L
            )
        )
        composeRule.setContent {
            KasWarungTheme {
                HariPalingRamaiScreen(
                    branchLabel = "Cabang 1",
                    salesOrders = emptyList(),
                    transactions = txs,
                    todayDateKey = "2026-12-26"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hari_paling_ramai_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("peak_page_summary_text").assertIsDisplayed()
        composeRule.onNodeWithText("Paling Ramai").assertIsDisplayed()
        composeRule.onNodeWithTag("peak_bar_sab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("peak_day_detail_card").assertIsDisplayed()
        composeRule.onNodeWithTag("peak_hour_overall_card").assertIsDisplayed()
    }

    @Test
    fun themeSheet_allowsSelectingMarunAndResettingToDefault() {
        var savedSetting: CardAppearanceSetting? = null
        var resetCalled = false

        composeRule.setContent {
            KasWarungTheme {
                CardThemeAndPhotoSheet(
                    target = CardAppearanceTarget.SUMMARY_CARD,
                    initialSetting = CardAppearanceSetting.defaults(target = CardAppearanceTarget.SUMMARY_CARD),
                    branchLabel = "Cabang 1",
                    isAllCabangSelected = false,
                    isSaving = false,
                    onDismiss = {},
                    onSave = { savedSetting = it },
                    onResetToDefault = { resetCalled = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("card_preset_marun_warung").performClick()
        composeRule.onNodeWithTag("card_save_theme_button").performClick()
        assertEquals(CardThemePreset.MARUN_WARUNG.id, savedSetting?.presetId)

        composeRule.onNodeWithTag("card_reset_theme_button").performClick()
        assertTrue(resetCalled)
    }
}

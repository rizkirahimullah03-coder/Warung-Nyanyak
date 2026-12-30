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
import com.example.model.PaymentMethod
import com.example.model.PeakDayAnalytics
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.components.CardThemeAndPhotoSheet
import com.example.ui.components.FinancialSummaryHeroCard
import com.example.ui.components.PeakDayHeroCard
import com.example.ui.components.WarungPhotoBannerCard
import com.example.ui.theme.KasWarungTheme
import com.example.viewmodel.WalletBalances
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
    fun peakDayAnalytics_picksHighestRevenueDay() {
        // 2026-12-26 = Saturday, 2026-12-25 = Friday, 2026-12-24 = Thursday
        val txs = listOf(
            WarungTransaction(
                id = "1",
                dateKey = "2026-12-24",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 100_000L
            ),
            WarungTransaction(
                id = "2",
                dateKey = "2026-12-26",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 400_000L
            ),
            WarungTransaction(
                id = "3",
                dateKey = "2026-12-26",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 200_000L
            ),
            WarungTransaction(
                id = "4",
                dateKey = "2026-12-25",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 300_000L
            )
        )
        val summary = PeakDayAnalytics.compute(transactions = txs, todayDateKey = "2026-12-26")
        assertTrue(summary.hasData)
        assertEquals("Sabtu", summary.peakBucket?.fullLabel)
        assertEquals(600_000L, summary.peakBucket?.revenue)
        assertEquals(2, summary.peakBucket?.txCount)
        assertEquals(60, summary.peakSharePercent)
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
                        onClickTheme = { openedTheme = true },
                        onClickSeeDetails = {}
                    )
                    PeakDayHeroCard(
                        summary = PeakDayAnalytics.compute(emptyList(), todayDateKey = "2026-12-30"),
                        setting = CardAppearanceSetting.defaults(target = CardAppearanceTarget.SUMMARY_CARD),
                        balancesVisible = visible,
                        onToggleBalances = { visible = !visible }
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
        composeRule.onNodeWithTag("peak_day_hero_card").assertIsDisplayed()

        composeRule.onNodeWithTag("warung_photo_change_button").performClick()
        assertTrue(openedPhoto)
        composeRule.onNodeWithTag("summary_card_theme_button").performClick()
        assertTrue(openedTheme)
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

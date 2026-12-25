package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.model.EntryKind
import com.example.model.FeeInputMode
import com.example.model.MakolCalculations
import com.example.model.MakolDailyReportSummary
import com.example.model.MakolFeeSettings
import com.example.model.MakolOrderStatus
import com.example.model.MakolPlatformKey
import com.example.model.MakolQueueOrder
import com.example.model.MakolScreenshotDraft
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.components.MakolQuickInputSheet
import com.example.ui.screens.AntrianMakolContent
import com.example.ui.theme.KasWarungTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AntrianMakolTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun makolTx(
        id: String,
        platform: String,
        gross: Long,
        fee: Long,
        dateKey: String = "2026-12-24",
        deletedAtMillis: Long = 0L
    ) = WarungTransaction(
        id = id,
        cabangId = "cabang_1",
        entryKind = EntryKind.OPERASIONAL.value,
        type = TransactionType.PEMASUKAN.value,
        amount = (gross - fee).coerceAtLeast(0L),
        grossAmount = gross,
        platformFee = fee,
        platformName = platform,
        category = "Makol",
        paymentMethod = PaymentMethod.SALDO_PLATFORM.label,
        dateKey = dateKey,
        deletedAtMillis = deletedAtMillis
    )

    private fun sampleOrder(
        id: String,
        platform: String = MakolPlatformKey.GRAB.canonicalName,
        orderNumber: String = "GF-1001",
        gross: Long = 100_000L,
        fee: Long = 20_000L,
        status: MakolOrderStatus = MakolOrderStatus.BARU,
        cabangId: String = "cabang_1",
        linkedTxId: String = ""
    ) = MakolQueueOrder(
        id = id,
        cabangId = cabangId,
        platform = platform,
        orderNumber = orderNumber,
        normalizedOrderNumber = MakolCalculations.normalizeOrderNumber(orderNumber),
        grossAmount = gross,
        feeInputMode = FeeInputMode.PERSEN.value,
        feeInputValue = 20L,
        platformFee = fee,
        netAmount = gross - fee,
        status = status.value,
        dateKey = "2026-12-24",
        createdAtMillis = 1_700_000_000_000L,
        linkedTransactionId = linkedTxId
    )

    @Test
    fun feeAndNetCalculation_handlesPercentNominalNoneAndBounds() {
        assertEquals(20_000L, MakolCalculations.calculateFee(100_000L, FeeInputMode.PERSEN, 20L))
        assertEquals(80_000L, MakolCalculations.calculateNet(100_000L, FeeInputMode.PERSEN, 20L))

        assertEquals(7_500L, MakolCalculations.calculateFee(50_000L, FeeInputMode.NOMINAL, 7_500L))
        assertEquals(42_500L, MakolCalculations.calculateNet(50_000L, FeeInputMode.NOMINAL, 7_500L))

        // Nominal fee clamped at gross
        assertEquals(10_000L, MakolCalculations.calculateFee(10_000L, FeeInputMode.NOMINAL, 25_000L))
        assertEquals(0L, MakolCalculations.calculateNet(10_000L, FeeInputMode.NOMINAL, 25_000L))

        // No fee & zero gross
        assertEquals(0L, MakolCalculations.calculateFee(50_000L, FeeInputMode.NONE, 20L))
        assertEquals(0L, MakolCalculations.calculateNet(0L, FeeInputMode.PERSEN, 20L))
    }

    @Test
    fun findDuplicateOrder_ignoresCaseSpacesCancelledAndOtherBranches() {
        val existing = listOf(
            sampleOrder("o1", orderNumber = "GF - 1234", status = MakolOrderStatus.BARU, cabangId = "cabang_1"),
            sampleOrder("o2", orderNumber = "GO-999", status = MakolOrderStatus.BATAL, cabangId = "cabang_1"),
            sampleOrder("o3", orderNumber = "GF-555", status = MakolOrderStatus.SIAP, cabangId = "cabang_2")
        )

        val dup = MakolCalculations.findDuplicateOrder(existing, "gf-1234", "cabang_1")
        assertNotNull(dup)
        assertEquals("o1", dup?.id)

        // Cancelled order does not trigger duplicate warning
        assertNull(MakolCalculations.findDuplicateOrder(existing, "GO-999", "cabang_1"))

        // Other branch order does not trigger duplicate warning
        assertNull(MakolCalculations.findDuplicateOrder(existing, "GF-555", "cabang_1"))

        // Excluding itself returns null
        assertNull(MakolCalculations.findDuplicateOrder(existing, "GF-1234", "cabang_1", excludeOrderId = "o1"))
    }

    @Test
    fun computePlatformBalancesAndDailyReport_separatesPlatformsAndHandlesReversalAndPayout() {
        val grabOrder1 = makolTx("t1", "GrabFood", 100_000L, 20_000L) // net 80k
        val grabReversed = makolTx("t2", "GrabFood", 50_000L, 10_000L, deletedAtMillis = 1_700_001_000_000L) // reversed
        val goFoodOrder = makolTx("t3", "GoFood", 60_000L, 12_000L) // net 48k
        val grabPayout = WarungTransaction(
            id = "t4",
            cabangId = "cabang_1",
            entryKind = EntryKind.PINDAH_DANA.value,
            type = TransactionType.PENGELUARAN.value,
            amount = 30_000L,
            platformName = "GrabFood",
            paymentMethod = PaymentMethod.SALDO_PLATFORM.label,
            targetPaymentMethod = PaymentMethod.TRANSFER.label,
            dateKey = "2026-12-24"
        )
        val yesterdayGoFood = makolTx("t5", "GoFood", 40_000L, 8_000L, dateKey = "2026-12-23") // net 32k

        val all = listOf(grabOrder1, grabReversed, goFoodOrder, grabPayout, yesterdayGoFood)
        val balances = MakolCalculations.computePlatformBalances(all)

        val grab = balances.first { it.platform == "GrabFood" }
        assertEquals(80_000L, grab.masuk)
        assertEquals(30_000L, grab.keluar)
        assertEquals(50_000L, grab.saldo)

        val goFood = balances.first { it.platform == "GoFood" }
        assertEquals(80_000L, goFood.masuk) // 48k today + 32k yesterday
        assertEquals(0L, goFood.keluar)
        assertEquals(80_000L, goFood.saldo)

        val todayReport = MakolCalculations.computeDailyReport("2026-12-24", all)
        assertEquals(2, todayReport.orderCount) // reversed & yesterday excluded
        assertEquals(160_000L, todayReport.grossTotal)
        assertEquals(32_000L, todayReport.feeTotal)
        assertEquals(128_000L, todayReport.netTotal)
    }

    @Test
    fun antrianMakol_ceoSeesPlatformBalancesAndCanTapSiapAndBatal() {
        var readyClickedId = ""
        var cancelClickedId = ""
        val orders = listOf(
            sampleOrder("ord_1", platform = "GrabFood", orderNumber = "GF-88", status = MakolOrderStatus.BARU)
        )
        val balances = MakolCalculations.computePlatformBalances(
            listOf(makolTx("t1", "GrabFood", 100_000L, 20_000L))
        )

        composeRule.setContent {
            KasWarungTheme {
                AntrianMakolContent(
                    userRole = UserRole.CEO,
                    branchName = "Cabang 1",
                    orders = orders,
                    platformBalances = balances,
                    dailyReport = MakolDailyReportSummary(dateKey = "2026-12-24", orderCount = 1, grossTotal = 100_000L, feeTotal = 20_000L, netTotal = 80_000L),
                    soundEnabled = true,
                    isSaving = false,
                    isScanningScreenshot = false,
                    onToggleSound = {},
                    onOpenQuickAdd = {},
                    onPickScreenshots = {},
                    onOpenFeeSettings = {},
                    onOpenPindahDana = {},
                    onOpenPenyesuaianSaldo = {},
                    onMarkStatus = { order, status ->
                        if (status == MakolOrderStatus.SIAP) readyClickedId = order.id
                    },
                    onRequestCancel = { cancelClickedId = it.id }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("makol_platform_balances_card").assertIsDisplayed()
        composeRule.onNodeWithTag("makol_balance_chip_grab").assertIsDisplayed()
        composeRule.onNodeWithTag("makol_balance_chip_gofood").assertIsDisplayed()

        composeRule.onNodeWithTag("makol_queue_list")
            .performScrollToNode(hasTestTag("makol_order_card_ord_1"))
        composeRule.onNodeWithTag("makol_btn_siap_ord_1").performClick()
        composeRule.onNodeWithTag("makol_btn_batal_ord_1").performClick()

        assertEquals("ord_1", readyClickedId)
        assertEquals("ord_1", cancelClickedId)
    }

    @Test
    fun antrianMakol_stafDoesNotSeePlatformBalancesCard() {
        val orders = listOf(
            sampleOrder("ord_staf", platform = "GoFood", orderNumber = "GO-21", status = MakolOrderStatus.BARU)
        )

        composeRule.setContent {
            KasWarungTheme {
                AntrianMakolContent(
                    userRole = UserRole.STAF,
                    branchName = "Cabang 1",
                    orders = orders,
                    platformBalances = MakolCalculations.computePlatformBalances(emptyList()),
                    dailyReport = MakolDailyReportSummary(dateKey = "2026-12-24"),
                    soundEnabled = true,
                    isSaving = false,
                    isScanningScreenshot = false,
                    onToggleSound = {},
                    onOpenQuickAdd = {},
                    onPickScreenshots = {},
                    onOpenFeeSettings = {},
                    onOpenPindahDana = {},
                    onOpenPenyesuaianSaldo = {},
                    onMarkStatus = { _, _ -> },
                    onRequestCancel = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("makol_platform_balances_card").assertDoesNotExist()
        composeRule.onNodeWithTag("makol_order_card_ord_staf").assertIsDisplayed()
    }

    @Test
    fun quickInputSheet_showsDuplicateWarningOcrBannerAndLiveNetPreview() {
        val existing = listOf(sampleOrder("dup1", orderNumber = "GO-555", status = MakolOrderStatus.BARU))
        val draft = MakolScreenshotDraft(
            id = "d1",
            platform = MakolPlatformKey.GOFOOD.canonicalName,
            orderNumber = "GO-555",
            grossAmount = 50_000L,
            uncertainFields = listOf("nominal"),
            warningNote = "Nominal kurang jelas, mohon periksa kembali."
        )
        var savedReadyImmediately = false
        var savedPlatform = ""
        var savedGross = 0L

        composeRule.setContent {
            KasWarungTheme {
                MakolQuickInputSheet(
                    feeSettings = MakolFeeSettings(),
                    menus = emptyList(),
                    isSaving = false,
                    initialDraft = draft,
                    draftPositionLabel = "Screenshot 1 dari 1",
                    onCheckDuplicate = { num ->
                        MakolCalculations.findDuplicateOrder(existing, num, "cabang_1")
                    },
                    onPickScreenshot = {},
                    onDismiss = {},
                    onSave = { platform, _, gross, _, _, _, _, _, _, _, markReady ->
                        savedPlatform = platform
                        savedGross = gross
                        savedReadyImmediately = markReady
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("makol_ocr_warning_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("makol_duplicate_warning").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("makol_net_preview_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("40.000", substring = true).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("makol_save_ready_button").performScrollTo().performClick()
        assertEquals("GoFood", savedPlatform)
        assertEquals(50_000L, savedGross)
        assertTrue(savedReadyImmediately)
    }

    @Test
    fun quickInputSheet_manualGrabInputUpdatesNetLive() {
        var savedAmount = 0L
        var savedMarkReady = true

        composeRule.setContent {
            KasWarungTheme {
                MakolQuickInputSheet(
                    feeSettings = MakolFeeSettings(),
                    menus = emptyList(),
                    isSaving = false,
                    onCheckDuplicate = { null },
                    onPickScreenshot = {},
                    onDismiss = {},
                    onSave = { _, _, gross, _, _, _, _, _, _, _, markReady ->
                        savedAmount = gross
                        savedMarkReady = markReady
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("makol_platform_btn_grab").performScrollTo().performClick()
        composeRule.onNodeWithTag("makol_gross_amount_input").performScrollTo().performTextInput("100000")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("makol_net_preview_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("80.000", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("makol_save_button").performScrollTo().performClick()

        assertEquals(100_000L, savedAmount)
        assertTrue(!savedMarkReady)
    }
}

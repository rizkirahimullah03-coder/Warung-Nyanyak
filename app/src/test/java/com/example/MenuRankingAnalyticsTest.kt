package com.example

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.example.model.KitchenTicket
import com.example.ui.screens.DapurSection
import com.example.model.ALL_CABANG_ID
import com.example.model.MakolOrderItemLine
import com.example.model.MakolOrderStatus
import com.example.model.MakolQueueOrder
import com.example.model.MenuItem
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.ui.components.MenuQuickEditDialog
import com.example.ui.components.MenuTerlarisHeader
import com.example.ui.components.MenuTerlarisPullUpHandle
import com.example.ui.components.MenuTerlarisRowCard
import com.example.ui.theme.KasWarungTheme
import com.example.viewmodel.BestSellerPeriod
import com.example.viewmodel.MenuRankingAnalytics
import com.example.viewmodel.MenuStockStatus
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
class MenuRankingAnalyticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val menus = listOf(
        MenuItem(id = "m1", name = "Ayam Geprek", sellPrice = 18_000L, trackStock = true, stockQty = 20, lowStockThreshold = 5),
        MenuItem(id = "m2", name = "Es Teh Manis", sellPrice = 5_000L, trackStock = true, stockQty = 3, lowStockThreshold = 5),
        MenuItem(id = "m3", name = "Mie Nyanyak", sellPrice = 15_000L, available = false),
        MenuItem(id = "m4", name = "Sate Taichan", sellPrice = 22_000L)
    )

    private fun salesOrder(
        id: String,
        cabangId: String,
        dateKey: String,
        status: OrderStatus,
        items: List<OrderItemLine>
    ) = SalesOrder(
        id = id,
        cabangId = cabangId,
        dateKey = dateKey,
        status = status.value,
        itemsJson = SalesOrder.encodeOrderItems(items)
    )

    @Test
    fun computeRanking_aggregatesKasirAndMakol_excludesCancelledAndRespectsBranchAndPeriod() {
        val today = "2026-12-27" // Sunday -> Monday of this week is 2026-12-21
        val yesterday = "2026-12-26"
        val prevMonth = "2026-11-15"

        val sales = listOf(
            salesOrder(
                id = "s1",
                cabangId = "c1",
                dateKey = today,
                status = OrderStatus.PAID,
                items = listOf(
                    OrderItemLine(menuId = "m1", menuName = "Ayam Geprek", qty = 4),
                    OrderItemLine(menuId = "m2", menuName = "Es Teh Manis", qty = 2)
                )
            ),
            salesOrder(
                id = "s_cancel",
                cabangId = "c1",
                dateKey = today,
                status = OrderStatus.CANCELLED,
                items = listOf(OrderItemLine(menuId = "m4", menuName = "Sate Taichan", qty = 50))
            ),
            salesOrder(
                id = "s_return",
                cabangId = "c1",
                dateKey = today,
                status = OrderStatus.RETURNED,
                items = listOf(OrderItemLine(menuId = "m4", menuName = "Sate Taichan", qty = 30))
            ),
            salesOrder(
                id = "s_other_branch",
                cabangId = "c2",
                dateKey = today,
                status = OrderStatus.PAID,
                items = listOf(OrderItemLine(menuId = "m3", menuName = "Mie Nyanyak", qty = 10))
            ),
            salesOrder(
                id = "s_yest",
                cabangId = "c1",
                dateKey = yesterday,
                status = OrderStatus.PAID,
                items = listOf(OrderItemLine(menuId = "m2", menuName = "Es Teh Manis", qty = 7))
            ),
            salesOrder(
                id = "s_prev_month",
                cabangId = "c1",
                dateKey = prevMonth,
                status = OrderStatus.PAID,
                items = listOf(OrderItemLine(menuId = "m3", menuName = "Mie Nyanyak", qty = 25))
            )
        )

        val makol = listOf(
            MakolQueueOrder(
                id = "mk1",
                cabangId = "c1",
                dateKey = today,
                status = MakolOrderStatus.SIAP.value,
                items = listOf(MakolOrderItemLine(name = "Ayam Geprek", qty = 3))
            ),
            MakolQueueOrder(
                id = "mk_cancel",
                cabangId = "c1",
                dateKey = today,
                status = MakolOrderStatus.BATAL.value,
                items = listOf(MakolOrderItemLine(name = "Sate Taichan", qty = 100))
            )
        )

        val todayRows = MenuRankingAnalytics.computeRanking(
            menus = menus,
            salesOrders = sales,
            makolOrders = makol,
            period = BestSellerPeriod.HARI_INI,
            todayDateKey = today,
            selectedCabangId = "c1",
            isAllCabangSelected = false
        )
        assertEquals(listOf("m1", "m2", "m3", "m4"), todayRows.map { it.menu.id })
        assertEquals(7, todayRows[0].qtySold)
        assertTrue(todayRows[0].isMostPopular)
        assertEquals(MenuStockStatus.TERSEDIA, todayRows[0].stockStatus)
        assertEquals(2, todayRows[1].qtySold)
        assertFalse(todayRows[1].isMostPopular)
        assertEquals(MenuStockStatus.MENIPIS, todayRows[1].stockStatus)
        assertEquals(0, todayRows[2].qtySold)
        assertEquals(MenuStockStatus.HABIS, todayRows[2].stockStatus)
        assertEquals(0, todayRows[3].qtySold)

        val weekRows = MenuRankingAnalytics.computeRanking(
            menus = menus,
            salesOrders = sales,
            makolOrders = makol,
            period = BestSellerPeriod.MINGGU_INI,
            todayDateKey = today,
            selectedCabangId = "c1",
            isAllCabangSelected = false
        )
        assertEquals("m2", weekRows[0].menu.id)
        assertEquals(9, weekRows[0].qtySold)

        val allRows = MenuRankingAnalytics.computeRanking(
            menus = menus,
            salesOrders = sales,
            makolOrders = makol,
            period = BestSellerPeriod.SEMUA,
            todayDateKey = today,
            selectedCabangId = ALL_CABANG_ID,
            isAllCabangSelected = true
        )
        assertEquals("m3", allRows[0].menu.id)
        assertEquals(35, allRows[0].qtySold)

        val top3 = MenuRankingAnalytics.topThreeMenuIds(
            MenuRankingAnalytics.computeSoldQtyByMenuId(
                menus = menus,
                salesOrders = sales,
                makolOrders = makol,
                period = BestSellerPeriod.SEMUA,
                todayDateKey = today,
                selectedCabangId = ALL_CABANG_ID,
                isAllCabangSelected = true
            )
        )
        assertEquals(setOf("m1", "m2", "m3"), top3)
    }

    @Test
    fun menuTerlarisHeader_stafHidesPeriodFiltersAndShowsTodayOnly_noMoneyShown() {
        val sampleRow = MenuRankingAnalytics.computeRanking(
            menus = menus,
            salesOrders = listOf(
                salesOrder("s1", "c1", "2026-12-27", OrderStatus.PAID, listOf(OrderItemLine(menuId = "m1", menuName = "Ayam Geprek", qty = 5)))
            ),
            makolOrders = emptyList(),
            period = BestSellerPeriod.HARI_INI,
            todayDateKey = "2026-12-27",
            selectedCabangId = "c1",
            isAllCabangSelected = false
        ).first()

        composeRule.setContent {
            KasWarungTheme {
                androidx.compose.foundation.layout.Column {
                    MenuTerlarisHeader(
                        selectedPeriod = BestSellerPeriod.HARI_INI,
                        isStaf = true,
                        branchLabel = "Cabang Pusat",
                        totalMenuCount = menus.size,
                        onSelectPeriod = {}
                    )
                    MenuTerlarisRowCard(row = sampleRow)
                }
            }
        }

        assertTrue(composeRule.onAllNodesWithTag("menu_terlaris_period_minggu_ini").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("menu_terlaris_period_bulan_ini").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("menu_terlaris_period_semua").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Hari Ini").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_terlaris_badge_paling_laris", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("5 terjual").assertIsDisplayed()
        composeRule.onNodeWithText("Rp 18.000").assertDoesNotExist()
        // Keep compiler happy if UserRole imported for clarity
        assertEquals(UserRole.STAF, UserRole.STAF)
    }

    @Test
    fun menuTerlaris_toggleAndPullUpCollapseAndExpandRowsAndPeriodFilters() {
        val sampleRow = MenuRankingAnalytics.computeRanking(
            menus = menus,
            salesOrders = listOf(
                salesOrder("s1", "c1", "2026-12-27", OrderStatus.PAID, listOf(OrderItemLine(menuId = "m1", menuName = "Ayam Geprek", qty = 5)))
            ),
            makolOrders = emptyList(),
            period = BestSellerPeriod.HARI_INI,
            todayDateKey = "2026-12-27",
            selectedCabangId = "c1",
            isAllCabangSelected = false
        ).first()

        composeRule.setContent {
            KasWarungTheme {
                var expanded by remember { mutableStateOf(true) }
                Column {
                    MenuTerlarisHeader(
                        selectedPeriod = BestSellerPeriod.HARI_INI,
                        isStaf = false,
                        branchLabel = "Cabang Pusat",
                        totalMenuCount = menus.size,
                        isExpanded = expanded,
                        onToggleExpanded = { expanded = !expanded },
                        onSelectPeriod = {}
                    )
                    AnimatedVisibility(visible = expanded) {
                        Column {
                            MenuTerlarisRowCard(row = sampleRow, onEditMenu = {})
                            MenuTerlarisPullUpHandle(onCollapse = { expanded = false })
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithTag("menu_terlaris_row_m1").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_terlaris_period_hari_ini").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_terlaris_edit_m1").assertIsDisplayed()

        // Collapse via toggle button
        composeRule.onNodeWithTag("menu_terlaris_toggle_button").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("menu_terlaris_row_m1").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("menu_terlaris_period_hari_ini").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Tampilkan").assertIsDisplayed()

        // Expand via downward swipe gesture on header
        composeRule.onNodeWithTag("menu_terlaris_section_header").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_terlaris_row_m1").assertIsDisplayed()

        // Collapse via pull-up handle click
        composeRule.onNodeWithTag("menu_terlaris_pull_up_handle").performClick()
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("menu_terlaris_row_m1").fetchSemanticsNodes().isEmpty())

        // Expand via toggle button and collapse via upward swipe gesture
        composeRule.onNodeWithTag("menu_terlaris_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_terlaris_pull_up_handle").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("menu_terlaris_row_m1").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun menuTerlarisRow_stafHasNoEditButton() {
        val sampleRow = MenuRankingAnalytics.computeRanking(
            menus = menus,
            salesOrders = emptyList(),
            makolOrders = emptyList(),
            period = BestSellerPeriod.HARI_INI,
            todayDateKey = "2026-12-27",
            selectedCabangId = "c1",
            isAllCabangSelected = false
        ).first()

        composeRule.setContent {
            KasWarungTheme {
                MenuTerlarisRowCard(row = sampleRow, onEditMenu = null)
            }
        }

        assertTrue(composeRule.onAllNodesWithTag("menu_terlaris_edit_${sampleRow.menu.id}").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun menuQuickEditDialog_editsNameAndPriceAndShowsBranchNotice() {
        var savedName: String? = null
        var savedPrice: Long? = null
        val menu = MenuItem(id = "m1", name = "Ayam Geprek", sellPrice = 18_000L)

        composeRule.setContent {
            KasWarungTheme {
                MenuQuickEditDialog(
                    menu = menu,
                    branchLabel = "Cabang Barat",
                    hasBranchPriceOverride = true,
                    onDismiss = {},
                    onSave = { n, p ->
                        savedName = n
                        savedPrice = p
                    }
                )
            }
        }

        composeRule.onNodeWithText("Harga khusus disimpan untuk Cabang Barat. Perubahan nama berlaku untuk semua cabang.")
            .performScrollTo()
            .assertIsDisplayed()

        // Blank name rejected
        composeRule.onNodeWithTag("quick_edit_menu_name_input").performTextClearance()
        composeRule.onNodeWithTag("quick_edit_menu_save_button").performClick()
        composeRule.onNodeWithTag("quick_edit_menu_error").performScrollTo().assertIsDisplayed()
        assertEquals(null, savedName)

        // Valid edit saved
        composeRule.onNodeWithTag("quick_edit_menu_name_input").performTextInput("Ayam Geprek Keju")
        composeRule.onNodeWithTag("quick_edit_menu_price_input").performTextClearance()
        composeRule.onNodeWithTag("quick_edit_menu_price_input").performTextInput("22000")
        composeRule.onNodeWithTag("quick_edit_menu_save_button").performClick()

        assertEquals("Ayam Geprek Keju", savedName)
        assertEquals(22_000L, savedPrice)
    }

    @Test
    fun menuQuickEditDialog_rejectsDuplicateNameInSameCategoryAndInvalidPrices_andSupportsBranchScope() {
        var savedName: String? = null
        var savedSell: Long? = null
        var savedCost: Long? = null
        var savedBranchOnly: Boolean? = null

        val target = MenuItem(id = "m1", name = "Ayam Geprek", category = "Makanan", sellPrice = 18_000L)
        val sameCatDuplicate = MenuItem(id = "m2", name = "Ayam Bakar", category = "Makanan", sellPrice = 20_000L)
        val otherCatSameName = MenuItem(id = "m3", name = "Es Teh", category = "Minuman", sellPrice = 5_000L)

        composeRule.setContent {
            KasWarungTheme {
                MenuQuickEditDialog(
                    menu = target,
                    initialCostPrice = 10_000L,
                    allMenus = listOf(target, sameCatDuplicate, otherCatSameName),
                    branchLabel = "Cabang Timur",
                    canSelectBranchScope = true,
                    onDismiss = {},
                    onSave = { _, _ -> },
                    onSaveDetailed = { n, s, c, branchOnly ->
                        savedName = n
                        savedSell = s
                        savedCost = c
                        savedBranchOnly = branchOnly
                    }
                )
            }
        }

        // Duplicate name in same category rejected (case-insensitive)
        composeRule.onNodeWithTag("quick_edit_menu_name_input").performTextClearance()
        composeRule.onNodeWithTag("quick_edit_menu_name_input").performTextInput("ayam bakar")
        composeRule.onNodeWithTag("quick_edit_menu_save_button").performClick()
        composeRule.onNodeWithTag("quick_edit_menu_error").performScrollTo().assertIsDisplayed()
        assertEquals(null, savedName)

        // Same name in different category allowed, check sell price == 0 rejected
        composeRule.onNodeWithTag("quick_edit_menu_name_input").performTextClearance()
        composeRule.onNodeWithTag("quick_edit_menu_name_input").performTextInput("Es Teh")
        composeRule.onNodeWithTag("quick_edit_menu_price_input").performTextClearance()
        composeRule.onNodeWithTag("quick_edit_menu_price_input").performTextInput("0")
        composeRule.onNodeWithTag("quick_edit_menu_save_button").performClick()
        composeRule.onNodeWithTag("quick_edit_menu_error").performScrollTo().assertIsDisplayed()
        assertEquals(null, savedName)

        // Cost price == 0 rejected
        composeRule.onNodeWithTag("quick_edit_menu_price_input").performTextClearance()
        composeRule.onNodeWithTag("quick_edit_menu_price_input").performTextInput("25000")
        composeRule.onNodeWithTag("quick_edit_menu_cost_input").performTextClearance()
        composeRule.onNodeWithTag("quick_edit_menu_cost_input").performTextInput("0")
        composeRule.onNodeWithTag("quick_edit_menu_save_button").performClick()
        composeRule.onNodeWithTag("quick_edit_menu_error").performScrollTo().assertIsDisplayed()
        assertEquals(null, savedName)

        // Choose branch-only scope and save valid sell + cost price
        composeRule.onNodeWithTag("quick_edit_scope_branch").performClick()
        composeRule.onNodeWithTag("quick_edit_menu_cost_input").performTextClearance()
        composeRule.onNodeWithTag("quick_edit_menu_cost_input").performTextInput("12000")
        composeRule.onNodeWithTag("quick_edit_menu_save_button").performClick()

        assertEquals("Es Teh", savedName)
        assertEquals(25_000L, savedSell)
        assertEquals(12_000L, savedCost)
        assertEquals(true, savedBranchOnly)
    }

    @Test
    fun menuTerlarisHeader_collapsedSummaryDisplaysTopMenuAndZeroFallback() {
        composeRule.setContent {
            KasWarungTheme {
                Column {
                    MenuTerlarisHeader(
                        selectedPeriod = BestSellerPeriod.HARI_INI,
                        isStaf = false,
                        branchLabel = "Cabang Pusat",
                        totalMenuCount = menus.size,
                        isExpanded = false,
                        collapsedSummary = "#1 Ayam Geprek • 5 terjual",
                        onToggleExpanded = {},
                        onSelectPeriod = {}
                    )
                    MenuTerlarisHeader(
                        selectedPeriod = BestSellerPeriod.HARI_INI,
                        isStaf = false,
                        branchLabel = "Cabang Pusat",
                        totalMenuCount = 0,
                        isExpanded = false,
                        collapsedSummary = "Belum ada penjualan",
                        onToggleExpanded = {},
                        onSelectPeriod = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("#1 Ayam Geprek • 5 terjual").assertIsDisplayed()
        composeRule.onNodeWithText("Belum ada penjualan").assertIsDisplayed()
    }

    @Test
    fun menuTerlarisRow_longPressTriggersEditCallback() {
        var edited = false
        val sampleRow = MenuRankingAnalytics.computeRanking(
            menus = menus,
            salesOrders = emptyList(),
            makolOrders = emptyList(),
            period = BestSellerPeriod.HARI_INI,
            todayDateKey = "2026-12-27",
            selectedCabangId = "c1",
            isAllCabangSelected = false
        ).first()

        composeRule.setContent {
            KasWarungTheme {
                MenuTerlarisRowCard(
                    row = sampleRow,
                    onEditMenu = { edited = true }
                )
            }
        }

        composeRule.onNodeWithTag("menu_terlaris_row_${sampleRow.menu.id}")
            .performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertTrue(edited)
    }

    @Test
    fun dapurSection_usesSingleLazyColumnContainingFiltersAndTickets() {
        val tickets = listOf(
            KitchenTicket(id = "t1", queueNumber = "A01", status = "MENUNGGU", orderType = "MAKAN_DI_TEMPAT"),
            KitchenTicket(id = "t2", queueNumber = "A02", status = "DIMASAK", orderType = "BUNGKUS")
        )
        composeRule.setContent {
            KasWarungTheme {
                DapurSection(
                    tickets = tickets,
                    onAdvanceStatus = { _, _ -> },
                    onPrintTicket = {}
                )
            }
        }

        composeRule.onNodeWithTag("dapur_ticket_list").assertIsDisplayed()
        composeRule.onNodeWithText("Antrian Dapur").assertIsDisplayed()
        composeRule.onNodeWithTag("dapur_ticket_list").performScrollToNode(hasTestTag("dapur_ticket_A01"))
        composeRule.onNodeWithText("A01").assertIsDisplayed()
    }

    @Test
    fun historicalSalesOrderSnapshot_isImmutableWhenMenuNameOrPriceChanges() {
        val originalMenu = MenuItem(id = "m1", name = "Ayam Geprek", sellPrice = 18_000L)
        val recordedOrder = salesOrder(
            id = "s_hist",
            cabangId = "c1",
            dateKey = "2026-12-27",
            status = OrderStatus.PAID,
            items = listOf(OrderItemLine(menuId = originalMenu.id, menuName = originalMenu.name, qty = 2, unitSellPrice = originalMenu.sellPrice))
        )

        // Simulate menu catalog update
        val updatedCatalogMenu = originalMenu.copy(name = "Ayam Geprek Spesial", sellPrice = 25_000L)
        val storedLine = recordedOrder.parseItems().single()

        assertEquals("Ayam Geprek Spesial", updatedCatalogMenu.name)
        assertEquals(25_000L, updatedCatalogMenu.sellPrice)
        assertEquals("Ayam Geprek", storedLine.menuName)
        assertEquals(18_000L, storedLine.unitSellPrice)
        assertEquals(36_000L, storedLine.lineTotal)
    }
}


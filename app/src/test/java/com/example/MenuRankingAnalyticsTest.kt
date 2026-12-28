package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.model.ALL_CABANG_ID
import com.example.model.MakolOrderItemLine
import com.example.model.MakolOrderStatus
import com.example.model.MakolQueueOrder
import com.example.model.MenuItem
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.ui.components.MenuTerlarisHeader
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
}

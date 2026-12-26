package com.example

import com.example.model.CashierPanelCalculations
import com.example.model.DailySummaryRecord
import com.example.model.EntryKind
import com.example.model.MenuItem
import com.example.model.MenuStockStatus
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.model.SalesSummaryPeriod
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ModernDashboardKasirTest {

    private val ayamPanir = MenuItem(
        id = "m_ayam",
        name = "Ayam Panir",
        category = "Makanan",
        sellPrice = 15_000L,
        available = true,
        trackStock = true,
        stockQty = 10,
        lowStockThreshold = 5
    )

    private val esTeh = MenuItem(
        id = "m_esteh",
        name = "Es Teh Manis",
        category = "Minuman",
        sellPrice = 5_000L,
        available = true,
        trackStock = true,
        stockQty = 3,
        lowStockThreshold = 5
    )

    private val sambalBawang = MenuItem(
        id = "m_sambal",
        name = "Sambal Bawang",
        category = "Tambahan",
        sellPrice = 4_000L,
        available = true,
        trackStock = true,
        stockQty = 0,
        lowStockThreshold = 5
    )

    @Test
    fun `select two menus direct qty edit uang pas and 50rb change calculation`() {
        // Select 2 menus with directly typed quantities: Ayam Panir x 2 (30.000) + Es Teh x 3 (15.000) = 45.000
        val cart = listOf(
            OrderItemLine(
                cartKey = "m_ayam||",
                menuId = ayamPanir.id,
                menuName = ayamPanir.name,
                category = ayamPanir.category,
                qty = 2,
                unitSellPrice = ayamPanir.sellPrice
            ),
            OrderItemLine(
                cartKey = "m_esteh||",
                menuId = esTeh.id,
                menuName = esTeh.name,
                category = esTeh.category,
                qty = 3,
                unitSellPrice = esTeh.sellPrice
            )
        )
        val totalBill = cart.sumOf { it.lineTotal }
        assertEquals(45_000L, totalBill)

        // Uang Pas -> kembalian 0
        val uangPasInput = CashierPanelCalculations.parseRupiahInput(totalBill.toString())
        assertEquals(0L, CashierPanelCalculations.computeChange(uangPasInput, totalBill))

        // 50rb -> kembalian 5.000
        val fiftyK = CashierPanelCalculations.parseRupiahInput("50.000")
        assertEquals(50_000L, fiftyK)
        assertEquals("50.000", CashierPanelCalculations.formatThousands(fiftyK))
        assertEquals(5_000L, CashierPanelCalculations.computeChange(fiftyK, totalBill))

        // Kurang bayar (20rb) -> -25.000
        val twentyK = CashierPanelCalculations.parseRupiahInput("20.000")
        assertEquals(-25_000L, CashierPanelCalculations.computeChange(twentyK, totalBill))
    }

    @Test
    fun `best seller ranking and stock status update after paid order`() {
        val today = "2026-12-26"
        val paidOrder = SalesOrder(
            id = "ord_1",
            receiptNumber = "WN-001",
            status = OrderStatus.PAID.value,
            dateKey = today,
            finalTotal = 45_000L,
            itemsJson = SalesOrder.encodeOrderItems(
                listOf(
                    OrderItemLine(
                        cartKey = "m_ayam||",
                        menuId = ayamPanir.id,
                        menuName = ayamPanir.name,
                        qty = 2,
                        unitSellPrice = 15_000L
                    ),
                    OrderItemLine(
                        cartKey = "m_esteh||",
                        menuId = esTeh.id,
                        menuName = esTeh.name,
                        qty = 5,
                        unitSellPrice = 5_000L
                    )
                )
            )
        )
        val cancelledOrder = SalesOrder(
            id = "ord_cancel",
            receiptNumber = "WN-002",
            status = OrderStatus.CANCELLED.value,
            dateKey = today,
            finalTotal = 40_000L,
            itemsJson = SalesOrder.encodeOrderItems(
                listOf(
                    OrderItemLine(
                        cartKey = "m_sambal||",
                        menuId = sambalBawang.id,
                        menuName = sambalBawang.name,
                        qty = 10,
                        unitSellPrice = 4_000L
                    )
                )
            )
        )

        val updatedMenus = listOf(
            ayamPanir.copy(stockQty = 8),       // Tersedia
            esTeh.copy(stockQty = 2),           // Menipis
            sambalBawang.copy(stockQty = 0)     // Habis
        )

        val ranking = CashierPanelCalculations.computeMenuPerformance(
            menus = updatedMenus,
            salesOrders = listOf(paidOrder, cancelledOrder),
            dateKeyPrefix = today,
            limit = 3
        )

        assertEquals(3, ranking.size)
        // Cancelled order must be excluded from ranking
        assertEquals("Es Teh Manis", ranking[0].menu.name)
        assertEquals(1, ranking[0].rank)
        assertEquals(5, ranking[0].soldQty)
        assertEquals(MenuStockStatus.MENIPIS, ranking[0].status)

        assertEquals("Ayam Panir", ranking[1].menu.name)
        assertEquals(2, ranking[1].rank)
        assertEquals(2, ranking[1].soldQty)
        assertEquals(MenuStockStatus.TERSEDIA, ranking[1].status)

        assertEquals("Sambal Bawang", ranking[2].menu.name)
        assertEquals(3, ranking[2].rank)
        assertEquals(0, ranking[2].soldQty)
        assertEquals(MenuStockStatus.HABIS, ranking[2].status)
    }

    @Test
    fun `sales summary computes harian mingguan bulanan tahunan and prefers dailySummary fast path`() {
        val today = "2026-12-26"
        val yesterday = Formatters.shiftDateKey(today, -1)
        val txs = listOf(
            WarungTransaction(
                id = "t1",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 45_000L,
                dateKey = today,
                transactionAtMillis = Formatters.millisFromDateKey(today)
            ),
            WarungTransaction(
                id = "t2",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 100_000L,
                dateKey = yesterday,
                transactionAtMillis = Formatters.millisFromDateKey(yesterday)
            ),
            // Non-operational transfer must be ignored
            WarungTransaction(
                id = "t3",
                entryKind = EntryKind.PINDAH_DANA.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 500_000L,
                dateKey = today,
                transactionAtMillis = Formatters.millisFromDateKey(today)
            ),
            // Soft deleted must be ignored
            WarungTransaction(
                id = "t4",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 200_000L,
                dateKey = today,
                deletedAtMillis = 1234L
            )
        )
        val orders = listOf(
            SalesOrder(
                id = "o1",
                status = OrderStatus.PAID.value,
                dateKey = today,
                itemsJson = SalesOrder.encodeOrderItems(
                    listOf(OrderItemLine(menuId = "m_ayam", menuName = "Ayam Panir", qty = 3, unitSellPrice = 15_000L))
                )
            ),
            SalesOrder(
                id = "o2",
                status = OrderStatus.PAID.value,
                dateKey = yesterday,
                itemsJson = SalesOrder.encodeOrderItems(
                    listOf(OrderItemLine(menuId = "m_esteh", menuName = "Es Teh", qty = 4, unitSellPrice = 5_000L))
                )
            )
        )
        val dailySummary = DailySummaryRecord(
            dateKey = today,
            totalMasuk = 120_000L,
            txCount = 4L
        )

        val harian = CashierPanelCalculations.computeSalesSummary(
            SalesSummaryPeriod.HARIAN, today, dailySummary, txs, orders
        )
        assertEquals(120_000L, harian.totalOmzet)
        assertEquals(4, harian.totalTransactions)
        assertEquals(3, harian.totalItemsSold)
        assertEquals(8, harian.points.size)

        val mingguan = CashierPanelCalculations.computeSalesSummary(
            SalesSummaryPeriod.MINGGUAN, today, dailySummary, txs, orders
        )
        assertEquals(145_000L, mingguan.totalOmzet)
        assertEquals(2, mingguan.totalTransactions)
        assertEquals(7, mingguan.totalItemsSold)
        assertEquals(7, mingguan.points.size)

        val bulanan = CashierPanelCalculations.computeSalesSummary(
            SalesSummaryPeriod.BULANAN, today, dailySummary, txs, orders
        )
        assertEquals(145_000L, bulanan.totalOmzet)
        assertEquals(4, bulanan.points.size)

        val tahunan = CashierPanelCalculations.computeSalesSummary(
            SalesSummaryPeriod.TAHUNAN, today, dailySummary, txs, orders
        )
        assertEquals(145_000L, tahunan.totalOmzet)
        assertEquals(12, tahunan.points.size)
        assertTrue(tahunan.points[11].amount == 145_000L) // Desember
    }

    @Test
    fun `resolveStockStatus detects tersedia menipis habis accurately`() {
        assertEquals(MenuStockStatus.TERSEDIA, CashierPanelCalculations.resolveStockStatus(ayamPanir))
        assertEquals(MenuStockStatus.MENIPIS, CashierPanelCalculations.resolveStockStatus(esTeh))
        assertEquals(MenuStockStatus.HABIS, CashierPanelCalculations.resolveStockStatus(sambalBawang))
        assertEquals(
            MenuStockStatus.HABIS,
            CashierPanelCalculations.resolveStockStatus(ayamPanir.copy(available = false))
        )
        assertEquals(
            MenuStockStatus.TERSEDIA,
            CashierPanelCalculations.resolveStockStatus(sambalBawang.copy(trackStock = false))
        )
    }
}

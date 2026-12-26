package com.example

import com.example.model.ApprovalActionKind
import com.example.model.ApprovalGuard
import com.example.model.ApprovalPinHasher
import com.example.model.ApprovalPolicySettings
import com.example.model.ApprovalValidationResult
import com.example.model.BillItemLine
import com.example.model.BillingCalculator
import com.example.model.BillingSettings
import com.example.model.CashClosingRecord
import com.example.model.DailyDigestCalculator
import com.example.model.EntryKind
import com.example.model.KitchenTicket
import com.example.model.MenuRecipe
import com.example.model.OpenBill
import com.example.model.OpenBillPlanner
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.PaymentMethod
import com.example.model.ProfitAndLossCalculator
import com.example.model.QueueNumberFormatter
import com.example.model.RecipeEngine
import com.example.model.RecipeIngredientLine
import com.example.model.SalesOrder
import com.example.model.StockItem
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.model.WhatsAppPhoneFormatter
import com.example.util.KitchenTicketPrinter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RestaurantSuiteTest {

    @Test
    fun tesLengkap_meja3_tiketDapur_tambahMenu_pisahBayar_pinBatal_stok_ringkasan() {
        // 1. Buat pesanan 2 menu di Meja 3 -> nomor antrian A-001
        val queueNo = QueueNumberFormatter.format(1)
        assertEquals("A-001", queueNo)

        val item1 = OrderItemLine(
            cartKey = "l1",
            menuId = "m_ayam",
            menuName = "Ayam Panir",
            qty = 2,
            unitSellPrice = 20_000L,
            variantsLabel = "Pedas Sedang",
            note = "Sambal pisah"
        )
        val item2 = OrderItemLine(
            cartKey = "l2",
            menuId = "m_es_teh",
            menuName = "Es Teh Manis",
            qty = 1,
            unitSellPrice = 5_000L
        )

        // 2. Tiket dapur berisi antrian, Meja 3, menu/varian/catatan, TANPA harga
        val ticket = KitchenTicket(
            id = "t1",
            cabangId = "cabang_1",
            cabangName = "Warung Nyanyak Pusat",
            dateKey = "2026-12-26",
            queueNumber = queueNo,
            queueSeq = 1,
            orderType = OrderType.MAKAN_DI_TEMPAT.value,
            tableNumber = "3",
            itemsJson = SalesOrder.encodeOrderItems(listOf(item1, item2)),
            note = "Antar cepat"
        )
        val ticketText = KitchenTicketPrinter.buildKitchenTicketText(ticket)
        assertTrue(ticketText.contains("A-001"))
        assertTrue(ticketText.contains("MEJA        : 3"))
        assertTrue(ticketText.contains("2x  Ayam Panir"))
        assertTrue(ticketText.contains("Pedas Sedang"))
        assertTrue(ticketText.contains("Sambal pisah"))
        assertTrue(ticketText.contains("1x  Es Teh Manis"))
        assertFalse("Tiket dapur tidak boleh menampilkan harga", ticketText.contains("Rp"))
        assertFalse("Tiket dapur tidak boleh menampilkan nominal harga", ticketText.contains("20000"))

        // 3. Buka bill Meja 3 lalu tambah menu ke-3 dengan PPN 11%, layanan 5%, pembulatan Rp100
        val billLines = listOf(
            BillItemLine(lineId = "b1", menuId = "m_ayam", menuName = "Ayam Panir", qty = 2, unitSellPrice = 20_000L, sentToKitchen = true),
            BillItemLine(lineId = "b2", menuId = "m_es_teh", menuName = "Es Teh Manis", qty = 1, unitSellPrice = 5_000L, sentToKitchen = true),
            BillItemLine(lineId = "b3", menuId = "m_nasi", menuName = "Nasi Putih", qty = 1, unitSellPrice = 6_000L, sentToKitchen = false)
        )
        val billing = BillingSettings(
            ppnEnabled = true,
            ppnPercent = 11.0,
            serviceChargeEnabled = true,
            serviceChargePercent = 5.0,
            serviceChargeDineInOnly = true,
            roundingEnabled = true,
            roundingStep = 100L
        )
        val breakdown = OpenBillPlanner.recalculateTotals(billLines, discountAmount = 0L, billingSettings = billing)
        assertEquals(51_000L, breakdown.subtotal)
        assertEquals(2_550L, breakdown.serviceChargeAmount) // 5% dari 51.000
        assertEquals(5_891L, breakdown.taxAmount) // 11% dari 53.550 = 5890.5 -> 5891
        assertEquals(0L, breakdown.finalTotal % 100L) // Dibulatkan ke Rp100 terdekat

        // 4. Bayar sebagian per menu (1 Ayam Panir + 1 Es Teh Manis)
        val (afterPartial, paidNow) = OpenBillPlanner.applyPartialItemPayment(
            billLines,
            mapOf("b1" to 1, "b2" to 1)
        )
        assertEquals(25_000L, paidNow)
        assertEquals(1, afterPartial.first { it.lineId == "b1" }.remainingQty)
        assertEquals(0, afterPartial.first { it.lineId == "b2" }.remainingQty)
        assertEquals(26_000L, OpenBillPlanner.computeUnpaidSubtotal(afterPartial))

        // 5. Coba batal TANPA PIN -> harus DITOLAK; PIN salah -> DITOLAK; PIN benar + alasan -> DIIZINKAN
        val salt = ApprovalPinHasher.generateSalt()
        val hash = ApprovalPinHasher.hashPin("1234", salt)
        val policy = ApprovalPolicySettings(
            pinSalt = salt,
            pinHash = hash,
            requirePinCancel = true,
            discountThresholdPercent = 10,
            discountThresholdNominal = 20_000L
        )
        assertTrue(
            ApprovalGuard.validate(
                action = ApprovalActionKind.BATAL_PESANAN,
                policy = policy,
                enteredPin = "",
                reason = "Salah pesan"
            ) is ApprovalValidationResult.Rejected
        )
        assertTrue(
            ApprovalGuard.validate(
                action = ApprovalActionKind.BATAL_PESANAN,
                policy = policy,
                enteredPin = "9999",
                reason = "Salah pesan"
            ) is ApprovalValidationResult.Rejected
        )
        assertTrue(
            ApprovalGuard.validate(
                action = ApprovalActionKind.BATAL_PESANAN,
                policy = policy,
                enteredPin = "1234",
                reason = "Salah pesan"
            ) is ApprovalValidationResult.Allowed
        )

        // 6. Cek pengurangan stok bahan otomatis berdasarkan resep & HPP
        val stockAyam = StockItem(id = "s_ayam", name = "Ayam Fillet", unit = "kg", qty = 1, qtyDecimal = 0.35, minQty = 1, unitCost = 60_000L)
        val stockBeras = StockItem(id = "s_beras", name = "Beras", unit = "kg", qty = 5, qtyDecimal = 5.0, minQty = 2, unitCost = 14_000L)
        val recipeAyam = MenuRecipe(
            id = "m_ayam",
            menuId = "m_ayam",
            menuName = "Ayam Panir",
            ingredientsJson = MenuRecipe.encodeIngredients(
                listOf(
                    RecipeIngredientLine(stockItemId = "s_ayam", ingredientName = "Ayam Fillet", unit = "kg", qtyPerServing = 0.15, unitCost = 60_000L)
                )
            )
        )
        val hppAyam = RecipeEngine.computeHpp(recipeAyam.parseIngredients(), mapOf("s_ayam" to stockAyam, "s_beras" to stockBeras))
        assertEquals(9_000L, hppAyam)

        val deductions = RecipeEngine.computeDeductions(
            soldItems = listOf(item1), // 2x Ayam Panir -> butuh 0.30 kg
            recipesByMenuId = mapOf("m_ayam" to recipeAyam)
        )
        assertEquals(0.30, deductions["s_ayam"] ?: 0.0, 0.0001)

        val updatedStockAyam = stockAyam.copy(qtyDecimal = stockAyam.effectiveQty - (deductions["s_ayam"] ?: 0.0))
        val depletedMenus = RecipeEngine.findDepletedMenuIds(
            updatedStockById = mapOf("s_ayam" to updatedStockAyam),
            recipes = listOf(recipeAyam)
        )
        assertTrue("Menu Ayam Panir harus otomatis ditandai habis karena sisa 0.05 kg < 0.15 kg", depletedMenus.contains("m_ayam"))

        // 7. Cek Laba Rugi, Ringkasan Harian & Format WhatsApp
        val txList = listOf(
            WarungTransaction(
                id = "tx1",
                dateKey = "2026-12-26",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PEMASUKAN.value,
                amount = 100_000L,
                paymentMethod = PaymentMethod.TUNAI.label
            ),
            WarungTransaction(
                id = "tx2",
                dateKey = "2026-12-26",
                entryKind = EntryKind.OPERASIONAL.value,
                type = TransactionType.PENGELUARAN.value,
                amount = 30_000L,
                category = "Gas & Listrik",
                paymentMethod = PaymentMethod.TUNAI.label
            )
        )
        val paidOrders = listOf(
            SalesOrder(
                id = "o1",
                dateKey = "2026-12-26",
                status = OrderStatus.PAID.value,
                subtotal = 100_000L,
                finalTotal = 100_000L,
                itemsJson = SalesOrder.encodeOrderItems(listOf(item1))
            ),
            SalesOrder(
                id = "o2",
                dateKey = "2026-12-26",
                status = OrderStatus.CANCELLED.value,
                finalTotal = 20_000L
            )
        )
        val pnl = ProfitAndLossCalculator.compute(
            periodTitle = "2026-12",
            periodSubtitle = "Pusat",
            periodTransactions = txList,
            periodOrders = paidOrders,
            menuCostsByMenuId = emptyMap(),
            recipesByMenuId = mapOf("m_ayam" to recipeAyam),
            stockById = mapOf("s_ayam" to stockAyam)
        )
        assertEquals(18_000L, pnl.hpp) // 2 * 9.000
        assertEquals(82_000L, pnl.grossProfit)
        assertEquals(52_000L, pnl.netProfit)

        val digest = DailyDigestCalculator.build(
            dateKey = "2026-12-26",
            branchName = "Pusat",
            transactions = txList,
            cashClosings = listOf(CashClosingRecord(dateKey = "2026-12-26", difference = -5_000L, recordedAtMillis = 1000L)),
            salesOrders = paidOrders
        )
        assertEquals(100_000L, digest.salesTotal)
        assertEquals(30_000L, digest.expenseTotal)
        assertEquals(70_000L, digest.profit)
        assertEquals(-5_000L, digest.cashDifference)
        assertEquals(1, digest.cancelCount)
        assertTrue(digest.formatNotificationBody().contains("Batal 1"))

        assertEquals("628123456789", WhatsAppPhoneFormatter.normalizeForWa("0812-3456-789"))
        assertTrue(WhatsAppPhoneFormatter.buildDirectWaUrl("08123456789", "Halo")!!.startsWith("https://wa.me/628123456789"))
    }
}

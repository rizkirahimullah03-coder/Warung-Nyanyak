package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.model.DrawerMovement
import com.example.model.DrawerMovementKind
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.ui.components.QrisPaymentDialog
import com.example.ui.theme.KasWarungTheme
import com.example.util.BluetoothPrinterHelper
import com.example.util.PrinterSettings
import com.example.util.PrinterSettingsManager
import com.example.util.TerbilangHelper
import com.example.viewmodel.WarungViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class FeatureBatch5Test {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun terbilangHelper_formatsIndonesianAmountsAndQrisSpeech() {
        assertEquals("nol", TerbilangHelper.toWords(0L))
        assertEquals("seribu", TerbilangHelper.toWords(1_000L))
        assertEquals("tiga puluh ribu", TerbilangHelper.toWords(30_000L))
        assertEquals("seratus dua puluh lima ribu lima ratus", TerbilangHelper.toWords(125_500L))
        assertEquals(
            "Pembayaran QRIS diterima, sejumlah tiga puluh ribu rupiah",
            TerbilangHelper.qrisConfirmationSpeech(30_000L)
        )
    }

    @Test
    fun printerSettingsManager_defaultsTo80mmAndPersistsSettings() {
        context.getSharedPreferences("kas_warung_printer_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()

        val defaults = PrinterSettingsManager.load(context)
        assertEquals(80, defaults.paperWidthMm)
        assertEquals(48, defaults.charWidth)
        assertTrue(defaults.autoCut)
        assertTrue(defaults.autoPrintAfterPay)
        assertEquals(1, defaults.safeCopies)
        assertFalse(defaults.openCashDrawer)

        PrinterSettingsManager.save(
            context,
            PrinterSettings(
                paperWidthMm = 58,
                autoCut = false,
                copies = 3,
                openCashDrawer = true,
                autoPrintAfterPay = false,
                storeAddress = "Jl. Kenangan No. 12"
            )
        )
        val saved = PrinterSettingsManager.load(context)
        assertEquals(58, saved.paperWidthMm)
        assertEquals(32, saved.charWidth)
        assertFalse(saved.autoCut)
        assertEquals(3, saved.safeCopies)
        assertTrue(saved.openCashDrawer)
        assertFalse(saved.autoPrintAfterPay)
        assertEquals("Jl. Kenangan No. 12", saved.storeAddress)
    }

    @Test
    fun bluetoothPrinterHelper_builds80mmReceiptWithCutAndCashDrawerCommands() {
        val order = SalesOrder(
            id = "ord_test_80",
            receiptNumber = "WN-080",
            status = "PAID",
            orderType = "MAKAN_DI_TEMPAT",
            tableNumber = "5",
            itemsJson = """[{"menuId":"m1","menuName":"Ayam Geprek","qty":2,"unitPrice":15000,"lineTotal":30000,"variantsLabel":""}]""",
            subtotal = 30_000L,
            finalTotal = 30_000L,
            paidAmount = 50_000L,
            changeAmount = 20_000L,
            paymentMethod = "Tunai",
            cashierName = "Rizki"
        )
        val bytes = BluetoothPrinterHelper.buildPosOrderEscPos(
            context = context,
            order = order,
            settings = PrinterSettings(
                paperWidthMm = 80,
                autoCut = true,
                copies = 1,
                openCashDrawer = true,
                storeAddress = "Jl. Warung Nyanyak 88"
            )
        )
        val text = bytes.toString(Charsets.ISO_8859_1)
        assertTrue("Expected 48-char divider for 80mm paper", text.contains("-".repeat(48)))
        assertTrue("Expected store address in receipt", text.contains("Jl. Warung Nyanyak 88"))
        assertTrue("Expected GS V auto-cut command", containsSequence(bytes, byteArrayOf(0x1D, 0x56, 0x42, 0x03)))
        assertTrue("Expected ESC p cash drawer kick", containsSequence(bytes, byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte())))
    }

    @Test
    fun qrisPaymentDialog_showsConfirmAndCancelButtonsAndCallsCallbacks() {
        var receivedClicked = 0
        var cancelClicked = 0
        composeRule.setContent {
            KasWarungTheme {
                QrisPaymentDialog(
                    amountToPay = 30_000L,
                    qrisImageBase64 = null,
                    qrisPayload = null,
                    canManageQris = false,
                    onUploadQrisImage = null,
                    onPaymentReceived = { receivedClicked++ },
                    onCancelPayment = { cancelClicked++ },
                    onDismiss = { cancelClicked++ }
                )
            }
        }
        composeRule.onNodeWithTag("qris_payment_received_button").assertIsDisplayed().performClick()
        assertEquals(1, receivedClicked)

        composeRule.onNodeWithTag("qris_cancel_payment_button").assertIsDisplayed().performClick()
        assertEquals(1, cancelClicked)
    }

    @Test
    fun uangLaciBalance_isIsolatedFromOperationalWalletTotal() {
        val transactions = listOf(
            WarungTransaction(
                id = "tx_income",
                entryKind = EntryKind.OPERASIONAL.name,
                type = TransactionType.PEMASUKAN.name,
                amount = 100_000L,
                paymentMethod = PaymentMethod.TUNAI.label
            ),
            WarungTransaction(
                id = "tx_transfer_to_drawer",
                entryKind = EntryKind.PINDAH_DANA.name,
                type = TransactionType.PENGELUARAN.name,
                amount = 50_000L,
                paymentMethod = PaymentMethod.TUNAI.label,
                targetPaymentMethod = PaymentMethod.UANG_LACI.label
            )
        )
        val movements = listOf(
            DrawerMovement(
                id = "m1",
                kind = DrawerMovementKind.TAMBAH.name,
                amount = 30_000L,
                reason = "Receh",
                dateKey = "2026-12-19"
            ),
            DrawerMovement(
                id = "m2",
                kind = DrawerMovementKind.AMBIL.name,
                amount = 10_000L,
                reason = "Setor",
                dateKey = "2026-12-19"
            )
        )

        val wallets = WarungViewModel.calculateWalletBalances(transactions)
        assertEquals(50_000L, wallets.tunai)
        assertEquals(50_000L, wallets.uangLaci)
        assertEquals("Uang Laci must NOT be included in operational WalletBalances.total", 50_000L, wallets.total)

        val laciBalance = WarungViewModel.calculateUangLaciBalance(
            initialAmount = 200_000L,
            movements = movements,
            transactions = transactions
        )
        // 200k initial + 30k - 10k + 50k transfer in = 270k
        assertEquals(270_000L, laciBalance)
        assertEquals(20_000L, WarungViewModel.calculateTodayDrawerMovementNet(movements, todayKey = "2026-12-19"))
    }

    private fun containsSequence(haystack: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || haystack.size < needle.size) return false
        for (i in 0..haystack.size - needle.size) {
            var matched = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }
}

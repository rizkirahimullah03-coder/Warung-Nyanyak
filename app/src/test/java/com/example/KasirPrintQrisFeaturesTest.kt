package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.model.MenuItem
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.ui.components.QrisPaymentDialog
import com.example.ui.screens.KasirScreen
import com.example.ui.theme.KasWarungTheme
import com.example.util.BluetoothPrinterHelper
import com.example.util.PrintHelper
import com.example.util.PrintPaperFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class KasirPrintQrisFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun kasirMenuCard_showsMinusAndPlus_andDecrementsWhenInCart() {
        val menu = MenuItem(
            id = "m_geprek",
            name = "Ayam Geprek",
            category = "Makanan",
            sellPrice = 15000L,
            available = true
        )
        var addCount = 0
        var decCount = 0

        composeRule.setContent {
            KasWarungTheme {
                KasirScreen(
                    userRole = UserRole.CEO,
                    menus = listOf(menu),
                    visibleMenuCategories = listOf("Makanan"),
                    cartItems = emptyList(),
                    editingDraftOrder = null,
                    salesOrders = emptyList(),
                    onAddToCart = { _, _, _, _, _ -> addCount++ },
                    onClearDraft = {},
                    onOpenCartSheet = {},
                    onOpenOrdersSheet = {},
                    onOpenMenuProduk = {},
                    onDecrementMenuFromCart = { decCount++ }
                )
            }
        }

        // Saat keranjang kosong, tombol - tetap tampil tapi nonaktif; tombol + aktif
        composeRule.onNodeWithTag("kasir_menu_minus_m_geprek").assertIsDisplayed().assertIsNotEnabled()
        composeRule.onNodeWithTag("kasir_menu_options_m_geprek").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("kasir_menu_options_m_geprek").performClick()
        assertEquals(1, addCount)
    }

    @Test
    fun kasirMenuCard_minusButtonEnabledWhenInCart() {
        val menu = MenuItem(
            id = "m_es_teh",
            name = "Es Teh Manis",
            category = "Minuman",
            sellPrice = 5000L,
            available = true
        )
        var decrementedId = ""
        val cartLine = OrderItemLine(
            cartKey = "m_es_teh||",
            menuId = "m_es_teh",
            menuName = "Es Teh Manis",
            category = "Minuman",
            qty = 2,
            unitSellPrice = 5000L
        )

        composeRule.setContent {
            KasWarungTheme {
                KasirScreen(
                    userRole = UserRole.STAF,
                    menus = listOf(menu),
                    visibleMenuCategories = listOf("Minuman"),
                    cartItems = listOf(cartLine),
                    editingDraftOrder = null,
                    salesOrders = emptyList(),
                    onAddToCart = { _, _, _, _, _ -> },
                    onClearDraft = {},
                    onOpenCartSheet = {},
                    onOpenOrdersSheet = {},
                    onOpenMenuProduk = {},
                    onDecrementMenuFromCart = { decrementedId = it }
                )
            }
        }

        composeRule.onNodeWithTag("kasir_menu_minus_m_es_teh").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("kasir_menu_minus_m_es_teh").performClick()
        assertEquals("m_es_teh", decrementedId)
    }

    @Test
    fun bluetoothEscPos_encodesLogoRasterAndStrukKasirHeader() {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        bmp.setPixel(2, 2, Color.BLACK)
        bmp.setPixel(3, 2, Color.BLACK)

        val raster = BluetoothPrinterHelper.encodeBitmapToEscPosRaster(bmp, maxWidthPx = 16)
        assertTrue(raster.size > 8)
        assertEquals(0x1D.toByte(), raster[0])
        assertEquals(0x76.toByte(), raster[1])
        assertEquals(0x30.toByte(), raster[2])
        assertEquals(0x00.toByte(), raster[3])

        val order = SalesOrder(
            id = "ord_1",
            receiptNumber = "WN-001",
            status = OrderStatus.PAID.value,
            orderType = OrderType.BAWA_PULANG.value,
            itemsJson = SalesOrder.encodeOrderItems(
                listOf(
                    OrderItemLine(
                        cartKey = "m1||",
                        menuId = "m1",
                        menuName = "Nasi Ayam Geprek",
                        category = "Makanan",
                        qty = 2,
                        unitSellPrice = 15000L
                    )
                )
            ),
            subtotal = 30000L,
            finalTotal = 30000L,
            paidAmount = 50000L,
            changeAmount = 20000L,
            paymentMethod = "Tunai",
            dateKey = "2026-12-19",
            cashierName = "Rizki",
            orderAtMillis = 1700000000000L
        )
        val payload = BluetoothPrinterHelper.buildPosOrderEscPos(context, order)
        val text = payload.toString(Charset.forName("CP437"))
        assertTrue(text.contains("WARUNG NYANYAK"))
        assertTrue(text.contains("Struk Kasir Warung Nyanyak"))
        assertTrue(text.contains("WN-001"))
        assertTrue(text.contains("Nasi Ayam Geprek"))
    }

    @Test
    fun printHelper_loadsWarungLogoForReceipts() {
        val logo = PrintHelper.loadLogoBitmap(context)
        assertTrue("Logo Warung Nyanyak harus bisa dimuat untuk struk", logo != null && logo.width > 0 && logo.height > 0)
    }

    @Test
    fun qrisPaymentDialog_showsAmountAndImageOrEmptyState() {
        val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
        val fakeQrisBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        composeRule.setContent {
            KasWarungTheme {
                QrisPaymentDialog(
                    amountToPay = 45000L,
                    qrisImageBase64 = fakeQrisBase64,
                    canManageQris = false,
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("QRIS Warung Nyanyak").assertIsDisplayed()
        composeRule.onNodeWithTag("qris_dialog_amount_text").assertIsDisplayed()
        composeRule.onNodeWithTag("qris_dialog_image").assertIsDisplayed()
    }
}

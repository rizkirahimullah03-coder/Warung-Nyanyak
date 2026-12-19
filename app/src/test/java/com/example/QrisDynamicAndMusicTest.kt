package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.QrisPaymentDialog
import com.example.ui.theme.KasWarungTheme
import com.example.util.OrderSuccessSoundPlayer
import com.example.util.QrisDynamicHelper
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
class QrisDynamicAndMusicTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun buildSampleShopeeStaticQris(): String {
        val body = buildString {
            append("000201") // Payload Format Indicator
            append("010211") // Static QRIS
            // Tag 26: Merchant Account Info (Shopee Partner / AirPay)
            val merchantSub = "0014COM.SHOPEE.WWW01189360091800215364200209000123456"
            append("26${merchantSub.length.toString().padStart(2, '0')}$merchantSub")
            append("52045812") // MCC Eating Places
            append("5303360")  // Currency IDR
            append("5802ID")   // Country ID
            append("5914WARUNG NYANYAK")
            append("6007JAKARTA")
            append("6304")
        }
        return body + QrisDynamicHelper.crc16CcittFalse(body)
    }

    @Test
    fun qrisDynamicHelper_validatesStaticAndBuildsValidDynamicShopeeQris() {
        val staticQris = buildSampleShopeeStaticQris()
        assertTrue(QrisDynamicHelper.isValidQrisPayload(staticQris))
        assertFalse(QrisDynamicHelper.isValidQrisPayload(staticQris.dropLast(4) + "0000"))
        assertFalse(QrisDynamicHelper.isValidQrisPayload("123456"))

        val meta = QrisDynamicHelper.extractMetadata(staticQris)
        assertTrue(meta.isShopeePartner)
        assertEquals("WARUNG NYANYAK", meta.merchantName)
        assertFalse(meta.isDynamicOriginally)

        val dynamicQris = QrisDynamicHelper.buildDynamicQris(staticQris, 45000L)
        assertTrue(QrisDynamicHelper.isValidQrisPayload(dynamicQris))

        val tags = QrisDynamicHelper.parseTlv(dynamicQris)
        assertEquals("12", tags.firstOrNull { it.first == "01" }?.second)
        assertEquals("45000", tags.firstOrNull { it.first == "54" }?.second)
        assertEquals("WARUNG NYANYAK", tags.firstOrNull { it.first == "59" }?.second)
    }

    @Test
    fun qrisDynamicHelper_encodesAndDecodesQrBitmapRoundTrip() {
        val staticQris = buildSampleShopeeStaticQris()
        val dynamicQris = QrisDynamicHelper.buildDynamicQris(staticQris, 27500L)

        val bitmap = QrisDynamicHelper.encodeQrBitmap(dynamicQris, sizePx = 512)
        assertEquals(512, bitmap.width)
        assertEquals(512, bitmap.height)

        val decoded = QrisDynamicHelper.decodeQrFromBitmap(bitmap)
        assertEquals(dynamicQris, decoded)
    }

    @Test
    fun orderSuccessSoundPlayer_persistsToggleAndHasValidBundledWav() {
        // Default enabled
        assertTrue(OrderSuccessSoundPlayer.isEnabled(context))
        OrderSuccessSoundPlayer.setEnabled(context, false)
        assertFalse(OrderSuccessSoundPlayer.isEnabled(context))
        OrderSuccessSoundPlayer.setEnabled(context, true)
        assertTrue(OrderSuccessSoundPlayer.isEnabled(context))

        val wavBytes = context.resources.openRawResource(R.raw.order_success_jingle).use { it.readBytes() }
        assertTrue("WAV harus lebih dari 50KB", wavBytes.size > 50_000)
        assertEquals("RIFF", String(wavBytes.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals("WAVE", String(wavBytes.copyOfRange(8, 12), Charsets.US_ASCII))
    }

    @Test
    fun qrisPaymentDialog_showsDynamicShopeePartnerBadgeAndButton() {
        val staticQris = buildSampleShopeeStaticQris()

        composeRule.setContent {
            KasWarungTheme {
                QrisPaymentDialog(
                    amountToPay = 35000L,
                    qrisImageBase64 = null,
                    qrisPayload = staticQris,
                    canManageQris = false,
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("qris_dynamic_badge").assertIsDisplayed()
        composeRule.onNode(
            hasText("Shopee Partner", substring = true) and
                hasText("WARUNG NYANYAK", substring = true) and
                hasAnyAncestor(hasTestTag("qris_dynamic_badge"))
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("qris_open_shopee_partner_button").assertIsDisplayed()
    }
}

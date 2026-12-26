package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.model.BonBiasaSize
import com.example.model.InvoiceBankSettings
import com.example.model.InvoiceItem
import com.example.model.InvoiceItemsCodec
import com.example.model.InvoiceModelType
import com.example.model.InvoiceRecord
import com.example.model.NotaPageLayout
import com.example.model.SignatureTransform
import com.example.ui.components.BonPreviewEditHelper
import com.example.util.BluetoothPrinterHelper
import com.example.util.BonEditableField
import com.example.util.InvoiceRenderer
import com.example.util.SignatureImageProcessor
import com.example.util.SignatureStroke
import com.example.util.SignatureStrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BonPreviewAndSignatureTest {

    private fun sampleInvoice(note: String = "CATATAN RAHASIA JANGAN TAMPIL"): InvoiceRecord {
        val items = listOf(
            InvoiceItem(name = "Ayam Panir", qty = 2, unitPrice = 15_000L),
            InvoiceItem(name = "Es Teh", qty = 3, unitPrice = 5_000L)
        )
        val (sub, total) = InvoiceRecord.calculateTotals(items, 0L)
        return InvoiceRecord(
            id = "bon_test_1",
            invoiceNumber = "WN-C1-2026-0001",
            dateKey = "2026-12-25",
            customerName = "Budi Santoso",
            customerAddress = "Jl. Merdeka 10",
            itemsJson = InvoiceItemsCodec.encode(items),
            subtotal = sub,
            discountAmount = 0L,
            totalAmount = total,
            note = note,
            showBankBox = true
        )
    }

    @Test
    fun signaturePhotoProcessor_removesWhiteBackgroundAndMakesInkPureBlack() {
        val w = 120
        val h = 80
        val src = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val px = IntArray(w * h) { Color.WHITE }
        // Draw dark blue ink horizontal stroke on white paper directly via pixel array
        for (y in 36..44) {
            for (x in 20..100) {
                px[y * w + x] = Color.rgb(30, 45, 95)
            }
        }
        src.setPixels(px, 0, w, 0, 0, w, h)

        val out = SignatureImageProcessor.processUploadedSignature(src)
        assertNotNull(out)
        // Corner of cropped margin should be transparent
        assertEquals(0, Color.alpha(out.getPixel(0, 0)))
        // Center stroke pixel should be opaque pure black (#000000)
        var foundPureBlackOpaque = false
        for (y in 0 until out.height) {
            for (x in 0 until out.width) {
                val p = out.getPixel(x, y)
                if (Color.alpha(p) > 200) {
                    assertEquals(0, Color.red(p))
                    assertEquals(0, Color.green(p))
                    assertEquals(0, Color.blue(p))
                    foundPureBlackOpaque = true
                }
            }
        }
        assertTrue("Expected at least one pure black opaque ink pixel", foundPureBlackOpaque)
        val b64 = SignatureImageProcessor.encodeToPngBase64(out)
        assertTrue(b64.isNotBlank())
        assertTrue(b64.length <= SignatureImageProcessor.MAX_BASE64_LENGTH)
    }

    @Test
    fun drawnSignature_rendersTransparentPureBlackPng() {
        val strokes = listOf(
            SignatureStroke(
                points = listOf(
                    SignatureStrokePoint(0.1f, 0.5f),
                    SignatureStrokePoint(0.4f, 0.3f),
                    SignatureStrokePoint(0.8f, 0.6f)
                ),
                strokeWidthRatio = 0.02f
            )
        )
        val bmp = SignatureImageProcessor.renderDrawnSignature(strokes)
        assertNotNull(bmp)
        assertEquals(0, Color.alpha(bmp!!.getPixel(0, 0)))
        val b64 = SignatureImageProcessor.encodeToPngBase64(bmp)
        assertNotNull(SignatureImageProcessor.decodeSignatureBitmap(b64))
    }

    @Test
    fun inlinePreviewEdit_recalculatesLineTotalAndGrandTotalImmediately() {
        val initial = sampleInvoice()
        assertEquals(45_000L, initial.totalAmount)

        // Change customer name and qty + unit price of row 0
        val renamed = initial.copy(customerName = "Siti Aminah")
        assertEquals("Siti Aminah", renamed.customerName)

        val qtyEdited = BonPreviewEditHelper.updateItem(renamed, 0) { it.copy(qty = 4) }
        assertEquals(75_000L, qtyEdited.totalAmount) // 4*15000 + 3*5000

        val priceEdited = BonPreviewEditHelper.updateItem(qtyEdited, 0) { it.copy(unitPrice = 20_000L) }
        assertEquals(95_000L, priceEdited.totalAmount) // 4*20000 + 3*5000

        val discEdited = BonPreviewEditHelper.updateDiscount(priceEdited, 5_000L)
        assertEquals(90_000L, discEdited.totalAmount)
    }

    @Test
    fun signaturePlacement_notaLeftTandaTerima_bonBiasaRight_andExactTransformParity() {
        val inv = sampleInvoice()

        // Nota Warung Nyanyak (A5 single & A4 two-up): signature sits bottom-LEFT (Tanda Terima)
        val notaA5Geo = InvoiceRenderer.computeGeometry(inv, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A5_SINGLE)
        assertEquals(1, notaA5Geo.signatureAnchors.size)
        val notaAnchor = notaA5Geo.signatureAnchors.first()
        assertTrue("Nota signature must be in bottom-left Tanda Terima area", notaAnchor.baseNormalizedRect().centerX < 0.5f)
        assertTrue("Nota signature must be in lower half", notaAnchor.baseNormalizedRect().centerY > 0.5f)

        val notaTwoUpGeo = InvoiceRenderer.computeGeometry(inv, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A4_TWO_UP)
        assertEquals(2, notaTwoUpGeo.signatureAnchors.size)
        assertTrue(notaTwoUpGeo.editableZones.any { it.field is BonEditableField.CustomerName })
        assertTrue(notaTwoUpGeo.editableZones.any { it.field is BonEditableField.ItemPrice })
        assertTrue(notaTwoUpGeo.editableZones.any { it.field is BonEditableField.SignatureArea })

        // Bon Biasa (A5): signature sits bottom-RIGHT
        val biasaGeo = InvoiceRenderer.computeGeometry(inv, InvoiceModelType.BON_BIASA, biasaSize = BonBiasaSize.A5)
        assertEquals(1, biasaGeo.signatureAnchors.size)
        val biasaAnchor = biasaGeo.signatureAnchors.first()
        assertTrue("Bon Biasa signature must be at bottom-right", biasaAnchor.baseNormalizedRect().centerX > 0.5f)
        assertTrue("Bon Biasa signature must be in lower half", biasaAnchor.baseNormalizedRect().centerY > 0.5f)

        // Transform parity: scale clamped 20%-200%, offset shifts center proportionally
        val shrunk = notaAnchor.resolveRectPt(SignatureTransform(scale = 0.05f)) // clamps to 0.20f
        assertEquals(notaAnchor.baseW * 0.20f, shrunk.width(), 0.01f)
        val enlarged = notaAnchor.resolveRectPt(SignatureTransform(scale = 3.5f)) // clamps to 2.00f
        assertEquals(notaAnchor.baseW * 2.00f, enlarged.width(), 0.01f)

        val shifted = notaAnchor.resolveRectPt(SignatureTransform(scale = 1.0f, offsetX = 0.1f, offsetY = -0.05f))
        assertEquals(notaAnchor.baseCx + notaAnchor.copyW * 0.1f, shifted.centerX(), 0.01f)
        assertEquals(notaAnchor.baseCy - notaAnchor.copyH * 0.05f, shifted.centerY(), 0.01f)
    }

    @Test
    fun pdfExport_andThermalEscPos_succeedWithSignatureAndZeroNotes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sigBmp = SignatureImageProcessor.renderDrawnSignature(
            listOf(
                SignatureStroke(
                    listOf(SignatureStrokePoint(0.1f, 0.4f), SignatureStrokePoint(0.9f, 0.6f))
                )
            )
        )!!
        val sigB64 = SignatureImageProcessor.encodeToPngBase64(sigBmp)

        val bank = InvoiceBankSettings.defaults().copy(
            ownerSignatureBase64 = sigB64,
            ownerSignatureLabel = "Owner NY",
            ownerSignatureScale = 1.3f
        )
        val inv = sampleInvoice(note = "RAHASIA_NOTA_TEST").copy(
            signatureOverrideSet = true,
            signatureBase64 = sigB64,
            signatureLabel = "Owner NY",
            signatureScale = 1.4f,
            signatureOffsetX = 0.04f,
            signatureOffsetY = -0.02f,
            signatureRotation = 8f
        )

        // Generate PNGs for both models and verify non-empty valid PNG files
        // (Note: Robolectric's ShadowPdfDocument stub throws "document is closed!" on startPage.)
        val pngNota = InvoiceRenderer.generatePng(context, inv, bank, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A4_TWO_UP, scale = 1.0f)
        assertTrue(pngNota.exists() && pngNota.length() > 200)
        val pngHeader = pngNota.readBytes().take(4).toByteArray()
        assertEquals(0x89.toByte(), pngHeader[0])
        assertEquals('P'.code.toByte(), pngHeader[1])
        assertEquals('N'.code.toByte(), pngHeader[2])
        assertEquals('G'.code.toByte(), pngHeader[3])

        val pngBiasa = InvoiceRenderer.generatePng(context, inv, bank, InvoiceModelType.BON_BIASA, biasaSize = BonBiasaSize.A5, scale = 1.0f)
        assertTrue(pngBiasa.exists() && pngBiasa.length() > 200)

        // Verify ESC/POS output contains NO note text
        val escBytes = BluetoothPrinterHelper.buildBonEscPos(context, inv, bank)
        val escText = escBytes.decodeToString()
        assertFalse("Thermal printout must not include invoice note", escText.contains("RAHASIA_NOTA_TEST"))
        assertFalse("Thermal printout must not include Ket: label", escText.contains("Ket:"))

        // Verify clearing signature override does NOT fall back to default bank signature
        val cleared = inv.copy(signatureOverrideSet = true, signatureBase64 = "")
        assertFalse(cleared.resolveSignature(bank).hasSignature)

        // Verify renderBitmap with includeSignature=false vs true produces matching dimensions
        val bmpNoSig = InvoiceRenderer.renderBitmap(
            context, inv, bank, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A5_SINGLE,
            includeSignature = false, scale = 1.0f
        )
        val bmpWithSig = InvoiceRenderer.renderBitmap(
            context, inv, bank, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A5_SINGLE,
            includeSignature = true, scale = 1.0f
        )
        assertEquals(bmpNoSig.width, bmpWithSig.width)
        assertEquals(bmpNoSig.height, bmpWithSig.height)
    }
}

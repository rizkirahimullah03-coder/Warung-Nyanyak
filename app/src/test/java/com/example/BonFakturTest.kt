package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.InvoiceFinancePlanner
import com.example.model.BonBiasaSize
import com.example.model.Cabang
import com.example.model.DebtKind
import com.example.model.EntryKind
import com.example.model.InvoiceBankSettings
import com.example.model.InvoiceItem
import com.example.model.InvoiceItemsCodec
import com.example.model.InvoiceModelType
import com.example.model.InvoiceNumbering
import com.example.model.InvoiceRecord
import com.example.model.InvoiceStatus
import com.example.model.NotaPageLayout
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.PaymentMethod
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.util.BluetoothPrinterHelper
import com.example.util.InvoiceRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BonFakturTest {

    private fun sampleThreeItemInvoice(
        status: InvoiceStatus = InvoiceStatus.BELUM_LUNAS,
        discount: Long = 5000L
    ): InvoiceRecord {
        val items = listOf(
            InvoiceItem(name = "Nasi Uduk Spesial", qty = 4, unitPrice = 18000L),
            InvoiceItem(name = "Ayam Goreng Lengkuas", qty = 2, unitPrice = 22000L),
            InvoiceItem(name = "Es Teh Manis", qty = 6, unitPrice = 5000L)
        )
        val (subtotal, total) = InvoiceRecord.calculateTotals(items, discount)
        return InvoiceRecord(
            id = "bon_test_1",
            cabangId = "cabang_1",
            cabangName = "Cabang 1",
            invoiceNumber = "WN-C1-2026-0001",
            dateKey = "2026-12-23",
            customerName = "Bu Ani Wijaya",
            customerAddress = "Jl. Melati No. 12",
            itemsJson = InvoiceItemsCodec.encode(items),
            subtotal = subtotal,
            discountAmount = discount,
            totalAmount = total,
            note = "Antar jam 12.00",
            showBankBox = true,
            status = status.value,
            dueDateKey = "2026-12-30"
        )
    }

    @Test
    fun threeItemTotalsAndFileNameAndNumberingAreAccurate() {
        val inv = sampleThreeItemInvoice(discount = 5000L)
        // 4*18000 = 72000, 2*22000 = 44000, 6*5000 = 30000 => subtotal 146000, total 141000
        assertEquals(146000L, inv.subtotal)
        assertEquals(141000L, inv.totalAmount)
        assertEquals("Bon-WN-C1-2026-0001-Bu-Ani-Wijaya", inv.fileBaseName())
        assertEquals("Bon-Kosong-C1", inv.fileBaseName(isBlankTemplate = true))
        assertEquals("WN-C1-2026-0001", InvoiceNumbering.formatInvoiceNumber("cabang_1", 2026, 1))
        assertEquals("WN-C2-2026-0014", InvoiceNumbering.formatInvoiceNumber("cabang_2", 2026, 14))
    }

    @Test
    fun notaWarungNyanyakTwoUpAndA5AndBlankPngAndGrayscaleRenderCorrectly() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val inv = sampleThreeItemInvoice()
        val bank = InvoiceBankSettings.defaults("cabang_1")
        val cabang = Cabang(id = "cabang_1", nama = "Cabang 1", alamat = "Jl. Merdeka")

        // Model A: 2 copies on A4 landscape
        val bmpTwoUp = InvoiceRenderer.renderBitmap(
            ctx, inv, bank, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A4_TWO_UP, BonBiasaSize.A5, cabang, scale = 1f
        )
        assertTrue("2-up A4 harus landscape (width > height)", bmpTwoUp.width > bmpTwoUp.height)
        assertEquals(842, bmpTwoUp.width)
        assertEquals(595, bmpTwoUp.height)
        // Verify strictly black & white / grayscale (no saturated color pixels)
        for (y in 0 until bmpTwoUp.height step 12) {
            for (x in 0 until bmpTwoUp.width step 12) {
                val px = bmpTwoUp.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                assertTrue("Model Nota Warung Nyanyak harus hitam putih", kotlin.math.abs(r - g) <= 2 && kotlin.math.abs(g - b) <= 2)
            }
        }
        bmpTwoUp.recycle()

        val pngTwoUp = InvoiceRenderer.generatePng(
            ctx, inv, bank, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A4_TWO_UP, BonBiasaSize.A5, cabang, scale = 1f
        )
        assertTrue(pngTwoUp.exists() && pngTwoUp.length() > 1000L)
        assertEquals("Bon-WN-C1-2026-0001-Bu-Ani-Wijaya.png", pngTwoUp.name)
        val pngMagic = pngTwoUp.readBytes().copyOfRange(0, 4)
        assertEquals(0x89.toByte(), pngMagic[0])
        assertEquals('P'.code.toByte(), pngMagic[1])
        assertEquals('N'.code.toByte(), pngMagic[2])
        assertEquals('G'.code.toByte(), pngMagic[3])

        // Model A: 1 copy A5 portrait + Blank Template
        val bmpA5 = InvoiceRenderer.renderBitmap(
            ctx, inv, bank, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A5_SINGLE, BonBiasaSize.A5, cabang, scale = 1f
        )
        assertTrue("1-up A5 harus portrait (height > width)", bmpA5.height > bmpA5.width)
        bmpA5.recycle()

        val blankPng = InvoiceRenderer.generatePng(
            ctx, inv, bank, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A4_TWO_UP, BonBiasaSize.A5, cabang, isBlankTemplate = true, scale = 1f
        )
        assertTrue(blankPng.exists() && blankPng.length() > 500L)
        assertEquals("Bon-Kosong-C1.png", blankPng.name)
    }

    @Test
    fun bonBiasaAllSizesAndThermal80mmBytesGenerateCorrectly() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val inv = sampleThreeItemInvoice(status = InvoiceStatus.LUNAS)
        val bank = InvoiceBankSettings.defaults("cabang_1")
        val cabang = Cabang(id = "cabang_1", nama = "Cabang 1")

        BonBiasaSize.entries.forEach { sz ->
            val png = InvoiceRenderer.generatePng(
                ctx, inv, bank, InvoiceModelType.BON_BIASA, NotaPageLayout.A4_TWO_UP, sz, cabang, scale = 1f
            )
            assertTrue("PNG ${sz.name} harus ada & berisi", png.exists() && png.length() > 500L)
        }

        val escBytes = BluetoothPrinterHelper.buildBonEscPos(ctx, inv, bank, cabang = cabang)
        assertTrue("ESC/POS 80mm harus menghasilkan byte struk", escBytes.size > 100)
        val escText = String(escBytes, Charsets.ISO_8859_1)
        assertTrue(escText.contains("WN-C1-2026-0001"))
        assertTrue(escText.contains("Bank Syariah Indonesia"))
    }

    @Test
    fun belumLunasLinksPiutangAndTandaiLunasRecordsIncomeOnce() {
        val belumLunas = sampleThreeItemInvoice(status = InvoiceStatus.BELUM_LUNAS)

        // When CEO/Owner saves BELUM_LUNAS, creates PIUTANG_PELANGGAN link and ZERO income
        assertTrue(InvoiceFinancePlanner.shouldCreateDebtOnSave(InvoiceStatus.BELUM_LUNAS, true, belumLunas.totalAmount))
        assertFalse(InvoiceFinancePlanner.shouldCreateDebtOnSave(InvoiceStatus.BELUM_LUNAS, false, belumLunas.totalAmount))

        val linkedDebt = InvoiceFinancePlanner.buildLinkedDebtRecord(
            invoice = belumLunas,
            debtId = "debt_1",
            actorUid = "uid_ceo",
            actorEmail = "ceo@warung.test",
            actorName = "CEO",
            nowMillis = 1000L
        )
        assertEquals(DebtKind.PIUTANG_PELANGGAN.value, linkedDebt.kind)
        assertEquals(141000L, linkedDebt.totalAmount)
        assertEquals(0L, linkedDebt.paidAmount)
        assertFalse(linkedDebt.settled)
        assertTrue(linkedDebt.note.contains("WN-C1-2026-0001"))

        // First settlement allowed -> records ONE OPERASIONAL PEMASUKAN "Pesanan"
        assertTrue(InvoiceFinancePlanner.canSettle(belumLunas))
        val incomeTx = InvoiceFinancePlanner.buildPesananIncomeTransaction(
            invoice = belumLunas,
            txId = "tx_bon_1",
            paymentMethod = PaymentMethod.TRANSFER,
            actorUid = "uid_ceo",
            actorEmail = "ceo@warung.test",
            actorName = "CEO",
            actorRole = UserRole.CEO,
            viaStaffMode = false,
            nowMillis = 2000L,
            dateKey = "2026-12-23"
        )
        assertEquals(EntryKind.OPERASIONAL.value, incomeTx.entryKind)
        assertEquals(TransactionType.PEMASUKAN.value, incomeTx.type)
        assertEquals("Pesanan", incomeTx.category)
        assertEquals(PaymentMethod.TRANSFER.label, incomeTx.paymentMethod)
        assertEquals(141000L, incomeTx.amount)

        // Attempting to settle again (already LUNAS or linkedTransactionId present) MUST be blocked
        val settled = belumLunas.copy(status = InvoiceStatus.LUNAS.value, linkedTransactionId = "tx_bon_1")
        assertFalse(InvoiceFinancePlanner.canSettle(settled))
        assertFalse(InvoiceFinancePlanner.canSettle(belumLunas.copy(linkedTransactionId = "tx_bon_1")))
    }

    @Test
    fun fromSalesOrderPrefillsItemsDiscountAndNote() {
        val itemsJson = SalesOrder.encodeOrderItems(
            listOf(
                OrderItemLine(
                    menuId = "m1",
                    menuName = "Tumpeng Mini",
                    qty = 5,
                    unitSellPrice = 35000L,
                    variantsLabel = "Ayam Bakar"
                )
            )
        )
        val order = SalesOrder(
            id = "ord_po_1",
            cabangId = "cabang_2",
            cabangName = "Cabang 2",
            receiptNumber = "PO-2026-009",
            status = OrderStatus.DRAFT.value,
            orderType = OrderType.PRE_ORDER.value,
            itemsJson = itemsJson,
            subtotal = 175000L,
            discountAmount = 10000L,
            finalTotal = 165000L,
            pickupDateKey = "2026-12-25",
            dateKey = "2026-12-23",
            note = "Acara kantor"
        )
        val prefilled = InvoiceRecord.fromSalesOrder(order, "WN-C2-2026-0007", "Cabang 2")
        assertEquals("WN-C2-2026-0007", prefilled.invoiceNumber)
        assertEquals("cabang_2", prefilled.cabangId)
        assertEquals(175000L, prefilled.subtotal)
        assertEquals(10000L, prefilled.discountAmount)
        assertEquals(165000L, prefilled.totalAmount)
        assertEquals(InvoiceStatus.BELUM_LUNAS, prefilled.statusEnum)
        assertEquals("ord_po_1", prefilled.sourceOrderId)
        assertEquals(1, prefilled.parseItems().size)
        assertTrue(prefilled.parseItems().first().name.contains("Tumpeng Mini"))
    }

    private fun createSampleSignatureBase64(): String {
        val sig = Bitmap.createBitmap(200, 80, Bitmap.Config.ARGB_8888)
        val c = Canvas(sig)
        c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 52, 140) // dark blue ink to also verify grayscale conversion on Nota
            strokeWidth = 6f
            style = Paint.Style.STROKE
        }
        c.drawLine(20f, 55f, 90f, 20f, p)
        c.drawLine(90f, 20f, 140f, 60f, p)
        c.drawLine(140f, 60f, 180f, 30f, p)
        val out = java.io.ByteArrayOutputStream()
        sig.compress(Bitmap.CompressFormat.PNG, 100, out)
        sig.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun ownerSignatureRendersOnNotaGrayscaleAndBonBiasa() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val inv = sampleThreeItemInvoice()
        val cabang = Cabang(id = "cabang_1", nama = "Cabang 1")
        val bankWithoutSig = InvoiceBankSettings.defaults("cabang_1")
        val bankWithSig = bankWithoutSig.copy(
            ownerSignatureBase64 = createSampleSignatureBase64(),
            ownerSignatureLabel = "Raita Juwita"
        )
        assertTrue(bankWithSig.hasOwnerSignature)
        assertFalse(bankWithoutSig.hasOwnerSignature)

        // Model A: Nota Warung Nyanyak stays strictly grayscale and differs when signature is present
        val notaNoSig = InvoiceRenderer.renderBitmap(
            ctx, inv, bankWithoutSig, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A4_TWO_UP, BonBiasaSize.A5, cabang, scale = 1f
        )
        val notaWithSig = InvoiceRenderer.renderBitmap(
            ctx, inv, bankWithSig, InvoiceModelType.NOTA_WARUNG_NYANYAK, NotaPageLayout.A4_TWO_UP, BonBiasaSize.A5, cabang, scale = 1f
        )
        var diffPixelsNota = 0
        for (y in 0 until notaWithSig.height step 6) {
            for (x in 0 until notaWithSig.width step 6) {
                val px = notaWithSig.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                assertTrue("Nota dengan TTD biru tetap harus hitam putih", kotlin.math.abs(r - g) <= 2 && kotlin.math.abs(g - b) <= 2)
                if (px != notaNoSig.getPixel(x, y)) diffPixelsNota++
            }
        }
        assertTrue("TTD harus terlihat pada Nota Warung Nyanyak (diff=$diffPixelsNota)", diffPixelsNota > 20)
        notaNoSig.recycle()
        notaWithSig.recycle()

        // Model B: Bon Biasa A5 renders signature cleanly in footer area
        val biasaNoSig = InvoiceRenderer.renderBitmap(
            ctx, inv, bankWithoutSig, InvoiceModelType.BON_BIASA, NotaPageLayout.A4_TWO_UP, BonBiasaSize.A5, cabang, scale = 1f
        )
        val biasaWithSig = InvoiceRenderer.renderBitmap(
            ctx, inv, bankWithSig, InvoiceModelType.BON_BIASA, NotaPageLayout.A4_TWO_UP, BonBiasaSize.A5, cabang, scale = 1f
        )
        var diffPixelsBiasa = 0
        for (y in 320 until biasaWithSig.height step 4) {
            for (x in (biasaWithSig.width / 2) until biasaWithSig.width step 4) {
                if (biasaWithSig.getPixel(x, y) != biasaNoSig.getPixel(x, y)) diffPixelsBiasa++
            }
        }
        assertTrue("TTD harus terlihat pada Bon Biasa A5 (diff=$diffPixelsBiasa)", diffPixelsBiasa > 20)
        biasaNoSig.recycle()
        biasaWithSig.recycle()
    }
}

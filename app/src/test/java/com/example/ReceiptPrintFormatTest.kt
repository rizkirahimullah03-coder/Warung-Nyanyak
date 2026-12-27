package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.example.model.Cabang
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.util.BluetoothPrinterHelper
import com.example.util.PrintHelper
import com.example.util.PrintPaperFormat
import com.example.util.PrinterSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReceiptPrintFormatTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private val sampleCabang = Cabang(
        id = "cabang_1",
        nama = "Cabang Utama",
        alamat = "Jl. Merdeka No. 12",
        telepon = "0812-3456-7890",
        kepalaStruk = "Warung Nyanyak - Cabang Utama"
    )

    private val sampleItemsJson = SalesOrder.encodeOrderItems(
        listOf(
            OrderItemLine(
                menuId = "m1",
                menuName = "Ayam Panir Sambal Matah",
                qty = 2,
                unitSellPrice = 18_000L,
                variantsLabel = "Paha Atas",
                note = "tidak pedas"
            ),
            OrderItemLine(
                menuId = "m2",
                menuName = "Es Teh Manis",
                qty = 1,
                unitSellPrice = 5_000L
            )
        )
    )

    private fun tunaiOrder(): SalesOrder = SalesOrder(
        id = "ord-tunai",
        cabangId = "cabang_1",
        cabangName = "Cabang Utama",
        receiptNumber = "WN-261227-010203",
        status = OrderStatus.PAID.value,
        orderType = OrderType.MAKAN_DI_TEMPAT.value,
        tableNumber = "4",
        itemsJson = sampleItemsJson,
        subtotal = 41_000L,
        discountAmount = 1_000L,
        finalTotal = 40_000L,
        queueNumber = "a-007",
        paidAmount = 50_000L,
        changeAmount = 10_000L,
        paymentMethod = "Tunai",
        cashierName = "Rizki",
        dateKey = "2026-12-27",
        orderAtMillis = 1_798_360_000_000L
    )

    private fun qrisOrder(): SalesOrder = tunaiOrder().copy(
        id = "ord-qris",
        receiptNumber = "WN-261227-010506",
        paymentMethod = "QRIS",
        paidAmount = 40_000L,
        changeAmount = 0L
    )

    @Test
    fun receiptPreview_58mmAnd80mm_tunaiAndQris_layoutAndAlignmentAreExact() {
        for (widthMm in listOf(58, 80)) {
            val expectedCols = if (widthMm == 80) 48 else 32
            val settings = PrinterSettings(
                paperWidthMm = widthMm,
                printLogo = true,
                footerText = "IG: @warungnyanyak"
            )

            val tunaiLines = BluetoothPrinterHelper.formatPosOrderPreviewLines(
                order = tunaiOrder(),
                settings = settings,
                cabang = sampleCabang,
                printTimestamp = "27/12/2026 11:10"
            )
            val fullTunai = tunaiLines.joinToString("\n")

            assertFalse("Tidak boleh ada teks lama 'Struk Kasir Warung Nyanyak'", fullTunai.contains("Struk Kasir Warung Nyanyak"))
            assertTrue("Header cabang harus tampil", fullTunai.contains("WARUNG NYANYAK - CABANG UTAMA"))
            assertTrue("Alamat cabang harus tampil", fullTunai.contains("Jl. Merdeka No. 12"))
            assertTrue("Telepon cabang harus tampil", fullTunai.contains("Telp: 0812-3456-7890"))
            assertTrue("Nomor antrian huruf besar harus tampil", fullTunai.contains("ANTRIAN A-007"))
            assertTrue("Varian menu harus tampil", fullTunai.contains("Paha Atas"))
            assertTrue("Catatan menu harus tampil", fullTunai.contains("Catatan: tidak pedas"))
            assertTrue("Jumlah item harus tampil", fullTunai.contains("3 item"))
            assertTrue("Nominal pakai titik ribuan", fullTunai.contains("Rp 40.000"))
            assertTrue("Kembalian harus tampil untuk Tunai", fullTunai.contains("Kembalian"))
            assertTrue("Footer terima kasih harus tampil", fullTunai.contains("Terima kasih, selamat menikmati!"))
            assertTrue("Footer kustom harus tampil", fullTunai.contains("IG: @warungnyanyak"))
            assertFalse("Tunai tidak boleh tampil LUNAS QRIS", fullTunai.contains("LUNAS -"))

            val dividerLine = tunaiLines.first { it.startsWith("-") && it.endsWith("-") }
            assertEquals("Lebar garis pemisah harus $expectedCols", expectedCols, dividerLine.length)

            val moneyLines = tunaiLines.filter { it.contains("Rp ") }
            assertTrue("Harus ada baris nominal", moneyLines.isNotEmpty())
            moneyLines.forEach { line ->
                assertEquals("Nominal harus rata kanan di kolom $expectedCols: '$line'", expectedCols, line.length)
            }

            // QRIS
            val qrisLines = BluetoothPrinterHelper.formatPosOrderPreviewLines(
                order = qrisOrder(),
                settings = settings,
                cabang = sampleCabang,
                printTimestamp = "27/12/2026 11:12"
            )
            val fullQris = qrisLines.joinToString("\n")
            assertTrue("QRIS harus menampilkan LUNAS - QRIS", fullQris.contains("LUNAS - QRIS"))
            assertFalse("QRIS tidak boleh menampilkan Kembalian", fullQris.contains("Kembalian"))
            qrisLines.filter { it.contains("Rp ") }.forEach { line ->
                assertEquals("Nominal QRIS harus rata kanan di kolom $expectedCols: '$line'", expectedCols, line.length)
            }
        }
    }

    @Test
    fun thermalLogo_isMostlyWhiteBackground_notSolidBlackBlock_andRespectsToggle() {
        val logo = BitmapFactory.decodeResource(context.resources, R.drawable.ic_warung_logo_thermal)
        val raster = BluetoothPrinterHelper.encodeBitmapToEscPosRaster(logo, maxWidthPx = 144)
        // Header GS v 0 m xL xH yL yH = 8 bytes
        assertEquals(0x1D.toByte(), raster[0])
        assertEquals(0x76.toByte(), raster[1])
        assertEquals(0x30.toByte(), raster[2])
        val dataBytes = raster.copyOfRange(8, raster.size)
        var blackBits = 0
        dataBytes.forEach { b -> blackBits += Integer.bitCount(b.toInt() and 0xFF) }
        val totalBits = dataBytes.size * 8
        val ratio = blackBits.toDouble() / totalBits.toDouble()
        assertTrue("Logo thermal harus punya tinta hitam (>5%), dapat $ratio", ratio > 0.05)
        assertTrue("Logo thermal tidak boleh jadi blok hitam (<48%), dapat $ratio", ratio < 0.48)

        val withLogo = BluetoothPrinterHelper.buildPosOrderEscPos(
            context = context,
            order = tunaiOrder(),
            settings = PrinterSettings(paperWidthMm = 58, printLogo = true, autoCut = false),
            cabang = sampleCabang
        )
        val withoutLogo = BluetoothPrinterHelper.buildPosOrderEscPos(
            context = context,
            order = tunaiOrder(),
            settings = PrinterSettings(paperWidthMm = 58, printLogo = false, autoCut = false),
            cabang = sampleCabang
        )
        assertTrue("Payload dengan logo harus lebih besar daripada tanpa logo", withLogo.size > withoutLogo.size + 200)
        // Perintah GS ! 0x11 untuk antrian huruf besar
        var hasDoubleSizeCmd = false
        for (i in 0 until withoutLogo.size - 2) {
            if (withoutLogo[i] == 0x1D.toByte() && withoutLogo[i + 1] == 0x21.toByte() && withoutLogo[i + 2] == 0x11.toByte()) {
                hasDoubleSizeCmd = true
                break
            }
        }
        assertTrue("Struk harus memakai perintah huruf besar (GS ! 0x11) untuk nomor antrian", hasDoubleSizeCmd)
    }

    @Test
    fun settingsPersistence_andEscPosPayloads_tunaiAndQris_58And80mm() {
        val custom = PrinterSettings(
            paperWidthMm = 58,
            printLogo = false,
            autoCut = false,
            autoPrintAfterPay = true,
            footerText = "IG: @warungnyanyak"
        )
        com.example.util.PrinterSettingsManager.save(context, custom)
        val loaded = com.example.util.PrinterSettingsManager.load(context)
        assertEquals(58, loaded.paperWidthMm)
        assertEquals(32, loaded.charWidth)
        assertFalse(loaded.printLogo)
        assertEquals("IG: @warungnyanyak", loaded.footerText)

        val qris80 = BluetoothPrinterHelper.buildPosOrderEscPos(
            context = context,
            order = qrisOrder(),
            settings = custom.copy(paperWidthMm = 80),
            cabang = sampleCabang
        ).toString(Charsets.ISO_8859_1)
        assertTrue(qris80.contains("WARUNG NYANYAK - CABANG UTAMA"))
        assertTrue(qris80.contains("LUNAS - QRIS"))
        assertTrue(qris80.contains("Catatan: tidak pedas"))
        assertTrue(qris80.contains("ANTRIAN A-007"))
        assertTrue(qris80.contains("IG: @warungnyanyak"))
        assertTrue(qris80.contains("-".repeat(48)))
        assertFalse(qris80.contains("Struk Kasir Warung Nyanyak"))
        assertFalse(qris80.contains("Kembalian"))

        val tunai58 = BluetoothPrinterHelper.buildPosOrderEscPos(
            context = context,
            order = tunaiOrder(),
            settings = custom.copy(paperWidthMm = 58),
            cabang = sampleCabang
        ).toString(Charsets.ISO_8859_1)
        assertTrue(tunai58.contains("Kembalian"))
        assertTrue(tunai58.contains("Rp 10.000"))
        assertTrue(tunai58.contains("-".repeat(32)))
        assertFalse(tunai58.contains("LUNAS -"))
    }
}

package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.KitchenTicket
import com.example.model.ProfitAndLossReport
import com.example.model.WhatsAppPhoneFormatter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Utility untuk:
 * 1. Format, Bitmap, dan PDF Tiket Dapur (tanpa harga, nomor antrian besar).
 * 2. Ekspor PDF & Excel (.xlsx) Laporan Laba Rugi.
 * 3. Berbagi Struk / Bon / Laporan ke WhatsApp atau Share Sheet via FileProvider.
 */
object KitchenTicketPrinter {

    const val MIME_PDF = "application/pdf"
    const val MIME_PNG = "image/png"
    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }

    private fun stamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())

    private fun formatTimeJakarta(millis: Long): String {
        val safe = if (millis > 0L) millis else System.currentTimeMillis()
        return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date(safe))
    }

    /**
     * Teks Tiket Dapur — sengaja TIDAK memuat harga satuan maupun total.
     */
    fun buildKitchenTicketText(ticket: KitchenTicket): String {
        val sb = StringBuilder()
        sb.appendLine("================================")
        sb.appendLine("       TIKET DAPUR")
        if (ticket.cabangName.isNotBlank()) {
            sb.appendLine("       ${ticket.cabangName.uppercase()}")
        }
        sb.appendLine("================================")
        sb.appendLine("NO. ANTRIAN : ${ticket.queueNumber}")
        if (ticket.isAddition) {
            sb.appendLine("STATUS      : TAMBAHAN PESANAN")
        }
        sb.appendLine("JENIS       : ${ticket.orderTypeEnum.label}")
        if (ticket.tableNumber.isNotBlank()) {
            sb.appendLine("MEJA        : ${ticket.tableNumber}")
        }
        sb.appendLine("WAKTU       : ${formatTimeJakarta(ticket.createdAtMillis)}")
        sb.appendLine("--------------------------------")
        val items = ticket.parseItems()
        items.forEach { line ->
            sb.appendLine("${line.qty}x  ${line.menuName}")
            if (line.variantsLabel.isNotBlank()) {
                sb.appendLine("     Varian: ${line.variantsLabel}")
            }
            if (line.note.isNotBlank()) {
                sb.appendLine("     Catatan: ${line.note}")
            }
        }
        if (ticket.note.isNotBlank()) {
            sb.appendLine("--------------------------------")
            sb.appendLine("CATATAN PESANAN: ${ticket.note}")
        }
        sb.appendLine("================================")
        return sb.toString().trimEnd()
    }

    fun renderKitchenTicketBitmap(ticket: KitchenTicket, widthPx: Int = 576): Bitmap {
        val items = ticket.parseItems()
        val pad = 28f
        val lineH = 34f
        var estimatedH = 320
        items.forEach { item ->
            estimatedH += 42
            if (item.variantsLabel.isNotBlank()) estimatedH += 30
            if (item.note.isNotBlank()) estimatedH += 30
        }
        if (ticket.note.isNotBlank()) estimatedH += 70

        val bmp = Bitmap.createBitmap(widthPx, estimatedH.coerceAtLeast(360), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 26f
        }
        val queuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 72f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textAlign = Paint.Align.CENTER
            textSize = 22f
        }
        val itemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 28f
        }
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 22f
        }
        val linePaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 2f
        }

        var y = 44f
        canvas.drawText("TIKET DAPUR", widthPx / 2f, y, centerBold)
        y += 30f
        if (ticket.cabangName.isNotBlank()) {
            canvas.drawText(ticket.cabangName.uppercase(), widthPx / 2f, y, subPaint)
            y += 28f
        }
        if (ticket.isAddition) {
            canvas.drawText("*** TAMBAHAN PESANAN ***", widthPx / 2f, y, centerBold.apply { textSize = 20f })
            centerBold.textSize = 26f
            y += 28f
        }
        y += 42f
        canvas.drawText(ticket.queueNumber, widthPx / 2f, y, queuePaint)
        y += 36f
        val infoLine = buildString {
            append(ticket.orderTypeEnum.label)
            if (ticket.tableNumber.isNotBlank()) append("  •  Meja ${ticket.tableNumber}")
        }
        canvas.drawText(infoLine, widthPx / 2f, y, centerBold.apply { textSize = 24f })
        y += 28f
        canvas.drawText(formatTimeJakarta(ticket.createdAtMillis), widthPx / 2f, y, subPaint)
        y += 20f
        canvas.drawLine(pad, y, widthPx - pad, y, linePaint)
        y += 38f

        items.forEach { item ->
            canvas.drawText("${item.qty}x  ${item.menuName}", pad, y, itemPaint)
            y += lineH
            if (item.variantsLabel.isNotBlank()) {
                canvas.drawText("   Varian: ${item.variantsLabel}", pad, y, detailPaint)
                y += 28f
            }
            if (item.note.isNotBlank()) {
                canvas.drawText("   Catatan: ${item.note}", pad, y, detailPaint)
                y += 28f
            }
            y += 6f
        }

        if (ticket.note.isNotBlank()) {
            canvas.drawLine(pad, y, widthPx - pad, y, linePaint)
            y += 32f
            canvas.drawText("Catatan: ${ticket.note}", pad, y, detailPaint)
            y += lineH
        }
        canvas.drawLine(pad, y, widthPx - pad, y, linePaint)
        return bmp
    }

    fun generateKitchenTicketPdf(
        context: Context,
        ticket: KitchenTicket,
        format: PrintPaperFormat = PrintPaperFormat.THERMAL_58MM
    ): File {
        val pageWidth = when (format) {
            PrintPaperFormat.THERMAL_58MM -> 164
            PrintPaperFormat.THERMAL_80MM -> 226
            PrintPaperFormat.A4 -> 595
        }
        val items = ticket.parseItems()
        val pageHeight = (200 + items.size * 34 + if (ticket.note.isNotBlank()) 40 else 0).coerceAtLeast(240)
        val outFile = File(exportsDir(context), "Tiket_Dapur_${ticket.queueNumber}_${stamp()}.pdf")
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas
        val pad = 10f
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = if (format == PrintPaperFormat.A4) 16f else 10f
        }
        val queueP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = if (format == PrintPaperFormat.A4) 44f else 26f
        }
        val metaP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textAlign = Paint.Align.CENTER
            textSize = if (format == PrintPaperFormat.A4) 11f else 7.5f
        }
        val itemP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = if (format == PrintPaperFormat.A4) 13f else 9f
        }
        val detailP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = if (format == PrintPaperFormat.A4) 11f else 7.5f
        }
        val lineP = Paint().apply {
            color = Color.BLACK
            strokeWidth = 0.8f
        }

        var y = 20f
        canvas.drawText("TIKET DAPUR", pageWidth / 2f, y, titleP)
        y += if (format == PrintPaperFormat.A4) 18f else 12f
        if (ticket.cabangName.isNotBlank()) {
            canvas.drawText(ticket.cabangName.uppercase(), pageWidth / 2f, y, metaP)
            y += 12f
        }
        if (ticket.isAddition) {
            canvas.drawText("TAMBAHAN PESANAN", pageWidth / 2f, y, metaP)
            y += 12f
        }
        y += if (format == PrintPaperFormat.A4) 36f else 22f
        canvas.drawText(ticket.queueNumber, pageWidth / 2f, y, queueP)
        y += if (format == PrintPaperFormat.A4) 20f else 13f
        val info = buildString {
            append(ticket.orderTypeEnum.label)
            if (ticket.tableNumber.isNotBlank()) append(" • Meja ${ticket.tableNumber}")
        }
        canvas.drawText(info, pageWidth / 2f, y, metaP)
        y += 11f
        canvas.drawText(formatTimeJakarta(ticket.createdAtMillis), pageWidth / 2f, y, metaP)
        y += 8f
        canvas.drawLine(pad, y, pageWidth - pad, y, lineP)
        y += 14f

        items.forEach { item ->
            canvas.drawText("${item.qty}x ${item.menuName}", pad, y, itemP)
            y += if (format == PrintPaperFormat.A4) 16f else 11f
            if (item.variantsLabel.isNotBlank()) {
                canvas.drawText("  Varian: ${item.variantsLabel}", pad, y, detailP)
                y += 10f
            }
            if (item.note.isNotBlank()) {
                canvas.drawText("  Catatan: ${item.note}", pad, y, detailP)
                y += 10f
            }
            y += 4f
        }
        if (ticket.note.isNotBlank()) {
            canvas.drawLine(pad, y, pageWidth - pad, y, lineP)
            y += 12f
            canvas.drawText("Catatan: ${ticket.note}", pad, y, detailP)
        }
        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    fun printKitchenTicket(
        context: Context,
        ticket: KitchenTicket,
        format: PrintPaperFormat = PrintPaperFormat.THERMAL_58MM
    ): File {
        val pdfFile = generateKitchenTicketPdf(context, ticket, format)
        PrintHelper.printPdfFile(context, pdfFile, "Tiket Dapur ${ticket.queueNumber}", format)
        return pdfFile
    }

    /**
     * Membagikan file PDF/Gambar ke Share Sheet Android (atau langsung membuka chat WhatsApp
     * bila nomor telepon pelanggan tersedia dan dipilih mode langsung).
     */
    fun shareFileToWhatsAppOrChooser(
        context: Context,
        file: File,
        mimeType: String,
        captionText: String,
        customerPhone: String = "",
        preferWhatsAppPackage: Boolean = true
    ) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val normalized = WhatsAppPhoneFormatter.normalizeForWa(customerPhone)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (captionText.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, captionText)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (normalized.isNotBlank()) {
                putExtra("jid", "${normalized}@s.whatsapp.net")
            }
        }
        if (preferWhatsAppPackage) {
            val waIntent = Intent(baseIntent).apply { setPackage("com.whatsapp") }
            if (waIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(waIntent)
                return
            }
            val waBizIntent = Intent(baseIntent).apply { setPackage("com.whatsapp.w4b") }
            if (waBizIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(waBizIntent)
                return
            }
        }
        context.startActivity(Intent.createChooser(baseIntent, "Bagikan ke WhatsApp / Aplikasi Lain"))
    }

    fun openWhatsAppDirectChat(context: Context, phone: String, message: String): Boolean {
        val url = WhatsAppPhoneFormatter.buildDirectWaUrl(phone, message) ?: return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Ekspor Laporan Laba Rugi ke PDF.
     */
    fun exportProfitAndLossPdf(
        context: Context,
        report: ProfitAndLossReport,
        branchLabel: String
    ): File {
        val safeTag = branchLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "Semua" }
        val outFile = File(exportsDir(context), "Laba_Rugi_${safeTag}_${stamp()}.pdf")
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#B3342F") }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FDF3E7")
            textSize = 11f
        }
        val sectionP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2B2220")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4E413D")
            textSize = 10.5f
        }
        val valueP = Paint(labelP).apply {
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = Color.parseColor("#2B2220")
        }
        val dividerP = Paint().apply {
            color = Color.parseColor("#E3D6CC")
            strokeWidth = 1f
        }

        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 90f, headerBg)
        canvas.drawText("LAPORAN LABA RUGI", margin, 40f, titleP)
        canvas.drawText("Warung Nyanyak • $branchLabel • ${report.periodTitle}", margin, 62f, subP)

        var y = 120f
        fun drawRow(label: String, amount: Long, bold: Boolean = false, accentColor: Int? = null) {
            val lp = if (bold) sectionP else labelP
            val vp = Paint(valueP).apply {
                if (bold) textSize = 11.5f
                if (accentColor != null) color = accentColor
            }
            canvas.drawText(label, margin, y, lp)
            canvas.drawText(Formatters.formatRupiah(amount), pageWidth - margin, y, vp)
            y += 22f
        }

        canvas.drawText("PENDAPATAN", margin, y, sectionP)
        y += 20f
        drawRow("Penjualan Kotor", report.grossSales)
        drawRow("Diskon & Promo", -report.discounts)
        drawRow("Potongan Platform (Makol)", -report.platformFees)
        drawRow("Pajak (PPN) Dipungut", report.taxCollected)
        drawRow("Biaya Layanan", report.serviceChargeCollected)
        drawRow("Pembulatan", report.roundingAdjustment)
        canvas.drawLine(margin, y - 10f, pageWidth - margin, y - 10f, dividerP)
        drawRow("Penjualan Bersih", report.netSales, bold = true)
        y += 10f

        canvas.drawText("HPP & LABA KOTOR", margin, y, sectionP)
        y += 20f
        drawRow("Harga Pokok Penjualan (HPP)", -report.hpp)
        canvas.drawLine(margin, y - 10f, pageWidth - margin, y - 10f, dividerP)
        drawRow("Laba Kotor", report.grossProfit, bold = true, accentColor = if (report.grossProfit >= 0) Color.parseColor("#15803D") else Color.parseColor("#B91C1C"))
        y += 10f

        canvas.drawText("BEBAN OPERASIONAL PER KATEGORI", margin, y, sectionP)
        y += 20f
        if (report.operatingExpensesByCategory.isEmpty()) {
            canvas.drawText("Tidak ada beban operasional pada periode ini.", margin, y, labelP)
            y += 22f
        } else {
            report.operatingExpensesByCategory.forEach { (cat, amt) ->
                if (y < pageHeight - 100f) {
                    drawRow(cat, -amt)
                }
            }
        }
        canvas.drawLine(margin, y - 10f, pageWidth - margin, y - 10f, dividerP)
        drawRow("Total Beban Operasional", -report.totalOperatingExpenses, bold = true)
        y += 16f

        canvas.drawRect(margin - 6f, y - 18f, pageWidth - margin + 6f, y + 14f, Paint().apply {
            color = if (report.netProfit >= 0) Color.parseColor("#ECFDF5") else Color.parseColor("#FEF2F2")
        })
        drawRow(
            "LABA BERSIH",
            report.netProfit,
            bold = true,
            accentColor = if (report.netProfit >= 0) Color.parseColor("#15803D") else Color.parseColor("#B91C1C")
        )

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /**
     * Ekspor Laporan Laba Rugi ke Excel (.xlsx) minimal OpenXML (tanpa dependensi POI besar).
     */
    fun exportProfitAndLossXlsx(
        context: Context,
        report: ProfitAndLossReport,
        branchLabel: String
    ): File {
        val safeTag = branchLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "Semua" }
        val outFile = File(exportsDir(context), "Laba_Rugi_${safeTag}_${stamp()}.xlsx")

        val rows = mutableListOf<Pair<String, Any>>()
        rows += "Laporan Laba Rugi - Warung Nyanyak" to branchLabel
        rows += "Periode" to "${report.periodTitle} (${report.periodSubtitle})"
        rows += "" to ""
        rows += "Penjualan Kotor" to report.grossSales
        rows += "Diskon" to -report.discounts
        rows += "Potongan Platform (Makol)" to -report.platformFees
        rows += "Pajak (PPN)" to report.taxCollected
        rows += "Biaya Layanan" to report.serviceChargeCollected
        rows += "Pembulatan" to report.roundingAdjustment
        rows += "Penjualan Bersih" to report.netSales
        rows += "HPP (Harga Pokok Penjualan)" to -report.hpp
        rows += "Laba Kotor" to report.grossProfit
        rows += "" to ""
        rows += "Beban Operasional per Kategori" to "Nominal"
        report.operatingExpensesByCategory.forEach { (cat, amt) ->
            rows += cat to -amt
        }
        rows += "Total Beban Operasional" to -report.totalOperatingExpenses
        rows += "LABA BERSIH" to report.netProfit

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            rows.forEachIndexed { idx, (label, value) ->
                val r = idx + 1
                append("""<row r="$r">""")
                append("""<c r="A$r" t="inlineStr"><is><t>${xmlEsc(label)}</t></is></c>""")
                if (value is Long) {
                    append("""<c r="B$r"><v>$value</v></c>""")
                } else {
                    append("""<c r="B$r" t="inlineStr"><is><t>${xmlEsc(value.toString())}</t></is></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="Laba Rugi" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun put(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put("[Content_Types].xml", contentTypes)
            put("_rels/.rels", rels)
            put("xl/workbook.xml", workbook)
            put("xl/_rels/workbook.xml.rels", wbRels)
            put("xl/worksheets/sheet1.xml", sheetXml)
        }
        return outFile
    }

    private fun xmlEsc(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}

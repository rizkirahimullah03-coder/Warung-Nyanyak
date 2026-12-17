package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.CashClosingRecord
import com.example.model.DebtRecord
import com.example.model.TransactionType
import com.example.model.WarungCategory
import com.example.model.WarungConfig
import com.example.model.WarungTransaction
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ReportExporter {

    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val MIME_PDF = "application/pdf"
    const val MIME_JSON = "application/json"

    private fun exportsDir(context: Context): File {
        return File(context.cacheDir, "exports").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun safeFileStamp(): String {
        return SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    }

    fun exportToPdf(
        context: Context,
        periodTitle: String,
        periodSubtitle: String,
        transactions: List<WarungTransaction>
    ): File {
        val fileName = "Laporan_Kas_Warung_Nyanyak_${safeFileStamp()}.pdf"
        val outFile = File(exportsDir(context), fileName)

        val totalPemasukan = transactions
            .filter { it.transactionType == TransactionType.PEMASUKAN }
            .sumOf { it.amount }
        val totalPengeluaran = transactions
            .filter { it.transactionType == TransactionType.PENGELUARAN }
            .sumOf { it.amount }
        val labaBersih = totalPemasukan - totalPengeluaran

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val redPaint = Paint().apply {
            color = Color.parseColor("#C62828")
            style = Paint.Style.FILL
        }
        val lightRedPaint = Paint().apply {
            color = Color.parseColor("#FFF5F5")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#E5C7C7")
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val whiteTitlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whiteSubPaint = Paint().apply {
            color = Color.parseColor("#FFE4E4")
            textSize = 11f
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#1F1414")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#6B5353")
            textSize = 10f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#1F1414")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val incomePaint = Paint(valuePaint).apply {
            color = Color.parseColor("#15803D")
        }
        val expensePaint = Paint(valuePaint).apply {
            color = Color.parseColor("#C62828")
        }
        val tableHeaderPaint = Paint().apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellPaint = Paint().apply {
            color = Color.parseColor("#1F1414")
            textSize = 9f
            isAntiAlias = true
        }
        val cellRightPaint = Paint(cellPaint).apply {
            textAlign = Paint.Align.RIGHT
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, redPaint)
        canvas.drawText("KAS WARUNG NYANYAK", margin, 36f, whiteTitlePaint)
        canvas.drawText("Laporan Keuangan - $periodTitle ($periodSubtitle)", margin, 56f, whiteSubPaint)
        val printedAt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID")).format(Date())
        canvas.drawText("Dicetak: $printedAt", margin, 72f, whiteSubPaint)

        var y = 106f

        val boxGap = 10f
        val boxWidth = (contentWidth - boxGap * 2) / 3f
        val boxHeight = 56f

        fun drawSummaryBox(index: Int, title: String, amountText: String, amountColorPaint: Paint) {
            val left = margin + index * (boxWidth + boxGap)
            canvas.drawRoundRect(left, y, left + boxWidth, y + boxHeight, 8f, 8f, lightRedPaint)
            canvas.drawRoundRect(left, y, left + boxWidth, y + boxHeight, 8f, 8f, borderPaint)
            canvas.drawText(title, left + 10f, y + 20f, labelPaint)
            canvas.drawText(amountText, left + 10f, y + 41f, amountColorPaint)
        }

        drawSummaryBox(0, "Total Pemasukan", Formatters.formatRupiah(totalPemasukan), incomePaint)
        drawSummaryBox(1, "Total Pengeluaran", Formatters.formatRupiah(totalPengeluaran), expensePaint)
        drawSummaryBox(
            2,
            if (labaBersih >= 0) "Laba Bersih" else "Rugi Bersih",
            Formatters.formatRupiah(labaBersih),
            if (labaBersih >= 0) incomePaint else expensePaint
        )

        y += boxHeight + 22f
        canvas.drawText("Daftar Transaksi (${transactions.size} catatan)", margin, y, headingPaint)
        y += 12f

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            c.drawRect(margin, topY, margin + contentWidth, topY + 22f, redPaint)
            c.drawText("Tanggal", margin + 6f, topY + 14f, tableHeaderPaint)
            c.drawText("Jenis", margin + 74f, topY + 14f, tableHeaderPaint)
            c.drawText("Kategori", margin + 130f, topY + 14f, tableHeaderPaint)
            c.drawText("Bayar", margin + 216f, topY + 14f, tableHeaderPaint)
            c.drawText("Catatan / Pencatat", margin + 272f, topY + 14f, tableHeaderPaint)
            val rightHeader = Paint(tableHeaderPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("Nominal", margin + contentWidth - 6f, topY + 14f, rightHeader)
            return topY + 22f
        }

        y = drawTableHeader(canvas, y)

        if (transactions.isEmpty()) {
            y += 24f
            canvas.drawText("Belum ada transaksi pada periode ini.", margin + 6f, y, cellPaint)
        } else {
            val rowHeight = 20f
            transactions.forEachIndexed { index, tx ->
                if (y + rowHeight > pageHeight - 48f) {
                    pdf.finishPage(page)
                    pageNumber += 1
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    canvas.drawText("Kas Warung Nyanyak - $periodTitle (Hal. $pageNumber)", margin, 32f, labelPaint)
                    y = drawTableHeader(canvas, 44f)
                }

                if (index % 2 == 1) {
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, lightRedPaint)
                }
                canvas.drawLine(margin, y + rowHeight, margin + contentWidth, y + rowHeight, borderPaint)

                val textY = y + 13.5f
                canvas.drawText(Formatters.formatDateIndonesian(tx.dateKey), margin + 6f, textY, cellPaint)
                canvas.drawText(
                    if (tx.transactionType == TransactionType.PEMASUKAN) "Masuk" else "Keluar",
                    margin + 74f,
                    textY,
                    cellPaint
                )
                canvas.drawText(tx.category.take(14), margin + 130f, textY, cellPaint)
                canvas.drawText(tx.paymentMethod.take(10), margin + 216f, textY, cellPaint)
                val noteDisplay = "${tx.note.ifBlank { "-" }.take(18)} (${tx.recorderDisplayName.take(10)})"
                canvas.drawText(noteDisplay, margin + 272f, textY, cellPaint)

                val amountPaint = Paint(cellRightPaint).apply {
                    color = if (tx.transactionType == TransactionType.PEMASUKAN) {
                        Color.parseColor("#15803D")
                    } else {
                        Color.parseColor("#C62828")
                    }
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText(Formatters.formatRupiah(tx.amount), margin + contentWidth - 6f, textY, amountPaint)
                y += rowHeight
            }
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()
        return outFile
    }

    fun exportToExcelXlsx(
        context: Context,
        periodTitle: String,
        periodSubtitle: String,
        transactions: List<WarungTransaction>
    ): File {
        val fileName = "Laporan_Kas_Warung_Nyanyak_${safeFileStamp()}.xlsx"
        val outFile = File(exportsDir(context), fileName)

        val totalPemasukan = transactions
            .filter { it.transactionType == TransactionType.PEMASUKAN }
            .sumOf { it.amount }
        val totalPengeluaran = transactions
            .filter { it.transactionType == TransactionType.PENGELUARAN }
            .sumOf { it.amount }
        val labaBersih = totalPemasukan - totalPengeluaran

        val summaryRows = listOf(
            listOf(CellValue.Text("LAPORAN KEUANGAN KAS WARUNG NYANYAK", bold = true)),
            listOf(CellValue.Text("Periode", bold = true), CellValue.Text("$periodTitle ($periodSubtitle)")),
            listOf(CellValue.Text("Jumlah Transaksi", bold = true), CellValue.Number(transactions.size.toLong())),
            listOf(CellValue.Text("Total Pemasukan (Rp)", bold = true), CellValue.Number(totalPemasukan)),
            listOf(CellValue.Text("Total Pengeluaran (Rp)", bold = true), CellValue.Number(totalPengeluaran)),
            listOf(CellValue.Text("Laba Bersih (Rp)", bold = true), CellValue.Number(labaBersih))
        )

        val detailHeader = listOf(
            CellValue.Text("No", bold = true),
            CellValue.Text("Tanggal", bold = true),
            CellValue.Text("Jenis", bold = true),
            CellValue.Text("Kategori", bold = true),
            CellValue.Text("Metode Bayar", bold = true),
            CellValue.Text("Nominal (Rp)", bold = true),
            CellValue.Text("Catatan", bold = true),
            CellValue.Text("Pencatat", bold = true),
            CellValue.Text("Pengubah Terakhir", bold = true)
        )
        val detailRows = mutableListOf<List<CellValue>>(detailHeader)
        transactions.forEachIndexed { idx, tx ->
            detailRows.add(
                listOf(
                    CellValue.Number((idx + 1).toLong()),
                    CellValue.Text(tx.dateKey),
                    CellValue.Text(tx.transactionType.label),
                    CellValue.Text(tx.category),
                    CellValue.Text(tx.paymentMethod),
                    CellValue.Number(tx.amount),
                    CellValue.Text(tx.note.ifBlank { "-" }),
                    CellValue.Text(tx.recorderDisplayName),
                    CellValue.Text(tx.editorDisplayName.ifBlank { "-" })
                )
            )
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "xl/workbook.xml", WORKBOOK_XML)
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            writeZipEntry(zip, "xl/styles.xml", STYLES_XML)
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", buildSheetXml(summaryRows, listOf(28, 34)))
            writeZipEntry(
                zip,
                "xl/worksheets/sheet2.xml",
                buildSheetXml(detailRows, listOf(6, 14, 15, 18, 15, 18, 30, 22, 22))
            )
        }

        return outFile
    }

    fun exportBackupJson(
        context: Context,
        config: WarungConfig,
        categories: List<WarungCategory>,
        transactions: List<WarungTransaction>,
        cashClosings: List<CashClosingRecord>,
        debts: List<DebtRecord>
    ): File {
        val fileName = "Cadangan_Kas_Warung_Nyanyak_${safeFileStamp()}.json"
        val outFile = File(exportsDir(context), fileName)

        val root = JSONObject().apply {
            put("app", "Kas Warung Nyanyak")
            put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))
            put("warungConfig", JSONObject().apply {
                put("ownerEmail", config.ownerEmail)
                put("allowedEmails", JSONArray(config.allowedEmails))
                put("warungName", config.warungName)
            })
            put("categories", JSONArray().apply {
                categories.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("type", c.type)
                        put("hidden", c.hidden)
                        put("sortOrder", c.sortOrder)
                    })
                }
            })
            put("transactions", JSONArray().apply {
                transactions.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("entryKind", t.entryKind)
                        put("type", t.type)
                        put("amount", t.amount)
                        put("category", t.category)
                        put("paymentMethod", t.paymentMethod)
                        put("targetPaymentMethod", t.targetPaymentMethod)
                        put("note", t.note)
                        put("hasReceiptPhoto", t.receiptPhotoBase64.isNotBlank())
                        put("receiptPhotoBase64", t.receiptPhotoBase64)
                        put("dateKey", t.dateKey)
                        put("transactionAtMillis", t.transactionAtMillis)
                        put("createdByEmail", t.createdByEmail)
                        put("createdByName", t.createdByName)
                        put("updatedByEmail", t.updatedByEmail)
                        put("updatedByName", t.updatedByName)
                        put("updatedAtMillis", t.updatedAtMillis)
                        put("deletedAtMillis", t.deletedAtMillis)
                        put("deletedByEmail", t.deletedByEmail)
                        put("deletedByName", t.deletedByName)
                    })
                }
            })
            put("cashClosings", JSONArray().apply {
                cashClosings.forEach { cc ->
                    put(JSONObject().apply {
                        put("id", cc.id)
                        put("dateKey", cc.dateKey)
                        put("openingCash", cc.openingCash)
                        put("cashInToday", cc.cashInToday)
                        put("cashOutToday", cc.cashOutToday)
                        put("expectedCash", cc.expectedCash)
                        put("actualCash", cc.actualCash)
                        put("difference", cc.difference)
                        put("note", cc.note)
                        put("createdByName", cc.createdByName)
                        put("createdByEmail", cc.createdByEmail)
                        put("recordedAtMillis", cc.recordedAtMillis)
                    })
                }
            })
            put("debts", JSONArray().apply {
                debts.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("kind", d.kind)
                        put("personName", d.personName)
                        put("phone", d.phone)
                        put("totalAmount", d.totalAmount)
                        put("paidAmount", d.paidAmount)
                        put("dueDateKey", d.dueDateKey)
                        put("note", d.note)
                        put("settled", d.settled)
                        put("disburseWallet", d.disburseWallet)
                        put("paymentsJson", d.paymentsJson)
                        put("createdByName", d.createdByName)
                        put("createdAtMillis", d.createdAtMillis)
                    })
                }
            })
        }

        outFile.writeText(root.toString(2), Charsets.UTF_8)
        return outFile
    }

    fun copyFileToUri(context: Context, source: File, destinationUri: Uri) {
        context.contentResolver.openOutputStream(destinationUri)?.use { output ->
            source.inputStream().use { input ->
                input.copyTo(output)
            }
        }
    }

    fun buildShareIntent(context: Context, file: File, mimeType: String, subject: String = "Laporan Kas Warung Nyanyak"): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Bagikan atau Buka File")
    }

    private sealed interface CellValue {
        data class Text(val value: String, val bold: Boolean = false) : CellValue
        data class Number(val value: Long) : CellValue
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun columnRef(colIndex: Int, rowIndex: Int): String {
        var c = colIndex
        val letters = StringBuilder()
        while (c >= 0) {
            letters.insert(0, ('A'.code + (c % 26)).toChar())
            c = c / 26 - 1
        }
        return "${letters}${rowIndex + 1}"
    }

    private fun buildSheetXml(rows: List<List<CellValue>>, colWidths: List<Int>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<cols>")
        colWidths.forEachIndexed { idx, width ->
            val col = idx + 1
            sb.append("""<col min="$col" max="$col" width="$width" customWidth="1"/>""")
        }
        sb.append("</cols><sheetData>")
        rows.forEachIndexed { rIdx, row ->
            sb.append("""<row r="${rIdx + 1}">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = columnRef(cIdx, rIdx)
                when (cell) {
                    is CellValue.Text -> {
                        val style = if (cell.bold) """ s="1"""" else ""
                        sb.append("""<c r="$ref" t="inlineStr"$style><is><t>${escapeXml(cell.value)}</t></is></c>""")
                    }
                    is CellValue.Number -> {
                        sb.append("""<c r="$ref" s="2"><v>${cell.value}</v></c>""")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-officedocument.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private const val WORKBOOK_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Ringkasan" sheetId="1" r:id="rId1"/>
    <sheet name="Rincian Transaksi" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""

    private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="1">
    <numFmt numFmtId="164" formatCode="#,##0"/>
  </numFmts>
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""
}

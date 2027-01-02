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
import com.example.model.ActivityLogEntry
import com.example.model.CashClosingRecord
import com.example.model.DebtRecord
import com.example.model.EntryKind
import com.example.model.InterBranchTransfer
import com.example.model.MakolPlatform
import com.example.model.TransactionType
import com.example.model.WarungCategory
import com.example.model.WarungTransaction
import com.example.model.WarungUser
import com.example.viewmodel.BranchReportComparison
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

    internal fun buildHeaderSubtitle(
        branchLabel: String,
        periodTitle: String,
        periodSubtitle: String
    ): String {
        return if (branchLabel.isNotBlank()) {
            "Laporan $branchLabel - $periodTitle ($periodSubtitle)"
        } else {
            "Laporan Keuangan - $periodTitle ($periodSubtitle)"
        }
    }

    fun exportToPdf(
        context: Context,
        periodTitle: String,
        periodSubtitle: String,
        transactions: List<WarungTransaction>,
        branchLabel: String = "",
        branchComparisons: List<BranchReportComparison> = emptyList(),
        interBranchTransfers: List<InterBranchTransfer> = emptyList()
    ): File {
        val safeBranchTag = branchLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
        val fileName = if (safeBranchTag.isNotBlank()) {
            "Laporan_Warung_Nyanyak_${safeBranchTag}_${safeFileStamp()}.pdf"
        } else {
            "Laporan_Kas_Warung_Nyanyak_${safeFileStamp()}.pdf"
        }
        val outFile = File(exportsDir(context), fileName)

        val opTx = transactions.filter { it.entryKindEnum == EntryKind.OPERASIONAL && !it.softDeleted }
        val totalPemasukan = opTx
            .filter { it.transactionType == TransactionType.PEMASUKAN }
            .sumOf { it.amount }
        val totalPengeluaran = opTx
            .filter { it.transactionType == TransactionType.PENGELUARAN }
            .sumOf { it.amount }
        val labaBersih = totalPemasukan - totalPengeluaran
        val makolTx = opTx.filter { it.isMakol }

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val maroonPaint = Paint().apply {
            color = Color.parseColor("#800020")
            style = Paint.Style.FILL
        }
        val goldLinePaint = Paint().apply {
            color = Color.parseColor("#C99E2C")
            strokeWidth = 2.5f
        }
        val lightPaint = Paint().apply {
            color = Color.parseColor("#FAF6F7")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#E8DDDD")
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
            color = Color.parseColor("#FBE9EC")
            textSize = 11f
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#1A1113")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#6B595D")
            textSize = 10f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#1A1113")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val incomePaint = Paint(valuePaint).apply { color = Color.parseColor("#15803D") }
        val expensePaint = Paint(valuePaint).apply { color = Color.parseColor("#B91C1C") }
        val tableHeaderPaint = Paint().apply {
            color = Color.WHITE
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val cellPaint = Paint().apply {
            color = Color.parseColor("#1A1113")
            textSize = 8.5f
            isAntiAlias = true
        }
        val cellRightPaint = Paint(cellPaint).apply { textAlign = Paint.Align.RIGHT }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas

        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, maroonPaint)
        canvas.drawLine(0f, 86f, pageWidth.toFloat(), 86f, goldLinePaint)
        canvas.drawText("KAS WARUNG NYANYAK", margin, 36f, whiteTitlePaint)
        val subtitleLine = buildHeaderSubtitle(branchLabel, periodTitle, periodSubtitle)
        canvas.drawText(subtitleLine, margin, 56f, whiteSubPaint)
        val printedAt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID")).format(Date())
        canvas.drawText("Dicetak: $printedAt", margin, 72f, whiteSubPaint)

        var y = 106f
        val boxGap = 10f
        val boxWidth = (contentWidth - boxGap * 2) / 3f
        val boxHeight = 56f

        fun drawSummaryBox(index: Int, title: String, amountText: String, amountColorPaint: Paint) {
            val left = margin + index * (boxWidth + boxGap)
            canvas.drawRoundRect(left, y, left + boxWidth, y + boxHeight, 8f, 8f, lightPaint)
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

        y += boxHeight + 18f

        if (makolTx.isNotEmpty()) {
            canvas.drawText("Ringkasan Makol (Makan Online)", margin, y, headingPaint)
            y += 10f
            val grouped = makolTx.groupBy { it.platformName.ifBlank { "Lainnya" } }
            grouped.forEach { (plat, list) ->
                val kotor = list.sumOf { it.effectiveGrossAmount }
                val pot = list.sumOf { it.platformFee }
                val bersih = list.sumOf { it.amount }
                canvas.drawText(
                    "• $plat (${list.size}x): Kotor ${Formatters.formatRupiah(kotor)} | Potongan -${Formatters.formatRupiah(pot)} | Bersih ${Formatters.formatRupiah(bersih)}",
                    margin + 6f,
                    y + 12f,
                    cellPaint
                )
                y += 16f
            }
            y += 8f
        }

        if (branchComparisons.isNotEmpty()) {
            canvas.drawText("Perbandingan Antar Cabang", margin, y, headingPaint)
            y += 12f
            canvas.drawRect(margin, y, margin + contentWidth, y + 19f, maroonPaint)
            canvas.drawText("Cabang", margin + 6f, y + 13f, tableHeaderPaint)
            canvas.drawText("Pemasukan", margin + 128f, y + 13f, tableHeaderPaint)
            canvas.drawText("Pengeluaran", margin + 216f, y + 13f, tableHeaderPaint)
            canvas.drawText("Laba", margin + 306f, y + 13f, tableHeaderPaint)
            canvas.drawText("Makol", margin + 392f, y + 13f, tableHeaderPaint)
            canvas.drawText("Terlaris", margin + 458f, y + 13f, tableHeaderPaint)
            y += 19f
            branchComparisons.forEachIndexed { idx, bc ->
                val rowH = 18f
                if (idx % 2 == 1) canvas.drawRect(margin, y, margin + contentWidth, y + rowH, lightPaint)
                canvas.drawLine(margin, y + rowH, margin + contentWidth, y + rowH, borderPaint)
                canvas.drawText(bc.cabangName.take(18), margin + 6f, y + 12.5f, cellPaint)
                canvas.drawText(Formatters.formatRupiah(bc.pemasukan), margin + 128f, y + 12.5f, cellPaint)
                canvas.drawText(Formatters.formatRupiah(bc.pengeluaran), margin + 216f, y + 12.5f, cellPaint)
                canvas.drawText(Formatters.formatRupiah(bc.laba), margin + 306f, y + 12.5f, cellPaint)
                canvas.drawText(Formatters.formatRupiah(bc.makolNet), margin + 392f, y + 12.5f, cellPaint)
                canvas.drawText(bc.topMenuName.ifBlank { "-" }.take(14), margin + 458f, y + 12.5f, cellPaint)
                y += rowH
            }
            y += 14f
        }

        val unsettledTransfers = interBranchTransfers.filter { !it.settled }
        if (unsettledTransfers.isNotEmpty()) {
            canvas.drawText("Pinjaman / Utang Antar Cabang Belum Lunas (${unsettledTransfers.size})", margin, y, headingPaint)
            y += 10f
            unsettledTransfers.take(8).forEach { tr ->
                canvas.drawText(
                    "• ${tr.fromCabangName} → ${tr.toCabangName}: ${Formatters.formatRupiah(tr.amount)} (${tr.itemKindEnum.label}) - ${tr.reason.ifBlank { "-" }}",
                    margin + 6f,
                    y + 12f,
                    cellPaint
                )
                y += 15f
            }
            y += 8f
        }

        canvas.drawText("Daftar Transaksi (${opTx.size} catatan)", margin, y, headingPaint)
        y += 12f

        fun drawTableHeader(c: Canvas, topY: Float): Float {
            c.drawRect(margin, topY, margin + contentWidth, topY + 22f, maroonPaint)
            c.drawText("Tanggal", margin + 6f, topY + 14f, tableHeaderPaint)
            c.drawText("Jenis", margin + 68f, topY + 14f, tableHeaderPaint)
            c.drawText("Kategori / Platform", margin + 114f, topY + 14f, tableHeaderPaint)
            c.drawText("Bayar", margin + 216f, topY + 14f, tableHeaderPaint)
            c.drawText("Catatan / Pencatat", margin + 286f, topY + 14f, tableHeaderPaint)
            val rightHeader = Paint(tableHeaderPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("Nominal Bersih", margin + contentWidth - 6f, topY + 14f, rightHeader)
            return topY + 22f
        }

        y = drawTableHeader(canvas, y)

        if (opTx.isEmpty()) {
            y += 24f
            canvas.drawText("Belum ada transaksi pada periode ini.", margin + 6f, y, cellPaint)
        } else {
            val rowHeight = 20f
            opTx.forEachIndexed { index, tx ->
                if (y + rowHeight > pageHeight - 48f) {
                    pdf.finishPage(page)
                    pageNumber += 1
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    canvas.drawText("Kas Warung Nyanyak - $periodTitle ($periodSubtitle) (Hal. $pageNumber)", margin, 32f, labelPaint)
                    y = drawTableHeader(canvas, 44f)
                }

                if (index % 2 == 1) {
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, lightPaint)
                }
                canvas.drawLine(margin, y + rowHeight, margin + contentWidth, y + rowHeight, borderPaint)

                val textY = y + 13.5f
                canvas.drawText(Formatters.formatDateIndonesian(tx.dateKey), margin + 6f, textY, cellPaint)
                canvas.drawText(
                    if (tx.transactionType == TransactionType.PEMASUKAN) "Masuk" else "Keluar",
                    margin + 68f,
                    textY,
                    cellPaint
                )
                val catPlat = if (tx.platformName.isNotBlank()) "${tx.category} (${tx.platformName})" else tx.category
                canvas.drawText(catPlat.take(18), margin + 114f, textY, cellPaint)
                canvas.drawText(tx.paymentMethod.take(14), margin + 216f, textY, cellPaint)
                val feeTag = if (tx.platformFee > 0L) " Pot:${Formatters.formatCompactRupiah(tx.platformFee)}" else ""
                val noteDisplay = "${tx.note.ifBlank { "-" }.take(15)}$feeTag (${tx.recorderDisplayName.take(8)})"
                canvas.drawText(noteDisplay.take(28), margin + 286f, textY, cellPaint)

                val amountPaint = Paint(cellRightPaint).apply {
                    color = if (tx.transactionType == TransactionType.PEMASUKAN) {
                        Color.parseColor("#15803D")
                    } else {
                        Color.parseColor("#B91C1C")
                    }
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText(Formatters.formatRupiah(tx.amount), margin + contentWidth - 6f, textY, amountPaint)
                y += rowHeight
            }
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { fos -> pdf.writeTo(fos) }
        pdf.close()
        return outFile
    }

    fun exportToExcelXlsx(
        context: Context,
        periodTitle: String,
        periodSubtitle: String,
        transactions: List<WarungTransaction>,
        branchLabel: String = "",
        branchComparisons: List<BranchReportComparison> = emptyList(),
        interBranchTransfers: List<InterBranchTransfer> = emptyList()
    ): File {
        val safeBranchTag = branchLabel.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
        val fileName = if (safeBranchTag.isNotBlank()) {
            "Laporan_Warung_Nyanyak_${safeBranchTag}_${safeFileStamp()}.xlsx"
        } else {
            "Laporan_Kas_Warung_Nyanyak_${safeFileStamp()}.xlsx"
        }
        val outFile = File(exportsDir(context), fileName)

        val opTx = transactions.filter { it.entryKindEnum == EntryKind.OPERASIONAL && !it.softDeleted }
        val totalPemasukan = opTx
            .filter { it.transactionType == TransactionType.PEMASUKAN }
            .sumOf { it.amount }
        val totalPengeluaran = opTx
            .filter { it.transactionType == TransactionType.PENGELUARAN }
            .sumOf { it.amount }
        val labaBersih = totalPemasukan - totalPengeluaran
        val makolTx = opTx.filter { it.isMakol }

        val summaryRows = mutableListOf(
            listOf(CellValue.Text("LAPORAN KEUANGAN KAS WARUNG NYANYAK", bold = true)),
            listOf(CellValue.Text("Cabang", bold = true), CellValue.Text(branchLabel.ifBlank { "Semua" })),
            listOf(CellValue.Text("Periode", bold = true), CellValue.Text("$periodTitle ($periodSubtitle)")),
            listOf(CellValue.Text("Jumlah Transaksi", bold = true), CellValue.Number(opTx.size.toLong())),
            listOf(CellValue.Text("Total Pemasukan Bersih (Rp)", bold = true), CellValue.Number(totalPemasukan)),
            listOf(CellValue.Text("Total Pengeluaran (Rp)", bold = true), CellValue.Number(totalPengeluaran)),
            listOf(CellValue.Text("Laba Bersih (Rp)", bold = true), CellValue.Number(labaBersih))
        )

        if (makolTx.isNotEmpty()) {
            summaryRows.add(listOf(CellValue.Text("")))
            summaryRows.add(
                listOf(
                    CellValue.Text("RINGKASAN MAKOL PER PLATFORM", bold = true),
                    CellValue.Text("Kotor (Rp)", bold = true),
                    CellValue.Text("Potongan (Rp)", bold = true),
                    CellValue.Text("Bersih (Rp)", bold = true)
                )
            )
            makolTx.groupBy { it.platformName.ifBlank { "Lainnya" } }.forEach { (plat, list) ->
                summaryRows.add(
                    listOf(
                        CellValue.Text(plat),
                        CellValue.Number(list.sumOf { it.effectiveGrossAmount }),
                        CellValue.Number(list.sumOf { it.platformFee }),
                        CellValue.Number(list.sumOf { it.amount })
                    )
                )
            }
        }

        val unsettledTransfers = interBranchTransfers.filter { !it.settled }
        if (unsettledTransfers.isNotEmpty()) {
            summaryRows.add(listOf(CellValue.Text("")))
            summaryRows.add(
                listOf(
                    CellValue.Text("PINJAMAN / UTANG ANTAR CABANG", bold = true),
                    CellValue.Text("Nominal (Rp)", bold = true),
                    CellValue.Text("Jenis", bold = true),
                    CellValue.Text("Alasan", bold = true)
                )
            )
            unsettledTransfers.forEach { tr ->
                summaryRows.add(
                    listOf(
                        CellValue.Text("${tr.fromCabangName} -> ${tr.toCabangName}"),
                        CellValue.Number(tr.amount),
                        CellValue.Text(tr.itemKindEnum.label),
                        CellValue.Text(tr.reason.ifBlank { "-" })
                    )
                )
            }
        }

        val detailHeader = listOf(
            CellValue.Text("No", bold = true),
            CellValue.Text("Cabang", bold = true),
            CellValue.Text("Tanggal", bold = true),
            CellValue.Text("Jenis", bold = true),
            CellValue.Text("Kategori", bold = true),
            CellValue.Text("Platform", bold = true),
            CellValue.Text("Metode Bayar", bold = true),
            CellValue.Text("Kotor (Rp)", bold = true),
            CellValue.Text("Potongan (Rp)", bold = true),
            CellValue.Text("Bersih (Rp)", bold = true),
            CellValue.Text("Catatan", bold = true),
            CellValue.Text("Pencatat", bold = true),
            CellValue.Text("Pengubah Terakhir", bold = true)
        )
        val detailRows = mutableListOf<List<CellValue>>(detailHeader)
        opTx.forEachIndexed { idx, tx ->
            detailRows.add(
                listOf(
                    CellValue.Number((idx + 1).toLong()),
                    CellValue.Text(tx.cabangId.ifBlank { "cabang_1" }),
                    CellValue.Text(tx.dateKey),
                    CellValue.Text(tx.transactionType.label),
                    CellValue.Text(tx.category),
                    CellValue.Text(tx.platformName.ifBlank { "-" }),
                    CellValue.Text(tx.paymentMethod),
                    CellValue.Number(tx.effectiveGrossAmount),
                    CellValue.Number(tx.platformFee),
                    CellValue.Number(tx.amount),
                    CellValue.Text(tx.note.ifBlank { "-" }),
                    CellValue.Text(tx.recorderDisplayName),
                    CellValue.Text(tx.editorDisplayName.ifBlank { "-" })
                )
            )
        }

        val hasBranchSheet = branchComparisons.isNotEmpty()
        ZipOutputStream(FileOutputStream(outFile)).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", if (hasBranchSheet) CONTENT_TYPES_3_XML else CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "xl/workbook.xml", if (hasBranchSheet) WORKBOOK_3_XML else WORKBOOK_XML)
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", if (hasBranchSheet) WORKBOOK_RELS_3_XML else WORKBOOK_RELS_XML)
            writeZipEntry(zip, "xl/styles.xml", STYLES_XML)
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", buildSheetXml(summaryRows, listOf(34, 22, 18, 24)))
            writeZipEntry(
                zip,
                "xl/worksheets/sheet2.xml",
                buildSheetXml(detailRows, listOf(6, 12, 14, 15, 16, 14, 16, 16, 16, 16, 28, 20, 20))
            )
            if (hasBranchSheet) {
                val branchHeader = listOf(
                    CellValue.Text("Cabang", bold = true),
                    CellValue.Text("Pemasukan (Rp)", bold = true),
                    CellValue.Text("Pengeluaran (Rp)", bold = true),
                    CellValue.Text("Laba Bersih (Rp)", bold = true),
                    CellValue.Text("Makol Bersih (Rp)", bold = true),
                    CellValue.Text("Jumlah Order", bold = true),
                    CellValue.Text("Menu Terlaris", bold = true),
                    CellValue.Text("Uang Laci (Rp)", bold = true),
                    CellValue.Text("Saldo Operasional (Rp)", bold = true)
                )
                val branchRows = mutableListOf<List<CellValue>>(branchHeader)
                branchComparisons.forEach { bc ->
                    branchRows.add(
                        listOf(
                            CellValue.Text(bc.cabangName),
                            CellValue.Number(bc.pemasukan),
                            CellValue.Number(bc.pengeluaran),
                            CellValue.Number(bc.laba),
                            CellValue.Number(bc.makolNet),
                            CellValue.Number(bc.paidOrdersCount.toLong()),
                            CellValue.Text(bc.topMenuName.ifBlank { "-" }),
                            CellValue.Number(bc.uangLaci),
                            CellValue.Number(bc.wallets.total)
                        )
                    )
                }
                writeZipEntry(
                    zip,
                    "xl/worksheets/sheet3.xml",
                    buildSheetXml(branchRows, listOf(22, 18, 18, 18, 18, 14, 24, 16, 20))
                )
            }
        }

        return outFile
    }

    fun exportBackupJson(
        context: Context,
        users: List<WarungUser>,
        platforms: List<MakolPlatform>,
        categories: List<WarungCategory>,
        transactions: List<WarungTransaction>,
        cashClosings: List<CashClosingRecord>,
        debts: List<DebtRecord>,
        activityLogs: List<ActivityLogEntry>
    ): File {
        val fileName = "Cadangan_Kas_Warung_Nyanyak_${safeFileStamp()}.json"
        val outFile = File(exportsDir(context), fileName)

        val root = JSONObject().apply {
            put("app", "Kas Warung Nyanyak")
            put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))
            put("users", JSONArray().apply {
                users.forEach { u ->
                    put(JSONObject().apply {
                        put("email", u.email)
                        put("role", u.role)
                        put("displayName", u.displayName)
                        put("active", u.active)
                    })
                }
            })
            put("platforms", JSONArray().apply {
                platforms.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("hidden", p.hidden)
                    })
                }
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
                        put("grossAmount", t.grossAmount)
                        put("platformFee", t.platformFee)
                        put("platformName", t.platformName)
                        put("category", t.category)
                        put("paymentMethod", t.paymentMethod)
                        put("targetPaymentMethod", t.targetPaymentMethod)
                        put("note", t.note)
                        put("receiptPhotoBase64", t.receiptPhotoBase64)
                        put("dateKey", t.dateKey)
                        put("transactionAtMillis", t.transactionAtMillis)
                        put("createdByEmail", t.createdByEmail)
                        put("createdByName", t.createdByName)
                        put("createdByRole", t.createdByRole)
                        put("updatedByEmail", t.updatedByEmail)
                        put("updatedByName", t.updatedByName)
                        put("updatedAtMillis", t.updatedAtMillis)
                        put("deletedAtMillis", t.deletedAtMillis)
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
            put("activityLogs", JSONArray().apply {
                activityLogs.forEach { log ->
                    put(JSONObject().apply {
                        put("id", log.id)
                        put("action", log.action)
                        put("detail", log.detail)
                        put("actorEmail", log.actorEmail)
                        put("actorName", log.actorName)
                        put("actorRole", log.actorRole)
                        put("timestampMillis", log.timestampMillis)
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

    private const val CONTENT_TYPES_3_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-officedocument.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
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

    private const val WORKBOOK_3_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Ringkasan" sheetId="1" r:id="rId1"/>
    <sheet name="Rincian Transaksi" sheetId="2" r:id="rId2"/>
    <sheet name="Perbandingan Cabang" sheetId="3" r:id="rId3"/>
  </sheets>
</workbook>"""

    private const val WORKBOOK_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val WORKBOOK_RELS_3_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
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

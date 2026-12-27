package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import com.example.R
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.model.Cabang
import com.example.model.CashClosingRecord
import com.example.model.DebtRecord
import com.example.model.EntryKind
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PrintPaperFormat(val label: String, val subtitle: String) {
    THERMAL_80MM("Struk Thermal 80 mm", "Kertas gulung kasir lebar 80 mm (48 kar)"),
    THERMAL_58MM("Struk Thermal 58 mm", "Kertas gulung kasir lebar 58 mm (32 kar)"),
    A4("Kertas A4", "Standar dokumen 210 x 297 mm")
}

object PrintHelper {

    private fun exportsDir(context: Context): File {
        return File(context.cacheDir, "exports").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun nowDisplay(): String =
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("id-ID")).format(Date())

    internal fun loadLogoBitmap(context: Context): Bitmap? = try {
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_warung_logo_nyanyak)
    } catch (_: Throwable) {
        null
    }

    internal fun loadThermalLogoBitmap(context: Context): Bitmap? = try {
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_warung_logo_thermal)
    } catch (_: Throwable) {
        null
    }

    private fun readPdfHeightMils(pdfFile: File, fallbackMils: Int): Int = try {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount > 0) {
                    renderer.openPage(0).use { page ->
                        ((page.height / 72f) * 1000f).toInt().coerceAtLeast(1500)
                    }
                } else fallbackMils
            }
        }
    } catch (_: Throwable) {
        fallbackMils
    }

    fun printPdfFile(
        context: Context,
        pdfFile: File,
        jobName: String,
        format: PrintPaperFormat
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Tujuan cetak tidak tersedia.")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }

        val mediaSize = when (format) {
            PrintPaperFormat.A4 -> PrintAttributes.MediaSize.ISO_A4
            PrintPaperFormat.THERMAL_80MM -> {
                val heightMils = readPdfHeightMils(pdfFile, 4000)
                PrintAttributes.MediaSize("THERMAL_80MM", "Thermal 80 mm", 3150, heightMils)
            }
            PrintPaperFormat.THERMAL_58MM -> {
                val heightMils = readPdfHeightMils(pdfFile, 4000)
                PrintAttributes.MediaSize("THERMAL_58MM", "Thermal 58 mm", 2283, heightMils)
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    fun generateTransactionPdf(
        context: Context,
        tx: WarungTransaction,
        format: PrintPaperFormat,
        cabang: Cabang? = null
    ): File {
        val outFile = File(exportsDir(context), "Struk_Transaksi_${format.name}_${stamp()}.pdf")
        val branchHeader = cabang?.kepalaStruk?.trim()?.takeIf { it.isNotBlank() } ?: "WARUNG NYANYAK"
        val branchSub = buildList {
            if (!cabang?.nama.isNullOrBlank()) add(cabang!!.nama)
            add("${tx.entryKindEnum.label} • ${tx.transactionType.label}")
        }.joinToString(" • ")

        if (format == PrintPaperFormat.A4) {
            return renderSimpleA4(
                context = context,
                outFile = outFile,
                docTitle = "BUKTI TRANSAKSI ${branchHeader.uppercase(Locale.ROOT)}",
                subtitle = branchSub,
                rows = buildList {
                    if (!cabang?.nama.isNullOrBlank()) add("Cabang" to cabang!!.nama)
                    if (!cabang?.alamat.isNullOrBlank()) add("Alamat Cabang" to cabang!!.alamat)
                    add("Tanggal" to Formatters.formatDateFullIndonesian(tx.dateKey))
                    val jam = Formatters.formatTimeFromMillis(tx.transactionAtMillis)
                    if (jam.isNotBlank()) add("Waktu" to jam)
                    add("Kategori" to tx.category)
                    if (tx.platformName.isNotBlank()) {
                        add("Platform Makol" to tx.platformName)
                    }
                    add("Metode Bayar" to tx.paymentMethod)
                    if (tx.targetPaymentMethod.isNotBlank()) {
                        add("Tujuan Dana" to tx.targetPaymentMethod)
                    }
                    if (tx.isMakol) {
                        add("Pemasukan Kotor" to Formatters.formatRupiah(tx.effectiveGrossAmount))
                        add("Potongan Platform" to "-${Formatters.formatRupiah(tx.platformFee)}")
                        add("Pemasukan Bersih" to Formatters.formatRupiah(tx.amount))
                    } else {
                        add("Nominal" to Formatters.formatRupiah(tx.amount))
                    }
                    add("Catatan" to tx.note.ifBlank { "-" })
                    add("Dicatat Oleh" to "${tx.recorderDisplayName} (${tx.createdByEmail})")
                    if (tx.updatedAtMillis > tx.transactionAtMillis + 2000L && tx.editorDisplayName.isNotBlank()) {
                        add("Diubah Terakhir" to "${tx.editorDisplayName} • ${Formatters.formatDateTimeFromMillis(tx.updatedAtMillis)}")
                    }
                },
                footer = "Terima kasih telah mencatat dengan tertib di Kas Warung Nyanyak."
            )
        }

        val lines = buildList {
            add(ReceiptLine.CenterBold(branchHeader.uppercase(Locale.ROOT)))
            if (!cabang?.nama.isNullOrBlank()) add(ReceiptLine.Center(cabang!!.nama))
            if (!cabang?.alamat.isNullOrBlank()) add(ReceiptLine.Center(cabang!!.alamat))
            if (!cabang?.telepon.isNullOrBlank()) add(ReceiptLine.Center("Telp: ${cabang!!.telepon}"))
            add(ReceiptLine.Center("Keuangan Warung Harian"))
            add(ReceiptLine.Divider)
            add(ReceiptLine.CenterBold("STRUK TRANSAKSI"))
            add(ReceiptLine.Pair("Tgl", Formatters.formatDateIndonesian(tx.dateKey)))
            val jam = Formatters.formatTimeFromMillis(tx.transactionAtMillis)
            if (jam.isNotBlank()) add(ReceiptLine.Pair("Jam", jam))
            add(ReceiptLine.Pair("Jenis", tx.transactionType.label))
            add(ReceiptLine.Pair("Kat", tx.category))
            if (tx.platformName.isNotBlank()) add(ReceiptLine.Pair("Platform", tx.platformName))
            add(ReceiptLine.Pair("Via", tx.paymentMethod))
            if (tx.targetPaymentMethod.isNotBlank()) {
                add(ReceiptLine.Pair("Ke", tx.targetPaymentMethod))
            }
            add(ReceiptLine.Divider)
            if (tx.isMakol) {
                add(ReceiptLine.Pair("Kotor", Formatters.formatRupiah(tx.effectiveGrossAmount)))
                add(ReceiptLine.Pair("Potongan", "-${Formatters.formatRupiah(tx.platformFee)}"))
                add(ReceiptLine.PairBold("BERSIH", Formatters.formatRupiah(tx.amount)))
            } else {
                add(ReceiptLine.PairBold("NOMINAL", Formatters.formatRupiah(tx.amount)))
            }
            if (tx.note.isNotBlank()) {
                add(ReceiptLine.Divider)
                add(ReceiptLine.Left("Catatan: ${tx.note}"))
            }
            add(ReceiptLine.Divider)
            add(ReceiptLine.Left("Kasir: ${tx.recorderDisplayName}"))
            if (tx.editorDisplayName.isNotBlank() && tx.updatedAtMillis > tx.transactionAtMillis + 2000L) {
                add(ReceiptLine.Left("Edit : ${tx.editorDisplayName}"))
            }
            add(ReceiptLine.Center("Cetak: ${nowDisplay()}"))
            add(ReceiptLine.Center("Terima kasih"))
        }
        val printerSettings = PrinterSettingsManager.load(context)
        return renderThermal(
            context = context,
            outFile = outFile,
            lines = lines,
            is80mm = format == PrintPaperFormat.THERMAL_80MM,
            showLogo = printerSettings.printLogo
        )
    }

    fun generateCashClosingPdf(
        context: Context,
        record: CashClosingRecord,
        format: PrintPaperFormat,
        cabang: Cabang? = null
    ): File {
        val outFile = File(exportsDir(context), "Tutup_Kas_${format.name}_${stamp()}.pdf")
        val selisihLabel = when {
            record.difference == 0L -> "Pas (Rp 0)"
            record.difference > 0L -> "Lebih ${Formatters.formatRupiah(record.difference)}"
            else -> "Kurang ${Formatters.formatRupiah(kotlin.math.abs(record.difference))}"
        }
        val branchHeader = cabang?.kepalaStruk?.trim()?.takeIf { it.isNotBlank() } ?: "WARUNG NYANYAK"
        val branchName = cabang?.nama?.trim().orEmpty()

        if (format == PrintPaperFormat.A4) {
            return renderSimpleA4(
                context = context,
                outFile = outFile,
                docTitle = "BERITA ACARA TUTUP KAS HARIAN",
                subtitle = "${if (branchName.isNotBlank()) "$branchName • " else ""}${Formatters.formatDateFullIndonesian(record.dateKey)}",
                rows = buildList {
                    if (branchName.isNotBlank()) add("Cabang" to branchName)
                    add("Uang Laci Awal" to Formatters.formatRupiah(record.openingCash))
                    add("Tunai Masuk Hari Ini" to Formatters.formatRupiah(record.cashInToday))
                    add("Tunai Keluar Hari Ini" to Formatters.formatRupiah(record.cashOutToday))
                    add("Kas Tunai Seharusnya" to Formatters.formatRupiah(record.expectedCash))
                    add("Uang Fisik Dihitung" to Formatters.formatRupiah(record.actualCash))
                    add("Selisih Kas" to selisihLabel)
                    add("Catatan" to record.note.ifBlank { "-" })
                    add("Disimpan Oleh" to "${record.createdByName} (${Formatters.formatDateTimeFromMillis(record.recordedAtMillis)})")
                },
                footer = "Arsip Tutup Kas Harian — Kas Warung Nyanyak"
            )
        }

        val lines = buildList {
            add(ReceiptLine.CenterBold(branchHeader.uppercase(Locale.ROOT)))
            if (branchName.isNotBlank()) add(ReceiptLine.Center(branchName))
            if (!cabang?.alamat.isNullOrBlank()) add(ReceiptLine.Center(cabang!!.alamat))
            add(ReceiptLine.CenterBold("LAPORAN TUTUP KAS"))
            add(ReceiptLine.Center(Formatters.formatDateIndonesian(record.dateKey)))
            add(ReceiptLine.Divider)
            add(ReceiptLine.Pair("Uang Laci Awal", Formatters.formatRupiah(record.openingCash)))
            add(ReceiptLine.Pair("Tunai Masuk", Formatters.formatRupiah(record.cashInToday)))
            add(ReceiptLine.Pair("Tunai Keluar", Formatters.formatRupiah(record.cashOutToday)))
            add(ReceiptLine.Divider)
            add(ReceiptLine.PairBold("Seharusnya", Formatters.formatRupiah(record.expectedCash)))
            add(ReceiptLine.PairBold("Uang Fisik", Formatters.formatRupiah(record.actualCash)))
            add(ReceiptLine.PairBold("SELISIH", selisihLabel))
            if (record.note.isNotBlank()) {
                add(ReceiptLine.Divider)
                add(ReceiptLine.Left("Catatan: ${record.note}"))
            }
            add(ReceiptLine.Divider)
            add(ReceiptLine.Left("Oleh : ${record.createdByName}"))
            add(ReceiptLine.Center("Cetak: ${nowDisplay()}"))
        }
        val printerSettings = PrinterSettingsManager.load(context)
        return renderThermal(
            context = context,
            outFile = outFile,
            lines = lines,
            is80mm = format == PrintPaperFormat.THERMAL_80MM,
            showLogo = printerSettings.printLogo
        )
    }

    fun generateDebtPdf(
        context: Context,
        debt: DebtRecord,
        format: PrintPaperFormat,
        cabang: Cabang? = null
    ): File {
        val outFile = File(exportsDir(context), "Nota_Kasbon_${format.name}_${stamp()}.pdf")
        val payments = debt.parsePayments()
        val statusText = if (debt.settled) "LUNAS" else "BELUM LUNAS"
        val branchHeader = cabang?.kepalaStruk?.trim()?.takeIf { it.isNotBlank() } ?: "WARUNG NYANYAK"
        val branchName = cabang?.nama?.trim().orEmpty()

        if (format == PrintPaperFormat.A4) {
            val rows = buildList {
                if (branchName.isNotBlank()) add("Cabang" to branchName)
                add("Jenis Catatan" to debt.debtKind.label)
                add("Nama Pihak" to debt.personName)
                if (debt.phone.isNotBlank()) add("No. HP / WA" to debt.phone)
                add("Total Pokok" to Formatters.formatRupiah(debt.totalAmount))
                add("Sudah Dibayar / Cicil" to Formatters.formatRupiah(debt.paidAmount))
                add("Sisa Tagihan" to Formatters.formatRupiah(debt.remainingAmount))
                add("Status" to statusText)
                if (debt.dueDateKey.isNotBlank()) add("Jatuh Tempo" to Formatters.formatDateIndonesian(debt.dueDateKey))
                add("Catatan" to debt.note.ifBlank { "-" })
                add("Dicatat Oleh" to "${debt.createdByName} (${Formatters.formatDateTimeFromMillis(debt.createdAtMillis)})")
                if (payments.isNotEmpty()) {
                    add("Riwayat Cicilan" to "${payments.size} kali pembayaran")
                    payments.forEachIndexed { idx, p ->
                        add(
                            "  Cicilan #${idx + 1} (${Formatters.formatDateIndonesian(p.dateKey)})" to
                                "${Formatters.formatRupiah(p.amount)} via ${p.paymentMethod}"
                        )
                    }
                }
            }
            return renderSimpleA4(
                context = context,
                outFile = outFile,
                docTitle = "NOTA ${debt.debtKind.label.uppercase()}",
                subtitle = "${if (branchName.isNotBlank()) "$branchName • " else ""}Status: $statusText",
                rows = rows,
                footer = "Simpan nota ini sebagai bukti catatan kasbon / utang piutang."
            )
        }

        val lines = buildList {
            add(ReceiptLine.CenterBold(branchHeader.uppercase(Locale.ROOT)))
            if (branchName.isNotBlank()) add(ReceiptLine.Center(branchName))
            add(ReceiptLine.CenterBold("NOTA ${debt.debtKind.label.uppercase()}"))
            add(ReceiptLine.Divider)
            add(ReceiptLine.Pair("Nama", debt.personName))
            if (debt.phone.isNotBlank()) add(ReceiptLine.Pair("HP", debt.phone))
            add(ReceiptLine.Pair("Total", Formatters.formatRupiah(debt.totalAmount)))
            add(ReceiptLine.Pair("Dibayar", Formatters.formatRupiah(debt.paidAmount)))
            add(ReceiptLine.PairBold("SISA", Formatters.formatRupiah(debt.remainingAmount)))
            add(ReceiptLine.PairBold("Status", statusText))
            if (debt.dueDateKey.isNotBlank()) {
                add(ReceiptLine.Pair("Tempo", Formatters.formatDateIndonesian(debt.dueDateKey)))
            }
            if (payments.isNotEmpty()) {
                add(ReceiptLine.Divider)
                add(ReceiptLine.Left("Riwayat Cicilan:"))
                payments.forEachIndexed { idx, p ->
                    add(ReceiptLine.Pair("${idx + 1}. ${Formatters.formatDateIndonesian(p.dateKey)}", Formatters.formatRupiah(p.amount)))
                }
            }
            if (debt.note.isNotBlank()) {
                add(ReceiptLine.Divider)
                add(ReceiptLine.Left("Ket: ${debt.note}"))
            }
            add(ReceiptLine.Divider)
            add(ReceiptLine.Center("Cetak: ${nowDisplay()}"))
        }
        val printerSettings = PrinterSettingsManager.load(context)
        return renderThermal(
            context = context,
            outFile = outFile,
            lines = lines,
            is80mm = format == PrintPaperFormat.THERMAL_80MM,
            showLogo = printerSettings.printLogo
        )
    }

    fun generateReportPrintPdf(
        context: Context,
        periodTitle: String,
        periodSubtitle: String,
        transactions: List<WarungTransaction>,
        format: PrintPaperFormat,
        cabang: Cabang? = null,
        branchLabel: String = ""
    ): File {
        val effectiveLabel = branchLabel.ifBlank { cabang?.nama.orEmpty() }
        if (format == PrintPaperFormat.A4) {
            return ReportExporter.exportToPdf(
                context = context,
                periodTitle = periodTitle,
                periodSubtitle = periodSubtitle,
                transactions = transactions,
                branchLabel = effectiveLabel
            )
        }
        val outFile = File(exportsDir(context), "Ringkasan_Laporan_58mm_${stamp()}.pdf")
        val opTx = transactions.filter { it.entryKindEnum == EntryKind.OPERASIONAL && !it.softDeleted }
        val masuk = opTx.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
        val keluar = opTx.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
        val laba = masuk - keluar
        val makolTx = opTx.filter { it.isMakol }

        val byMethod = opTx.groupBy { it.paymentMethod }
        val branchHeader = cabang?.kepalaStruk?.trim()?.takeIf { it.isNotBlank() } ?: "WARUNG NYANYAK"
        val lines = buildList {
            add(ReceiptLine.CenterBold(branchHeader.uppercase(Locale.ROOT)))
            if (effectiveLabel.isNotBlank()) add(ReceiptLine.Center(effectiveLabel))
            add(ReceiptLine.CenterBold("LAPORAN $periodTitle".uppercase()))
            add(ReceiptLine.Center(periodSubtitle))
            add(ReceiptLine.Divider)
            add(ReceiptLine.Pair("Jumlah Catatan", "${opTx.size} tx"))
            add(ReceiptLine.Pair("Pemasukan", Formatters.formatRupiah(masuk)))
            add(ReceiptLine.Pair("Pengeluaran", Formatters.formatRupiah(keluar)))
            add(ReceiptLine.Divider)
            add(ReceiptLine.PairBold(if (laba >= 0) "LABA BERSIH" else "RUGI BERSIH", Formatters.formatRupiah(laba)))
            if (makolTx.isNotEmpty()) {
                add(ReceiptLine.Divider)
                add(ReceiptLine.Left("Rincian Makol:"))
                add(ReceiptLine.Pair("Kotor Makol", Formatters.formatRupiah(makolTx.sumOf { it.effectiveGrossAmount })))
                add(ReceiptLine.Pair("Total Potongan", "-${Formatters.formatRupiah(makolTx.sumOf { it.platformFee })}"))
                add(ReceiptLine.Pair("Bersih Makol", Formatters.formatRupiah(makolTx.sumOf { it.amount })))
            }
            add(ReceiptLine.Divider)
            add(ReceiptLine.Left("Ringkasan per Metode:"))
            byMethod.forEach { (method, list) ->
                val net = list.sumOf { if (it.transactionType == TransactionType.PEMASUKAN) it.amount else -it.amount }
                add(ReceiptLine.Pair(method, Formatters.formatRupiah(net)))
            }
            add(ReceiptLine.Divider)
            add(ReceiptLine.Center("Cetak: ${nowDisplay()}"))
        }
        val printerSettings = PrinterSettingsManager.load(context)
        return renderThermal(
            context = context,
            outFile = outFile,
            lines = lines,
            is80mm = format == PrintPaperFormat.THERMAL_80MM,
            showLogo = printerSettings.printLogo
        )
    }

    fun generatePosOrderPdf(
        context: Context,
        order: SalesOrder,
        format: PrintPaperFormat,
        cabang: Cabang? = null
    ): File {
        val outFile = File(exportsDir(context), "Struk_${order.receiptNumber}_${format.name}.pdf")
        val items = order.parseItems()
        val splits = order.parsePayments()
        val typeText = when (order.orderTypeEnum) {
            OrderType.MAKAN_DI_TEMPAT -> if (order.tableNumber.isNotBlank()) "Makan di Tempat (Meja ${order.tableNumber})" else "Makan di Tempat"
            OrderType.MAKOL -> "Makol (${order.platformName})"
            OrderType.PRE_ORDER -> "Pre-Order (Ambil ${Formatters.formatDateIndonesian(order.pickupDateKey)})"
            OrderType.BAWA_PULANG -> "Bawa Pulang"
        }
        val branchHeader = cabang?.kepalaStruk?.trim()?.takeIf { it.isNotBlank() }
            ?: if (order.cabangName.isNotBlank()) "WARUNG NYANYAK - ${order.cabangName}" else "WARUNG NYANYAK"
        val branchDisplay = cabang?.nama?.trim()?.takeIf { it.isNotBlank() } ?: order.cabangName.trim()

        if (format == PrintPaperFormat.A4) {
            val rows = buildList {
                add("No. Struk" to order.receiptNumber)
                if (branchDisplay.isNotBlank()) add("Cabang" to branchDisplay)
                if (!cabang?.alamat.isNullOrBlank()) add("Alamat" to cabang!!.alamat)
                add("Tanggal & Jam" to "${Formatters.formatDateIndonesian(order.dateKey)} • ${Formatters.formatTimeFromMillis(order.orderAtMillis)}")
                add("Jenis Pesanan" to typeText)
                add("Kasir" to order.cashierName)
                items.forEachIndexed { idx, item ->
                    val varText = if (item.variantsLabel.isNotBlank()) " (${item.variantsLabel})" else ""
                    val noteText = if (item.note.isNotBlank()) " [${item.note}]" else ""
                    add(
                        "Item ${idx + 1}" to "${item.qty}x ${item.menuName}$varText$noteText = ${Formatters.formatRupiah(item.lineTotal)}"
                    )
                }
                add("Subtotal" to Formatters.formatRupiah(order.subtotal))
                if (order.discountAmount > 0L) {
                    add("Diskon" to "-${Formatters.formatRupiah(order.discountAmount)}")
                }
                if (order.orderTypeEnum == OrderType.MAKOL && order.platformFee > 0L) {
                    add("Potongan ${order.platformName}" to "-${Formatters.formatRupiah(order.platformFee)}")
                    add("Bersih Diterima" to Formatters.formatRupiah(order.netAfterPlatformFee))
                }
                add("Total Tagihan" to Formatters.formatRupiah(order.finalTotal))
                add("Metode Bayar" to order.paymentMethod)
                if (splits.size > 1) {
                    splits.forEach { sp ->
                        add("  Rincian ${sp.method}" to Formatters.formatRupiah(sp.amount))
                    }
                }
                add("Dibayar" to Formatters.formatRupiah(order.paidAmount))
                if (order.changeAmount > 0L) {
                    add("Kembalian" to Formatters.formatRupiah(order.changeAmount))
                }
                if (order.remainingPreOrderDue > 0L) {
                    add("Sisa Pelunasan PO" to Formatters.formatRupiah(order.remainingPreOrderDue))
                }
                if (order.note.isNotBlank()) {
                    add("Catatan Pesanan" to order.note)
                }
            }
            return renderSimpleA4(
                context = context,
                outFile = outFile,
                docTitle = "STRUK ${branchHeader.uppercase(Locale.ROOT)}",
                subtitle = "${order.receiptNumber} • $typeText",
                rows = rows,
                footer = "Terima kasih telah berbelanja di Warung Nyanyak."
            )
        }

        val printerSettings = PrinterSettingsManager.load(context)
        val (headerTitle, address, phone) = BluetoothPrinterHelper.resolveBranchHeader(cabang, printerSettings, order.cabangName)
        val totalQty = items.sumOf { it.qty }
        val isCash = order.paymentMethod.contains("Tunai", ignoreCase = true)
        val isPaidNonCash = BluetoothPrinterHelper.isOrderPaidNonCash(order)

        val lines = buildList {
            add(ReceiptLine.CenterBold(headerTitle.uppercase(Locale.ROOT)))
            if (address.isNotBlank()) add(ReceiptLine.Center(address))
            if (phone.isNotBlank()) add(ReceiptLine.Center("Telp: $phone"))
            add(ReceiptLine.Divider)
            add(ReceiptLine.Pair("No. Struk", order.receiptNumber))
            add(ReceiptLine.Pair("Tanggal", "${Formatters.formatDateIndonesian(order.dateKey)} ${Formatters.formatTimeFromMillis(order.orderAtMillis)}"))
            add(ReceiptLine.Pair("Jenis", typeText))
            add(ReceiptLine.Pair("Kasir", order.cashierName.ifBlank { "-" }))
            if (order.queueNumber.isNotBlank()) {
                add(ReceiptLine.Divider)
                add(ReceiptLine.BigCenterBold("ANTRIAN ${order.queueNumber.trim().uppercase(Locale.ROOT)}"))
            }
            add(ReceiptLine.Divider)
            items.forEach { item ->
                add(ReceiptLine.Left(item.menuName))
                if (item.variantsLabel.isNotBlank()) {
                    add(ReceiptLine.Left("  ${item.variantsLabel}"))
                }
                if (item.note.isNotBlank()) {
                    add(ReceiptLine.Left("  Catatan: ${item.note}"))
                }
                add(
                    ReceiptLine.Pair(
                        "  ${item.qty} x ${Formatters.formatRupiah(item.effectiveUnitPrice, withPrefix = false)}",
                        Formatters.formatRupiah(item.lineTotal)
                    )
                )
            }
            add(ReceiptLine.Divider)
            add(ReceiptLine.Pair("Jumlah Item", "$totalQty item"))
            add(ReceiptLine.Pair("Subtotal", Formatters.formatRupiah(order.subtotal)))
            if (order.discountAmount > 0L) {
                add(ReceiptLine.Pair("Diskon", "-${Formatters.formatRupiah(order.discountAmount)}"))
            }
            if (order.orderTypeEnum == OrderType.MAKOL && order.platformFee > 0L) {
                add(ReceiptLine.Pair("Pot. ${order.platformName}", "-${Formatters.formatRupiah(order.platformFee)}"))
                add(ReceiptLine.PairBold("BERSIH", Formatters.formatRupiah(order.netAfterPlatformFee)))
            } else {
                add(ReceiptLine.PairBold("TOTAL", Formatters.formatRupiah(order.finalTotal)))
            }
            add(ReceiptLine.Pair("Metode Bayar", order.paymentMethod))
            if (splits.size > 1) {
                splits.forEach { sp ->
                    add(ReceiptLine.Pair("  ${sp.method}", Formatters.formatRupiah(sp.amount)))
                }
            }
            add(ReceiptLine.Pair("Dibayar", Formatters.formatRupiah(order.paidAmount)))
            if (isCash && order.changeAmount > 0L) {
                add(ReceiptLine.PairBold("Kembalian", Formatters.formatRupiah(order.changeAmount)))
            }
            if (isPaidNonCash) {
                add(ReceiptLine.CenterBold("LUNAS - ${order.paymentMethod.uppercase(Locale.ROOT)}"))
            }
            if (order.remainingPreOrderDue > 0L) {
                add(ReceiptLine.PairBold("SISA PO", Formatters.formatRupiah(order.remainingPreOrderDue)))
            }
            if (order.note.isNotBlank()) {
                add(ReceiptLine.Divider)
                add(ReceiptLine.Left("Catatan: ${order.note}"))
            }
            add(ReceiptLine.Divider)
            add(ReceiptLine.Center("Cetak: ${nowDisplay()}"))
            add(ReceiptLine.Center("Terima kasih, selamat menikmati!"))
            if (printerSettings.footerText.isNotBlank()) {
                add(ReceiptLine.Center(printerSettings.footerText.trim()))
            }
        }
        return renderThermal(
            context = context,
            outFile = outFile,
            lines = lines,
            is80mm = format == PrintPaperFormat.THERMAL_80MM,
            showLogo = printerSettings.printLogo
        )
    }

    private fun renderSimpleA4(
        context: Context,
        outFile: File,
        docTitle: String,
        subtitle: String,
        rows: List<Pair<String, String>>,
        footer: String
    ): File {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val contentWidth = pageWidth - margin * 2

        val maroonPaint = Paint().apply { color = Color.parseColor("#800020") }
        val goldLinePaint = Paint().apply { color = Color.parseColor("#C99E2C"); strokeWidth = 2.5f }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#E8DDDD")
            strokeWidth = 1f
            style = Paint.Style.STROKE
        }
        val bgAltPaint = Paint().apply { color = Color.parseColor("#FAF6F7") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#FBE9EC")
            textSize = 11f
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#5C4646")
            textSize = 11f
            isAntiAlias = true
        }
        val valPaint = Paint().apply {
            color = Color.parseColor("#1A1113")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas: Canvas = page.canvas

        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, maroonPaint)
        canvas.drawLine(0f, 86f, pageWidth.toFloat(), 86f, goldLinePaint)
        val logoBitmap = loadLogoBitmap(context)
        val textStartX = if (logoBitmap != null) {
            val logoSize = 54f
            val logoTop = 16f
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(
                RectF(margin, logoTop, margin + logoSize, logoTop + logoSize),
                10f,
                10f,
                bgPaint
            )
            canvas.drawBitmap(
                logoBitmap,
                null,
                RectF(margin + 3f, logoTop + 3f, margin + logoSize - 3f, logoTop + logoSize - 3f),
                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            )
            margin + logoSize + 14f
        } else {
            margin
        }
        canvas.drawText(docTitle, textStartX, 38f, titlePaint)
        canvas.drawText(subtitle, textStartX, 60f, subPaint)

        var y = 114f
        rows.forEachIndexed { idx, (label, value) ->
            val wrapped = wrapText(value, valPaint, contentWidth * 0.56f)
            val rowH = (wrapped.size * 16f + 16f).coerceAtLeast(30f)
            if (idx % 2 == 0) {
                canvas.drawRect(margin, y, margin + contentWidth, y + rowH, bgAltPaint)
            }
            canvas.drawLine(margin, y + rowH, margin + contentWidth, y + rowH, borderPaint)
            canvas.drawText(label, margin + 10f, y + 20f, labelPaint)
            wrapped.forEachIndexed { lineIdx, line ->
                canvas.drawText(line, margin + contentWidth * 0.42f, y + 20f + lineIdx * 16f, valPaint)
            }
            y += rowH
        }

        y += 28f
        canvas.drawText("Dicetak: ${nowDisplay()}", margin, y, labelPaint)
        canvas.drawText(footer, margin, y + 18f, labelPaint)

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    private sealed interface ReceiptLine {
        data class BigCenterBold(val text: String) : ReceiptLine
        data class CenterBold(val text: String) : ReceiptLine
        data class Center(val text: String) : ReceiptLine
        data class Left(val text: String) : ReceiptLine
        data class Pair(val left: String, val right: String) : ReceiptLine
        data class PairBold(val left: String, val right: String) : ReceiptLine
        data object Divider : ReceiptLine
    }

    private fun renderThermal(
        context: Context,
        outFile: File,
        lines: List<ReceiptLine>,
        is80mm: Boolean,
        showLogo: Boolean
    ): File {
        val width = if (is80mm) 227 else 164
        val charWidth = if (is80mm) 48 else 32
        val margin = if (is80mm) 9f else 7f
        val usableW = width - margin * 2
        val logoBitmap = if (showLogo) loadThermalLogoBitmap(context) else null
        val logoMaxW = if (is80mm) 72f else 56f
        val logoHeight = if (logoBitmap != null && logoBitmap.width > 0) {
            (logoMaxW * logoBitmap.height.toFloat() / logoBitmap.width.toFloat()).coerceAtMost(logoMaxW)
        } else 0f
        val logoGap = if (logoBitmap != null) 6f else 0f

        val baseSize = if (is80mm) 7.2f else 7.1f
        val monoRegular = Paint().apply {
            color = Color.BLACK
            textSize = baseSize
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }
        val monoBold = Paint(monoRegular).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = baseSize + 0.4f
        }
        val monoBigBold = Paint(monoBold).apply {
            textSize = if (is80mm) 12.5f else 11.2f
        }

        val dividerText = "-".repeat(charWidth)
        var totalHeight = 14f + logoHeight + logoGap
        lines.forEach { line ->
            when (line) {
                ReceiptLine.Divider -> totalHeight += 8.5f
                is ReceiptLine.BigCenterBold -> {
                    val wrapped = wrapText(line.text, monoBigBold, usableW)
                    totalHeight += wrapped.size * (if (is80mm) 15f else 13.5f) + 3f
                }
                is ReceiptLine.CenterBold -> {
                    val wrapped = wrapText(line.text, monoBold, usableW)
                    totalHeight += wrapped.size * 10.5f + 1.5f
                }
                is ReceiptLine.Center -> {
                    val wrapped = wrapText(line.text, monoRegular, usableW)
                    totalHeight += wrapped.size * 9.8f + 1f
                }
                is ReceiptLine.Left -> {
                    val wrapped = wrapText(line.text, monoRegular, usableW)
                    totalHeight += wrapped.size * 9.8f + 1f
                }
                is ReceiptLine.Pair, is ReceiptLine.PairBold -> totalHeight += 10.5f
            }
        }
        val pageHeight = (totalHeight + 8f).toInt().coerceAtLeast(80)

        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(width, pageHeight, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        var y = 10f
        if (logoBitmap != null) {
            val left = (width - logoMaxW) / 2f
            canvas.drawBitmap(
                logoBitmap,
                null,
                RectF(left, y, left + logoMaxW, y + logoHeight),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            y += logoHeight + logoGap + 6f
        }
        lines.forEach { line ->
            when (line) {
                ReceiptLine.Divider -> {
                    val dashPaint = Paint(monoRegular).apply { textAlign = Paint.Align.CENTER }
                    canvas.drawText(dividerText, width / 2f, y, dashPaint)
                    y += 8.5f
                }
                is ReceiptLine.BigCenterBold -> {
                    val p = Paint(monoBigBold).apply { textAlign = Paint.Align.CENTER }
                    wrapText(line.text, monoBigBold, usableW).forEach { part ->
                        canvas.drawText(part, width / 2f, y + 3f, p)
                        y += if (is80mm) 15f else 13.5f
                    }
                    y += 2f
                }
                is ReceiptLine.CenterBold -> {
                    val p = Paint(monoBold).apply { textAlign = Paint.Align.CENTER }
                    wrapText(line.text, monoBold, usableW).forEach { part ->
                        canvas.drawText(part, width / 2f, y, p)
                        y += 10.5f
                    }
                    y += 1f
                }
                is ReceiptLine.Center -> {
                    val p = Paint(monoRegular).apply { textAlign = Paint.Align.CENTER }
                    wrapText(line.text, monoRegular, usableW).forEach { part ->
                        canvas.drawText(part, width / 2f, y, p)
                        y += 9.8f
                    }
                    y += 0.5f
                }
                is ReceiptLine.Left -> {
                    wrapText(line.text, monoRegular, usableW).forEach { part ->
                        canvas.drawText(part, margin, y, monoRegular)
                        y += 9.8f
                    }
                    y += 0.5f
                }
                is ReceiptLine.Pair -> {
                    val rightP = Paint(monoRegular).apply { textAlign = Paint.Align.RIGHT }
                    val rightW = monoRegular.measureText(line.right)
                    val maxLeftW = (usableW - rightW - 4f).coerceAtLeast(usableW * 0.35f)
                    val leftFit = ellipsizeText(line.left, monoRegular, maxLeftW)
                    canvas.drawText(leftFit, margin, y, monoRegular)
                    canvas.drawText(line.right, width - margin, y, rightP)
                    y += 10.5f
                }
                is ReceiptLine.PairBold -> {
                    val rightP = Paint(monoBold).apply { textAlign = Paint.Align.RIGHT }
                    val rightW = monoBold.measureText(line.right)
                    val maxLeftW = (usableW - rightW - 4f).coerceAtLeast(usableW * 0.35f)
                    val leftFit = ellipsizeText(line.left, monoBold, maxLeftW)
                    canvas.drawText(leftFit, margin, y, monoBold)
                    canvas.drawText(line.right, width - margin, y, rightP)
                    y += 10.8f
                }
            }
        }

        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end)) > maxWidth) {
            end--
        }
        return text.substring(0, end)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return listOf("-")
        val words = text.split(" ")
        val result = mutableListOf<String>()
        var current = StringBuilder()
        words.forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) result.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result.ifEmpty { listOf(text) }
    }
}

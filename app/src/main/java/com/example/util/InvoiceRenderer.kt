package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.Base64
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.BonBiasaSize
import com.example.model.Cabang
import com.example.model.InvoiceBankSettings
import com.example.model.InvoiceItem
import com.example.model.InvoiceModelType
import com.example.model.InvoiceRecord
import com.example.model.NotaPageLayout
import com.example.util.Formatters.formatDateIndonesian
import com.example.util.Formatters.formatRupiah
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class SavedExportResult(
    val cacheFile: File,
    val displayLocation: String,
    val savedToDownloads: Boolean
)

object InvoiceRenderer {

    // PostScript point sizes (72 dpi)
    private const val A4_WIDTH_PT = 595
    private const val A4_HEIGHT_PT = 842
    private const val A5_WIDTH_PT = 420
    private const val A5_HEIGHT_PT = 595
    private const val THERMAL_80_WIDTH_PT = 226

    private val grayscaleFilter by lazy {
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    }

    // Converts photographed signatures to crisp black-on-white grayscale (no gray paper tint)
    private val signatureGrayscaleFilter by lazy {
        val gray = ColorMatrix().apply { setSaturation(0f) }
        val contrast = ColorMatrix(
            floatArrayOf(
                1.25f, 0f, 0f, 0f, -15f,
                0f, 1.25f, 0f, 0f, -15f,
                0f, 0f, 1.25f, 0f, -15f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        gray.postConcat(contrast)
        ColorMatrixColorFilter(gray)
    }

    private fun decodeOwnerSignatureBitmap(bank: InvoiceBankSettings): Bitmap? {
        val raw = bank.ownerSignatureBase64.trim()
        if (raw.isBlank()) return null
        return try {
            val cleaned = raw.substringAfter("base64,", raw).trim()
            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Throwable) {
            null
        }
    }

    private fun drawAspectFitBitmap(canvas: Canvas, bitmap: Bitmap, target: RectF, paint: Paint) {
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val scale = minOf(target.width() / bw, target.height() / bh)
        val dw = bw * scale
        val dh = bh * scale
        val left = target.left + (target.width() - dw) / 2f
        val top = target.top + (target.height() - dh) / 2f
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + dw, top + dh), paint)
    }

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }

    /**
     * Renders a crisp preview / PNG bitmap matching the chosen Bon model and layout.
     */
    fun renderBitmap(
        context: Context,
        invoice: InvoiceRecord,
        bank: InvoiceBankSettings,
        model: InvoiceModelType,
        notaLayout: NotaPageLayout = NotaPageLayout.A4_TWO_UP,
        biasaSize: BonBiasaSize = BonBiasaSize.A5,
        cabang: Cabang? = null,
        isBlankTemplate: Boolean = false,
        scale: Float = 2f
    ): Bitmap {
        val (wPt, hPt) = computePageSizePt(invoice, model, notaLayout, biasaSize)
        val bmp = Bitmap.createBitmap(
            (wPt * scale).roundToInt().coerceAtLeast(100),
            (hPt * scale).roundToInt().coerceAtLeast(100),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        canvas.scale(scale, scale)
        drawPageContent(
            context = context,
            canvas = canvas,
            pageW = wPt.toFloat(),
            pageH = hPt.toFloat(),
            invoice = invoice,
            bank = bank,
            model = model,
            notaLayout = notaLayout,
            biasaSize = biasaSize,
            cabang = cabang,
            isBlankTemplate = isBlankTemplate
        )
        return bmp
    }

    /**
     * Renders a PDF file in cache/exports using the exact filename Bon-[nomor]-[nama].pdf.
     */
    fun generatePdf(
        context: Context,
        invoice: InvoiceRecord,
        bank: InvoiceBankSettings,
        model: InvoiceModelType,
        notaLayout: NotaPageLayout = NotaPageLayout.A4_TWO_UP,
        biasaSize: BonBiasaSize = BonBiasaSize.A5,
        cabang: Cabang? = null,
        isBlankTemplate: Boolean = false
    ): File {
        val (wPt, hPt) = computePageSizePt(invoice, model, notaLayout, biasaSize)
        val fileName = "${invoice.fileBaseName(isBlankTemplate)}.pdf"
        val outFile = File(exportsDir(context), fileName)
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(wPt, hPt, 1).create())
        page.canvas.drawColor(Color.WHITE)
        drawPageContent(
            context = context,
            canvas = page.canvas,
            pageW = wPt.toFloat(),
            pageH = hPt.toFloat(),
            invoice = invoice,
            bank = bank,
            model = model,
            notaLayout = notaLayout,
            biasaSize = biasaSize,
            cabang = cabang,
            isBlankTemplate = isBlankTemplate
        )
        pdf.finishPage(page)
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /**
     * Generates a PNG file in cache/exports using Bon-[nomor]-[nama].png.
     */
    fun generatePng(
        context: Context,
        invoice: InvoiceRecord,
        bank: InvoiceBankSettings,
        model: InvoiceModelType,
        notaLayout: NotaPageLayout = NotaPageLayout.A4_TWO_UP,
        biasaSize: BonBiasaSize = BonBiasaSize.A5,
        cabang: Cabang? = null,
        isBlankTemplate: Boolean = false,
        scale: Float = 2.5f
    ): File {
        val bmp = renderBitmap(
            context = context,
            invoice = invoice,
            bank = bank,
            model = model,
            notaLayout = notaLayout,
            biasaSize = biasaSize,
            cabang = cabang,
            isBlankTemplate = isBlankTemplate,
            scale = scale
        )
        val fileName = "${invoice.fileBaseName(isBlankTemplate)}.png"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bmp.recycle()
        return outFile
    }

    /**
     * Saves PDF/PNG directly to Downloads via MediaStore (API 29+, zero broad storage permissions).
     */
    fun saveToDownloads(
        context: Context,
        sourceFile: File,
        mimeType: String
    ): SavedExportResult {
        val fileName = sourceFile.name
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/WarungNyanyak")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourceFile).use { inp -> inp.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return SavedExportResult(
                        cacheFile = sourceFile,
                        displayLocation = "Download/WarungNyanyak/$fileName",
                        savedToDownloads = true
                    )
                }
            } catch (_: Throwable) {
                // Fallback to app cache/exports below (e.g., Robolectric / restricted environments)
            }
        }
        return SavedExportResult(
            cacheFile = sourceFile,
            displayLocation = sourceFile.name,
            savedToDownloads = false
        )
    }

    fun shareFile(context: Context, file: File, mimeType: String, subject: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Bagikan Bon").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printInvoicePdf(
        context: Context,
        pdfFile: File,
        jobName: String,
        model: InvoiceModelType,
        notaLayout: NotaPageLayout,
        biasaSize: BonBiasaSize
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
                    .setPageCount(1)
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
                    FileInputStream(pdfFile).use { inp ->
                        FileOutputStream(destination.fileDescriptor).use { out ->
                            inp.copyTo(out)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        val mediaSize = when (model) {
            InvoiceModelType.NOTA_WARUNG_NYANYAK -> when (notaLayout) {
                NotaPageLayout.A4_TWO_UP -> PrintAttributes.MediaSize.ISO_A4.asLandscape()
                NotaPageLayout.A5_SINGLE -> PrintAttributes.MediaSize.ISO_A5
            }
            InvoiceModelType.BON_BIASA -> when (biasaSize) {
                BonBiasaSize.A4 -> PrintAttributes.MediaSize.ISO_A4
                BonBiasaSize.A5 -> PrintAttributes.MediaSize.ISO_A5
                BonBiasaSize.THERMAL_80MM -> PrintAttributes.MediaSize("THERMAL_80MM", "Thermal 80 mm", 3150, 8268)
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    private fun computePageSizePt(
        invoice: InvoiceRecord,
        model: InvoiceModelType,
        notaLayout: NotaPageLayout,
        biasaSize: BonBiasaSize
    ): Pair<Int, Int> {
        val items = invoice.parseItems()
        return when (model) {
            InvoiceModelType.NOTA_WARUNG_NYANYAK -> when (notaLayout) {
                NotaPageLayout.A4_TWO_UP -> A4_HEIGHT_PT to A4_WIDTH_PT // 842 x 595 landscape
                NotaPageLayout.A5_SINGLE -> {
                    val extraRows = (items.size - 6).coerceAtLeast(0)
                    A5_WIDTH_PT to (A5_HEIGHT_PT + extraRows * 24)
                }
            }
            InvoiceModelType.BON_BIASA -> when (biasaSize) {
                BonBiasaSize.A5 -> {
                    val extraRows = (items.size - 8).coerceAtLeast(0)
                    A5_WIDTH_PT to (A5_HEIGHT_PT + extraRows * 22)
                }
                BonBiasaSize.A4 -> {
                    val extraRows = (items.size - 16).coerceAtLeast(0)
                    A4_WIDTH_PT to (A4_HEIGHT_PT + extraRows * 20)
                }
                BonBiasaSize.THERMAL_80MM -> {
                    val estimatedH = 290 + items.size * 34 +
                        (if (invoice.discountAmount > 0L) 16 else 0) +
                        (if (invoice.note.isNotBlank()) 36 else 0) +
                        (if (invoice.showBankBox) 56 else 0)
                    THERMAL_80_WIDTH_PT to estimatedH.coerceAtLeast(320)
                }
            }
        }
    }

    private fun drawPageContent(
        context: Context,
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        invoice: InvoiceRecord,
        bank: InvoiceBankSettings,
        model: InvoiceModelType,
        notaLayout: NotaPageLayout,
        biasaSize: BonBiasaSize,
        cabang: Cabang?,
        isBlankTemplate: Boolean
    ) {
        when (model) {
            InvoiceModelType.NOTA_WARUNG_NYANYAK -> {
                if (notaLayout == NotaPageLayout.A4_TWO_UP) {
                    val halfW = pageW / 2f
                    // Left copy
                    drawNotaWarungNyanyakCopy(
                        context = context,
                        canvas = canvas,
                        bounds = RectF(16f, 16f, halfW - 14f, pageH - 16f),
                        invoice = invoice,
                        bank = bank,
                        isBlankTemplate = isBlankTemplate
                    )
                    // Center dashed cut line
                    val cutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(120, 120, 120)
                        strokeWidth = 1f
                        style = Paint.Style.STROKE
                        pathEffect = DashPathEffect(floatArrayOf(5f, 5f), 0f)
                    }
                    canvas.drawLine(halfW, 10f, halfW, pageH - 10f, cutPaint)
                    // Small scissor mark hint
                    val cutLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(120, 120, 120)
                        textSize = 7.5f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("✂ potong", halfW, 12f, cutLabel)

                    // Right copy
                    drawNotaWarungNyanyakCopy(
                        context = context,
                        canvas = canvas,
                        bounds = RectF(halfW + 14f, 16f, pageW - 16f, pageH - 16f),
                        invoice = invoice,
                        bank = bank,
                        isBlankTemplate = isBlankTemplate
                    )
                } else {
                    drawNotaWarungNyanyakCopy(
                        context = context,
                        canvas = canvas,
                        bounds = RectF(18f, 18f, pageW - 18f, pageH - 18f),
                        invoice = invoice,
                        bank = bank,
                        isBlankTemplate = isBlankTemplate
                    )
                }
            }
            InvoiceModelType.BON_BIASA -> {
                if (biasaSize == BonBiasaSize.THERMAL_80MM) {
                    drawBonBiasaThermal80(
                        context = context,
                        canvas = canvas,
                        pageW = pageW,
                        invoice = invoice,
                        bank = bank,
                        cabang = cabang
                    )
                } else {
                    drawBonBiasaSheet(
                        context = context,
                        canvas = canvas,
                        pageW = pageW,
                        pageH = pageH,
                        invoice = invoice,
                        bank = bank,
                        cabang = cabang,
                        isA4 = biasaSize == BonBiasaSize.A4
                    )
                }
            }
        }
    }

    /**
     * Model A — STRICTLY BLACK & WHITE (ink-saving) Warung Nyanyak Nota template.
     */
    private fun drawNotaWarungNyanyakCopy(
        context: Context,
        canvas: Canvas,
        bounds: RectF,
        invoice: InvoiceRecord,
        bank: InvoiceBankSettings,
        isBlankTemplate: Boolean
    ) {
        val left = bounds.left
        val top = bounds.top
        val width = bounds.width()
        val right = bounds.right
        val pad = 10f
        val innerL = left + pad
        val innerR = right - pad
        val innerW = innerR - innerL

        val blackLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 1.1f
            style = Paint.Style.STROKE
        }
        val thinLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 0.75f
            style = Paint.Style.STROKE
        }
        val boldTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val labelBold = Paint(labelPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
        }
        val valueBold = Paint(valuePaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Subtle outer border frame so copy cuts neatly
        canvas.drawRect(bounds, thinLine)

        // Header left: B&W Logo + WARUNG NYANYAK
        val logoBitmap = PrintHelper.loadLogoBitmap(context)
        var headerTextX = innerL
        if (logoBitmap != null) {
            val logoSize = 48f
            val logoPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = grayscaleFilter
            }
            canvas.drawBitmap(
                logoBitmap,
                null,
                RectF(innerL, top + 10f, innerL + logoSize, top + 10f + logoSize),
                logoPaint
            )
            headerTextX = innerL + logoSize + 8f
        }
        canvas.drawText("WARUNG", headerTextX, top + 30f, boldTitle)
        canvas.drawText("NYANYAK", headerTextX, top + 46f, boldTitle)

        // Header right: Hari/Tanggal & Kepada (2 fill lines)
        val rightColX = left + width * 0.47f
        val fieldX = rightColX + 66f
        val dateText = if (isBlankTemplate || invoice.dateKey.isBlank()) "" else formatDateIndonesian(invoice.dateKey)
        val custText = if (isBlankTemplate) "" else invoice.customerName
        val addrText = if (isBlankTemplate) "" else invoice.customerAddress

        canvas.drawText("Hari/Tanggal :", rightColX, top + 24f, labelPaint)
        canvas.drawLine(fieldX, top + 26f, innerR, top + 26f, thinLine)
        if (dateText.isNotBlank()) {
            canvas.drawText(ellipsize(dateText, valuePaint, innerR - fieldX - 2f), fieldX + 2f, top + 23f, valuePaint)
        }

        canvas.drawText("Kepada :", rightColX, top + 44f, labelPaint)
        canvas.drawLine(fieldX, top + 46f, innerR, top + 46f, thinLine)
        if (custText.isNotBlank()) {
            canvas.drawText(ellipsize(custText, valueBold, innerR - fieldX - 2f), fieldX + 2f, top + 43f, valueBold)
        }
        canvas.drawLine(fieldX, top + 64f, innerR, top + 64f, thinLine)
        if (addrText.isNotBlank()) {
            canvas.drawText(ellipsize(addrText, valuePaint, innerR - fieldX - 2f), fieldX + 2f, top + 61f, valuePaint)
        }

        // Faktur/Nomor Order.
        val orderRowY = top + 86f
        canvas.drawText("Faktur/Nomor Order.", innerL, orderRowY, labelBold)
        val invLineStart = innerL + 102f
        canvas.drawLine(invLineStart, orderRowY + 2f, innerR, orderRowY + 2f, thinLine)
        if (!isBlankTemplate && invoice.invoiceNumber.isNotBlank()) {
            canvas.drawText(
                ellipsize(invoice.invoiceNumber, valueBold, innerR - invLineStart - 4f),
                invLineStart + 4f,
                orderRowY - 1f,
                valueBold
            )
        }

        // Table: No | Nama | Jumlah | @ | Harga  (min 6 rows)
        val items = if (isBlankTemplate) emptyList() else invoice.parseItems()
        val rowCount = max(6, items.size)
        val tableTop = orderRowY + 14f
        val headerH = 22f
        val signatureBitmap = decodeOwnerSignatureBitmap(bank)
        val hasSignature = signatureBitmap != null
        val availForFooter = when {
            invoice.showBankBox && hasSignature -> 160f
            invoice.showBankBox -> 142f
            hasSignature -> 94f
            else -> 66f
        }
        val remainingForRows = (bounds.bottom - tableTop - headerH - availForFooter).coerceAtLeast(rowCount * 22f)
        val rowH = (remainingForRows / rowCount).coerceIn(22f, 34f)
        val tableBottom = tableTop + headerH + rowH * rowCount

        val colNoW = innerW * 0.08f
        val colNameW = innerW * 0.42f
        val colQtyW = innerW * 0.13f
        val colAtW = innerW * 0.17f
        val x0 = innerL
        val x1 = x0 + colNoW
        val x2 = x1 + colNameW
        val x3 = x2 + colQtyW
        val x4 = x3 + colAtW
        val x5 = innerR

        // Table header bg (light gray stroke only — pure ink saving white background)
        canvas.drawRect(x0, tableTop, x5, tableBottom, blackLine)
        canvas.drawLine(x0, tableTop + headerH, x5, tableTop + headerH, blackLine)
        // Column verticals
        listOf(x1, x2, x3, x4).forEach { cx ->
            canvas.drawLine(cx, tableTop, cx, tableBottom, thinLine)
        }
        // Horizontal row lines
        for (r in 1 until rowCount) {
            val ry = tableTop + headerH + r * rowH
            canvas.drawLine(x0, ry, x5, ry, thinLine)
        }

        val centerBold = Paint(labelBold).apply { textAlign = Paint.Align.CENTER }
        val centerVal = Paint(valuePaint).apply { textAlign = Paint.Align.CENTER }
        val rightVal = Paint(valuePaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(valueBold).apply { textAlign = Paint.Align.RIGHT }

        val headerTextY = tableTop + headerH / 2f + 3.5f
        canvas.drawText("No", (x0 + x1) / 2f, headerTextY, centerBold)
        canvas.drawText("Nama", (x1 + x2) / 2f, headerTextY, centerBold)
        canvas.drawText("Jumlah", (x2 + x3) / 2f, headerTextY, centerBold)
        canvas.drawText("@", (x3 + x4) / 2f, headerTextY, centerBold)
        canvas.drawText("Harga", (x4 + x5) / 2f, headerTextY, centerBold)

        for (r in 0 until rowCount) {
            val ry = tableTop + headerH + r * rowH
            val textY = ry + rowH / 2f + 3.5f
            val item: InvoiceItem? = items.getOrNull(r)
            if (item != null && item.name.isNotBlank()) {
                canvas.drawText("${r + 1}", (x0 + x1) / 2f, textY, centerVal)
                canvas.drawText(ellipsize(item.name, valuePaint, colNameW - 8f), x1 + 4f, textY, valuePaint)
                canvas.drawText(item.safeQty.toString(), (x2 + x3) / 2f, textY, centerVal)
                canvas.drawText(formatRupiah(item.safeUnitPrice, withPrefix = false), x4 - 4f, textY, rightVal)
                canvas.drawText(formatRupiah(item.lineTotal, withPrefix = false), x5 - 4f, textY, rightVal)
            }
        }

        // Bottom row: Tanda Terima (left) | Total Rp. [box] (right)
        var footY = tableBottom + 10f
        if (!isBlankTemplate && invoice.discountAmount > 0L) {
            canvas.drawText("Diskon", x3 + 4f, footY + 9f, labelPaint)
            canvas.drawText("-${formatRupiah(invoice.discountAmount, withPrefix = false)}", x5 - 4f, footY + 9f, rightVal)
            footY += 16f
        }

        val totalBoxH = 26f
        val totalBoxW = (x5 - x3)
        canvas.drawText("Total Rp.", x3 - 50f, footY + 17f, labelBold)
        canvas.drawRect(x3, footY, x5, footY + totalBoxH, blackLine)
        if (!isBlankTemplate) {
            canvas.drawText(
                formatRupiah(invoice.totalAmount, withPrefix = false),
                x5 - 6f,
                footY + 17.5f,
                Paint(rightBold).apply { textSize = 11f }
            )
        }

        // Tanda Terima on bottom left
        val signX = innerL + 4f
        canvas.drawText("Tanda Terima,", signX, footY + 14f, labelPaint)
        canvas.drawLine(signX, footY + 48f, signX + 106f, footY + 48f, thinLine)

        // Optional owner signature (Hormat Kami) right below Total Rp. box
        if (signatureBitmap != null) {
            val sigCx = (x3 + x5) / 2f
            val sigTop = footY + 33f
            val sigSmallPaint = Paint(labelPaint).apply {
                textSize = 7.5f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Hormat Kami,", sigCx, sigTop + 6f, sigSmallPaint)
            val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = signatureGrayscaleFilter
            }
            drawAspectFitBitmap(
                canvas = canvas,
                bitmap = signatureBitmap,
                target = RectF(x3 + 4f, sigTop + 8f, x5 - 4f, sigTop + 37f),
                paint = sigPaint
            )
            canvas.drawLine(x3 + 6f, sigTop + 39f, x5 - 6f, sigTop + 39f, thinLine)
            val ownerLabel = bank.ownerSignatureLabel.ifBlank { bank.accountOwner }
            if (ownerLabel.isNotBlank()) {
                val ownerPaint = Paint(labelBold).apply {
                    textSize = 7.2f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(
                    ellipsize(ownerLabel, ownerPaint, (x5 - x3) - 6f),
                    sigCx,
                    sigTop + 48f,
                    ownerPaint
                )
            }
        }

        // Optional note tiny line (shifted safely clear of signature block)
        if (!isBlankTemplate && invoice.note.isNotBlank()) {
            val notePaint = Paint(labelPaint).apply { textSize = 8f }
            if (hasSignature) {
                canvas.drawText(
                    ellipsize("Cat: ${invoice.note}", notePaint, (x3 - signX - 8f).coerceAtLeast(60f)),
                    signX,
                    footY + 62f,
                    notePaint
                )
            } else {
                canvas.drawText(
                    ellipsize("Cat: ${invoice.note}", notePaint, innerW - 120f),
                    x2,
                    footY + 42f,
                    notePaint
                )
            }
        }

        // Bank box centered at bottom (strictly B&W)
        if (invoice.showBankBox) {
            val boxW = (innerW * 0.72f).coerceAtMost(240f)
            val boxH = 56f
            val boxL = left + (width - boxW) / 2f
            val minBoxOffset = if (hasSignature) 88f else 60f
            val boxT = (footY + minBoxOffset).coerceAtMost(bounds.bottom - boxH - 8f)
            val boxR = boxL + boxW
            val boxB = boxT + boxH
            canvas.drawRoundRect(RectF(boxL, boxT, boxR, boxB), 4f, 4f, blackLine)

            val centerBank = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textAlign = Paint.Align.CENTER
            }
            val bankCx = (boxL + boxR) / 2f
            canvas.drawText(
                bank.bankName.ifBlank { InvoiceBankSettings.DEFAULT_BANK_NAME },
                bankCx,
                boxT + 15f,
                Paint(centerBank).apply {
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            )
            canvas.drawLine(boxL + 12f, boxT + 20f, boxR - 12f, boxT + 20f, thinLine)
            canvas.drawText(
                "No. Rekening: ${bank.accountNumber.ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_NUMBER }}",
                bankCx,
                boxT + 34f,
                Paint(centerBank).apply {
                    textSize = 10f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            )
            canvas.drawText(
                "a/n ${bank.accountOwner.ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_OWNER }}",
                bankCx,
                boxT + 47f,
                Paint(centerBank).apply {
                    textSize = 8.5f
                }
            )
        }
    }

    /**
     * Model B — Bon Biasa (A5 / A4).
     */
    private fun drawBonBiasaSheet(
        context: Context,
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        invoice: InvoiceRecord,
        bank: InvoiceBankSettings,
        cabang: Cabang?,
        isA4: Boolean
    ) {
        val margin = if (isA4) 36f else 24f
        val innerW = pageW - margin * 2
        val maroon = Color.parseColor("#800020")
        val gold = Color.parseColor("#C99E2C")

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = maroon }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; strokeWidth = 2.5f }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DDD4CE")
            strokeWidth = 0.9f
            style = Paint.Style.STROKE
        }
        val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isA4) 18f else 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FBE9EC")
            textSize = if (isA4) 10.5f else 9f
        }
        val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2B2220")
            textSize = if (isA4) 10.5f else 9.2f
        }
        val boldP = Paint(textP).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedP = Paint(textP).apply { color = Color.parseColor("#756864") }

        val bannerH = if (isA4) 84f else 68f
        canvas.drawRect(0f, 0f, pageW, bannerH, headerBg)
        canvas.drawLine(0f, bannerH, pageW, bannerH, accentPaint)

        val logo = PrintHelper.loadLogoBitmap(context)
        var textX = margin
        if (logo != null) {
            val ls = if (isA4) 50f else 40f
            val lt = (bannerH - ls) / 2f
            val whiteBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(RectF(margin, lt, margin + ls, lt + ls), 8f, 8f, whiteBg)
            canvas.drawBitmap(logo, null, RectF(margin + 2f, lt + 2f, margin + ls - 2f, lt + ls - 2f), Paint(Paint.FILTER_BITMAP_FLAG))
            textX = margin + ls + 12f
        }
        val branchTitle = cabang?.nama?.ifBlank { null } ?: invoice.cabangName
        canvas.drawText("WARUNG NYANYAK", textX, if (isA4) 36f else 30f, titleP)
        canvas.drawText(
            buildList {
                if (branchTitle.isNotBlank()) add(branchTitle)
                if (!cabang?.alamat.isNullOrBlank()) add(cabang!!.alamat)
            }.joinToString(" • ").ifBlank { "Bon / Faktur Pembelian" },
            textX,
            if (isA4) 56f else 46f,
            subWhite
        )

        // Status pill on right of banner
        val statusLabel = if (invoice.isSettled) "LUNAS" else "BELUM LUNAS"
        val statusColor = if (invoice.isSettled) Color.parseColor("#2F8F6B") else Color.parseColor("#D9593D")
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusColor }
        val pillW = if (invoice.isSettled) 74f else 98f
        val pillH = 22f
        val pillRect = RectF(pageW - margin - pillW, (bannerH - pillH) / 2f, pageW - margin, (bannerH + pillH) / 2f)
        canvas.drawRoundRect(pillRect, 11f, 11f, pillPaint)
        canvas.drawText(
            statusLabel,
            pillRect.centerX(),
            pillRect.centerY() + 3.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9.2f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
        )

        var y = bannerH + 20f
        canvas.drawText("No. Bon: ${invoice.invoiceNumber}", margin, y, boldP)
        val rightAlign = Paint(mutedP).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Tanggal: ${formatDateIndonesian(invoice.dateKey)}", pageW - margin, y, rightAlign)
        y += 16f
        canvas.drawText("Pelanggan: ${invoice.customerName}", margin, y, boldP)
        if (invoice.isSettled && invoice.paymentMethod.isNotBlank()) {
            canvas.drawText("Metode: ${invoice.paymentMethod}", pageW - margin, y, rightAlign)
        } else if (invoice.dueDateKey.isNotBlank()) {
            canvas.drawText("Jatuh Tempo: ${formatDateIndonesian(invoice.dueDateKey)}", pageW - margin, y, rightAlign)
        }
        if (invoice.customerAddress.isNotBlank()) {
            y += 14f
            canvas.drawText(ellipsize(invoice.customerAddress, mutedP, innerW), margin, y, mutedP)
        }
        y += 16f

        // Items Table Header
        val headH = 24f
        canvas.drawRect(margin, y, pageW - margin, y + headH, Paint().apply { color = Color.parseColor("#FAF3EC") })
        canvas.drawLine(margin, y, pageW - margin, y, borderPaint)
        canvas.drawLine(margin, y + headH, pageW - margin, y + headH, borderPaint)
        val colNameR = margin + innerW * 0.50f
        val colQtyR = margin + innerW * 0.62f
        val colPriceR = margin + innerW * 0.80f
        val colSubR = pageW - margin

        val hy = y + 16f
        canvas.drawText("Item", margin + 6f, hy, boldP)
        canvas.drawText("Qty", colQtyR - 6f, hy, Paint(boldP).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Harga", colPriceR - 6f, hy, Paint(boldP).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Subtotal", colSubR - 6f, hy, Paint(boldP).apply { textAlign = Paint.Align.RIGHT })
        y += headH

        val items = invoice.parseItems()
        val rowH = if (isA4) 24f else 21f
        items.forEachIndexed { idx, item ->
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, pageW - margin, y + rowH, Paint().apply { color = Color.parseColor("#FCF9F6") })
            }
            val ry = y + rowH / 2f + 3.5f
            canvas.drawText(ellipsize(item.name, textP, colNameR - margin - 10f), margin + 6f, ry, textP)
            canvas.drawText("${item.safeQty}", colQtyR - 6f, ry, Paint(textP).apply { textAlign = Paint.Align.RIGHT })
            canvas.drawText(formatRupiah(item.safeUnitPrice, withPrefix = false), colPriceR - 6f, ry, Paint(textP).apply { textAlign = Paint.Align.RIGHT })
            canvas.drawText(formatRupiah(item.lineTotal, withPrefix = false), colSubR - 6f, ry, Paint(boldP).apply { textAlign = Paint.Align.RIGHT })
            canvas.drawLine(margin, y + rowH, pageW - margin, y + rowH, borderPaint)
            y += rowH
        }

        y += 14f
        val sumLabelX = margin + innerW * 0.56f
        canvas.drawText("Subtotal", sumLabelX, y, mutedP)
        canvas.drawText(formatRupiah(invoice.subtotal), colSubR - 6f, y, Paint(textP).apply { textAlign = Paint.Align.RIGHT })
        if (invoice.discountAmount > 0L) {
            y += 16f
            canvas.drawText("Diskon", sumLabelX, y, mutedP)
            canvas.drawText("-${formatRupiah(invoice.discountAmount)}", colSubR - 6f, y, Paint(textP).apply { textAlign = Paint.Align.RIGHT })
        }
        y += 22f
        val totalBg = RectF(sumLabelX - 8f, y - 16f, colSubR, y + 8f)
        canvas.drawRoundRect(totalBg, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FAF3EC") })
        canvas.drawText("TOTAL", sumLabelX, y, boldP)
        canvas.drawText(
            formatRupiah(invoice.totalAmount),
            colSubR - 6f,
            y,
            Paint(boldP).apply {
                color = maroon
                textSize = if (isA4) 13f else 11.5f
                textAlign = Paint.Align.RIGHT
            }
        )

        if (invoice.note.isNotBlank()) {
            y += 24f
            canvas.drawText("Catatan: ${ellipsize(invoice.note, mutedP, innerW)}", margin, y, mutedP)
        }

        if (invoice.showBankBox) {
            y += 20f
            val boxRect = RectF(margin, y, margin + innerW, y + 48f)
            canvas.drawRoundRect(boxRect, 8f, 8f, borderPaint)
            canvas.drawText(bank.bankName, margin + 12f, y + 17f, boldP)
            canvas.drawText("No. Rek: ${bank.accountNumber}  •  a/n ${bank.accountOwner}", margin + 12f, y + 34f, textP)
            y += 48f
        }

        decodeOwnerSignatureBitmap(bank)?.let { sigBmp ->
            val sigW = if (isA4) 156f else 134f
            val sigR = pageW - margin
            val sigL = sigR - sigW
            val sigCx = (sigL + sigR) / 2f
            val sigTop = (y + 18f).coerceAtMost(pageH - 96f)
            val sigTitlePaint = Paint(mutedP).apply {
                textAlign = Paint.Align.CENTER
                textSize = if (isA4) 9.5f else 8.5f
            }
            canvas.drawText("Hormat Kami,", sigCx, sigTop + 8f, sigTitlePaint)
            val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            drawAspectFitBitmap(
                canvas = canvas,
                bitmap = sigBmp,
                target = RectF(sigL + 8f, sigTop + 12f, sigR - 8f, sigTop + 48f),
                paint = sigPaint
            )
            val sigLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#756864")
                strokeWidth = 0.8f
            }
            canvas.drawLine(sigL + 8f, sigTop + 50f, sigR - 8f, sigTop + 50f, sigLinePaint)
            val ownerLabel = bank.ownerSignatureLabel.ifBlank { bank.accountOwner }
            if (ownerLabel.isNotBlank()) {
                val ownerPaint = Paint(boldP).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = if (isA4) 9.2f else 8.2f
                }
                canvas.drawText(
                    ellipsize(ownerLabel, ownerPaint, sigW - 10f),
                    sigCx,
                    sigTop + 61f,
                    ownerPaint
                )
            }
        }

        val footY = pageH - 22f
        canvas.drawText(
            "Terima kasih atas pesanan Anda di Warung Nyanyak.",
            pageW / 2f,
            footY,
            Paint(mutedP).apply { textAlign = Paint.Align.CENTER; textSize = 8.5f }
        )
    }

    /**
     * Model B — Bon Biasa Thermal 80 mm preview/PDF layout.
     */
    private fun drawBonBiasaThermal80(
        context: Context,
        canvas: Canvas,
        pageW: Float,
        invoice: InvoiceRecord,
        bank: InvoiceBankSettings,
        cabang: Cabang?
    ) {
        val m = 10f
        val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.2f
            typeface = Typeface.MONOSPACE
        }
        val monoBold = Paint(mono).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textSize = 8.8f
        }
        val center = Paint(mono).apply { textAlign = Paint.Align.CENTER }
        val centerBold = Paint(monoBold).apply { textAlign = Paint.Align.CENTER }
        val right = Paint(mono).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(monoBold).apply { textAlign = Paint.Align.RIGHT }

        var y = 14f
        PrintHelper.loadLogoBitmap(context)?.let { logo ->
            val ls = 44f
            val lx = (pageW - ls) / 2f
            val p = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = grayscaleFilter }
            canvas.drawBitmap(logo, null, RectF(lx, y, lx + ls, y + ls), p)
            y += ls + 10f
        }
        canvas.drawText("WARUNG NYANYAK", pageW / 2f, y, centerBold); y += 12f
        val branchName = cabang?.nama?.ifBlank { null } ?: invoice.cabangName
        if (branchName.isNotBlank()) { canvas.drawText(branchName, pageW / 2f, y, center); y += 11f }
        canvas.drawText("------------------------------------", pageW / 2f, y, center); y += 11f
        canvas.drawText("BON: ${invoice.invoiceNumber}", m, y, monoBold); y += 11f
        canvas.drawText("Tgl: ${formatDateIndonesian(invoice.dateKey)}", m, y, mono); y += 11f
        canvas.drawText("Plg: ${ellipsize(invoice.customerName, mono, pageW - m * 2 - 26f)}", m, y, mono); y += 11f
        canvas.drawText("Status: ${invoice.statusEnum.label}", m, y, monoBold); y += 11f
        canvas.drawText("------------------------------------", pageW / 2f, y, center); y += 11f

        invoice.parseItems().forEach { item ->
            canvas.drawText(ellipsize(item.name, mono, pageW - m * 2), m, y, mono); y += 10.5f
            canvas.drawText("${item.safeQty} x ${formatRupiah(item.safeUnitPrice, false)}", m, y, mono)
            canvas.drawText(formatRupiah(item.lineTotal), pageW - m, y, right); y += 12f
        }
        canvas.drawText("------------------------------------", pageW / 2f, y, center); y += 11f
        canvas.drawText("Subtotal", m, y, mono)
        canvas.drawText(formatRupiah(invoice.subtotal), pageW - m, y, right); y += 11f
        if (invoice.discountAmount > 0L) {
            canvas.drawText("Diskon", m, y, mono)
            canvas.drawText("-${formatRupiah(invoice.discountAmount)}", pageW - m, y, right); y += 11f
        }
        canvas.drawText("TOTAL", m, y, monoBold)
        canvas.drawText(formatRupiah(invoice.totalAmount), pageW - m, y, rightBold); y += 13f
        if (invoice.note.isNotBlank()) {
            canvas.drawText("------------------------------------", pageW / 2f, y, center); y += 11f
            canvas.drawText(ellipsize("Cat: ${invoice.note}", mono, pageW - m * 2), m, y, mono); y += 12f
        }
        if (invoice.showBankBox) {
            canvas.drawText("------------------------------------", pageW / 2f, y, center); y += 11f
            canvas.drawText(bank.bankName, pageW / 2f, y, centerBold); y += 11f
            canvas.drawText(bank.accountNumber, pageW / 2f, y, centerBold); y += 11f
            canvas.drawText("a/n ${bank.accountOwner}", pageW / 2f, y, center); y += 12f
        }
        canvas.drawText("Terima kasih!", pageW / 2f, y + 6f, center)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        val suffix = "..."
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + suffix) > maxWidth) {
            end--
        }
        return if (end <= 0) "" else text.substring(0, end).trimEnd() + suffix
    }
}

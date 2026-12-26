package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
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
import com.example.model.SignatureTransform
import com.example.util.Formatters.formatDateIndonesian
import com.example.util.Formatters.formatRupiah
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class SavedExportResult(
    val cacheFile: File,
    val displayLocation: String,
    val savedToDownloads: Boolean
)

/**
 * Editable field identifiers overlaid on top of the Bon preview canvas.
 */
sealed class BonEditableField(val key: String) {
    data object Date : BonEditableField("date")
    data object CustomerName : BonEditableField("customer_name")
    data object CustomerAddress : BonEditableField("customer_address")
    data object InvoiceNumber : BonEditableField("invoice_number")
    data class ItemName(val rowIndex: Int) : BonEditableField("item_name_$rowIndex")
    data class ItemQty(val rowIndex: Int) : BonEditableField("item_qty_$rowIndex")
    data class ItemPrice(val rowIndex: Int) : BonEditableField("item_price_$rowIndex")
    data object Discount : BonEditableField("discount")
    data object BankBox : BonEditableField("bank_box")
    data object SignatureArea : BonEditableField("signature_area")
}

/**
 * Normalized rectangle expressed as 0..1 fractions of the total rendered page dimensions.
 */
data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class BonEditableZone(
    val field: BonEditableField,
    val rect: NormalizedRect,
    val label: String
)

/**
 * Exact anchor geometry for a signature box on a page, in PostScript points (72 dpi).
 * Both Compose preview overlay and Canvas PDF/PNG export use the exact same math so
 * signature size, drag offset, and rotation match identically.
 */
data class SignatureAnchorPt(
    val baseCx: Float,
    val baseCy: Float,
    val baseW: Float,
    val baseH: Float,
    val copyW: Float,
    val copyH: Float,
    val pageW: Float,
    val pageH: Float
) {
    /**
     * Resolves the transformed RectF center + size in page points for the given [transform].
     */
    fun resolveRectPt(transform: SignatureTransform): RectF {
        val t = transform.clamped()
        val cx = baseCx + t.offsetX * copyW
        val cy = baseCy + t.offsetY * copyH
        val w = baseW * t.scale
        val h = baseH * t.scale
        return RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
    }

    /**
     * Resolves the base (untransformed) anchor box as normalized 0..1 page coordinates.
     */
    fun baseNormalizedRect(): NormalizedRect = NormalizedRect(
        left = ((baseCx - baseW / 2f) / pageW).coerceIn(0f, 1f),
        top = ((baseCy - baseH / 2f) / pageH).coerceIn(0f, 1f),
        right = ((baseCx + baseW / 2f) / pageW).coerceIn(0f, 1f),
        bottom = ((baseCy + baseH / 2f) / pageH).coerceIn(0f, 1f)
    )

    /**
     * Resolves the transformed box as normalized 0..1 page coordinates.
     */
    fun resolvedNormalizedRect(transform: SignatureTransform): NormalizedRect {
        val r = resolveRectPt(transform)
        return NormalizedRect(
            left = r.left / pageW,
            top = r.top / pageH,
            right = r.right / pageW,
            bottom = r.bottom / pageH
        )
    }
}

data class BonLayoutGeometry(
    val pageWPt: Float,
    val pageHPt: Float,
    val editableZones: List<BonEditableZone>,
    val signatureAnchors: List<SignatureAnchorPt>
)

internal data class NotaCopyMetrics(
    val bounds: RectF,
    val innerL: Float,
    val innerR: Float,
    val innerW: Float,
    val rightColX: Float,
    val fieldX: Float,
    val orderRowY: Float,
    val invLineStart: Float,
    val tableTop: Float,
    val headerH: Float,
    val rowCount: Int,
    val rowH: Float,
    val tableBottom: Float,
    val x0: Float,
    val x1: Float,
    val x2: Float,
    val x3: Float,
    val x4: Float,
    val x5: Float,
    val footY: Float,
    val totalBoxH: Float,
    val signX: Float,
    val signLineW: Float,
    val signBaseY: Float,
    val sigAnchor: SignatureAnchorPt,
    val bankBoxRect: RectF?
)

internal data class BonBiasaMetrics(
    val margin: Float,
    val innerW: Float,
    val bannerH: Float,
    val infoRow1Y: Float,
    val infoRow2Y: Float,
    val addrY: Float,
    val tableTop: Float,
    val headH: Float,
    val colNameR: Float,
    val colQtyR: Float,
    val colPriceR: Float,
    val colSubR: Float,
    val rowH: Float,
    val items: List<InvoiceItem>,
    val discountY: Float?,
    val bankBoxRect: RectF?,
    val sigTitleY: Float,
    val sigLineL: Float,
    val sigLineR: Float,
    val sigLineY: Float,
    val sigAnchor: SignatureAnchorPt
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

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }

    /**
     * Computes exact page size, editable overlay rects, and signature anchors for both models.
     * Single source of truth shared between BonPreviewDialog and Canvas drawing.
     */
    fun computeGeometry(
        invoice: InvoiceRecord,
        model: InvoiceModelType,
        notaLayout: NotaPageLayout = NotaPageLayout.A4_TWO_UP,
        biasaSize: BonBiasaSize = BonBiasaSize.A5,
        isBlankTemplate: Boolean = false
    ): BonLayoutGeometry {
        val (wInt, hInt) = computePageSizePt(invoice, model, notaLayout, biasaSize)
        val pageW = wInt.toFloat()
        val pageH = hInt.toFloat()
        val zones = ArrayList<BonEditableZone>()
        val anchors = ArrayList<SignatureAnchorPt>()

        fun norm(l: Float, t: Float, r: Float, b: Float) = NormalizedRect(
            left = (l / pageW).coerceIn(0f, 1f),
            top = (t / pageH).coerceIn(0f, 1f),
            right = (r / pageW).coerceIn(0f, 1f),
            bottom = (b / pageH).coerceIn(0f, 1f)
        )

        when (model) {
            InvoiceModelType.NOTA_WARUNG_NYANYAK -> {
                val copyBoundsList = if (notaLayout == NotaPageLayout.A4_TWO_UP) {
                    val halfW = pageW / 2f
                    listOf(
                        RectF(16f, 16f, halfW - 14f, pageH - 16f),
                        RectF(halfW + 14f, 16f, pageW - 16f, pageH - 16f)
                    )
                } else {
                    listOf(RectF(18f, 18f, pageW - 18f, pageH - 18f))
                }
                copyBoundsList.forEachIndexed { idx, bounds ->
                    val m = computeNotaCopyMetrics(bounds, pageW, pageH, invoice, isBlankTemplate)
                    anchors.add(m.sigAnchor)
                    // Expose interactive edit hitboxes on the primary (first) copy
                    if (idx == 0 && !isBlankTemplate) {
                        val top = m.bounds.top
                        zones.add(BonEditableZone(BonEditableField.Date, norm(m.fieldX - 2f, top + 10f, m.innerR, top + 28f), "Tanggal"))
                        zones.add(BonEditableZone(BonEditableField.CustomerName, norm(m.fieldX - 2f, top + 30f, m.innerR, top + 48f), "Kepada"))
                        zones.add(BonEditableZone(BonEditableField.CustomerAddress, norm(m.fieldX - 2f, top + 50f, m.innerR, top + 66f), "Alamat"))
                        zones.add(BonEditableZone(BonEditableField.InvoiceNumber, norm(m.invLineStart, m.orderRowY - 12f, m.innerR, m.orderRowY + 4f), "No. Faktur"))
                        for (r in 0 until m.rowCount) {
                            val ry = m.tableTop + m.headerH + r * m.rowH
                            zones.add(BonEditableZone(BonEditableField.ItemName(r), norm(m.x1, ry, m.x2, ry + m.rowH), "Barang ${r + 1}"))
                            zones.add(BonEditableZone(BonEditableField.ItemQty(r), norm(m.x2, ry, m.x3, ry + m.rowH), "Jumlah ${r + 1}"))
                            zones.add(BonEditableZone(BonEditableField.ItemPrice(r), norm(m.x3, ry, m.x4, ry + m.rowH), "Harga ${r + 1}"))
                        }
                        if (invoice.discountAmount > 0L) {
                            zones.add(BonEditableZone(BonEditableField.Discount, norm(m.x3, m.tableBottom + 6f, m.x5, m.tableBottom + 24f), "Diskon"))
                        }
                        zones.add(BonEditableZone(BonEditableField.SignatureArea, m.sigAnchor.baseNormalizedRect(), "Tanda Terima"))
                        m.bankBoxRect?.let { br ->
                            zones.add(BonEditableZone(BonEditableField.BankBox, norm(br.left, br.top, br.right, br.bottom), "Rekening"))
                        }
                    }
                }
            }
            InvoiceModelType.BON_BIASA -> {
                if (biasaSize != BonBiasaSize.THERMAL_80MM) {
                    val isA4 = biasaSize == BonBiasaSize.A4
                    val m = computeBonBiasaMetrics(pageW, pageH, invoice, isA4)
                    anchors.add(m.sigAnchor)
                    val infoTop = m.infoRow1Y - 13f
                    zones.add(BonEditableZone(BonEditableField.InvoiceNumber, norm(m.margin, infoTop, m.margin + m.innerW * 0.50f, m.infoRow1Y + 4f), "No. Bon"))
                    zones.add(BonEditableZone(BonEditableField.Date, norm(m.margin + m.innerW * 0.52f, infoTop, pageW - m.margin, m.infoRow1Y + 4f), "Tanggal"))
                    zones.add(BonEditableZone(BonEditableField.CustomerName, norm(m.margin, m.infoRow2Y - 12f, m.margin + m.innerW * 0.55f, m.infoRow2Y + 4f), "Pelanggan"))
                    if (invoice.customerAddress.isNotBlank()) {
                        zones.add(BonEditableZone(BonEditableField.CustomerAddress, norm(m.margin, m.addrY - 11f, pageW - m.margin, m.addrY + 4f), "Alamat"))
                    } else {
                        zones.add(BonEditableZone(BonEditableField.CustomerAddress, norm(m.margin, m.infoRow2Y + 4f, m.margin + m.innerW * 0.55f, m.infoRow2Y + 15f), "Alamat"))
                    }
                    val tableStartY = m.tableTop + m.headH
                    m.items.forEachIndexed { idx, _ ->
                        val ry = tableStartY + idx * m.rowH
                        zones.add(BonEditableZone(BonEditableField.ItemName(idx), norm(m.margin, ry, m.colNameR, ry + m.rowH), "Item ${idx + 1}"))
                        zones.add(BonEditableZone(BonEditableField.ItemQty(idx), norm(m.colNameR, ry, m.colQtyR, ry + m.rowH), "Qty ${idx + 1}"))
                        zones.add(BonEditableZone(BonEditableField.ItemPrice(idx), norm(m.colQtyR, ry, m.colPriceR, ry + m.rowH), "Harga ${idx + 1}"))
                    }
                    m.discountY?.let { dy ->
                        val sumLabelX = m.margin + m.innerW * 0.56f
                        zones.add(BonEditableZone(BonEditableField.Discount, norm(sumLabelX - 4f, dy - 12f, pageW - m.margin, dy + 4f), "Diskon"))
                    }
                    m.bankBoxRect?.let { br ->
                        zones.add(BonEditableZone(BonEditableField.BankBox, norm(br.left, br.top, br.right, br.bottom), "Rekening"))
                    }
                    zones.add(BonEditableZone(BonEditableField.SignatureArea, m.sigAnchor.baseNormalizedRect(), "Tanda Tangan"))
                } else {
                    // Minimal tappable zones for thermal 80mm preview
                    zones.add(BonEditableZone(BonEditableField.InvoiceNumber, norm(8f, 76f, pageW - 8f, 92f), "No. Bon"))
                    zones.add(BonEditableZone(BonEditableField.Date, norm(8f, 92f, pageW - 8f, 106f), "Tanggal"))
                    zones.add(BonEditableZone(BonEditableField.CustomerName, norm(8f, 106f, pageW - 8f, 122f), "Pelanggan"))
                }
            }
        }
        return BonLayoutGeometry(pageW, pageH, zones, anchors)
    }

    /**
     * Renders a crisp preview / PNG bitmap matching the chosen Bon model and layout.
     * Pass [includeSignature] = false when rendering the background for interactive Compose
     * signature drag/pinch/rotate overlays so the signature never renders doubled.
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
        scale: Float = 2f,
        includeSignature: Boolean = true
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
            isBlankTemplate = isBlankTemplate,
            includeSignature = includeSignature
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
        try {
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
                isBlankTemplate = isBlankTemplate,
                includeSignature = true
            )
            pdf.finishPage(page)
            FileOutputStream(outFile).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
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
            scale = scale,
            includeSignature = true
        )
        val fileName = "${invoice.fileBaseName(isBlankTemplate)}.png"
        val outFile = File(exportsDir(context), fileName)
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        bmp.recycle()
        return outFile
    }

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

    internal fun computePageSizePt(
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
                        (if (invoice.showBankBox) 56 else 0)
                    THERMAL_80_WIDTH_PT to estimatedH.coerceAtLeast(320)
                }
            }
        }
    }

    private fun drawTransformedSignature(
        canvas: Canvas,
        bitmap: Bitmap,
        anchor: SignatureAnchorPt,
        transform: SignatureTransform
    ) {
        val t = transform.clamped()
        val rect = anchor.resolveRectPt(t)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val fitScale = minOf(rect.width() / bw, rect.height() / bh)
        val dw = bw * fitScale
        val dh = bh * fitScale
        val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        canvas.save()
        if (t.rotationDeg != 0f) {
            canvas.rotate(t.rotationDeg, cx, cy)
        }
        canvas.drawBitmap(
            bitmap,
            null,
            RectF(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f),
            drawPaint
        )
        canvas.restore()
    }

    private fun computeNotaCopyMetrics(
        bounds: RectF,
        pageW: Float,
        pageH: Float,
        invoice: InvoiceRecord,
        isBlankTemplate: Boolean
    ): NotaCopyMetrics {
        val left = bounds.left
        val top = bounds.top
        val width = bounds.width()
        val right = bounds.right
        val pad = 10f
        val innerL = left + pad
        val innerR = right - pad
        val innerW = innerR - innerL

        val rightColX = left + width * 0.47f
        val fieldX = rightColX + 66f
        val orderRowY = top + 86f
        val invLineStart = innerL + 102f

        val items = if (isBlankTemplate) emptyList() else invoice.parseItems()
        val rowCount = max(6, items.size)
        val tableTop = orderRowY + 14f
        val headerH = 22f
        val availForFooter = if (invoice.showBankBox) 152f else 92f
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

        var footY = tableBottom + 10f
        if (!isBlankTemplate && invoice.discountAmount > 0L) {
            footY += 16f
        }
        val totalBoxH = 26f
        val signX = innerL + 4f
        val signLineW = 114f
        val signBaseY = footY + 56f

        // Tanda Terima signature anchor sits right above the name line (bottom LEFT)
        val sigAnchor = SignatureAnchorPt(
            baseCx = signX + signLineW / 2f,
            baseCy = footY + 36f,
            baseW = 104f,
            baseH = 38f,
            copyW = bounds.width(),
            copyH = bounds.height(),
            pageW = pageW,
            pageH = pageH
        )

        val bankBoxRect = if (invoice.showBankBox) {
            val boxW = (innerW * 0.72f).coerceAtMost(240f)
            val boxH = 56f
            val boxL = left + (width - boxW) / 2f
            val boxT = (footY + 78f).coerceAtMost(bounds.bottom - boxH - 8f)
            RectF(boxL, boxT, boxL + boxW, boxT + boxH)
        } else null

        return NotaCopyMetrics(
            bounds = bounds,
            innerL = innerL,
            innerR = innerR,
            innerW = innerW,
            rightColX = rightColX,
            fieldX = fieldX,
            orderRowY = orderRowY,
            invLineStart = invLineStart,
            tableTop = tableTop,
            headerH = headerH,
            rowCount = rowCount,
            rowH = rowH,
            tableBottom = tableBottom,
            x0 = x0,
            x1 = x1,
            x2 = x2,
            x3 = x3,
            x4 = x4,
            x5 = x5,
            footY = footY,
            totalBoxH = totalBoxH,
            signX = signX,
            signLineW = signLineW,
            signBaseY = signBaseY,
            sigAnchor = sigAnchor,
            bankBoxRect = bankBoxRect
        )
    }

    private fun computeBonBiasaMetrics(
        pageW: Float,
        pageH: Float,
        invoice: InvoiceRecord,
        isA4: Boolean
    ): BonBiasaMetrics {
        val margin = if (isA4) 36f else 24f
        val innerW = pageW - margin * 2
        val bannerH = if (isA4) 84f else 68f
        var y = bannerH + 20f
        val infoRow1Y = y
        y += 16f
        val infoRow2Y = y
        val addrY = if (invoice.customerAddress.isNotBlank()) {
            y += 14f
            y
        } else y
        y += 16f
        val tableTop = y
        val headH = 24f
        val colNameR = margin + innerW * 0.50f
        val colQtyR = margin + innerW * 0.62f
        val colPriceR = margin + innerW * 0.80f
        val colSubR = pageW - margin
        val items = invoice.parseItems()
        val rowH = if (isA4) 24f else 21f
        y += headH + items.size * rowH
        y += 14f // Subtotal row
        val discountY = if (invoice.discountAmount > 0L) {
            y += 16f
            y
        } else null
        y += 22f // TOTAL row
        val bankBoxRect = if (invoice.showBankBox) {
            y += 20f
            val r = RectF(margin, y, margin + innerW, y + 48f)
            y += 48f
            r
        } else null

        val sigW = if (isA4) 156f else 134f
        val sigLineR = pageW - margin
        val sigLineL = sigLineR - sigW
        val sigTitleY = (y + 26f).coerceAtMost(pageH - 94f)
        val sigLineY = sigTitleY + 42f

        val sigAnchor = SignatureAnchorPt(
            baseCx = (sigLineL + sigLineR) / 2f,
            baseCy = sigTitleY + 21f,
            baseW = sigW - 14f,
            baseH = 38f,
            copyW = pageW,
            copyH = pageH,
            pageW = pageW,
            pageH = pageH
        )

        return BonBiasaMetrics(
            margin = margin,
            innerW = innerW,
            bannerH = bannerH,
            infoRow1Y = infoRow1Y,
            infoRow2Y = infoRow2Y,
            addrY = addrY,
            tableTop = tableTop,
            headH = headH,
            colNameR = colNameR,
            colQtyR = colQtyR,
            colPriceR = colPriceR,
            colSubR = colSubR,
            rowH = rowH,
            items = items,
            discountY = discountY,
            bankBoxRect = bankBoxRect,
            sigTitleY = sigTitleY,
            sigLineL = sigLineL,
            sigLineR = sigLineR,
            sigLineY = sigLineY,
            sigAnchor = sigAnchor
        )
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
        isBlankTemplate: Boolean,
        includeSignature: Boolean
    ) {
        val resolvedSig = invoice.resolveSignature(bank)
        val sigBitmap = if (includeSignature && resolvedSig.hasSignature) {
            SignatureImageProcessor.decodeSignatureBitmap(resolvedSig.base64)
        } else null

        try {
            when (model) {
                InvoiceModelType.NOTA_WARUNG_NYANYAK -> {
                    if (notaLayout == NotaPageLayout.A4_TWO_UP) {
                        val halfW = pageW / 2f
                        // Left copy
                        drawNotaWarungNyanyakCopy(
                            context = context,
                            canvas = canvas,
                            bounds = RectF(16f, 16f, halfW - 14f, pageH - 16f),
                            pageW = pageW,
                            pageH = pageH,
                            invoice = invoice,
                            bank = bank,
                            sigBitmap = sigBitmap,
                            sigLabel = resolvedSig.label,
                            sigTransform = resolvedSig.transform,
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
                            pageW = pageW,
                            pageH = pageH,
                            invoice = invoice,
                            bank = bank,
                            sigBitmap = sigBitmap,
                            sigLabel = resolvedSig.label,
                            sigTransform = resolvedSig.transform,
                            isBlankTemplate = isBlankTemplate
                        )
                    } else {
                        drawNotaWarungNyanyakCopy(
                            context = context,
                            canvas = canvas,
                            bounds = RectF(18f, 18f, pageW - 18f, pageH - 18f),
                            pageW = pageW,
                            pageH = pageH,
                            invoice = invoice,
                            bank = bank,
                            sigBitmap = sigBitmap,
                            sigLabel = resolvedSig.label,
                            sigTransform = resolvedSig.transform,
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
                            sigBitmap = sigBitmap,
                            sigLabel = resolvedSig.label,
                            sigTransform = resolvedSig.transform,
                            isA4 = biasaSize == BonBiasaSize.A4
                        )
                    }
                }
            }
        } finally {
            if (sigBitmap != null && !sigBitmap.isRecycled) sigBitmap.recycle()
        }
    }

    /**
     * Model A — STRICTLY BLACK & WHITE (ink-saving) Warung Nyanyak Nota template.
     * Signature is positioned in the "Tanda Terima" area (bottom left) with the name line below it.
     * No Notes section is rendered.
     */
    private fun drawNotaWarungNyanyakCopy(
        context: Context,
        canvas: Canvas,
        bounds: RectF,
        pageW: Float,
        pageH: Float,
        invoice: InvoiceRecord,
        bank: InvoiceBankSettings,
        sigBitmap: Bitmap?,
        sigLabel: String,
        sigTransform: SignatureTransform,
        isBlankTemplate: Boolean
    ) {
        val m = computeNotaCopyMetrics(bounds, pageW, pageH, invoice, isBlankTemplate)
        val top = bounds.top
        val innerL = m.innerL
        val innerR = m.innerR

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
        val dateText = if (isBlankTemplate || invoice.dateKey.isBlank()) "" else formatDateIndonesian(invoice.dateKey)
        val custText = if (isBlankTemplate) "" else invoice.customerName
        val addrText = if (isBlankTemplate) "" else invoice.customerAddress

        canvas.drawText("Hari/Tanggal :", m.rightColX, top + 24f, labelPaint)
        canvas.drawLine(m.fieldX, top + 26f, innerR, top + 26f, thinLine)
        if (dateText.isNotBlank()) {
            canvas.drawText(ellipsize(dateText, valuePaint, innerR - m.fieldX - 2f), m.fieldX + 2f, top + 23f, valuePaint)
        }

        canvas.drawText("Kepada :", m.rightColX, top + 44f, labelPaint)
        canvas.drawLine(m.fieldX, top + 46f, innerR, top + 46f, thinLine)
        if (custText.isNotBlank()) {
            canvas.drawText(ellipsize(custText, valueBold, innerR - m.fieldX - 2f), m.fieldX + 2f, top + 43f, valueBold)
        }
        canvas.drawLine(m.fieldX, top + 64f, innerR, top + 64f, thinLine)
        if (addrText.isNotBlank()) {
            canvas.drawText(ellipsize(addrText, valuePaint, innerR - m.fieldX - 2f), m.fieldX + 2f, top + 61f, valuePaint)
        }

        // Faktur/Nomor Order.
        canvas.drawText("Faktur/Nomor Order.", innerL, m.orderRowY, labelBold)
        canvas.drawLine(m.invLineStart, m.orderRowY + 2f, innerR, m.orderRowY + 2f, thinLine)
        if (!isBlankTemplate && invoice.invoiceNumber.isNotBlank()) {
            canvas.drawText(
                ellipsize(invoice.invoiceNumber, valueBold, innerR - m.invLineStart - 4f),
                m.invLineStart + 4f,
                m.orderRowY - 1f,
                valueBold
            )
        }

        // Table: No | Nama | Jumlah | @ | Harga (min 6 rows)
        val items = if (isBlankTemplate) emptyList() else invoice.parseItems()
        val colNameW = m.x2 - m.x1
        canvas.drawRect(m.x0, m.tableTop, m.x5, m.tableBottom, blackLine)
        canvas.drawLine(m.x0, m.tableTop + m.headerH, m.x5, m.tableTop + m.headerH, blackLine)
        listOf(m.x1, m.x2, m.x3, m.x4).forEach { cx ->
            canvas.drawLine(cx, m.tableTop, cx, m.tableBottom, thinLine)
        }
        for (r in 1 until m.rowCount) {
            val ry = m.tableTop + m.headerH + r * m.rowH
            canvas.drawLine(m.x0, ry, m.x5, ry, thinLine)
        }

        val centerBold = Paint(labelBold).apply { textAlign = Paint.Align.CENTER }
        val centerVal = Paint(valuePaint).apply { textAlign = Paint.Align.CENTER }
        val rightVal = Paint(valuePaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(valueBold).apply { textAlign = Paint.Align.RIGHT }

        val headerTextY = m.tableTop + m.headerH / 2f + 3.5f
        canvas.drawText("No", (m.x0 + m.x1) / 2f, headerTextY, centerBold)
        canvas.drawText("Nama", (m.x1 + m.x2) / 2f, headerTextY, centerBold)
        canvas.drawText("Jumlah", (m.x2 + m.x3) / 2f, headerTextY, centerBold)
        canvas.drawText("@", (m.x3 + m.x4) / 2f, headerTextY, centerBold)
        canvas.drawText("Harga", (m.x4 + m.x5) / 2f, headerTextY, centerBold)

        for (r in 0 until m.rowCount) {
            val ry = m.tableTop + m.headerH + r * m.rowH
            val textY = ry + m.rowH / 2f + 3.5f
            val item: InvoiceItem? = items.getOrNull(r)
            if (item != null && item.name.isNotBlank()) {
                canvas.drawText("${r + 1}", (m.x0 + m.x1) / 2f, textY, centerVal)
                canvas.drawText(ellipsize(item.name, valuePaint, colNameW - 8f), m.x1 + 4f, textY, valuePaint)
                canvas.drawText(item.safeQty.toString(), (m.x2 + m.x3) / 2f, textY, centerVal)
                canvas.drawText(formatRupiah(item.safeUnitPrice, withPrefix = false), m.x4 - 4f, textY, rightVal)
                canvas.drawText(formatRupiah(item.lineTotal, withPrefix = false), m.x5 - 4f, textY, rightVal)
            }
        }

        // Discount (optional) above Total Rp.
        if (!isBlankTemplate && invoice.discountAmount > 0L) {
            val discY = m.tableBottom + 19f
            canvas.drawText("Diskon", m.x3 + 4f, discY, labelPaint)
            canvas.drawText("-${formatRupiah(invoice.discountAmount, withPrefix = false)}", m.x5 - 4f, discY, rightVal)
        }

        // Total Rp. box (bottom right)
        canvas.drawText("Total Rp.", m.x3 - 50f, m.footY + 17f, labelBold)
        canvas.drawRect(m.x3, m.footY, m.x5, m.footY + m.totalBoxH, blackLine)
        if (!isBlankTemplate) {
            canvas.drawText(
                formatRupiah(invoice.totalAmount, withPrefix = false),
                m.x5 - 6f,
                m.footY + 17.5f,
                Paint(rightBold).apply { textSize = 11f }
            )
        }

        // Tanda Terima area (bottom LEFT) with name line below it
        canvas.drawText("Tanda Terima,", m.signX, m.footY + 13f, labelPaint)
        canvas.drawLine(m.signX, m.signBaseY, m.signX + m.signLineW, m.signBaseY, thinLine)
        val nameToShow = if (sigBitmap != null || invoice.resolveSignature(bank).hasSignature) sigLabel else ""
        if (nameToShow.isNotBlank()) {
            val namePaint = Paint(labelBold).apply {
                textSize = 7.6f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                ellipsize(nameToShow, namePaint, m.signLineW - 4f),
                m.signX + m.signLineW / 2f,
                m.signBaseY + 10f,
                namePaint
            )
        }
        if (sigBitmap != null) {
            drawTransformedSignature(canvas, sigBitmap, m.sigAnchor, sigTransform)
        }

        // Bank box centered at bottom (strictly B&W)
        m.bankBoxRect?.let { br ->
            canvas.drawRoundRect(br, 4f, 4f, blackLine)
            val centerBank = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textAlign = Paint.Align.CENTER
            }
            val bankCx = br.centerX()
            canvas.drawText(
                bank.bankName.ifBlank { InvoiceBankSettings.DEFAULT_BANK_NAME },
                bankCx,
                br.top + 15f,
                Paint(centerBank).apply {
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            )
            canvas.drawLine(br.left + 12f, br.top + 20f, br.right - 12f, br.top + 20f, thinLine)
            canvas.drawText(
                "No. Rekening: ${bank.accountNumber.ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_NUMBER }}",
                bankCx,
                br.top + 34f,
                Paint(centerBank).apply {
                    textSize = 10f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            )
            canvas.drawText(
                "a/n ${bank.accountOwner.ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_OWNER }}",
                bankCx,
                br.top + 47f,
                Paint(centerBank).apply {
                    textSize = 8.5f
                }
            )
        }
    }

    /**
     * Model B — Bon Biasa (A5 / A4).
     * Signature is positioned at bottom RIGHT. No Notes section is rendered.
     */
    private fun drawBonBiasaSheet(
        context: Context,
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        invoice: InvoiceRecord,
        bank: InvoiceBankSettings,
        cabang: Cabang?,
        sigBitmap: Bitmap?,
        sigLabel: String,
        sigTransform: SignatureTransform,
        isA4: Boolean
    ) {
        val m = computeBonBiasaMetrics(pageW, pageH, invoice, isA4)
        val margin = m.margin
        val innerW = m.innerW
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

        canvas.drawRect(0f, 0f, pageW, m.bannerH, headerBg)
        canvas.drawLine(0f, m.bannerH, pageW, m.bannerH, accentPaint)

        val logo = PrintHelper.loadLogoBitmap(context)
        var textX = margin
        if (logo != null) {
            val ls = if (isA4) 50f else 40f
            val lt = (m.bannerH - ls) / 2f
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
        val pillRect = RectF(pageW - margin - pillW, (m.bannerH - pillH) / 2f, pageW - margin, (m.bannerH + pillH) / 2f)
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

        val rightAlign = Paint(mutedP).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("No. Bon: ${invoice.invoiceNumber}", margin, m.infoRow1Y, boldP)
        canvas.drawText("Tanggal: ${formatDateIndonesian(invoice.dateKey)}", pageW - margin, m.infoRow1Y, rightAlign)
        canvas.drawText("Pelanggan: ${invoice.customerName}", margin, m.infoRow2Y, boldP)
        if (invoice.isSettled && invoice.paymentMethod.isNotBlank()) {
            canvas.drawText("Metode: ${invoice.paymentMethod}", pageW - margin, m.infoRow2Y, rightAlign)
        } else if (invoice.dueDateKey.isNotBlank()) {
            canvas.drawText("Jatuh Tempo: ${formatDateIndonesian(invoice.dueDateKey)}", pageW - margin, m.infoRow2Y, rightAlign)
        }
        if (invoice.customerAddress.isNotBlank()) {
            canvas.drawText(ellipsize(invoice.customerAddress, mutedP, innerW), margin, m.addrY, mutedP)
        }

        // Items Table Header
        var y = m.tableTop
        canvas.drawRect(margin, y, pageW - margin, y + m.headH, Paint().apply { color = Color.parseColor("#FAF3EC") })
        canvas.drawLine(margin, y, pageW - margin, y, borderPaint)
        canvas.drawLine(margin, y + m.headH, pageW - margin, y + m.headH, borderPaint)

        val hy = y + 16f
        canvas.drawText("Item", margin + 6f, hy, boldP)
        canvas.drawText("Qty", m.colQtyR - 6f, hy, Paint(boldP).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Harga", m.colPriceR - 6f, hy, Paint(boldP).apply { textAlign = Paint.Align.RIGHT })
        canvas.drawText("Subtotal", m.colSubR - 6f, hy, Paint(boldP).apply { textAlign = Paint.Align.RIGHT })
        y += m.headH

        m.items.forEachIndexed { idx, item ->
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, pageW - margin, y + m.rowH, Paint().apply { color = Color.parseColor("#FCF9F6") })
            }
            val ry = y + m.rowH / 2f + 3.5f
            canvas.drawText(ellipsize(item.name, textP, m.colNameR - margin - 10f), margin + 6f, ry, textP)
            canvas.drawText("${item.safeQty}", m.colQtyR - 6f, ry, Paint(textP).apply { textAlign = Paint.Align.RIGHT })
            canvas.drawText(formatRupiah(item.safeUnitPrice, withPrefix = false), m.colPriceR - 6f, ry, Paint(textP).apply { textAlign = Paint.Align.RIGHT })
            canvas.drawText(formatRupiah(item.lineTotal, withPrefix = false), m.colSubR - 6f, ry, Paint(boldP).apply { textAlign = Paint.Align.RIGHT })
            canvas.drawLine(margin, y + m.rowH, pageW - margin, y + m.rowH, borderPaint)
            y += m.rowH
        }

        y += 14f
        val sumLabelX = margin + innerW * 0.56f
        canvas.drawText("Subtotal", sumLabelX, y, mutedP)
        canvas.drawText(formatRupiah(invoice.subtotal), m.colSubR - 6f, y, Paint(textP).apply { textAlign = Paint.Align.RIGHT })
        m.discountY?.let { dy ->
            y = dy
            canvas.drawText("Diskon", sumLabelX, dy, mutedP)
            canvas.drawText("-${formatRupiah(invoice.discountAmount)}", m.colSubR - 6f, dy, Paint(textP).apply { textAlign = Paint.Align.RIGHT })
        }
        y += 22f
        val totalBg = RectF(sumLabelX - 8f, y - 16f, m.colSubR, y + 8f)
        canvas.drawRoundRect(totalBg, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FAF3EC") })
        canvas.drawText("TOTAL", sumLabelX, y, boldP)
        canvas.drawText(
            formatRupiah(invoice.totalAmount),
            m.colSubR - 6f,
            y,
            Paint(boldP).apply {
                color = maroon
                textSize = if (isA4) 13f else 11.5f
                textAlign = Paint.Align.RIGHT
            }
        )

        m.bankBoxRect?.let { boxRect ->
            canvas.drawRoundRect(boxRect, 8f, 8f, borderPaint)
            canvas.drawText(bank.bankName, boxRect.left + 12f, boxRect.top + 17f, boldP)
            canvas.drawText("No. Rek: ${bank.accountNumber}  •  a/n ${bank.accountOwner}", boxRect.left + 12f, boxRect.top + 34f, textP)
        }

        // Signature area at bottom RIGHT
        val sigCx = (m.sigLineL + m.sigLineR) / 2f
        val sigTitlePaint = Paint(mutedP).apply {
            textAlign = Paint.Align.CENTER
            textSize = if (isA4) 9.5f else 8.5f
        }
        canvas.drawText("Hormat Kami,", sigCx, m.sigTitleY, sigTitlePaint)
        val sigLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#756864")
            strokeWidth = 0.8f
        }
        canvas.drawLine(m.sigLineL + 8f, m.sigLineY, m.sigLineR - 8f, m.sigLineY, sigLinePaint)
        val showLabel = if (sigBitmap != null || invoice.resolveSignature(bank).hasSignature) sigLabel else ""
        if (showLabel.isNotBlank()) {
            val ownerPaint = Paint(boldP).apply {
                textAlign = Paint.Align.CENTER
                textSize = if (isA4) 9.2f else 8.2f
            }
            canvas.drawText(
                ellipsize(showLabel, ownerPaint, (m.sigLineR - m.sigLineL) - 10f),
                sigCx,
                m.sigLineY + 11f,
                ownerPaint
            )
        }
        if (sigBitmap != null) {
            drawTransformedSignature(canvas, sigBitmap, m.sigAnchor, sigTransform)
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
     * Model B — Bon Biasa Thermal 80 mm preview/PDF layout (NO notes rendered).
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

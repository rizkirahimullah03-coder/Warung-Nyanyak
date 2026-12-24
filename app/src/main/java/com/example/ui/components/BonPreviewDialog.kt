package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BonBiasaSize
import com.example.model.Cabang
import com.example.model.InvoiceBankSettings
import com.example.model.InvoiceModelType
import com.example.model.InvoiceRecord
import com.example.model.NotaPageLayout
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.BluetoothPrinterHelper
import com.example.util.InvoiceRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BonPreviewDialog(
    invoice: InvoiceRecord,
    bankSettings: InvoiceBankSettings,
    cabang: Cabang?,
    initialBlankTemplate: Boolean = false,
    onFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedModel by remember { mutableStateOf(InvoiceModelType.NOTA_WARUNG_NYANYAK) }
    var notaLayout by remember { mutableStateOf(NotaPageLayout.A4_TWO_UP) }
    var biasaSize by remember { mutableStateOf(BonBiasaSize.A5) }
    var blankMode by remember { mutableStateOf(initialBlankTemplate) }

    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var previewAspect by remember { mutableStateOf(1.41f) }
    var isRendering by remember { mutableStateOf(false) }
    var isBusyAction by remember { mutableStateOf(false) }

    LaunchedEffect(invoice, bankSettings, selectedModel, notaLayout, biasaSize, blankMode) {
        isRendering = true
        val effectiveBlank = blankMode && selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK
        val bmp = withContext(Dispatchers.Default) {
            InvoiceRenderer.renderBitmap(
                context = context,
                invoice = invoice,
                bank = bankSettings,
                model = selectedModel,
                notaLayout = notaLayout,
                biasaSize = biasaSize,
                cabang = cabang,
                isBlankTemplate = effectiveBlank,
                scale = 1.6f
            )
        }
        previewAspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.32f, 1.8f)
        previewBitmap = bmp.asImageBitmap()
        isRendering = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (blankMode && selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK) {
                                "Pratinjau Bon Kosong"
                            } else {
                                "Pratinjau Bon ${invoice.invoiceNumber}"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = invoice.fileBaseName(blankMode && selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup pratinjau")
                    }
                }

                // Pilih Model Bon
                Text("Pilih Model Bon", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InvoiceModelType.entries.forEach { m ->
                        FilterChip(
                            selected = selectedModel == m,
                            onClick = {
                                selectedModel = m
                                if (m != InvoiceModelType.NOTA_WARUNG_NYANYAK) blankMode = false
                            },
                            label = { Text(m.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = PutihBersih
                            ),
                            modifier = Modifier.testTag("bon_model_${m.name.lowercase()}")
                        )
                    }
                }

                // Pilih Ukuran / Tata Letak
                if (selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NotaPageLayout.entries.forEach { layout ->
                            FilterChip(
                                selected = notaLayout == layout,
                                onClick = { notaLayout = layout },
                                label = { Text(layout.label) },
                                modifier = Modifier.testTag("bon_layout_${layout.name.lowercase()}")
                            )
                        }
                        FilterChip(
                            selected = blankMode,
                            onClick = { blankMode = !blankMode },
                            label = { Text("Bon Kosong") },
                            modifier = Modifier.testTag("bon_blank_toggle")
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BonBiasaSize.entries.forEach { sz ->
                            FilterChip(
                                selected = biasaSize == sz,
                                onClick = { biasaSize = sz },
                                label = { Text(sz.label) },
                                modifier = Modifier.testTag("bon_size_${sz.name.lowercase()}")
                            )
                        }
                    }
                }

                // Area Pratinjau Tajam
                Surface(
                    color = Color(0xFFEAE4DE),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isRendering || previewBitmap == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        } else {
                            Surface(
                                color = Color.White,
                                shadowElevation = 3.dp,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth(if (previewAspect < 0.7f) 0.72f else 1f)
                                    .aspectRatio(previewAspect)
                            ) {
                                Image(
                                    bitmap = previewBitmap!!,
                                    contentDescription = "Pratinjau dokumen Bon",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }

                val isBlankNow = blankMode && selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK

                // Tombol Unduh PDF & PNG
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !isBusyAction,
                        onClick = {
                            scope.launch {
                                isBusyAction = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val pdf = InvoiceRenderer.generatePdf(
                                            context, invoice, bankSettings, selectedModel, notaLayout, biasaSize, cabang, isBlankNow
                                        )
                                        InvoiceRenderer.saveToDownloads(context, pdf, "application/pdf")
                                    }
                                }
                                isBusyAction = false
                                res.onSuccess { saved ->
                                    onFeedback(
                                        if (saved.savedToDownloads) "PDF tersimpan di ${saved.displayLocation}"
                                        else "PDF siap: ${saved.displayLocation}"
                                    )
                                }.onFailure { onFeedback("Gagal membuat PDF: ${it.message}") }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_download_pdf_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unduh PDF")
                    }
                    OutlinedButton(
                        enabled = !isBusyAction,
                        onClick = {
                            scope.launch {
                                isBusyAction = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val png = InvoiceRenderer.generatePng(
                                            context, invoice, bankSettings, selectedModel, notaLayout, biasaSize, cabang, isBlankNow
                                        )
                                        InvoiceRenderer.saveToDownloads(context, png, "image/png")
                                    }
                                }
                                isBusyAction = false
                                res.onSuccess { saved ->
                                    onFeedback(
                                        if (saved.savedToDownloads) "PNG tersimpan di ${saved.displayLocation}"
                                        else "PNG siap: ${saved.displayLocation}"
                                    )
                                }.onFailure { onFeedback("Gagal membuat PNG: ${it.message}") }
                            }
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_download_png_button")
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unduh PNG")
                    }
                }

                // Tombol Bagikan & Cetak
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = !isBusyAction,
                        onClick = {
                            scope.launch {
                                isBusyAction = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        InvoiceRenderer.generatePng(
                                            context, invoice, bankSettings, selectedModel, notaLayout, biasaSize, cabang, isBlankNow
                                        )
                                    }
                                }
                                isBusyAction = false
                                res.onSuccess { file ->
                                    try {
                                        InvoiceRenderer.shareFile(context, file, "image/png", invoice.fileBaseName(isBlankNow))
                                    } catch (e: Exception) {
                                        onFeedback("Gagal membuka menu bagikan: ${e.message}")
                                    }
                                }.onFailure { onFeedback("Gagal menyiapkan file: ${it.message}") }
                            }
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_share_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan")
                    }
                    OutlinedButton(
                        enabled = !isBusyAction,
                        onClick = {
                            scope.launch {
                                isBusyAction = true
                                if (selectedModel == InvoiceModelType.BON_BIASA && biasaSize == BonBiasaSize.THERMAL_80MM && !isBlankNow) {
                                    val btRes = withContext(Dispatchers.IO) {
                                        BluetoothPrinterHelper.printBonDirect(context, invoice, bankSettings, cabang)
                                    }
                                    isBusyAction = false
                                    if (btRes.isSuccess) {
                                        onFeedback("Bon dikirim ke printer Bluetooth 80 mm.")
                                        return@launch
                                    }
                                    onFeedback("Printer Bluetooth belum siap, membuka cetak PDF...")
                                }
                                val pdfRes = withContext(Dispatchers.IO) {
                                    runCatching {
                                        InvoiceRenderer.generatePdf(
                                            context, invoice, bankSettings, selectedModel, notaLayout, biasaSize, cabang, isBlankNow
                                        )
                                    }
                                }
                                isBusyAction = false
                                pdfRes.onSuccess { pdf ->
                                    InvoiceRenderer.printInvoicePdf(
                                        context, pdf, invoice.fileBaseName(isBlankNow), selectedModel, notaLayout, biasaSize
                                    )
                                }.onFailure { onFeedback("Gagal mencetak: ${it.message}") }
                            }
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_print_button")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cetak")
                    }
                }

                if (selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK && !isBlankNow) {
                    OutlinedButton(
                        enabled = !isBusyAction,
                        onClick = {
                            scope.launch {
                                isBusyAction = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val pdf = InvoiceRenderer.generatePdf(
                                            context, invoice, bankSettings, InvoiceModelType.NOTA_WARUNG_NYANYAK, notaLayout, biasaSize, cabang, isBlankTemplate = true
                                        )
                                        InvoiceRenderer.saveToDownloads(context, pdf, "application/pdf")
                                    }
                                }
                                isBusyAction = false
                                res.onSuccess { saved ->
                                    onFeedback("Template Bon Kosong tersimpan (${saved.displayLocation})")
                                }.onFailure { onFeedback("Gagal mengunduh Bon Kosong: ${it.message}") }
                            }
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("bon_download_blank_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unduh Bon Kosong (PDF)")
                    }
                }
            }
        }
    }
}

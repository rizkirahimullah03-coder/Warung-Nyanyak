package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CashClosingRecord
import com.example.model.DebtRecord
import com.example.model.SalesOrder
import com.example.model.WarungTransaction
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.PrintHelper
import com.example.util.PrintPaperFormat
import com.example.util.ReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface PrintTarget {
    data class Transaction(val tx: WarungTransaction) : PrintTarget
    data class PosReceipt(val order: SalesOrder) : PrintTarget
    data class CashClosing(val record: CashClosingRecord) : PrintTarget
    data class Debt(val debt: DebtRecord) : PrintTarget
    data class Report(
        val periodTitle: String,
        val periodSubtitle: String,
        val transactions: List<WarungTransaction>
    ) : PrintTarget
}

@Composable
fun PrintFormatDialog(
    target: PrintTarget,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedFormat by remember { mutableStateOf(PrintPaperFormat.THERMAL_58MM) }
    var isBusy by remember { mutableStateOf(false) }

    val titleLabel = when (target) {
        is PrintTarget.Transaction -> "Cetak Struk Transaksi"
        is PrintTarget.PosReceipt -> "Cetak Struk Kasir ${target.order.receiptNumber}"
        is PrintTarget.CashClosing -> "Cetak Laporan Tutup Kas"
        is PrintTarget.Debt -> "Cetak Nota Kasbon / Utang"
        is PrintTarget.Report -> "Cetak Laporan Keuangan"
    }

    fun generateAndRun(onReady: (java.io.File) -> Unit) {
        if (isBusy) return
        isBusy = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    when (target) {
                        is PrintTarget.Transaction ->
                            PrintHelper.generateTransactionPdf(context, target.tx, selectedFormat)
                        is PrintTarget.PosReceipt ->
                            PrintHelper.generatePosOrderPdf(context, target.order, selectedFormat)
                        is PrintTarget.CashClosing ->
                            PrintHelper.generateCashClosingPdf(context, target.record, selectedFormat)
                        is PrintTarget.Debt ->
                            PrintHelper.generateDebtPdf(context, target.debt, selectedFormat)
                        is PrintTarget.Report ->
                            PrintHelper.generateReportPrintPdf(
                                context,
                                target.periodTitle,
                                target.periodSubtitle,
                                target.transactions,
                                selectedFormat
                            )
                    }
                }
                onReady(file)
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal menyiapkan cetakan: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                isBusy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Print,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = titleLabel,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pilih ukuran kertas cetak:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PrintPaperFormat.entries.forEach { format ->
                    val selected = selectedFormat == format
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedFormat = format }
                            .testTag("print_format_${format.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { selectedFormat = format },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (format == PrintPaperFormat.A4) {
                                    Icons.Outlined.Description
                                } else {
                                    Icons.Outlined.Receipt
                                },
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = format.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        generateAndRun { file ->
                            val intent = ReportExporter.buildShareIntent(
                                context = context,
                                file = file,
                                mimeType = ReportExporter.MIME_PDF,
                                subject = titleLabel
                            )
                            context.startActivity(intent)
                            onDismiss()
                        }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder(enabled = !isBusy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Buka / Kirim ke App Printer Bluetooth")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    generateAndRun { file ->
                        PrintHelper.printPdfFile(context, file, titleLabel, selectedFormat)
                        onDismiss()
                    }
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("confirm_print_button")
            ) {
                Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isBusy) "Menyiapkan..." else "Cetak")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

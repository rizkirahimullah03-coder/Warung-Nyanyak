package com.example.ui.components

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import com.example.model.Cabang
import com.example.model.CashClosingRecord
import com.example.model.DebtRecord
import com.example.model.SalesOrder
import com.example.model.WarungTransaction
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.BluetoothPrinterHelper
import com.example.util.PairedPrinter
import com.example.util.PrintHelper
import com.example.util.PrintPaperFormat
import com.example.util.PrinterSettingsManager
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
    cabang: Cabang? = null,
    branchLabel: String = "",
    onOpenPrinterSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalWarungColors.current
    val scope = rememberCoroutineScope()
    val printerSettings = remember { PrinterSettingsManager.load(context) }
    var selectedFormat by remember {
        mutableStateOf(
            if (printerSettings.is80mm) PrintPaperFormat.THERMAL_80MM else PrintPaperFormat.THERMAL_58MM
        )
    }
    var isBusy by remember { mutableStateOf(false) }
    var btBusy by remember { mutableStateOf(false) }
    var savedPrinter by remember { mutableStateOf(BluetoothPrinterHelper.getSavedPrinter(context)) }
    var btStatusMessage by remember { mutableStateOf<String?>(null) }
    var showDevicePicker by remember { mutableStateOf(false) }
    var pairedPrinters by remember { mutableStateOf<List<PairedPrinter>>(emptyList()) }
    var pendingPickerAfterPerm by remember { mutableStateOf(false) }

    val titleLabel = when (target) {
        is PrintTarget.Transaction -> "Cetak Struk Transaksi"
        is PrintTarget.PosReceipt -> "Cetak Struk Kasir ${target.order.receiptNumber}"
        is PrintTarget.CashClosing -> "Cetak Laporan Tutup Kas"
        is PrintTarget.Debt -> "Cetak Nota Kasbon / Utang"
        is PrintTarget.Report -> "Cetak Laporan Keuangan"
    }

    fun openPairedPrinterPicker() {
        if (!BluetoothPrinterHelper.isBluetoothSupported(context)) {
            btStatusMessage = "Perangkat ini tidak mendukung Bluetooth."
            return
        }
        if (!BluetoothPrinterHelper.isBluetoothEnabled(context)) {
            btStatusMessage = "Bluetooth HP sedang mati. Aktifkan dulu lalu coba lagi."
            try {
                context.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } catch (_: Throwable) {
            }
            return
        }
        val result = BluetoothPrinterHelper.getPairedPrinters(context)
        result.onSuccess { list ->
            pairedPrinters = list
            if (list.isEmpty()) {
                btStatusMessage = "Belum ada printer terpasang. Pasangkan (pair) printer di Pengaturan Bluetooth HP dulu."
            } else {
                btStatusMessage = null
                showDevicePicker = true
            }
        }.onFailure { err ->
            btStatusMessage = err.message ?: "Gagal membaca daftar printer Bluetooth."
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it } || BluetoothPrinterHelper.hasConnectPermission(context)
        if (granted) {
            if (pendingPickerAfterPerm) {
                pendingPickerAfterPerm = false
                openPairedPrinterPicker()
            }
        } else {
            pendingPickerAfterPerm = false
            btStatusMessage = "Izin Bluetooth ditolak. Aktifkan izin Perangkat Sekitar di Pengaturan HP."
        }
    }

    fun requestPickerWithPermission() {
        val perms = BluetoothPrinterHelper.requiredPermissions()
        if (perms.isNotEmpty() && !BluetoothPrinterHelper.hasConnectPermission(context)) {
            pendingPickerAfterPerm = true
            btPermissionLauncher.launch(perms)
        } else {
            openPairedPrinterPicker()
        }
    }

    fun printDirectlyToBluetooth(printer: PairedPrinter, isTest: Boolean) {
        if (btBusy || isBusy) return
        if (!BluetoothPrinterHelper.hasConnectPermission(context)) {
            requestPickerWithPermission()
            return
        }
        btBusy = true
        btStatusMessage = "Menghubungkan ke ${printer.name}..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val payload = if (isTest) {
                    BluetoothPrinterHelper.buildTestReceiptEscPos(context, printer.name, cabang = cabang)
                } else {
                    when (target) {
                        is PrintTarget.Transaction -> BluetoothPrinterHelper.buildTransactionEscPos(context, target.tx, cabang = cabang)
                        is PrintTarget.PosReceipt -> BluetoothPrinterHelper.buildPosOrderEscPos(context, target.order, cabang = cabang)
                        is PrintTarget.CashClosing -> BluetoothPrinterHelper.buildCashClosingEscPos(context, target.record, cabang = cabang)
                        is PrintTarget.Debt -> BluetoothPrinterHelper.buildDebtEscPos(context, target.debt, cabang = cabang)
                        is PrintTarget.Report -> BluetoothPrinterHelper.buildReportEscPos(
                            context,
                            target.periodTitle,
                            target.periodSubtitle,
                            target.transactions,
                            cabang = cabang,
                            branchLabel = branchLabel
                        )
                    }
                }
                BluetoothPrinterHelper.printBytes(context, printer, payload)
            }
            btBusy = false
            result.onSuccess {
                val msg = if (isTest) "Tes cetak terkirim ke ${printer.name}." else "Struk dikirim ke ${printer.name}."
                btStatusMessage = msg
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                if (!isTest) onDismiss()
            }.onFailure { err ->
                val msg = err.message ?: "Gagal mencetak ke printer Bluetooth."
                btStatusMessage = msg
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun generateAndRun(onReady: (java.io.File) -> Unit) {
        if (isBusy || btBusy) return
        isBusy = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    when (target) {
                        is PrintTarget.Transaction ->
                            PrintHelper.generateTransactionPdf(context, target.tx, selectedFormat, cabang = cabang)
                        is PrintTarget.PosReceipt ->
                            PrintHelper.generatePosOrderPdf(context, target.order, selectedFormat, cabang = cabang)
                        is PrintTarget.CashClosing ->
                            PrintHelper.generateCashClosingPdf(context, target.record, selectedFormat, cabang = cabang)
                        is PrintTarget.Debt ->
                            PrintHelper.generateDebtPdf(context, target.debt, selectedFormat, cabang = cabang)
                        is PrintTarget.Report ->
                            PrintHelper.generateReportPrintPdf(
                                context,
                                target.periodTitle,
                                target.periodSubtitle,
                                target.transactions,
                                selectedFormat,
                                cabang = cabang,
                                branchLabel = branchLabel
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
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Kartu Printer Bluetooth Langsung (ESC/POS 58mm)
                Surface(
                    color = if (savedPrinter != null) palette.incomeContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (savedPrinter != null) palette.income else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (savedPrinter != null) Icons.Outlined.BluetoothConnected else Icons.Outlined.Bluetooth,
                                contentDescription = null,
                                tint = if (savedPrinter != null) palette.incomeText else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Printer Bluetooth Langsung",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = savedPrinter?.let { "${it.name} (${it.address.takeLast(5)})" }
                                        ?: "Belum ada printer dipilih",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!btStatusMessage.isNullOrBlank()) {
                            Text(
                                text = btStatusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (btStatusMessage?.contains("terkirim", ignoreCase = true) == true ||
                                    btStatusMessage?.contains("dikirim", ignoreCase = true) == true
                                ) palette.incomeText else palette.expenseText,
                                modifier = Modifier.testTag("bt_printer_status_text")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { requestPickerWithPermission() },
                                enabled = !btBusy && !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(enabled = !btBusy && !isBusy),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("bt_choose_printer_button")
                            ) {
                                Text(if (savedPrinter == null) "Pilih Printer" else "Ganti Printer", maxLines = 1)
                            }
                            if (savedPrinter != null) {
                                OutlinedButton(
                                    onClick = { printDirectlyToBluetooth(savedPrinter!!, isTest = true) },
                                    enabled = !btBusy && !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = secondaryOutlinedColors(),
                                    border = secondaryOutlinedBorder(enabled = !btBusy && !isBusy),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("bt_test_print_button")
                                ) {
                                    Text("Tes", maxLines = 1)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val printer = savedPrinter
                                if (printer == null) {
                                    requestPickerWithPermission()
                                } else {
                                    printDirectlyToBluetooth(printer, isTest = false)
                                }
                            },
                            enabled = !btBusy && !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.income,
                                contentColor = PutihBersih
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("bt_print_direct_button")
                        ) {
                            if (btBusy) {
                                CircularProgressIndicator(
                                    color = PutihBersih,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Mencetak...")
                            } else {
                                Icon(Icons.Outlined.BluetoothConnected, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (savedPrinter != null) "Cetak via Bluetooth (${printerSettings.paperWidthMm} mm)" else "Sambungkan & Cetak")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val bytes = withContext(Dispatchers.IO) {
                                            when (target) {
                                                is PrintTarget.Transaction -> BluetoothPrinterHelper.buildTransactionEscPos(context, target.tx, cabang = cabang)
                                                is PrintTarget.PosReceipt -> BluetoothPrinterHelper.buildPosOrderEscPos(context, target.order, cabang = cabang)
                                                is PrintTarget.CashClosing -> BluetoothPrinterHelper.buildCashClosingEscPos(context, target.record, cabang = cabang)
                                                is PrintTarget.Debt -> BluetoothPrinterHelper.buildDebtEscPos(context, target.debt, cabang = cabang)
                                                is PrintTarget.Report -> BluetoothPrinterHelper.buildReportEscPos(
                                                    context,
                                                    target.periodTitle,
                                                    target.periodSubtitle,
                                                    target.transactions,
                                                    cabang = cabang,
                                                    branchLabel = branchLabel
                                                )
                                            }
                                        }
                                        val sent = PrinterSettingsManager.sendToRawBt(context, bytes)
                                        if (!sent) {
                                            Toast.makeText(
                                                context,
                                                "Aplikasi RawBT belum terpasang. Mengarahkan ke Play Store.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            onDismiss()
                                        }
                                    }
                                },
                                enabled = !btBusy && !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(enabled = !btBusy && !isBusy),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("bt_rawbt_fallback_button")
                            ) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("RawBT", maxLines = 1)
                            }
                            if (onOpenPrinterSettings != null) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenPrinterSettings()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = secondaryOutlinedColors(),
                                    border = secondaryOutlinedBorder(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("bt_open_settings_button")
                                ) {
                                    Text("Pengaturan", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Atau cetak lewat PDF / sistem HP:",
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
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { selectedFormat = format },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (format == PrintPaperFormat.A4) {
                                    Icons.Outlined.Description
                                } else {
                                    Icons.Outlined.Receipt
                                },
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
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
                    enabled = !isBusy && !btBusy,
                    shape = RoundedCornerShape(14.dp),
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder(enabled = !isBusy && !btBusy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kirim PDF ke Aplikasi Printer")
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
                enabled = !isBusy && !btBusy,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("confirm_print_button")
            ) {
                Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isBusy) "Menyiapkan..." else "Cetak PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (showDevicePicker) {
        AlertDialog(
            onDismissRequest = { showDevicePicker = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Pilih Printer Bluetooth", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pilih printer thermal yang sudah dipasangkan (paired) di Bluetooth HP:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    pairedPrinters.forEach { device ->
                        val isSelected = savedPrinter?.address == device.address
                        Surface(
                            color = if (isSelected) palette.incomeContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) palette.income else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    BluetoothPrinterHelper.savePrinter(context, device)
                                    savedPrinter = device
                                    btStatusMessage = "Printer terhubung: ${device.name}. Tekan 'Cetak via Bluetooth' atau 'Tes'."
                                    showDevicePicker = false
                                }
                                .testTag("bt_device_${device.address}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bluetooth,
                                    contentDescription = null,
                                    tint = if (isSelected) palette.incomeText else MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = device.address,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDevicePicker = false }) { Text("Tutup") }
            }
        )
    }
}

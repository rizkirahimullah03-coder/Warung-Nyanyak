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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.BluetoothPrinterHelper
import com.example.util.PairedPrinter
import com.example.util.PrinterConnectionState
import com.example.util.PrinterSettings
import com.example.util.PrinterSettingsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import com.example.model.Cabang

@Composable
fun PrinterSettingsDialog(
    cabang: Cabang? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalWarungColors.current
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(PrinterSettingsManager.load(context)) }
    var savedPrinter by remember { mutableStateOf(BluetoothPrinterHelper.getSavedPrinter(context)) }
    val connectionState by BluetoothPrinterHelper.connectionState.collectAsState()
    val lastStatus by BluetoothPrinterHelper.lastStatusMessage.collectAsState()

    var isBusy by remember { mutableStateOf(false) }
    var localMessage by remember { mutableStateOf<String?>(null) }
    var showDevicePicker by remember { mutableStateOf(false) }
    var pairedPrinters by remember { mutableStateOf<List<PairedPrinter>>(emptyList()) }
    var pendingPickerAfterPerm by remember { mutableStateOf(false) }

    fun updateSettings(newSettings: PrinterSettings) {
        settings = newSettings
        PrinterSettingsManager.save(context, newSettings)
    }

    fun openPairedPicker() {
        if (!BluetoothPrinterHelper.isBluetoothSupported(context)) {
            localMessage = "Perangkat tidak mendukung Bluetooth langsung. Gunakan opsi 'Cetak lewat aplikasi RawBT'."
            return
        }
        if (!BluetoothPrinterHelper.isBluetoothEnabled(context)) {
            localMessage = "Bluetooth HP sedang mati. Aktifkan Bluetooth terlebih dahulu."
            try {
                context.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } catch (_: Throwable) {
            }
            return
        }
        BluetoothPrinterHelper.getPairedPrinters(context)
            .onSuccess { list ->
                pairedPrinters = list
                if (list.isEmpty()) {
                    localMessage = "Belum ada printer terpasang. Pasangkan (pair) printer di Pengaturan Bluetooth HP dulu."
                } else {
                    localMessage = null
                    showDevicePicker = true
                }
            }
            .onFailure { err ->
                localMessage = err.message ?: "Gagal membaca daftar perangkat Bluetooth."
            }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it } || BluetoothPrinterHelper.hasConnectPermission(context)
        if (granted && pendingPickerAfterPerm) {
            pendingPickerAfterPerm = false
            openPairedPicker()
        } else {
            pendingPickerAfterPerm = false
            if (!granted) {
                localMessage = "Izin Bluetooth ditolak. Izinkan Perangkat Sekitar di Pengaturan HP."
            }
        }
    }

    fun requestConnect() {
        val perms = BluetoothPrinterHelper.requiredPermissions()
        if (perms.isNotEmpty() && !BluetoothPrinterHelper.hasConnectPermission(context)) {
            pendingPickerAfterPerm = true
            btPermissionLauncher.launch(perms)
        } else {
            openPairedPicker()
        }
    }

    fun reconnectPrinter(printer: PairedPrinter) {
        if (isBusy) return
        if (!BluetoothPrinterHelper.hasConnectPermission(context)) {
            requestConnect()
            return
        }
        isBusy = true
        localMessage = "Menghubungkan ke ${printer.name}..."
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                BluetoothPrinterHelper.verifyConnection(context, printer)
            }
            isBusy = false
            res.onSuccess {
                savedPrinter = printer
                localMessage = "Terhubung ke ${printer.name}."
            }.onFailure { err ->
                localMessage = err.message ?: "Gagal menyambungkan ke ${printer.name}."
            }
        }
    }

    fun testPrint(printer: PairedPrinter) {
        if (isBusy) return
        if (!BluetoothPrinterHelper.hasConnectPermission(context)) {
            requestConnect()
            return
        }
        isBusy = true
        localMessage = "Mengirim tes cetak ke ${printer.name}..."
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                val payload = BluetoothPrinterHelper.buildTestReceiptEscPos(context, printer.name, settings, cabang = cabang)
                BluetoothPrinterHelper.printBytes(context, printer, payload)
            }
            isBusy = false
            res.onSuccess {
                localMessage = "Tes cetak berhasil dikirim ke ${printer.name}."
                Toast.makeText(context, "Tes cetak berhasil", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                localMessage = err.message ?: "Gagal mencetak tes."
            }
        }
    }

    val isConnected = savedPrinter != null && connectionState == PrinterConnectionState.CONNECTED
    val statusText = when {
        savedPrinter == null -> "Belum Terhubung"
        connectionState == PrinterConnectionState.CONNECTING -> "Menghubungkan..."
        isConnected -> "Terhubung"
        else -> "Belum Terhubung"
    }
    val statusBg = if (isConnected) palette.incomeContainer else palette.warningContainer
    val statusFg = if (isConnected) palette.incomeText else palette.warningText
    val statusMessageToShow = localMessage ?: lastStatus

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Print,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Pengaturan Printer Bluetooth",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status koneksi
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, statusFg.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("printer_status_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isConnected -> Icons.Outlined.BluetoothConnected
                                    savedPrinter != null -> Icons.Outlined.Bluetooth
                                    else -> Icons.Outlined.BluetoothDisabled
                                },
                                contentDescription = null,
                                tint = statusFg,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Status: $statusText",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusFg,
                                modifier = Modifier.testTag("printer_status_label")
                            )
                        }
                        Text(
                            text = savedPrinter?.let { "Printer tersimpan: ${it.name} (${it.address.takeLast(5)})" }
                                ?: "Belum ada printer tersimpan di perangkat ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!statusMessageToShow.isNullOrBlank()) {
                            Text(
                                text = statusMessageToShow,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Tombol Hubungkan / Sambungkan Ulang / Putuskan / Cetak Tes
                Button(
                    onClick = { requestConnect() },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("printer_connect_bt_button")
                ) {
                    Icon(Icons.Outlined.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (savedPrinter == null) "Hubungkan Printer Bluetooth" else "Ganti Printer Bluetooth"
                    )
                }

                if (savedPrinter != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { savedPrinter?.let { reconnectPrinter(it) } },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(enabled = !isBusy),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("printer_reconnect_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Sambungkan Ulang", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                BluetoothPrinterHelper.clearSavedPrinter(context)
                                savedPrinter = null
                                localMessage = "Printer diputuskan."
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(enabled = !isBusy),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("printer_disconnect_button")
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = null, tint = palette.expenseText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Putuskan", color = palette.expenseText, maxLines = 1)
                        }
                    }

                    Button(
                        onClick = { savedPrinter?.let { testPrint(it) } },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.income,
                            contentColor = PutihBersih
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("printer_test_print_button")
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cetak Tes (${settings.paperWidthMm} mm)")
                    }
                }

                HorizontalDivider()

                // Ukuran kertas
                Text(
                    text = "Ukuran Kertas",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.paperWidthMm == 80,
                        onClick = { updateSettings(settings.copy(paperWidthMm = 80)) },
                        label = { Text("80 mm (48 kar)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = PutihBersih
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("printer_paper_80mm_chip")
                    )
                    FilterChip(
                        selected = settings.paperWidthMm == 58,
                        onClick = { updateSettings(settings.copy(paperWidthMm = 58)) },
                        label = { Text("58 mm (32 kar)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = PutihBersih
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("printer_paper_58mm_chip")
                    )
                }

                // Pilihan cetak otomatis
                PrinterSwitchRow(
                    title = "Cetak otomatis setelah bayar",
                    subtitle = "Langsung cetak struk tanpa membuka pratinjau",
                    checked = settings.autoPrintAfterPay,
                    onCheckedChange = { updateSettings(settings.copy(autoPrintAfterPay = it)) },
                    testTag = "printer_auto_print_switch"
                )
                PrinterSwitchRow(
                    title = "Potong kertas otomatis",
                    subtitle = "Kirim perintah potong (auto-cut ESC/POS)",
                    checked = settings.autoCut,
                    onCheckedChange = { updateSettings(settings.copy(autoCut = it)) },
                    testTag = "printer_auto_cut_switch"
                )
                PrinterSwitchRow(
                    title = "Cetak logo di struk",
                    subtitle = "Gunakan logo hitam putih yang tajam dan hemat kertas",
                    checked = settings.printLogo,
                    onCheckedChange = { updateSettings(settings.copy(printLogo = it)) },
                    testTag = "printer_print_logo_switch"
                )
                PrinterSwitchRow(
                    title = "Buka laci uang otomatis",
                    subtitle = "Kirim sinyal ESC/POS ke laci kasir (jika terpasang)",
                    checked = settings.openCashDrawer,
                    onCheckedChange = { updateSettings(settings.copy(openCashDrawer = it)) },
                    testTag = "printer_open_drawer_switch"
                )

                // Jumlah salinan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Jumlah salinan struk", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        Text("1–3 lembar per transaksi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { updateSettings(settings.copy(copies = (settings.safeCopies - 1).coerceAtLeast(1))) },
                            enabled = settings.safeCopies > 1,
                            modifier = Modifier.testTag("printer_copies_minus")
                        ) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Kurangi salinan")
                        }
                        Text(
                            text = "${settings.safeCopies}x",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        IconButton(
                            onClick = { updateSettings(settings.copy(copies = (settings.safeCopies + 1).coerceAtMost(3))) },
                            enabled = settings.safeCopies < 3,
                            modifier = Modifier.testTag("printer_copies_plus")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Tambah salinan")
                        }
                    }
                }

                // Alamat warung cadangan di struk
                OutlinedTextField(
                    value = settings.storeAddress,
                    onValueChange = { updateSettings(settings.copy(storeAddress = it.take(120))) },
                    label = { Text("Alamat Cadangan di Struk (Opsional)") },
                    placeholder = { Text("Dipakai jika alamat cabang kosong") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("printer_store_address_input")
                )

                // Teks tambahan bawah struk (medsos / info warung)
                OutlinedTextField(
                    value = settings.footerText,
                    onValueChange = { updateSettings(settings.copy(footerText = it.take(120))) },
                    label = { Text("Teks Tambahan Bawah Struk (Opsional)") },
                    placeholder = { Text("Contoh: IG: @warungnyanyak") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("printer_footer_text_input")
                )

                HorizontalDivider()

                // Fallback RawBT
                OutlinedButton(
                    onClick = {
                        val testBytes = BluetoothPrinterHelper.buildTestReceiptEscPos(
                            context = context,
                            printerName = savedPrinter?.name ?: "RawBT",
                            settings = settings,
                            cabang = cabang
                        )
                        val sent = PrinterSettingsManager.sendToRawBt(context, testBytes)
                        if (!sent) {
                            Toast.makeText(
                                context,
                                "Aplikasi RawBT belum terpasang. Mengarahkan ke Play Store.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("printer_rawbt_fallback_button")
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cetak lewat aplikasi RawBT")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("printer_settings_done_button")
            ) {
                Text("Selesai")
            }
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
                        text = "Daftar perangkat yang sudah dipasangkan (paired) di HP:",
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
                                    showDevicePicker = false
                                    savedPrinter = device
                                    BluetoothPrinterHelper.savePrinter(context, device)
                                    reconnectPrinter(device)
                                }
                                .testTag("settings_bt_device_${device.address}")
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

@Composable
private fun PrinterSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

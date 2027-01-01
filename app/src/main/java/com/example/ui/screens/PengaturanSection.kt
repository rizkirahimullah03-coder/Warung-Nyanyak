package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeSettings
import com.example.model.SpreadsheetWebhookHelper
import com.example.model.ThemeColorMath
import com.example.model.ThemeMode
import com.example.model.UserRole
import com.example.model.WarungThemePresets
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.CustomColorPickerDialog
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernIconBadge
import com.example.ui.components.ModernSectionHeroHeader
import com.example.ui.components.ThemeLivePreviewCard
import com.example.ui.theme.LocalWarungColors

import com.example.util.Formatters
import com.example.util.GoogleDriveBackupHelper
import com.example.util.LastBackupInfo

@Composable
fun PengaturanSection(
    userRole: UserRole,
    cabangId: String,
    currentTheme: AppThemeSettings,
    lowPowerMode: Boolean,
    lowPowerNote: String,
    isSaving: Boolean,
    onSaveTheme: (AppThemeSettings) -> Unit,
    onResetTheme: (applyToAll: Boolean) -> Unit,
    onToggleLowPowerMode: (Boolean) -> Unit,
    onLoadSampleData: () -> Unit,
    onDownloadBackup: () -> Unit,
    onWipeAllData: () -> Unit,
    isRebuildingSummaries: Boolean = false,
    onRebuildSummaries: () -> Unit = {},
    lastBackupInfo: LastBackupInfo = LastBackupInfo(),
    includeReceiptPhotosInBackup: Boolean = true,
    isBackupBusy: Boolean = false,
    backupBusyMessage: String = "",
    onToggleIncludeReceiptPhotos: (Boolean) -> Unit = {},
    onSaveBackupToDrive: () -> Unit = {},
    onSaveBackupToFolder: () -> Unit = {},
    onRestoreBackupFromDrive: () -> Unit = {},
    extraContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (userRole == UserRole.STAF) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text("Pengaturan khusus CEO dan Owner.", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        }
        return
    }

    val systemIsDark = isSystemInDarkTheme()
    val palette = LocalWarungColors.current

    var draftPrimaryHex by remember(currentTheme.safePrimaryHex) { mutableStateOf(currentTheme.safePrimaryHex) }
    var draftAccentHex by remember(currentTheme.safeAccentHex) { mutableStateOf(currentTheme.safeAccentHex) }
    var draftMode by remember(currentTheme.mode) { mutableStateOf(currentTheme.themeModeEnum) }
    var draftApplyAll by remember(currentTheme.applyToAllBranches) { mutableStateOf(currentTheme.applyToAllBranches) }
    var draftWebhook by remember(currentTheme.spreadsheetWebhookUrl) { mutableStateOf(currentTheme.spreadsheetWebhookUrl) }

    var pickerTarget by remember { mutableStateOf<String?>(null) } // "PRIMARY" | "ACCENT"
    var showSampleConfirm by remember { mutableStateOf(false) }
    var wipeStep by remember { mutableStateOf(0) } // 0=closed, 1=backup prompt, 2=type HAPUS
    var wipeConfirmText by remember { mutableStateOf("") }

    val previewIsDark = when (draftMode) {
        ThemeMode.TERANG -> false
        ThemeMode.GELAP -> true
        ThemeMode.OTOMATIS -> systemIsDark
    }
    val lowContrastWarning = remember(draftPrimaryHex, previewIsDark) {
        ThemeColorMath.isLowContrastForTheme(ThemeColorMath.parseColor(draftPrimaryHex), previewIsDark)
    }
    val webhookValid = SpreadsheetWebhookHelper.isValidWebhookUrl(draftWebhook)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("pengaturan_section"),
        contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ModernSectionHeroHeader(
                title = "Pengaturan Aplikasi",
                subtitle = "Warna tema, mode hemat daya, cadangan & data cabang",
                icon = Icons.Outlined.Palette,
                accent = ModernAccent.SLATE,
                badgeText = if (userRole == UserRole.CEO) "CEO" else "Owner"
            )
        }

        // 1. WARNA TAMPILAN APLIKASI
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModernIconBadge(Icons.Outlined.Palette, ModernAccent.BRAND, 38)
                        Column {
                            Text(
                                text = "Warna Tampilan Aplikasi",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                            Text(
                                text = "Pilih warna siap pakai atau warna kustom, lalu tekan Simpan untuk mengubah warna seluruh aplikasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    ColorSwatchRow(
                        title = "Warna Utama",
                        selectedHex = draftPrimaryHex,
                        presets = WarungThemePresets.primaryPresets,
                        testTagPrefix = "primary_color",
                        onSelectHex = { draftPrimaryHex = it },
                        onOpenCustomPicker = { pickerTarget = "PRIMARY" }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    ColorSwatchRow(
                        title = "Warna Aksen",
                        selectedHex = draftAccentHex,
                        presets = WarungThemePresets.accentPresets,
                        testTagPrefix = "accent_color",
                        onSelectHex = { draftAccentHex = it },
                        onOpenCustomPicker = { pickerTarget = "ACCENT" }
                    )

                    ThemeLivePreviewCard(
                        primaryHex = draftPrimaryHex,
                        accentHex = draftAccentHex,
                        isDark = previewIsDark,
                        showLowContrastWarning = lowContrastWarning
                    )

                    // Mode: Terang, Gelap, Otomatis
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Mode Tampilan",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = draftMode == mode,
                                    onClick = { draftMode = mode },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = ThemeMode.entries.size),
                                    modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                                ) {
                                    Text(mode.label, maxLines = 1)
                                }
                            }
                        }
                    }

                    // Samakan semua cabang
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Samakan semua cabang",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (draftApplyAll) "Warna berlaku untuk seluruh cabang." else "Warna disimpan khusus cabang ini.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = draftApplyAll,
                            onCheckedChange = { draftApplyAll = it },
                            modifier = Modifier.testTag("theme_apply_all_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                draftPrimaryHex = WarungThemePresets.DEFAULT_PRIMARY_HEX
                                draftAccentHex = WarungThemePresets.DEFAULT_ACCENT_HEX
                                onResetTheme(draftApplyAll)
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_reset_button")
                        ) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset Warna", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                onSaveTheme(
                                    currentTheme.copy(
                                        cabangId = cabangId,
                                        primaryHex = draftPrimaryHex,
                                        accentHex = draftAccentHex,
                                        mode = draftMode.value,
                                        applyToAllBranches = draftApplyAll,
                                        spreadsheetWebhookUrl = draftWebhook.trim()
                                    )
                                )
                            },
                            enabled = !isSaving && webhookValid,
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("theme_save_button")
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simpan Pengaturan", maxLines = 1)
                        }
                    }
                }
            }
        }

        // 2. MODE HEMAT PERFORMA
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Mode Hemat (Ringan)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = lowPowerNote.ifBlank { "Kurangi animasi dan bayangan untuk HP ringan." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = lowPowerMode,
                        onCheckedChange = onToggleLowPowerMode,
                        modifier = Modifier.testTag("settings_low_power_switch")
                    )
                }
            }
        }

        // 3. DATA DAN CADANGAN
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = "Cadangan Google Drive & Data",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                            Text(
                                text = "Simpan seluruh memori warung (transaksi, menu, kasbon, pelanggan, stok, pengaturan) ke Google Drive Anda.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Status cadangan Google Drive terakhir
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (lastBackupInfo.hasBackup) {
                            palette.income.copy(alpha = 0.08f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (lastBackupInfo.hasBackup) palette.income.copy(alpha = 0.3f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drive_backup_status_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (lastBackupInfo.hasBackup) {
                                    "Cadangan terakhir: ${Formatters.formatDateTimeFromMillis(lastBackupInfo.timestampMillis)}"
                                } else {
                                    "Belum ada cadangan ke Google Drive"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (lastBackupInfo.hasBackup) palette.incomeText else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (lastBackupInfo.hasBackup) {
                                    val sizeLabel = if (lastBackupInfo.fileSizeBytes > 0L) {
                                        " • ${GoogleDriveBackupHelper.formatFileSize(lastBackupInfo.fileSizeBytes)}"
                                    } else ""
                                    "${lastBackupInfo.totalRecords} data$sizeLabel • ${lastBackupInfo.destinationLabel.ifBlank { "Google Drive" }}"
                                } else {
                                    "Setelan aplikasi juga otomatis dicadangkan Android ke Google Drive akun HP ini."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sertakan foto struk dalam cadangan",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (includeReceiptPhotosInBackup) {
                                    "Semua foto struk ikut tersimpan (ukuran file lebih besar)."
                                } else {
                                    "Lebih ringan & cepat untuk dicadangkan rutin."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = includeReceiptPhotosInBackup,
                            onCheckedChange = onToggleIncludeReceiptPhotos,
                            enabled = !isBackupBusy,
                            modifier = Modifier.testTag("backup_include_photos_switch")
                        )
                    }

                    Button(
                        onClick = onSaveBackupToDrive,
                        enabled = !isBackupBusy && !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("settings_save_to_drive_button")
                    ) {
                        if (isBackupBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(backupBusyMessage.ifBlank { "Menyiapkan cadangan..." }, maxLines = 1)
                        } else {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Simpan ke Google Drive", maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSaveBackupToFolder,
                            enabled = !isBackupBusy && !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_save_backup_folder_button")
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pilih Folder", maxLines = 1)
                        }
                        if (userRole == UserRole.CEO) {
                            OutlinedButton(
                                onClick = onRestoreBackupFromDrive,
                                enabled = !isBackupBusy && !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_restore_backup_button")
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pulihkan", maxLines = 1)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onDownloadBackup,
                                enabled = !isBackupBusy && !isSaving,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_download_backup_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Bagikan JSON", maxLines = 1)
                            }
                        }
                    }

                    if (userRole == UserRole.CEO) {
                        OutlinedButton(
                            onClick = onDownloadBackup,
                            enabled = !isBackupBusy && !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_download_backup_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Bagikan Cadangan JSON Lainnya", maxLines = 1)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    OutlinedTextField(
                        value = draftWebhook,
                        onValueChange = { draftWebhook = it },
                        label = { Text("URL Webhook Google Spreadsheet") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        isError = !webhookValid,
                        supportingText = {
                            Text(
                                if (!webhookValid) "URL harus diawali https://"
                                else "Kosongkan bila data cukup tersimpan di Firestore saja."
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("spreadsheet_webhook_input")
                    )

                    Button(
                        onClick = {
                            onSaveTheme(
                                currentTheme.copy(
                                    cabangId = cabangId,
                                    primaryHex = draftPrimaryHex,
                                    accentHex = draftAccentHex,
                                    mode = draftMode.value,
                                    applyToAllBranches = draftApplyAll,
                                    spreadsheetWebhookUrl = draftWebhook.trim()
                                )
                            )
                        },
                        enabled = !isSaving && webhookValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_webhook_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan URL Webhook")
                    }

                    if (userRole == UserRole.CEO) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Kontrol Khusus CEO",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.expenseText
                        )
                        OutlinedButton(
                            onClick = onRebuildSummaries,
                            enabled = !isSaving && !isRebuildingSummaries,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rebuild_summaries_button")
                        ) {
                            if (isRebuildingSummaries) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Menghitung Ulang...", maxLines = 1)
                            } else {
                                Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hitung Ulang Ringkasan", maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showSampleConfirm = true },
                                enabled = !isSaving && !isRebuildingSummaries,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("load_sample_data_button")
                            ) {
                                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Muat Data Contoh", maxLines = 1)
                            }
                            Button(
                                onClick = { wipeStep = 1; wipeConfirmText = "" },
                                enabled = !isSaving && !isRebuildingSummaries,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.expense,
                                    contentColor = MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wipe_all_data_button")
                            ) {
                                Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kosongkan Data", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        if (extraContent != null) {
            item(key = "pengaturan_extra_restaurant_suite") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    extraContent()
                }
            }
        }
    }

    pickerTarget?.let { target ->
        CustomColorPickerDialog(
            title = if (target == "PRIMARY") "Pilih Warna Utama Kustom" else "Pilih Warna Aksen Kustom",
            initialHex = if (target == "PRIMARY") draftPrimaryHex else draftAccentHex,
            onConfirmHex = { hex ->
                if (target == "PRIMARY") draftPrimaryHex = hex else draftAccentHex = hex
                pickerTarget = null
            },
            onDismiss = { pickerTarget = null }
        )
    }

    if (showSampleConfirm) {
        AlertDialog(
            onDismissRequest = { showSampleConfirm = false },
            title = { Text("Muat Data Contoh?", fontWeight = FontWeight.Bold) },
            text = { Text("Aplikasi akan menambahkan 4 menu contoh, 3 transaksi latihan, dan 1 stok gudang contoh untuk dicoba.") },
            confirmButton = {
                Button(
                    onClick = {
                        showSampleConfirm = false
                        onLoadSampleData()
                    }
                ) { Text("Muat Sekarang") }
            },
            dismissButton = {
                TextButton(onClick = { showSampleConfirm = false }) { Text("Batal") }
            }
        )
    }

    if (wipeStep == 1) {
        AlertDialog(
            onDismissRequest = { wipeStep = 0 },
            icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = palette.expense) },
            title = { Text("Cadangkan Sebelum Mengosongkan?", fontWeight = FontWeight.Bold) },
            text = { Text("Tindakan ini akan menghapus seluruh transaksi, pesanan, makol, jadwal, bon, pelanggan, supplier, stok, retur, dan diskon. Simpan cadangan ke Google Drive terlebih dahulu agar data aman.") },
            confirmButton = {
                Button(
                    onClick = { wipeStep = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.expense)
                ) { Text("Lanjutkan") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onSaveBackupToDrive) { Text("Simpan ke Drive") }
                    TextButton(onClick = { wipeStep = 0 }) { Text("Batal") }
                }
            }
        )
    }

    if (wipeStep == 2) {
        AlertDialog(
            onDismissRequest = { wipeStep = 0 },
            icon = { Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = palette.expense) },
            title = { Text("Konfirmasi Akhir", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ketik kata HAPUS (huruf besar) untuk mengosongkan semua data operasional:")
                    OutlinedTextField(
                        value = wipeConfirmText,
                        onValueChange = { wipeConfirmText = it },
                        singleLine = true,
                        placeholder = { Text("HAPUS") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wipe_confirm_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        wipeStep = 0
                        wipeConfirmText = ""
                        onWipeAllData()
                    },
                    enabled = wipeConfirmText.trim() == "HAPUS",
                    colors = ButtonDefaults.buttonColors(containerColor = palette.expense),
                    modifier = Modifier.testTag("wipe_confirm_execute_button")
                ) { Text("Hapus Permanen") }
            },
            dismissButton = {
                TextButton(onClick = { wipeStep = 0; wipeConfirmText = "" }) { Text("Batal") }
            }
        )
    }
}

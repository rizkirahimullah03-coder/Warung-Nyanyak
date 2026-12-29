package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.auth.StaffModeState
import com.example.model.ALL_CABANG_ID
import com.example.model.AccountStatus
import com.example.model.AccountValidation
import com.example.model.Cabang
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DisplayNameValidationResult
import com.example.model.FIRST_CEO_EMAIL
import com.example.model.MAX_USER_DISPLAY_NAME_LENGTH
import com.example.model.UserRole
import com.example.model.WarungUser
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.BluetoothPrinterHelper
import com.example.util.CompressedImageResult
import com.example.util.ImageCompressionProfile
import com.example.util.OrderSuccessSoundPlayer
import com.example.util.PrinterSettingsManager
import com.example.util.QrisDynamicHelper
import com.example.util.QrisVoiceAnnouncer
import com.example.util.ReceiptImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccessManagerSheet(
    currentUserName: String,
    currentUserEmail: String,
    currentRole: UserRole,
    users: List<WarungUser>,
    darkMode: Boolean,
    isSaving: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    lowPowerMode: Boolean = false,
    lowPowerAutoNote: String = "",
    onToggleLowPowerMode: ((Boolean) -> Unit)? = null,
    onSaveUserRole: (email: String, displayName: String, role: UserRole, active: Boolean) -> Unit,
    onRemoveUser: (email: String) -> Unit,
    onSignOut: () -> Unit,
    staffModeState: StaffModeState? = null,
    onEnterStaffMode: (() -> Unit)? = null,
    onManageStaffPin: (() -> Unit)? = null,
    onToggleAlwaysStartStaffMode: ((Boolean) -> Unit)? = null,
    qrisImageBase64: String? = null,
    qrisPayload: String? = null,
    onSaveQrisImage: ((CompressedImageResult) -> Unit)? = null,
    onSaveQrisSetting: ((CompressedImageResult?, String) -> Unit)? = null,
    onSaveQrisPayloadOnly: ((String) -> Unit)? = null,
    onDeleteQrisImage: (() -> Unit)? = null,
    orderSuccessMusicEnabled: Boolean = true,
    onToggleOrderSuccessMusic: ((Boolean) -> Unit)? = null,
    onOpenPrinterSettings: (() -> Unit)? = null,
    onOpenBonBankSettings: (() -> Unit)? = null,
    bonBankSummary: String = "",
    cabangList: List<Cabang> = emptyList(),
    defaultCabangId: String = DEFAULT_CABANG_ID,
    onOpenCabangManager: (() -> Unit)? = null,
    onSaveUserRoleWithBranches: ((email: String, displayName: String, role: UserRole, active: Boolean, cabangIds: List<String>) -> Unit)? = null,
    onAddUsersBatch: ((rawEmails: String, optionalDisplayName: String, role: UserRole, cabangIds: List<String>, onResult: (Result<List<String>>) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isProcessingQris by remember { mutableStateOf(false) }
    var qrisPayloadInput by remember(qrisPayload) { mutableStateOf(qrisPayload.orEmpty()) }
    val decodedQris = remember(qrisImageBase64) {
        if (qrisImageBase64.isNullOrBlank()) null
        else ReceiptImageHelper.decodeBase64ToImageBitmap(qrisImageBase64)
    }
    val effectivePayload = remember(qrisPayload, qrisImageBase64) {
        val explicit = QrisDynamicHelper.sanitizePayload(qrisPayload)
        if (QrisDynamicHelper.isValidQrisPayload(explicit)) {
            explicit
        } else if (!qrisImageBase64.isNullOrBlank()) {
            try {
                val bytes = Base64.decode(qrisImageBase64, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                val decoded = bmp?.let { QrisDynamicHelper.decodeQrFromBitmap(it) }
                if (QrisDynamicHelper.isValidQrisPayload(decoded)) decoded.orEmpty() else ""
            } catch (_: Throwable) {
                ""
            }
        } else {
            ""
        }
    }
    val qrisMeta = remember(effectivePayload) {
        if (effectivePayload.isNotBlank()) QrisDynamicHelper.extractMetadata(effectivePayload)
        else null
    }
    val qrisPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && (onSaveQrisSetting != null || onSaveQrisImage != null)) {
            isProcessingQris = true
            scope.launch {
                try {
                    val (compressed, autoDecodedPayload) = withContext(Dispatchers.IO) {
                        val rawDecoded = try {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                val origBmp = BitmapFactory.decodeStream(stream)
                                origBmp?.let { QrisDynamicHelper.decodeQrFromBitmap(it) }.orEmpty()
                            }.orEmpty()
                        } catch (_: Throwable) {
                            ""
                        }
                        val comp = ReceiptImageHelper.compressUriToProfile(
                            context = context,
                            uri = uri,
                            profile = ImageCompressionProfile.ATTACHMENT
                        )
                        val fallbackDecoded = if (QrisDynamicHelper.isValidQrisPayload(rawDecoded)) {
                            rawDecoded
                        } else {
                            try {
                                val bytes = Base64.decode(comp.base64, Base64.DEFAULT)
                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                bmp?.let { QrisDynamicHelper.decodeQrFromBitmap(it) }.orEmpty()
                            } catch (_: Throwable) {
                                ""
                            }
                        }
                        comp to fallbackDecoded
                    }
                    val validNewPayload = if (QrisDynamicHelper.isValidQrisPayload(autoDecodedPayload)) {
                        QrisDynamicHelper.sanitizePayload(autoDecodedPayload)
                    } else {
                        ""
                    }
                    val payloadToSave = validNewPayload.ifBlank {
                        QrisDynamicHelper.sanitizePayload(qrisPayload)
                            .takeIf { QrisDynamicHelper.isValidQrisPayload(it) }
                            .orEmpty()
                    }
                    if (validNewPayload.isNotBlank()) {
                        qrisPayloadInput = validNewPayload
                        Toast.makeText(
                            context,
                            "Kode QRIS Shopee Partner terbaca otomatis — nominal akan terisi otomatis.",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        Toast.makeText(
                            context,
                            "Gambar tersimpan. Jika QR belum terbaca otomatis, tempel kode 000201... di bawah.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    if (onSaveQrisSetting != null) {
                        onSaveQrisSetting(compressed, payloadToSave)
                    } else {
                        onSaveQrisImage?.invoke(compressed)
                    }
                } catch (e: Throwable) {
                    Toast.makeText(
                        context,
                        "Gagal memproses gambar QRIS: ${e.message ?: "coba gambar lain"}",
                        Toast.LENGTH_LONG
                    ).show()
                } finally {
                    isProcessingQris = false
                }
            }
        }
    }

    val palette = LocalWarungColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<WarungUser?>(null) }
    var deletingUser by remember { mutableStateOf<WarungUser?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (currentRole.canManageUsers) "Kelola Akun & Peran" else "Profil & Pengaturan",
                    style = MaterialTheme.typography.headlineMedium
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Kartu Akun Aktif
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Person, contentDescription = null, tint = PutihBersih)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentUserName.ifBlank { "Pengguna Kas Warung" },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = currentUserEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        RoleBadgePill(role = currentRole)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Mode Gelap Toggle
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Outlined.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Mode Gelap (Dark Mode)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Tampilan gelap nyaman di mata",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = darkMode, onCheckedChange = onToggleDarkMode)
                }
            }

            if (onToggleLowPowerMode != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Mode Hemat (Ringan)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = lowPowerAutoNote.ifBlank {
                                    "Matikan animasi & bayangan agar lebih cepat di HP spesifikasi ringan"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = lowPowerMode,
                            onCheckedChange = onToggleLowPowerMode,
                            modifier = Modifier.testTag("mode_hemat_switch")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Musik Sukses Pesanan
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Outlined.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Musik Sukses Pesanan", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Putar jingle ceria otomatis saat pesanan lunas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = orderSuccessMusicEnabled,
                            onCheckedChange = { enabled ->
                                onToggleOrderSuccessMusic?.invoke(enabled)
                            },
                            modifier = Modifier.testTag("order_success_music_switch")
                        )
                    }
                    OutlinedButton(
                        onClick = { OrderSuccessSoundPlayer.play(context, force = true) },
                        shape = RoundedCornerShape(12.dp),
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("test_order_success_music_button")
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tes Musik")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Pengaturan > Suara Konfirmasi QRIS
            var qrisVoiceEnabled by remember { mutableStateOf(QrisVoiceAnnouncer.isVoiceEnabled(context)) }
            var qrisVoiceVolume by remember { mutableFloatStateOf(QrisVoiceAnnouncer.getVoiceVolume(context)) }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Outlined.RecordVoiceOver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Suara Konfirmasi QRIS", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Ucapkan nominal rupiah dalam Bahasa Indonesia (id-ID)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = qrisVoiceEnabled,
                            onCheckedChange = { enabled ->
                                qrisVoiceEnabled = enabled
                                QrisVoiceAnnouncer.setVoiceEnabled(context, enabled)
                            },
                            modifier = Modifier.testTag("qris_voice_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Volume",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = qrisVoiceVolume,
                            onValueChange = { v ->
                                qrisVoiceVolume = v
                                QrisVoiceAnnouncer.setVoiceVolume(context, v)
                            },
                            valueRange = 0f..1f,
                            enabled = qrisVoiceEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qris_voice_volume_slider")
                        )
                        Text(
                            text = "${(qrisVoiceVolume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    OutlinedButton(
                        onClick = { QrisVoiceAnnouncer.testVoice(context) },
                        shape = RoundedCornerShape(12.dp),
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("qris_voice_test_button")
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tes Suara")
                    }
                }
            }

            if (onOpenPrinterSettings != null) {
                Spacer(modifier = Modifier.height(10.dp))
                val savedPrinterInfo = remember { BluetoothPrinterHelper.getSavedPrinter(context) }
                val printerCfg = remember { PrinterSettingsManager.load(context) }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Print,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Printer Bluetooth (${printerCfg.paperWidthMm} mm)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = savedPrinterInfo?.let {
                                        "${it.name} • Cetak otomatis ${if (printerCfg.autoPrintAfterPay) "aktif" else "nonaktif"}"
                                    } ?: "Belum terhubung • Default ${printerCfg.paperWidthMm} mm (${printerCfg.charWidth} kar)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenPrinterSettings,
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_open_printer_button")
                        ) {
                            Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pengaturan Printer")
                        }
                    }
                }
            }

            if (onOpenBonBankSettings != null && (currentRole == UserRole.CEO || currentRole == UserRole.OWNER)) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Bon / Faktur (Rekening & TTD)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = bonBankSummary.ifBlank { "Bank Syariah Indonesia • 7363489251 • a/n RAITA JUWITA PUTRI" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenBonBankSettings,
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_open_bon_bank_button")
                        ) {
                            Text("Atur Rekening & TTD Bon")
                        }
                    }
                }
            }

            if (currentRole == UserRole.CEO && onOpenCabangManager != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Pengaturan Cabang (${cabangList.size})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Tambah, ubah, atau nonaktifkan cabang warung",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenCabangManager,
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_open_cabang_button")
                        ) {
                            Icon(Icons.Outlined.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kelola Cabang")
                        }
                    }
                }
            }

            if ((currentRole == UserRole.CEO || currentRole == UserRole.OWNER) && staffModeState != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.goldAccent.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mode Staf & Keamanan PIN",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (staffModeState.hasPin) {
                                        "PIN 6 angka aktif & tersimpan terenkripsi (hash)."
                                    } else {
                                        "Belum ada PIN. Buat PIN saat pertama kali memakai Mode Staf."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (onToggleAlwaysStartStaffMode != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Selalu mulai di Mode Staf",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "Cocok untuk HP yang dipakai kasir",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = staffModeState.alwaysStartInStaffMode,
                                    onCheckedChange = onToggleAlwaysStartStaffMode,
                                    modifier = Modifier.testTag("always_start_staff_mode_switch")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onManageStaffPin != null) {
                                OutlinedButton(
                                    onClick = onManageStaffPin,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = secondaryOutlinedColors(),
                                    border = secondaryOutlinedBorder(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("manage_staff_mode_pin_button")
                                ) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (staffModeState.hasPin) "Ganti PIN" else "Buat PIN")
                                }
                            }
                            if (onEnterStaffMode != null) {
                                Button(
                                    onClick = onEnterStaffMode,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_enter_staff_mode_button")
                                ) {
                                    Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Mode Staf")
                                }
                            }
                        }
                    }
                }
            }

            if ((currentRole == UserRole.CEO || currentRole == UserRole.OWNER) && (onSaveQrisSetting != null || onSaveQrisImage != null)) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "QRIS Shopee Partner (Nominal Otomatis)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = when {
                                        qrisMeta != null -> "Terhubung: ${qrisMeta.merchantName.ifBlank { qrisMeta.acquirerLabel }} — nominal otomatis terisi saat discan."
                                        decodedQris != null -> "Poster QRIS aktif. Pastikan kode QRIS terbaca agar nominal otomatis muncul."
                                        else -> "Unggah poster QRIS Shopee Partner atau tempel kode 000201... agar nominal otomatis muncul."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (qrisMeta != null) {
                            Surface(
                                color = palette.incomeContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.incomeText.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("qris_settings_dynamic_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = palette.incomeText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = buildString {
                                            append("QR Dinamis aktif")
                                            if (qrisMeta.merchantName.isNotBlank()) {
                                                append(" • ${qrisMeta.merchantName}")
                                            }
                                            if (qrisMeta.isShopeePartner) {
                                                append(" (Shopee Partner)")
                                            } else if (qrisMeta.acquirerLabel.isNotBlank()) {
                                                append(" (${qrisMeta.acquirerLabel})")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.incomeText
                                    )
                                }
                            }
                        }

                        if (decodedQris != null) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Image(
                                    bitmap = decodedQris,
                                    contentDescription = "Pratinjau QRIS Warung Nyanyak",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp)
                                        .padding(8.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { qrisPickerLauncher.launch("image/*") },
                                enabled = !isSaving && !isProcessingQris,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_upload_qris_button")
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isProcessingQris -> "Memproses..."
                                        decodedQris != null -> "Ganti Poster"
                                        else -> "Unggah QRIS"
                                    }
                                )
                            }
                            if ((decodedQris != null || !qrisPayload.isNullOrBlank()) && onDeleteQrisImage != null) {
                                OutlinedButton(
                                    onClick = onDeleteQrisImage,
                                    enabled = !isSaving && !isProcessingQris,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = secondaryOutlinedColors(),
                                    border = secondaryOutlinedBorder(enabled = !isSaving && !isProcessingQris),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_delete_qris_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus QRIS",
                                        tint = palette.expenseText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = qrisPayloadInput,
                            onValueChange = { if (it.length <= 1024) qrisPayloadInput = it },
                            label = { Text("Kode QRIS Mentah (000201...)") },
                            placeholder = { Text("Otomatis terisi saat unggah, atau tempel di sini") },
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_qris_payload_input")
                        )

                        OutlinedButton(
                            onClick = {
                                val cleaned = QrisDynamicHelper.sanitizePayload(qrisPayloadInput)
                                if (!QrisDynamicHelper.isValidQrisPayload(cleaned)) {
                                    Toast.makeText(
                                        context,
                                        "Kode QRIS belum valid. Pastikan diawali 000201 dan disalin lengkap.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else if (onSaveQrisPayloadOnly != null) {
                                    onSaveQrisPayloadOnly(cleaned)
                                } else {
                                    onSaveQrisSetting?.invoke(null, cleaned)
                                }
                            },
                            enabled = !isSaving && !isProcessingQris && qrisPayloadInput.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(enabled = !isSaving && !isProcessingQris && qrisPayloadInput.isNotBlank()),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_save_qris_payload_button")
                        ) {
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simpan Kode QRIS")
                        }
                    }
                }
            }

            if (currentRole.canManageUsers) {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daftar Akun (${users.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { showAddAccountDialog = true },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("open_add_account_dialog_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Akun", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = palette.goldContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = palette.gold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Hanya CEO yang dapat menambah, mengubah, menonaktifkan, atau menghapus akun (dikunci di server Firestore).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                users.forEach { u ->
                    val canDelete = AccountValidation.canDeleteUser(u, users)
                    val statusEnum = u.accountStatus
                    val (statusBg, statusFg) = when (statusEnum) {
                        AccountStatus.AKTIF -> palette.incomeContainer to palette.incomeText
                        AccountStatus.BELUM_PERNAH_MASUK -> palette.goldContainer to palette.gold
                        AccountStatus.NONAKTIF -> palette.expenseContainer to palette.expenseText
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        color = if (statusEnum == AccountStatus.NONAKTIF) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("account_row_${u.email}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = if (statusEnum == AccountStatus.NONAKTIF) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = u.effectiveDisplayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = u.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(5.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    RoleBadgePill(role = u.userRole)
                                    val branchTag = when {
                                        u.userRole == UserRole.CEO -> "Semua Cabang"
                                        u.assignedCabangIds().isEmpty() -> "Cabang 1"
                                        else -> u.assignedCabangIds().joinToString(", ") { id ->
                                            cabangList.firstOrNull { it.effectiveId == id }?.displayName ?: id
                                        }
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = branchTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        color = statusBg,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.testTag("account_status_${u.email}")
                                    ) {
                                        Text(
                                            text = statusEnum.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = statusFg,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { editingUser = u },
                                enabled = !isSaving,
                                modifier = Modifier.testTag("edit_user_${u.email}")
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Ubah nama dan peran ${u.email}",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (canDelete) {
                                IconButton(
                                    onClick = { deletingUser = u },
                                    enabled = !isSaving,
                                    modifier = Modifier.testTag("delete_user_${u.email}")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus ${u.email}",
                                        tint = palette.expenseText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                border = secondaryOutlinedBorder(),
                colors = secondaryOutlinedColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Keluar dari Akun", style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (showAddAccountDialog) {
        val initialBranchId = remember(cabangList, defaultCabangId) {
            when {
                defaultCabangId.isNotBlank() && defaultCabangId != ALL_CABANG_ID &&
                    cabangList.any { it.effectiveId == defaultCabangId } -> defaultCabangId
                cabangList.isNotEmpty() -> cabangList.firstOrNull { it.aktif }?.effectiveId ?: cabangList.first().effectiveId
                defaultCabangId.isNotBlank() && defaultCabangId != ALL_CABANG_ID -> defaultCabangId
                else -> DEFAULT_CABANG_ID
            }
        }
        var rawEmails by remember { mutableStateOf("") }
        var optionalName by remember { mutableStateOf("") }
        var selectedRole by remember { mutableStateOf(UserRole.STAF) }
        var selectedCabangIds by remember(initialBranchId) { mutableStateOf(listOf(initialBranchId)) }
        var emailError by remember { mutableStateOf<String?>(null) }
        val existingEmails = remember(users) { users.map { it.email } }
        val parsedCount = remember(rawEmails) {
            rawEmails.split(Regex("[,;\\s\\r\\n]+")).count { it.trim().isNotBlank() }
        }
        val isBatchMode = parsedCount > 1

        AlertDialog(
            onDismissRequest = { if (!isSaving) showAddAccountDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Tambah Akun") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = rawEmails,
                        onValueChange = {
                            rawEmails = it
                            emailError = null
                        },
                        label = { Text("Email Google *") },
                        placeholder = { Text("contoh@gmail.com") },
                        supportingText = {
                            val err = emailError
                            if (err != null) {
                                Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("add_email_error"))
                            } else {
                                Text("Bisa tempel beberapa email (pisahkan koma atau baris baru)")
                            }
                        },
                        isError = emailError != null,
                        minLines = 1,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_email_input")
                    )

                    Text(
                        text = "Opsional (sudah terisi)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(UserRole.STAF, UserRole.OWNER, UserRole.CEO).forEach { r ->
                            FilterChip(
                                selected = selectedRole == r,
                                onClick = {
                                    selectedRole = r
                                    if (r == UserRole.STAF && selectedCabangIds.size > 1) {
                                        selectedCabangIds = listOf(selectedCabangIds.first())
                                    }
                                },
                                label = { Text(r.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = PutihBersih
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_user_role_${r.value}")
                            )
                        }
                    }

                    if (cabangList.isNotEmpty() && selectedRole != UserRole.CEO) {
                        Text(
                            text = if (selectedRole == UserRole.STAF) "Cabang (awal: cabang dipilih):" else "Cabang (boleh lebih dari satu):",
                            style = MaterialTheme.typography.labelMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            cabangList.forEach { cabang ->
                                val cid = cabang.effectiveId
                                val isSelected = selectedCabangIds.contains(cid)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedCabangIds = if (selectedRole == UserRole.STAF) {
                                            listOf(cid)
                                        } else {
                                            if (isSelected && selectedCabangIds.size > 1) selectedCabangIds - cid
                                            else if (!isSelected) selectedCabangIds + cid
                                            else selectedCabangIds
                                        }
                                    },
                                    label = { Text(cabang.displayName) },
                                    modifier = Modifier.testTag("add_user_branch_${cid}")
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = optionalName,
                        onValueChange = { optionalName = it.take(MAX_USER_DISPLAY_NAME_LENGTH) },
                        label = { Text("Nama (Opsional)") },
                        placeholder = { Text("Kosong = otomatis dari profil Google") },
                        supportingText = {
                            if (isBatchMode) {
                                Text("Saat menambah beberapa email, nama otomatis diambil dari email / Google.")
                            } else {
                                Text("${optionalName.length}/$MAX_USER_DISPLAY_NAME_LENGTH • Boleh dikosongkan")
                            }
                        },
                        enabled = !isBatchMode,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val validation = AccountValidation.parseAndValidateEmails(rawEmails, existingEmails)
                        val err = validation.firstErrorMessage()
                        if (err != null) {
                            emailError = err
                            return@Button
                        }
                        val assigned = when (selectedRole) {
                            UserRole.CEO -> emptyList()
                            UserRole.STAF -> listOf(selectedCabangIds.firstOrNull() ?: initialBranchId)
                            UserRole.OWNER -> selectedCabangIds.ifEmpty { listOf(initialBranchId) }
                        }
                        val cleanOptName = if (isBatchMode) "" else optionalName.trim()
                        if (onAddUsersBatch != null) {
                            onAddUsersBatch(rawEmails, cleanOptName, selectedRole, assigned) { result ->
                                result.onSuccess {
                                    showAddAccountDialog = false
                                }.onFailure { fail ->
                                    emailError = fail.message ?: "Gagal menambahkan akun."
                                }
                            }
                        } else {
                            validation.validEmails.forEach { email ->
                                if (onSaveUserRoleWithBranches != null) {
                                    onSaveUserRoleWithBranches(email, cleanOptName, selectedRole, true, assigned)
                                } else {
                                    onSaveUserRole(email, cleanOptName, selectedRole, true)
                                }
                            }
                            showAddAccountDialog = false
                        }
                    },
                    enabled = !isSaving && rawEmails.isNotBlank(),
                    modifier = Modifier.testTag("add_email_button")
                ) {
                    Text(if (isBatchMode) "Simpan ($parsedCount)" else "Simpan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddAccountDialog = false },
                    enabled = !isSaving
                ) { Text("Batal") }
            }
        )
    }

    editingUser?.let { target ->
        val canChangeRoleOrActive = remember(target, users) {
            AccountValidation.canDemoteOrDeactivate(target, users)
        }
        var editName by remember(target) { mutableStateOf(target.effectiveDisplayName.take(MAX_USER_DISPLAY_NAME_LENGTH)) }
        var editNameError by remember(target) { mutableStateOf<String?>(null) }
        var editRole by remember(target) { mutableStateOf(target.userRole) }
        var editActive by remember(target) { mutableStateOf(target.active) }
        var editCabangIds by remember(target) {
            mutableStateOf(
                target.assignedCabangIds().ifEmpty {
                    listOf(cabangList.firstOrNull()?.effectiveId ?: DEFAULT_CABANG_ID)
                }
            )
        }
        AlertDialog(
            onDismissRequest = { editingUser = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Ubah Akun & Nama") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(target.email, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = editName,
                        onValueChange = {
                            editName = it.take(MAX_USER_DISPLAY_NAME_LENGTH)
                            editNameError = null
                        },
                        label = { Text("Nama Tampilan *") },
                        supportingText = {
                            val err = editNameError
                            if (err != null) {
                                Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("edit_user_name_error"))
                            } else {
                                Text("${editName.length}/$MAX_USER_DISPLAY_NAME_LENGTH karakter")
                            }
                        },
                        isError = editNameError != null,
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_user_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(UserRole.STAF, UserRole.OWNER, UserRole.CEO).forEach { role ->
                            FilterChip(
                                selected = editRole == role,
                                enabled = canChangeRoleOrActive || role == UserRole.CEO,
                                onClick = {
                                    editRole = role
                                    if (role == UserRole.STAF && editCabangIds.size > 1) {
                                        editCabangIds = listOf(editCabangIds.first())
                                    }
                                },
                                label = { Text(role.label) }
                            )
                        }
                    }
                    if (!canChangeRoleOrActive) {
                        Text(
                            text = "CEO utama atau satu-satunya CEO terakhir tidak dapat diturunkan atau dinonaktifkan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (cabangList.isNotEmpty() && editRole != UserRole.CEO) {
                        Text(
                            text = when (editRole) {
                                UserRole.OWNER -> "Cabang Ditugaskan (multi):"
                                UserRole.STAF -> "Cabang Staf (satu):"
                                UserRole.CEO -> ""
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            cabangList.forEach { cabang ->
                                val cid = cabang.effectiveId
                                val isSelected = editCabangIds.contains(cid)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        editCabangIds = if (editRole == UserRole.STAF) {
                                            listOf(cid)
                                        } else {
                                            if (isSelected && editCabangIds.size > 1) editCabangIds - cid
                                            else if (!isSelected) editCabangIds + cid
                                            else editCabangIds
                                        }
                                    },
                                    label = { Text(cabang.displayName) }
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Akun Aktif")
                        Switch(
                            checked = editActive,
                            enabled = canChangeRoleOrActive,
                            onCheckedChange = { editActive = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (val validName = AccountValidation.validateDisplayName(editName)) {
                            is DisplayNameValidationResult.Invalid -> {
                                editNameError = validName.message
                                return@Button
                            }
                            is DisplayNameValidationResult.Valid -> {
                                val assigned = when (editRole) {
                                    UserRole.CEO -> emptyList()
                                    UserRole.STAF -> listOf(editCabangIds.firstOrNull() ?: DEFAULT_CABANG_ID)
                                    UserRole.OWNER -> editCabangIds.ifEmpty { listOf(DEFAULT_CABANG_ID) }
                                }
                                if (onSaveUserRoleWithBranches != null) {
                                    onSaveUserRoleWithBranches(target.email, validName.cleaned, editRole, editActive, assigned)
                                } else {
                                    onSaveUserRole(target.email, validName.cleaned, editRole, editActive)
                                }
                                editingUser = null
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("edit_user_save_button")
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingUser = null }) { Text("Batal") }
            }
        )
    }

    deletingUser?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingUser = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Hapus Akses Akun?") },
            text = {
                Text("Akun ${target.effectiveDisplayName} (${target.email}) tidak akan bisa masuk lagi dan akan otomatis keluar jika sedang aktif.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveUser(target.email)
                        deletingUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text("Hapus Akses") }
            },
            dismissButton = {
                TextButton(onClick = { deletingUser = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun RoleBadgePill(role: UserRole, modifier: Modifier = Modifier) {
    val palette = LocalWarungColors.current
    val (bg, fg) = when (role) {
        UserRole.CEO -> palette.goldContainer to palette.gold
        UserRole.OWNER -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        UserRole.STAF -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Text(
            text = role.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

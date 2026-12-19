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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.model.FIRST_CEO_EMAIL
import com.example.model.UserRole
import com.example.model.WarungUser
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.CompressedImageResult
import com.example.util.ImageCompressionProfile
import com.example.util.ReceiptImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessManagerSheet(
    currentUserName: String,
    currentUserEmail: String,
    currentRole: UserRole,
    users: List<WarungUser>,
    darkMode: Boolean,
    isSaving: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSaveUserRole: (email: String, displayName: String, role: UserRole, active: Boolean) -> Unit,
    onRemoveUser: (email: String) -> Unit,
    onSignOut: () -> Unit,
    staffModeState: StaffModeState? = null,
    onEnterStaffMode: (() -> Unit)? = null,
    onManageStaffPin: (() -> Unit)? = null,
    onToggleAlwaysStartStaffMode: ((Boolean) -> Unit)? = null,
    qrisImageBase64: String? = null,
    onSaveQrisImage: ((CompressedImageResult) -> Unit)? = null,
    onDeleteQrisImage: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isProcessingQris by remember { mutableStateOf(false) }
    val decodedQris = remember(qrisImageBase64) {
        if (qrisImageBase64.isNullOrBlank()) null
        else ReceiptImageHelper.decodeBase64ToImageBitmap(qrisImageBase64)
    }
    val qrisPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && onSaveQrisImage != null) {
            isProcessingQris = true
            scope.launch {
                try {
                    val compressed = withContext(Dispatchers.IO) {
                        ReceiptImageHelper.compressUriToProfile(
                            context = context,
                            uri = uri,
                            profile = ImageCompressionProfile.ATTACHMENT
                        )
                    }
                    onSaveQrisImage(compressed)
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
    var newEmail by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf(UserRole.STAF) }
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

            if ((currentRole == UserRole.CEO || currentRole == UserRole.OWNER) && onSaveQrisImage != null) {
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
                                    text = "QRIS Pembayaran Warung",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (decodedQris != null) {
                                        "QRIS aktif & siap ditampilkan di layar Kasir."
                                    } else {
                                        "Unggah gambar QRIS asli agar mudah discan pelanggan."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                                        decodedQris != null -> "Ganti QRIS"
                                        else -> "Unggah QRIS"
                                    }
                                )
                            }
                            if (decodedQris != null && onDeleteQrisImage != null) {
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
                    }
                }
            }

            if (currentRole.canManageUsers) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Daftar Akun Terdaftar (${users.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = palette.goldContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = palette.gold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Aturan peran dikunci langsung di server Firestore. CEO utama ($FIRST_CEO_EMAIL) otomatis aktif sejak login pertama.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                users.forEach { u ->
                    val isMainCeo = u.email.equals(FIRST_CEO_EMAIL, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        color = if (u.active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = u.displayName.ifBlank { u.email.substringBefore("@") },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = u.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RoleBadgePill(role = u.userRole)
                                    if (!u.active) {
                                        Surface(
                                            color = palette.expenseContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "Nonaktif",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.expenseText,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (!isMainCeo) {
                                IconButton(onClick = { editingUser = u }, enabled = !isSaving) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Ubah peran ${u.email}", modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { deletingUser = u }, enabled = !isSaving) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus ${u.email}", tint = palette.expenseText, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Tambah Akun Baru (CEO / Owner / Staf)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = newEmail,
                    onValueChange = { newEmail = it },
                    label = { Text("Email Google") },
                    placeholder = { Text("contoh@gmail.com") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_email_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(80) },
                    label = { Text("Nama Panggilan (Opsional)") },
                    placeholder = { Text("Contoh: Budi (Kasir)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Pilih Peran:", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UserRole.entries.forEach { role ->
                        FilterChip(
                            selected = newRole == role,
                            onClick = { newRole = role },
                            label = { Text(role.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = PutihBersih
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = newRole.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSaveUserRole(newEmail, newName, newRole, true)
                        newEmail = ""
                        newName = ""
                    },
                    enabled = !isSaving && newEmail.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("add_email_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simpan Akun & Peran", style = MaterialTheme.typography.titleMedium)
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

    editingUser?.let { target ->
        var editName by remember(target) { mutableStateOf(target.displayName) }
        var editRole by remember(target) { mutableStateOf(target.userRole) }
        var editActive by remember(target) { mutableStateOf(target.active) }
        AlertDialog(
            onDismissRequest = { editingUser = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Ubah Peran Akun") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(target.email, style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it.take(80) },
                        label = { Text("Nama") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UserRole.entries.forEach { role ->
                            FilterChip(
                                selected = editRole == role,
                                onClick = { editRole = role },
                                label = { Text(role.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Akun Aktif")
                        Switch(checked = editActive, onCheckedChange = { editActive = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveUserRole(target.email, editName, editRole, editActive)
                        editingUser = null
                    },
                    enabled = !isSaving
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
            text = { Text("Akun ${target.email} (${target.userRole.label}) tidak akan bisa login lagi.") },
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

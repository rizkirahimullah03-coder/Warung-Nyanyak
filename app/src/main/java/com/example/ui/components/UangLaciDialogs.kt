package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.DrawerMovementKind
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters

@Composable
fun DrawerInitialModalDialog(
    currentInitialAmount: Long,
    isSaving: Boolean,
    onSave: (amount: Long, note: String) -> Unit,
    onDismiss: () -> Unit,
    dateKey: String = Formatters.todayDateKey(),
    todayDateKey: String = Formatters.todayDateKey(),
    currentNote: String = "",
    isExistingRecord: Boolean = false
) {
    val palette = LocalWarungColors.current
    val isPastDate = dateKey < todayDateKey
    val tomorrowKey = remember(todayDateKey) { Formatters.shiftDateKey(todayDateKey, 1) }
    val dateLabel = remember(dateKey, todayDateKey, tomorrowKey) {
        when (dateKey) {
            todayDateKey -> "Hari Ini • ${Formatters.formatDateIndonesian(dateKey)}"
            tomorrowKey -> "Besok • ${Formatters.formatDateIndonesian(dateKey)}"
            else -> Formatters.formatDateFullIndonesian(dateKey)
        }
    }

    var digits by remember(dateKey, currentInitialAmount) {
        mutableStateOf(if (currentInitialAmount > 0L) currentInitialAmount.toString() else "")
    }
    var note by remember(dateKey, currentNote) {
        mutableStateOf(currentNote)
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pendingPastConfirmAmount by remember { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = if (isPastDate) Icons.Outlined.WarningAmber else Icons.Outlined.AccountBalanceWallet,
                contentDescription = null,
                tint = if (isPastDate) palette.expense else MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column {
                Text(
                    text = if (isExistingRecord) "Ubah Modal Laci" else "Atur Modal Laci",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isPastDate) palette.expenseText else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Uang Laci adalah dana kembalian terpisah. Tidak dihitung sebagai pemasukan, laba, maupun Total Uang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isPastDate) {
                    Surface(
                        color = palette.expenseContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Anda sedang mengubah tanggal yang sudah lewat. Perubahan akan mempengaruhi hitungan Tutup Kas tanggal tersebut dan tercatat di log aktivitas.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.expenseText,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = digits,
                    onValueChange = { raw ->
                        digits = raw.filter { it.isDigit() }.take(11)
                        errorMsg = null
                    },
                    label = { Text("Modal Laci (Rp)") },
                    prefix = { Text("Rp ") },
                    placeholder = { Text("Contoh: 50.000") },
                    visualTransformation = RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_initial_amount_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = {
                        note = it.take(160)
                        errorMsg = null
                    },
                    label = { Text("Catatan (Opsional)") },
                    placeholder = { Text("Contoh: tambah uang receh") },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_initial_note_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = digits.toLongOrNull() ?: 0L
                    if (amount < 0L || amount > 10_000_000_000L) {
                        errorMsg = "Nominal modal laci tidak valid."
                        return@Button
                    }
                    if (isPastDate) {
                        pendingPastConfirmAmount = amount
                    } else {
                        onSave(amount, note.trim())
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("drawer_initial_save_button")
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan Modal")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Batal") }
        }
    )

    pendingPastConfirmAmount?.let { confirmAmt ->
        AlertDialog(
            onDismissRequest = { pendingPastConfirmAmount = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Konfirmasi Ubah Tanggal Lalu") },
            text = {
                Text(
                    text = "Yakin ubah modal laci $dateLabel menjadi ${Formatters.formatRupiah(confirmAmt)}? Perubahan ini tercatat di Log Aktivitas CEO."
                )
            },
            confirmButton = {
                Button(
                    enabled = !isSaving,
                    onClick = {
                        pendingPastConfirmAmount = null
                        onSave(confirmAmt, note.trim())
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("drawer_past_confirm_button")
                ) {
                    Text("Ya, Ubah")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingPastConfirmAmount = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Batal") }
            }
        )
    }
}

@Composable
fun DailyDrawerModalReminderDialog(
    amount: Long,
    sourceDateKey: String?,
    isSaving: Boolean,
    onConfirmYes: () -> Unit,
    onTapEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Outlined.AccountBalanceWallet,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Modal Laci Hari Ini",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Modal laci hari ini ${Formatters.formatRupiah(amount)}, sudah benar?",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = if (!sourceDateKey.isNullOrBlank()) {
                        "Otomatis memakai nilai dari ${Formatters.formatDateIndonesian(sourceDateKey)} karena modal hari ini belum diisi."
                    } else {
                        "Otomatis memakai modal sebelumnya karena modal hari ini belum diisi."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = onConfirmYes,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("drawer_reminder_yes_button")
            ) {
                Text("Ya")
            }
        },
        dismissButton = {
            OutlinedButton(
                enabled = !isSaving,
                onClick = onTapEdit,
                colors = secondaryOutlinedColors(),
                border = secondaryOutlinedBorder(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("drawer_reminder_edit_button")
            ) {
                Text("Ubah")
            }
        }
    )
}

@Composable
fun DrawerMovementDialog(
    kind: DrawerMovementKind,
    isSaving: Boolean,
    onSave: (amount: Long, reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    var digits by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val isAdd = kind == DrawerMovementKind.TAMBAH
    val accent = if (isAdd) palette.income else palette.expense

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = if (isAdd) Icons.Outlined.AddCircleOutline else Icons.Outlined.RemoveCircleOutline,
                contentDescription = null,
                tint = accent
            )
        },
        title = {
            Text(
                text = kind.label,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isAdd) {
                        "Dana tambahan ke laci untuk kembalian. Dicatat lengkap dengan alasan, nama, dan waktu."
                    } else {
                        "Pengambilan dana dari laci. Dicatat lengkap dengan alasan, nama, dan waktu. Tidak masuk laba rugi."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = digits,
                    onValueChange = { raw ->
                        digits = raw.filter { it.isDigit() }.take(11)
                        errorMsg = null
                    },
                    label = { Text("Nominal (Rp)") },
                    prefix = { Text("Rp ") },
                    placeholder = { Text("Contoh: 50.000") },
                    visualTransformation = RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_movement_amount_input")
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it.take(160)
                        errorMsg = null
                    },
                    label = { Text("Alasan (Wajib)") },
                    placeholder = {
                        Text(if (isAdd) "Contoh: Tambah uang receh 5rb" else "Contoh: Ambil setor brankas")
                    },
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_movement_reason_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = digits.toLongOrNull() ?: 0L
                    val cleanedReason = reason.trim()
                    when {
                        amount <= 0L -> errorMsg = "Masukkan nominal lebih dari Rp 0."
                        cleanedReason.isBlank() -> errorMsg = "Alasan wajib diisi."
                        else -> onSave(amount, cleanedReason)
                    }
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = PutihBersih
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("drawer_movement_save_button")
            ) {
                Text(if (isAdd) "Tambah" else "Ambil")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Batal") }
        }
    )
}

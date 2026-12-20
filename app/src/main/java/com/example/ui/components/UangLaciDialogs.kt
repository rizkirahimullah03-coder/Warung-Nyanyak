package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.DrawerMovementKind
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters

@Composable
fun DrawerInitialModalDialog(
    currentInitialAmount: Long,
    isSaving: Boolean,
    onSave: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var digits by remember(currentInitialAmount) {
        mutableStateOf(if (currentInitialAmount > 0L) currentInitialAmount.toString() else "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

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
                text = "Atur Modal Uang Laci Awal",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Uang Laci adalah dana kembalian terpisah. Tidak dihitung sebagai pemasukan maupun laba warung.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = digits,
                    onValueChange = { raw ->
                        digits = raw.filter { it.isDigit() }.take(11)
                        errorMsg = null
                    },
                    label = { Text("Modal Laci Awal (Rp)") },
                    prefix = { Text("Rp ") },
                    placeholder = { Text("Contoh: 200.000") },
                    visualTransformation = DrawerRupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawer_initial_amount_input")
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
                    onSave(amount)
                },
                enabled = !isSaving,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("drawer_initial_save_button")
            ) {
                Text("Simpan Modal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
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
                    visualTransformation = DrawerRupiahVisualTransformation(),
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
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

private class DrawerRupiahVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        if (original.isEmpty()) {
            return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        }
        val numeric = original.toLongOrNull() ?: return TransformedText(text, OffsetMapping.Identity)
        val formatted = Formatters.formatRupiah(numeric, withPrefix = false)
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val safeOffset = offset.coerceIn(0, original.length)
                val digitsFromRight = original.length - safeOffset
                var seen = 0
                for (i in formatted.lastIndex downTo 0) {
                    if (formatted[i].isDigit()) {
                        if (seen == digitsFromRight) return (i + 1).coerceIn(0, formatted.length)
                        seen++
                    }
                }
                return 0
            }

            override fun transformedToOriginal(offset: Int): Int {
                val safeOffset = offset.coerceIn(0, formatted.length)
                val digitsFromRight = formatted.substring(safeOffset).count { it.isDigit() }
                return (original.length - digitsFromRight).coerceIn(0, original.length)
            }
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}

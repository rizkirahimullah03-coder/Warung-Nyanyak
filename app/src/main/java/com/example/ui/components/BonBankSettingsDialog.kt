package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.InvoiceBankSettings
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors

@Composable
fun BonBankSettingsDialog(
    branchLabel: String,
    current: InvoiceBankSettings,
    isSaving: Boolean,
    onSave: (bankName: String, accountNumber: String, accountOwner: String) -> Unit,
    onDismiss: () -> Unit
) {
    var bankName by remember(current.id, current.bankName) {
        mutableStateOf(current.bankName.ifBlank { InvoiceBankSettings.DEFAULT_BANK_NAME })
    }
    var accountNumber by remember(current.id, current.accountNumber) {
        mutableStateOf(current.accountNumber.ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_NUMBER })
    }
    var accountOwner by remember(current.id, current.accountOwner) {
        mutableStateOf(current.accountOwner.ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_OWNER })
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Rekening di Bon", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                if (branchLabel.isNotBlank()) {
                    Text(
                        text = branchLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Informasi ini tampil di kotak rekening pada Nota Warung Nyanyak dan Bon Biasa saat opsi kotak rekening aktif.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { if (it.length <= 80) bankName = it; errorText = null },
                    label = { Text("Nama Bank") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bon_bank_name_input")
                )
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { if (it.length <= 50) accountNumber = it; errorText = null },
                    label = { Text("No. Rekening") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bon_bank_number_input")
                )
                OutlinedTextField(
                    value = accountOwner,
                    onValueChange = { if (it.length <= 100) accountOwner = it; errorText = null },
                    label = { Text("Atas Nama (a/n)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bon_bank_owner_input")
                )
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            bankName = InvoiceBankSettings.DEFAULT_BANK_NAME
                            accountNumber = InvoiceBankSettings.DEFAULT_ACCOUNT_NUMBER
                            accountOwner = InvoiceBankSettings.DEFAULT_ACCOUNT_OWNER
                            errorText = null
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("bon_bank_reset_default_button")
                    ) {
                        Text("Pakai Default BSI Warung Nyanyak")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        bankName.isBlank() -> errorText = "Nama bank wajib diisi."
                        accountNumber.isBlank() -> errorText = "Nomor rekening wajib diisi."
                        accountOwner.isBlank() -> errorText = "Nama pemilik rekening wajib diisi."
                        else -> onSave(bankName.trim(), accountNumber.trim(), accountOwner.trim())
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("bon_bank_save_button")
            ) {
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

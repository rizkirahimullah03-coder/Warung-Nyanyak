package com.example.ui.components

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.InvoiceBankSettings
import com.example.model.SignatureTransform
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import kotlin.math.roundToInt

@Composable
fun BonBankSettingsDialog(
    branchLabel: String,
    current: InvoiceBankSettings,
    isSaving: Boolean,
    onSave: (
        bankName: String,
        accountNumber: String,
        accountOwner: String,
        ownerSignatureBase64: String,
        ownerSignatureLabel: String,
        ownerSignatureScale: Float,
        ownerSignatureOffsetX: Float,
        ownerSignatureOffsetY: Float,
        ownerSignatureRotation: Float
    ) -> Unit,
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
    var signatureBase64 by remember(current.id, current.ownerSignatureBase64) {
        mutableStateOf(current.ownerSignatureBase64)
    }
    var signatureLabel by remember(current.id, current.ownerSignatureLabel) {
        mutableStateOf(current.ownerSignatureLabel)
    }
    var signatureScale by remember(current.id, current.ownerSignatureScale) {
        mutableFloatStateOf(current.defaultSignatureTransform.scale)
    }
    var signatureOffsetX by remember(current.id, current.ownerSignatureOffsetX) {
        mutableFloatStateOf(current.defaultSignatureTransform.offsetX)
    }
    var signatureOffsetY by remember(current.id, current.ownerSignatureOffsetY) {
        mutableFloatStateOf(current.defaultSignatureTransform.offsetY)
    }
    var signatureRotation by remember(current.id, current.ownerSignatureRotation) {
        mutableFloatStateOf(current.defaultSignatureTransform.rotationDeg)
    }
    var showSignaturePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    "Rekening & TTD di Bon",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Draw,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Tanda Tangan Bawaan (TTD)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "Gambar langsung dengan jari, unggah foto (latar putih otomatis transparan & tinta hitam pekat), atau pilih dari koleksi tersimpan. Ukuran bawaan ikut dipakai pada bon berikutnya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                CheckeredSignaturePreviewBox(
                    base64 = signatureBase64,
                    emptyText = "Belum ada TTD bawaan",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = !isSaving,
                        onClick = { showSignaturePicker = true },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_ttd_change_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Draw,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (signatureBase64.isBlank()) "Atur Tanda Tangan" else "Ganti Tanda Tangan", maxLines = 1)
                    }
                    if (signatureBase64.isNotBlank()) {
                        OutlinedButton(
                            enabled = !isSaving,
                            onClick = {
                                signatureBase64 = ""
                                signatureOffsetX = 0f
                                signatureOffsetY = 0f
                                signatureRotation = 0f
                                errorText = null
                            },
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("bon_ttd_remove_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Hapus tanda tangan",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hapus", maxLines = 1)
                        }
                    }
                }

                if (signatureBase64.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Ukuran Bawaan TTD",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${(signatureScale * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = signatureScale,
                            onValueChange = { signatureScale = it.coerceIn(SignatureTransform.MIN_SCALE, SignatureTransform.MAX_SCALE) },
                            valueRange = SignatureTransform.MIN_SCALE..SignatureTransform.MAX_SCALE,
                            modifier = Modifier.testTag("bon_bank_sig_scale_slider")
                        )
                    }
                }

                OutlinedTextField(
                    value = signatureLabel,
                    onValueChange = { if (it.length <= 80) signatureLabel = it; errorText = null },
                    label = { Text("Nama di Bawah TTD (opsional)") },
                    placeholder = { Text(accountOwner.ifBlank { "Pemilik Warung" }) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bon_ttd_label_input")
                )

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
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
                        else -> onSave(
                            bankName.trim(),
                            accountNumber.trim(),
                            accountOwner.trim(),
                            signatureBase64.trim(),
                            signatureLabel.trim(),
                            signatureScale.coerceIn(SignatureTransform.MIN_SCALE, SignatureTransform.MAX_SCALE),
                            signatureOffsetX,
                            signatureOffsetY,
                            signatureRotation
                        )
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

    if (showSignaturePicker) {
        BonSignatureDialog(
            title = "Ganti Tanda Tangan Bawaan",
            defaultLabel = signatureLabel.ifBlank { accountOwner },
            defaultOwnerSignatureBase64 = signatureBase64,
            defaultOwnerSignatureLabel = signatureLabel,
            onSelect = { b64, label ->
                signatureBase64 = b64
                if (label.isNotBlank()) signatureLabel = label
                showSignaturePicker = false
            },
            onDismiss = { showSignaturePicker = false }
        )
    }
}

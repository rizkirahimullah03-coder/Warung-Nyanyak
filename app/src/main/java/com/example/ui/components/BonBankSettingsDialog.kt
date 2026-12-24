package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.InvoiceBankSettings
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.ImageCompressionProfile
import com.example.util.PhotoProcessingException
import com.example.util.ReceiptImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        ownerSignatureLabel: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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
    var isProcessingImage by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val signaturePreviewBitmap = remember(signatureBase64) {
        if (signatureBase64.isBlank()) null else ReceiptImageHelper.decodeBase64ToImageBitmap(signatureBase64)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        errorText = null
        isProcessingImage = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ReceiptImageHelper.compressUriToProfile(
                        context = context,
                        uri = uri,
                        profile = ImageCompressionProfile.MENU
                    )
                }
            }
            isProcessingImage = false
            result.onSuccess { compressed ->
                if (compressed.base64.length > 160_000) {
                    errorText = "Ukuran gambar TTD terlalu besar. Pilih foto yang lebih kecil."
                } else {
                    signatureBase64 = compressed.base64
                }
            }.onFailure { err ->
                errorText = when (err) {
                    is PhotoProcessingException -> err.userMessage
                    else -> "Gagal memuat gambar TTD. Coba foto JPG atau PNG lain."
                }
            }
        }
    }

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

                // Section TTD Pemilik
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
                        text = "Tanda Tangan Pemilik (TTD)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "Upload foto atau PNG TTD pemilik (latar putih/transparan disarankan). Otomatis tampil di Nota Warung Nyanyak (hitam putih) dan Bon Biasa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isProcessingImage -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text(
                                        "Memproses TTD...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF5D504C)
                                    )
                                }
                            }
                            signaturePreviewBitmap != null -> {
                                Image(
                                    bitmap = signaturePreviewBitmap,
                                    contentDescription = "Pratinjau tanda tangan pemilik",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            else -> {
                                Text(
                                    text = "Belum ada TTD pemilik",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8A7D78)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = !isProcessingImage && !isSaving,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_ttd_upload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (signatureBase64.isBlank()) "Upload TTD" else "Ganti TTD", maxLines = 1)
                    }
                    if (signatureBase64.isNotBlank()) {
                        OutlinedButton(
                            enabled = !isProcessingImage && !isSaving,
                            onClick = {
                                signatureBase64 = ""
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
                            signatureLabel.trim()
                        )
                    }
                },
                enabled = !isSaving && !isProcessingImage,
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

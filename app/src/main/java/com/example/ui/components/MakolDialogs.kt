package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.FeeInputMode
import com.example.model.MakolFeeSettings
import com.example.model.MakolPlatformFeeRule
import com.example.model.MakolPlatformKey
import com.example.model.MakolQueueOrder
import com.example.ui.theme.LocalWarungColors
import com.example.util.Formatters

@Composable
fun MakolCancelOrderDialog(
    order: MakolQueueOrder,
    isSaving: Boolean,
    onConfirmCancel: (reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    var reason by remember(order.id) { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Batalkan Pesanan ${order.platform}?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val orderTag = if (order.orderNumber.isNotBlank()) " #${order.orderNumber}" else ""
                Text(
                    text = "Pesanan ${order.platform}$orderTag (${Formatters.formatRupiah(order.netAmount)}).",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (order.hasRecordedTransaction) {
                    Surface(
                        color = palette.expenseContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.expenseText.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Pesanan ini sudah tercatat ke Saldo Platform. Pembatalan akan OTOMATIS membalik pencatatan sebesar ${Formatters.formatRupiah(order.netAmount)}.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.expenseText,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it.take(180)
                        showError = false
                    },
                    label = { Text("Alasan pembatalan (wajib)") },
                    placeholder = { Text("Contoh: Driver batal / stok habis") },
                    isError = showError,
                    supportingText = if (showError) {
                        { Text("Tuliskan alasan pembatalan terlebih dahulu.") }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("makol_cancel_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = {
                    val cleaned = reason.trim()
                    if (cleaned.isBlank()) {
                        showError = true
                        return@Button
                    }
                    onConfirmCancel(cleaned)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("makol_confirm_cancel_button")
            ) {
                Text("Ya, Batalkan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Kembali")
            }
        }
    )
}

@Composable
fun MakolFeeSettingsDialog(
    currentSettings: MakolFeeSettings,
    isSaving: Boolean,
    onSave: (Map<String, MakolPlatformFeeRule>) -> Unit,
    onDismiss: () -> Unit
) {
    val platforms = remember {
        listOf(
            MakolPlatformKey.GRAB.canonicalName,
            MakolPlatformKey.GOFOOD.canonicalName,
            MakolPlatformKey.SHOPEEFOOD.canonicalName
        )
    }
    val modeMap = remember(currentSettings) {
        mutableStateMapOf<String, FeeInputMode>().apply {
            platforms.forEach { p -> put(p, currentSettings.ruleFor(p).feeMode) }
        }
    }
    val valueMap = remember(currentSettings) {
        mutableStateMapOf<String, String>().apply {
            platforms.forEach { p -> put(p, currentSettings.ruleFor(p).feeValue.toString()) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Potongan Otomatis Platform",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Potongan ini otomatis terisi saat mencatat pesanan Makol di cabang ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                platforms.forEachIndexed { idx, plat ->
                    if (idx > 0) HorizontalDivider()
                    val brandColor = Color(MakolPlatformKey.fromRaw(plat).brandColorHex)
                    val mode = modeMap[plat] ?: FeeInputMode.PERSEN
                    val rawVal = valueMap[plat].orEmpty()

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = plat,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = brandColor
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = mode == FeeInputMode.PERSEN,
                                onClick = { modeMap[plat] = FeeInputMode.PERSEN },
                                label = { Text("Persen %") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            FilterChip(
                                selected = mode == FeeInputMode.NOMINAL,
                                onClick = { modeMap[plat] = FeeInputMode.NOMINAL },
                                label = { Text("Nominal Rp") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                        OutlinedTextField(
                            value = rawVal,
                            onValueChange = { v -> valueMap[plat] = v.filter(Char::isDigit).take(9) },
                            label = {
                                Text(if (mode == FeeInputMode.PERSEN) "Persentase (%)" else "Potongan tetap (Rp)")
                            },
                            suffix = if (mode == FeeInputMode.PERSEN) { { Text("%") } } else null,
                            prefix = if (mode == FeeInputMode.NOMINAL) { { Text("Rp ") } } else null,
                            singleLine = true,
                            visualTransformation = if (mode == FeeInputMode.NOMINAL) {
                                RupiahVisualTransformation()
                            } else {
                                androidx.compose.ui.text.input.VisualTransformation.None
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    val rules = platforms.associateWith { plat ->
                        val mode = modeMap[plat] ?: FeeInputMode.PERSEN
                        val value = valueMap[plat]?.toLongOrNull()?.let {
                            if (mode == FeeInputMode.PERSEN) it.coerceIn(0L, 100L) else it.coerceAtLeast(0L)
                        } ?: 0L
                        MakolPlatformFeeRule(platform = plat, feeMode = mode, feeValue = value)
                    }
                    onSave(rules)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal")
            }
        }
    )
}

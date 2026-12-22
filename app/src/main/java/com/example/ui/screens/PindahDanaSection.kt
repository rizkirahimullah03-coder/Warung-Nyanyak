package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.InterBranchTransfer
import com.example.model.PaymentMethod
import com.example.model.WarungTransaction
import androidx.compose.material3.OutlinedButton
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PindahDanaSection(
    nonLabaTransactions: List<WarungTransaction>,
    isSaving: Boolean,
    onTransfer: (
        from: PaymentMethod,
        to: PaymentMethod,
        amount: Long,
        note: String,
        dateKey: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onPersonalCash: (
        isDeposit: Boolean,
        wallet: PaymentMethod,
        amount: Long,
        note: String,
        dateKey: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onPrintTransaction: (WarungTransaction) -> Unit,
    onDeleteTransaction: (WarungTransaction) -> Unit,
    canTransferBetweenBranches: Boolean = false,
    interBranchTransfers: List<InterBranchTransfer> = emptyList(),
    onOpenInterBranchTransfer: (() -> Unit)? = null,
    onSettleInterBranchTransfer: ((InterBranchTransfer) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    var modeTransfer by remember { mutableStateOf(true) }

    // Form pindah dana (mendukung Tunai, QRIS, Rekening, dan Pencairan Saldo Platform)
    var fromWallet by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var toWallet by remember { mutableStateOf(PaymentMethod.TRANSFER) }
    var transferDigits by remember { mutableStateOf("") }
    var transferNote by remember { mutableStateOf("") }

    // Form uang pribadi
    var isDeposit by remember { mutableStateOf(false) } // false = Ambil Pribadi, true = Setor Pribadi
    var personalWallet by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var personalDigits by remember { mutableStateOf("") }
    var personalNote by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = palette.infoContainer,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.info.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = palette.infoText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pindah dana antar dompet (termasuk pencairan Saldo Platform ke Rekening) maupun setoran/pengambilan pribadi TIDAK dihitung dalam Laba Rugi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (canTransferBetweenBranches && onOpenInterBranchTransfer != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Transfer Antar Cabang",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Pinjaman uang/barang antar cabang (tidak masuk laba rugi)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = onOpenInterBranchTransfer,
                                modifier = Modifier.testTag("open_transfer_cabang_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Transfer")
                            }
                        }
                        val unsettled = interBranchTransfers.filter { !it.settled }
                        if (unsettled.isNotEmpty()) {
                            unsettled.take(5).forEach { tr ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${tr.fromCabangName} → ${tr.toCabangName}",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                                            )
                                            Text(
                                                text = "${Formatters.formatRupiah(tr.amount)} • ${tr.reason}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (onSettleInterBranchTransfer != null) {
                                            OutlinedButton(onClick = { onSettleInterBranchTransfer(tr) }) {
                                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Lunasi")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = modeTransfer,
                    onClick = { modeTransfer = true },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = PutihBersih
                    )
                ) {
                    Text("Pindah & Cairkan")
                }
                SegmentedButton(
                    selected = !modeTransfer,
                    onClick = { modeTransfer = false },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = PutihBersih
                    )
                ) {
                    Text("Uang Pribadi")
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (modeTransfer) {
                        Text(
                            text = "Pindah Dana / Pencairan Platform",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        AssistChip(
                            onClick = {
                                fromWallet = PaymentMethod.SALDO_PLATFORM
                                toWallet = PaymentMethod.TRANSFER
                                if (transferNote.isBlank()) {
                                    transferNote = "Pencairan dana Makol"
                                }
                            },
                            label = {
                                Text("Pintasan: Cairkan Saldo Platform → Rekening", color = palette.gold)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.DeliveryDining,
                                    contentDescription = null,
                                    tint = palette.gold,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(containerColor = palette.goldContainer),
                            border = BorderStroke(1.dp, palette.goldAccent.copy(alpha = 0.6f))
                        )

                        Text("Dari Dompet:", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaymentMethod.entries.forEach { m ->
                                FilterChip(
                                    selected = fromWallet == m,
                                    onClick = { fromWallet = m },
                                    label = { Text(m.walletTitle) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }

                        Text("Ke Dompet Tujuan:", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaymentMethod.entries.forEach { m ->
                                FilterChip(
                                    selected = toWallet == m,
                                    onClick = { toWallet = m },
                                    label = { Text(m.walletTitle) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = PutihBersih
                                    )
                                )
                            }
                        }

                        val transferAmtPreview = transferDigits.toLongOrNull() ?: 0L
                        val transferWords = remember(transferAmtPreview) {
                            Formatters.numberToIndonesianWords(transferAmtPreview)
                        }
                        OutlinedTextField(
                            value = transferDigits,
                            onValueChange = { transferDigits = it.filter { c -> c.isDigit() }.take(12).trimStart('0') },
                            label = { Text("Nominal Pindah Dana (Rp)") },
                            prefix = { Text("Rp ") },
                            visualTransformation = com.example.ui.components.RupiahVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            supportingText = if (transferWords.isNotEmpty()) {
                                {
                                    Text(
                                        text = transferWords,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("transfer_amount_words")
                                    )
                                }
                            } else null,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_amount_input")
                        )

                        OutlinedTextField(
                            value = transferNote,
                            onValueChange = { transferNote = it.take(150) },
                            label = { Text("Catatan (Opsional)") },
                            placeholder = { Text("Misal: Cairkan GoFood atau setor tunai ke bank") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        val amt = transferDigits.toLongOrNull() ?: 0L
                        Button(
                            onClick = {
                                onTransfer(fromWallet, toWallet, amt, transferNote, Formatters.todayDateKey()) {
                                    transferDigits = ""
                                    transferNote = ""
                                }
                            },
                            enabled = !isSaving && amt > 0L && fromWallet != toWallet,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("save_transfer_button")
                        ) {
                            Icon(Icons.Outlined.SwapHoriz, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("SIMPAN PINDAH DANA", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    } else {
                        Text(
                            text = "Catat Uang Pribadi (Prive)",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !isDeposit,
                                onClick = { isDeposit = false },
                                label = { Text("Pengambilan (-)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = PutihBersih
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = isDeposit,
                                onClick = { isDeposit = true },
                                label = { Text("Setoran (+)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.income,
                                    selectedLabelColor = PutihBersih
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text("Dompet:", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaymentMethod.operationalMethods.forEach { m ->
                                FilterChip(
                                    selected = personalWallet == m,
                                    onClick = { personalWallet = m },
                                    label = { Text(m.walletTitle) }
                                )
                            }
                        }

                        val personalAmtPreview = personalDigits.toLongOrNull() ?: 0L
                        val personalWords = remember(personalAmtPreview) {
                            Formatters.numberToIndonesianWords(personalAmtPreview)
                        }
                        OutlinedTextField(
                            value = personalDigits,
                            onValueChange = { personalDigits = it.filter { c -> c.isDigit() }.take(12).trimStart('0') },
                            label = { Text("Nominal (Rp)") },
                            prefix = { Text("Rp ") },
                            visualTransformation = com.example.ui.components.RupiahVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            supportingText = if (personalWords.isNotEmpty()) {
                                {
                                    Text(
                                        text = personalWords,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else null,
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("personal_amount_input")
                        )

                        OutlinedTextField(
                            value = personalNote,
                            onValueChange = { personalNote = it.take(150) },
                            label = { Text("Catatan (Opsional)") },
                            placeholder = { Text("Contoh: Ambil uang belanja keperluan rumah") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        val amt = personalDigits.toLongOrNull() ?: 0L
                        Button(
                            onClick = {
                                onPersonalCash(isDeposit, personalWallet, amt, personalNote, Formatters.todayDateKey()) {
                                    personalDigits = ""
                                    personalNote = ""
                                }
                            },
                            enabled = !isSaving && amt > 0L,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDeposit) palette.income else MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("save_personal_button")
                        ) {
                            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isDeposit) "SIMPAN SETORAN PRIBADI" else "SIMPAN PENGAMBILAN PRIBADI",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Riwayat Pindah Dana & Pribadi (${nonLabaTransactions.size})",
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (nonLabaTransactions.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada catatan pindah dana atau uang pribadi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(nonLabaTransactions.take(25), key = { it.id }) { tx ->
                TransactionRowCard(
                    transaction = tx,
                    canEditOrDelete = true,
                    canDeletePermanently = false,
                    showPrintAction = true,
                    onEdit = {},
                    onDelete = { onDeleteTransaction(tx) },
                    onPrint = { onPrintTransaction(tx) }
                )
            }
        }
    }
}

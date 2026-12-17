package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SwapHoriz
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
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.WarungTransaction
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.HijauPemasukan
import com.example.ui.theme.MerahLembut
import com.example.ui.theme.MerahUtama
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters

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
    onDeleteTransaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var modeTransfer by remember { mutableStateOf(true) }

    // Form pindah dana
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
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pindah dana antar dompet maupun setoran/pengambilan pribadi langsung mengubah saldo dompet, dan TIDAK dihitung dalam Laba Rugi warung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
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
                        activeContainerColor = MerahUtama,
                        activeContentColor = PutihBersih
                    )
                ) {
                    Text("Pindah Dana")
                }
                SegmentedButton(
                    selected = !modeTransfer,
                    onClick = { modeTransfer = false },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MerahUtama,
                        activeContentColor = PutihBersih
                    )
                ) {
                    Text("Uang Pribadi")
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PutihBersih),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (modeTransfer) {
                        Text(
                            text = "Pindah Dana Antar Dompet",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text("Dari Dompet:", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentMethod.entries.forEach { m ->
                                FilterChip(
                                    selected = fromWallet == m,
                                    onClick = { fromWallet = m },
                                    label = { Text(m.walletTitle) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MerahLembut,
                                        selectedLabelColor = MerahUtama
                                    )
                                )
                            }
                        }

                        Text("Ke Dompet Tujuan:", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentMethod.entries.forEach { m ->
                                FilterChip(
                                    selected = toWallet == m,
                                    onClick = { toWallet = m },
                                    label = { Text(m.walletTitle) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MerahUtama,
                                        selectedLabelColor = PutihBersih
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = transferDigits,
                            onValueChange = { transferDigits = it.filter { c -> c.isDigit() }.take(11) },
                            label = { Text("Nominal Pindah Dana (Rp)") },
                            prefix = { Text("Rp ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_amount_input")
                        )

                        OutlinedTextField(
                            value = transferNote,
                            onValueChange = { transferNote = it.take(150) },
                            label = { Text("Catatan (Opsional)") },
                            placeholder = { Text("Misal: Setor uang tunai laci ke bank") },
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
                            colors = ButtonDefaults.buttonColors(containerColor = MerahUtama),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("save_transfer_button")
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null)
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
                                label = { Text("Pengambilan Pribadi (-)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MerahUtama,
                                    selectedLabelColor = PutihBersih
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = isDeposit,
                                onClick = { isDeposit = true },
                                label = { Text("Setoran Pribadi (+)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = HijauPemasukan,
                                    selectedLabelColor = PutihBersih
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text("Dompet:", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PaymentMethod.entries.forEach { m ->
                                FilterChip(
                                    selected = personalWallet == m,
                                    onClick = { personalWallet = m },
                                    label = { Text(m.walletTitle) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = personalDigits,
                            onValueChange = { personalDigits = it.filter { c -> c.isDigit() }.take(11) },
                            label = { Text("Nominal (Rp)") },
                            prefix = { Text("Rp ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                                containerColor = if (isDeposit) HijauPemasukan else MerahUtama
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("save_personal_button")
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null)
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
                    color = PutihBersih,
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
                    showActions = true,
                    onEdit = {},
                    onDelete = { onDeleteTransaction(tx.id) },
                    onPrint = { onPrintTransaction(tx) }
                )
            }
        }
    }
}

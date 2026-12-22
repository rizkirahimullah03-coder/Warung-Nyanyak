package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.Cabang
import com.example.model.InterBranchTransfer
import com.example.model.PaymentMethod
import com.example.model.TransferItemKind
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransferAntarCabangDialog(
    cabangList: List<Cabang>,
    existingTransfers: List<InterBranchTransfer>,
    initialFromCabangId: String? = null,
    isBusy: Boolean = false,
    onCreateTransfer: (
        fromCabang: Cabang,
        toCabang: Cabang,
        fromWallet: PaymentMethod,
        toWallet: PaymentMethod,
        itemKind: TransferItemKind,
        amount: Long,
        reason: String,
        dateKey: String
    ) -> Unit,
    onSettleTransfer: (InterBranchTransfer) -> Unit,
    onDismiss: () -> Unit
) {
    val activeBranches = remember(cabangList) {
        cabangList.filter { it.aktif }.ifEmpty { cabangList }
    }
    var fromBranch by remember(activeBranches, initialFromCabangId) {
        mutableStateOf(
            activeBranches.firstOrNull { it.effectiveId == initialFromCabangId }
                ?: activeBranches.firstOrNull()
        )
    }
    var toBranch by remember(activeBranches, fromBranch) {
        mutableStateOf(
            activeBranches.firstOrNull { it.effectiveId != fromBranch?.effectiveId }
                ?: activeBranches.getOrNull(1)
        )
    }
    var fromWallet by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var toWallet by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var itemKind by remember { mutableStateOf(TransferItemKind.UANG) }
    var amountText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var dateKey by remember { mutableStateOf(Formatters.todayDateKey()) }
    var formError by remember { mutableStateOf<String?>(null) }

    var fromMenuExpanded by remember { mutableStateOf(false) }
    var toMenuExpanded by remember { mutableStateOf(false) }

    val walletOptions = remember {
        listOf(
            PaymentMethod.TUNAI,
            PaymentMethod.TRANSFER,
            PaymentMethod.QRIS,
            PaymentMethod.SALDO_PLATFORM,
            PaymentMethod.UANG_LACI
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 720.dp)
                .testTag("transfer_cabang_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.AutoMirrored.Outlined.CompareArrows,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Transfer Antar Cabang",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tidak dihitung pemasukan/pengeluaran atau laba",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeBranches.size < 2) {
                        Text(
                            text = "Tambahkan minimal 2 cabang aktif untuk melakukan transfer antar cabang.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        ExposedDropdownMenuBox(
                            expanded = fromMenuExpanded,
                            onExpandedChange = { fromMenuExpanded = !fromMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = fromBranch?.displayName.orEmpty(),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Dari Cabang (Pengirim)") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fromMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("transfer_from_cabang_field")
                            )
                            ExposedDropdownMenu(
                                expanded = fromMenuExpanded,
                                onDismissRequest = { fromMenuExpanded = false }
                            ) {
                                activeBranches.forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text(b.displayName) },
                                        onClick = {
                                            fromBranch = b
                                            if (toBranch?.effectiveId == b.effectiveId) {
                                                toBranch = activeBranches.firstOrNull { it.effectiveId != b.effectiveId }
                                            }
                                            fromMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        ExposedDropdownMenuBox(
                            expanded = toMenuExpanded,
                            onExpandedChange = { toMenuExpanded = !toMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = toBranch?.displayName.orEmpty(),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Ke Cabang (Penerima)") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = toMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("transfer_to_cabang_field")
                            )
                            ExposedDropdownMenu(
                                expanded = toMenuExpanded,
                                onDismissRequest = { toMenuExpanded = false }
                            ) {
                                activeBranches.filter { it.effectiveId != fromBranch?.effectiveId }.forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text(b.displayName) },
                                        onClick = {
                                            toBranch = b
                                            toMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Text("Jenis Transfer", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TransferItemKind.entries.forEach { kind ->
                                FilterChip(
                                    selected = itemKind == kind,
                                    onClick = { itemKind = kind },
                                    label = { Text(kind.label) },
                                    modifier = Modifier.testTag("transfer_kind_${kind.value.lowercase()}")
                                )
                            }
                        }

                        Text("Dompet Pengirim", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            walletOptions.forEach { w ->
                                FilterChip(
                                    selected = fromWallet == w,
                                    onClick = { fromWallet = w },
                                    label = { Text(w.label) }
                                )
                            }
                        }

                        Text("Dompet Penerima", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            walletOptions.forEach { w ->
                                FilterChip(
                                    selected = toWallet == w,
                                    onClick = { toWallet = w },
                                    label = { Text(w.label) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = amountText,
                            onValueChange = {
                                amountText = it.filter { ch -> ch.isDigit() }.take(12).trimStart('0')
                                formError = null
                            },
                            label = { Text("Nominal (Rp) *") },
                            prefix = { Text("Rp ") },
                            visualTransformation = RupiahVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            supportingText = {
                                val v = amountText.toLongOrNull() ?: 0L
                                if (v > 0L) Text(Formatters.numberToIndonesianWords(v))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_amount_input")
                        )

                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it; formError = null },
                            label = { Text("Alasan / Keterangan *") },
                            placeholder = { Text("Mis. Pinjam modal belanja bahan") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_reason_input")
                        )

                        OutlinedTextField(
                            value = dateKey,
                            onValueChange = { dateKey = it },
                            label = { Text("Tanggal (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (formError != null) {
                            Text(
                                text = formError!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Button(
                            onClick = {
                                val from = fromBranch
                                val to = toBranch
                                val amount = amountText.toLongOrNull() ?: 0L
                                val cleanReason = reason.trim()
                                when {
                                    from == null || to == null || from.effectiveId == to.effectiveId ->
                                        formError = "Pilih dua cabang yang berbeda."
                                    amount <= 0L ->
                                        formError = "Nominal transfer harus lebih dari 0."
                                    cleanReason.isBlank() ->
                                        formError = "Tuliskan alasan transfer."
                                    else -> {
                                        onCreateTransfer(
                                            from,
                                            to,
                                            fromWallet,
                                            toWallet,
                                            itemKind,
                                            amount,
                                            cleanReason,
                                            dateKey.ifBlank { Formatters.todayDateKey() }
                                        )
                                        amountText = ""
                                        reason = ""
                                    }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_submit_button")
                        ) {
                            Text("Catat Transfer Antar Cabang")
                        }
                    }

                    if (existingTransfers.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider()
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Riwayat Pinjaman / Transfer Antar Cabang",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        existingTransfers.forEach { tr ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${tr.fromCabangName} → ${tr.toCabangName}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    color = if (tr.settled) {
                                                        MaterialTheme.colorScheme.secondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.errorContainer
                                                    },
                                                    shape = RoundedCornerShape(6.dp)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (tr.settled) "Lunas" else "Belum Lunas",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (tr.settled) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onErrorContainer
                                                }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${Formatters.formatRupiah(tr.amount)} • ${tr.itemKindEnum.label} • ${tr.fromWallet} → ${tr.toWallet}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${tr.reason} • ${Formatters.formatDateIndonesian(tr.dateKey)} (${tr.actorName})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!tr.settled) {
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedButton(
                                            onClick = { onSettleTransfer(tr) },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .align(Alignment.End)
                                                .testTag("transfer_settle_${tr.id}")
                                        ) {
                                            Icon(
                                                Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.height(16.dp)
                                            )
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
}

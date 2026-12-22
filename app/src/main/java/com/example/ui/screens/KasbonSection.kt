package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.unit.sp
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.PaymentMethod
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KasbonSection(
    debts: List<DebtRecord>,
    isSaving: Boolean,
    onAddDebt: (
        kind: DebtKind,
        personName: String,
        phone: String,
        totalAmount: Long,
        dueDateKey: String,
        note: String,
        moveCashNow: Boolean,
        wallet: PaymentMethod,
        onSuccess: () -> Unit
    ) -> Unit,
    onRecordPayment: (
        debt: DebtRecord,
        amount: Long,
        method: PaymentMethod,
        note: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteDebt: (DebtRecord) -> Unit,
    onPrintDebt: (DebtRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    var kindFilter by remember { mutableStateOf<DebtKind?>(null) }
    var showSettled by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var payingDebt by remember { mutableStateOf<DebtRecord?>(null) }
    var deletingDebt by remember { mutableStateOf<DebtRecord?>(null) }

    val totalPiutangBelum = remember(debts) {
        debts.filter { !it.settled && (it.debtKind == DebtKind.PIUTANG_PELANGGAN || it.debtKind == DebtKind.KASBON_KARYAWAN) }
            .sumOf { it.remainingAmount }
    }
    val totalUtangBelum = remember(debts) {
        debts.filter { !it.settled && it.debtKind == DebtKind.UTANG_PEMASOK }
            .sumOf { it.remainingAmount }
    }

    val filteredDebts = remember(debts, kindFilter, showSettled) {
        debts.filter { d ->
            val matchKind = kindFilter == null || d.debtKind == kindFilter
            val matchSettled = d.settled == showSettled
            matchKind && matchSettled
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = palette.incomeContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Piutang & Kasbon", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = Formatters.formatRupiah(totalPiutangBelum),
                            style = rupiahTextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            color = palette.incomeText,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Surface(
                    color = palette.expenseContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Utang Pemasok", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = Formatters.formatRupiah(totalUtangBelum),
                            style = rupiahTextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            color = palette.expenseText,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("add_debt_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Catat Kasbon / Utang", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showSettled,
                        onClick = { showSettled = false },
                        label = { Text("Belum Lunas") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = PutihBersih
                        )
                    )
                    FilterChip(
                        selected = showSettled,
                        onClick = { showSettled = true },
                        label = { Text("Sudah Lunas") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.income,
                            selectedLabelColor = PutihBersih
                        )
                    )
                    FilterChip(
                        selected = kindFilter == null,
                        onClick = { kindFilter = null },
                        label = { Text("Semua Jenis") }
                    )
                    DebtKind.entries.forEach { k ->
                        FilterChip(
                            selected = kindFilter == k,
                            onClick = { kindFilter = if (kindFilter == k) null else k },
                            label = { Text(k.label) }
                        )
                    }
                }
                Text(
                    text = "Catatan: Saldo kas hanya berubah saat uang benar-benar berpindah (kasbon cair / cicilan dibayar).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (filteredDebts.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (showSettled) "Belum ada catatan yang lunas." else "Belum ada catatan kasbon atau utang yang belum lunas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredDebts, key = { it.id }) { debt ->
                DebtItemCard(
                    debt = debt,
                    onPayClick = { payingDebt = debt },
                    onPrintClick = { onPrintDebt(debt) },
                    onDeleteClick = { deletingDebt = debt }
                )
            }
        }
    }

    if (showAddDialog) {
        AddDebtDialog(
            isSaving = isSaving,
            onConfirm = { kind, person, phone, amount, dueKey, note, moveCashNow, wallet ->
                onAddDebt(kind, person, phone, amount, dueKey, note, moveCashNow, wallet) {
                    showAddDialog = false
                }
            },
            onDismiss = { showAddDialog = false }
        )
    }

    payingDebt?.let { debt ->
        DebtPaymentDialog(
            debt = debt,
            isSaving = isSaving,
            onConfirm = { amount, method, note ->
                onRecordPayment(debt, amount, method, note) {
                    payingDebt = null
                }
            },
            onDismiss = { payingDebt = null }
        )
    }

    deletingDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { deletingDebt = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Hapus Catatan Ini?") },
            text = { Text("Hapus catatan ${debt.debtKind.label} atas nama ${debt.personName}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDebt(debt)
                        deletingDebt = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deletingDebt = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun DebtItemCard(
    debt: DebtRecord,
    onPayClick: () -> Unit,
    onPrintClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val palette = LocalWarungColors.current
    val progress = if (debt.totalAmount > 0L) {
        (debt.paidAmount.toFloat() / debt.totalAmount.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val payments = remember(debt.paymentsJson) { debt.parsePayments() }
    val todayKey = Formatters.todayDateKey()
    val isOverdue = !debt.settled && debt.dueDateKey.isNotBlank() && debt.dueDateKey < todayKey

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = debt.debtKind.label,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = if (debt.settled) palette.incomeContainer else palette.expenseContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (debt.settled) "LUNAS" else "BELUM LUNAS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (debt.settled) palette.incomeText else palette.expenseText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                IconButton(onClick = onPrintClick) {
                    Icon(Icons.Outlined.Print, contentDescription = "Cetak nota kasbon", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus kasbon", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Text(
                text = debt.personName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            if (debt.phone.isNotBlank()) {
                Text(
                    text = "HP/WA: ${debt.phone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (debt.dueDateKey.isNotBlank()) {
                Text(
                    text = "Jatuh tempo: ${Formatters.formatDateIndonesian(debt.dueDateKey)}${if (isOverdue) " (Lewat tempo!)" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isOverdue) palette.expenseText else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total", style = MaterialTheme.typography.labelSmall)
                    Text(Formatters.formatRupiah(debt.totalAmount), style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                }
                Column {
                    Text("Dibayar", style = MaterialTheme.typography.labelSmall)
                    Text(Formatters.formatRupiah(debt.paidAmount), style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = palette.incomeText)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Sisa", style = MaterialTheme.typography.labelSmall)
                    Text(
                        Formatters.formatRupiah(debt.remainingAmount),
                        style = rupiahTextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        color = if (debt.settled) palette.incomeText else palette.expenseText
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = if (debt.settled) palette.income else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            if (debt.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Catatan: ${debt.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (payments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Riwayat Cicilan (${payments.size}x):", style = MaterialTheme.typography.labelMedium)
                payments.forEach { p ->
                    Text(
                        text = "• ${Formatters.formatDateIndonesian(p.dateKey)}: ${Formatters.formatRupiah(p.amount)} (${p.paymentMethod}) — ${p.recordedByName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!debt.settled) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onPayClick,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.income),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = palette.incomeText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Catat Cicilan / Pelunasan", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddDebtDialog(
    isSaving: Boolean,
    onConfirm: (
        kind: DebtKind,
        personName: String,
        phone: String,
        totalAmount: Long,
        dueDateKey: String,
        note: String,
        moveCashNow: Boolean,
        wallet: PaymentMethod
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var kind by remember { mutableStateOf(DebtKind.PIUTANG_PELANGGAN) }
    var personName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var amountDigits by remember { mutableStateOf("") }
    var dueDateKey by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var moveCashNow by remember { mutableStateOf(true) }
    var wallet by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Catat Kasbon / Utang", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DebtKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = { kind = k },
                            label = { Text(k.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = PutihBersih
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it.take(80) },
                    label = { Text("Nama Orang / Pemasok / Karyawan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(30) },
                    label = { Text("No. HP / WhatsApp (Opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountDigits,
                    onValueChange = { amountDigits = it.filter { c -> c.isDigit() }.take(12).trimStart('0') },
                    label = { Text("Nominal Total (Rp)") },
                    prefix = { Text("Rp ") },
                    visualTransformation = com.example.ui.components.RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (dueDateKey.isBlank()) "Pilih Jatuh Tempo (Opsional)"
                        else "Tempo: ${Formatters.formatDateIndonesian(dueDateKey)}"
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Catatan (Opsional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (kind == DebtKind.KASBON_KARYAWAN) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Uang kas diserahkan sekarang?", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Jika aktif, saldo dompet langsung berkurang.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = moveCashNow, onCheckedChange = { moveCashNow = it })
                    }
                    if (moveCashNow) {
                        Text("Dibayar dari:", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PaymentMethod.operationalMethods.forEach { m ->
                                FilterChip(
                                    selected = wallet == m,
                                    onClick = { wallet = m },
                                    label = { Text(m.walletTitle) }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Saldo kas tidak berubah saat mencatat bon/utang baru, dan hanya berubah ketika cicilan diterima/dibayar.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountDigits.toLongOrNull() ?: 0L
                    if (personName.isNotBlank() && amt > 0L) {
                        onConfirm(kind, personName, phone, amt, dueDateKey, note, moveCashNow, wallet)
                    }
                },
                enabled = !isSaving && personName.isNotBlank() && (amountDigits.toLongOrNull() ?: 0L) > 0L,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { dueDateKey = Formatters.dateKeyFromMillis(it) }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Batal") } }
        ) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DebtPaymentDialog(
    debt: DebtRecord,
    isSaving: Boolean,
    onConfirm: (amount: Long, method: PaymentMethod, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    val remaining = debt.remainingAmount
    var amountDigits by remember { mutableStateOf(remaining.toString()) }
    var method by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Catat Cicilan / Pelunasan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${debt.personName} • Sisa: ${Formatters.formatRupiah(remaining)}")
                OutlinedTextField(
                    value = amountDigits,
                    onValueChange = { amountDigits = it.filter { c -> c.isDigit() }.take(12).trimStart('0') },
                    label = { Text("Nominal Dibayar (Rp)") },
                    prefix = { Text("Rp ") },
                    visualTransformation = com.example.ui.components.RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (DebtKind.fromRaw(debt.kind) == DebtKind.UTANG_PEMASOK) "Dibayar dari:" else "Masuk ke dompet:",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PaymentMethod.operationalMethods.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.walletTitle) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    label = { Text("Catatan Cicilan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amt = amountDigits.toLongOrNull() ?: 0L
            Button(
                onClick = { if (amt in 1L..remaining) onConfirm(amt, method, note) },
                enabled = !isSaving && amt in 1L..remaining,
                colors = ButtonDefaults.buttonColors(containerColor = palette.income)
            ) { Text("Simpan Pembayaran") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

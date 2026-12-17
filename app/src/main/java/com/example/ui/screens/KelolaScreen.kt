package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CashClosingRecord
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.WarungCategory
import com.example.model.WarungTransaction
import com.example.ui.theme.HijauPemasukan
import com.example.ui.theme.MerahUtama
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters

enum class KelolaSubTab(val label: String) {
    TUTUP_KAS("Tutup Kas"),
    KASBON("Kasbon & Utang"),
    PINDAH_PRIBADI("Pindah & Pribadi"),
    KATEGORI("Kategori")
}

@Composable
fun KelolaScreen(
    selectedTab: KelolaSubTab,
    onSelectTab: (KelolaSubTab) -> Unit,
    todayTunaiInOut: Pair<Long, Long>,
    cashClosings: List<CashClosingRecord>,
    debts: List<DebtRecord>,
    allTransactions: List<WarungTransaction>,
    categories: List<WarungCategory>,
    isSaving: Boolean,
    onSaveCashClosing: (
        dateKey: String,
        openingCash: Long,
        cashInToday: Long,
        cashOutToday: Long,
        actualCash: Long,
        note: String
    ) -> Unit,
    onPrintCashClosing: (CashClosingRecord) -> Unit,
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
    onRecordDebtPayment: (
        debt: DebtRecord,
        amount: Long,
        method: PaymentMethod,
        note: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteDebt: (String) -> Unit,
    onPrintDebt: (DebtRecord) -> Unit,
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
    onAddCategory: (String, TransactionType) -> Unit,
    onUpdateCategory: (categoryId: String, newName: String, hidden: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val nonLabaTx = remember(allTransactions) {
        allTransactions.filter {
            !it.softDeleted &&
                (it.entryKindEnum == EntryKind.PINDAH_DANA || it.entryKindEnum == EntryKind.PRIBADI)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = PutihBersih,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KelolaSubTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MerahUtama,
                            selectedLabelColor = PutihBersih
                        ),
                        modifier = Modifier.testTag("kelola_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (selectedTab) {
            KelolaSubTab.TUTUP_KAS -> TutupKasSection(
                todayDateKey = Formatters.todayDateKey(),
                cashInToday = todayTunaiInOut.first,
                cashOutToday = todayTunaiInOut.second,
                history = cashClosings,
                isSaving = isSaving,
                onSaveClosing = onSaveCashClosing,
                onPrintClosing = onPrintCashClosing
            )

            KelolaSubTab.KASBON -> KasbonSection(
                debts = debts,
                isSaving = isSaving,
                onAddDebt = onAddDebt,
                onRecordPayment = onRecordDebtPayment,
                onDeleteDebt = onDeleteDebt,
                onPrintDebt = onPrintDebt
            )

            KelolaSubTab.PINDAH_PRIBADI -> PindahDanaSection(
                nonLabaTransactions = nonLabaTx,
                isSaving = isSaving,
                onTransfer = onTransfer,
                onPersonalCash = onPersonalCash,
                onPrintTransaction = onPrintTransaction,
                onDeleteTransaction = onDeleteTransaction
            )

            KelolaSubTab.KATEGORI -> InlineKategoriSection(
                categories = categories,
                isSaving = isSaving,
                onAddCategory = onAddCategory,
                onUpdateCategory = onUpdateCategory
            )
        }
    }
}

@Composable
private fun InlineKategoriSection(
    categories: List<WarungCategory>,
    isSaving: Boolean,
    onAddCategory: (String, TransactionType) -> Unit,
    onUpdateCategory: (categoryId: String, newName: String, hidden: Boolean) -> Unit
) {
    var selectedType by remember { mutableStateOf(TransactionType.PEMASUKAN) }
    var newName by remember { mutableStateOf("") }
    var editingCat by remember { mutableStateOf<WarungCategory?>(null) }
    var editName by remember { mutableStateOf("") }

    val filtered = remember(categories, selectedType) {
        categories.filter { it.transactionType == selectedType }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Atur Kategori Warung",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tambah, ubah nama, atau sembunyikan kategori yang jarang dipakai.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransactionType.entries.forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        shape = SegmentedButtonDefaults.itemShape(idx, TransactionType.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = if (type == TransactionType.PEMASUKAN) HijauPemasukan else MerahUtama,
                            activeContentColor = PutihBersih
                        )
                    ) {
                        Text(type.label)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(40) },
                    placeholder = { Text("Tambah kategori ${selectedType.label.lowercase()}...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onAddCategory(newName.trim(), selectedType)
                            newName = ""
                        }
                    },
                    enabled = !isSaving && newName.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 54.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah kategori")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        items(filtered, key = { it.id }) { cat ->
            Surface(
                color = if (cat.hidden) MaterialTheme.colorScheme.surfaceVariant else PutihBersih,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (cat.hidden) "Disembunyikan" else "Aktif saat catat transaksi",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cat.hidden) MerahUtama else HijauPemasukan
                        )
                    }
                    IconButton(
                        onClick = {
                            editingCat = cat
                            editName = cat.name
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Ubah nama kategori", modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { onUpdateCategory(cat.id, cat.name, !cat.hidden) }
                    ) {
                        Icon(
                            imageVector = if (cat.hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (cat.hidden) "Tampilkan" else "Sembunyikan",
                            tint = if (cat.hidden) MerahUtama else HijauPemasukan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    editingCat?.let { target ->
        AlertDialog(
            onDismissRequest = { editingCat = null },
            title = { Text("Ubah Nama Kategori") },
            text = {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it.take(40) },
                    label = { Text("Nama Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editName.isNotBlank()) {
                            onUpdateCategory(target.id, editName.trim(), target.hidden)
                            editingCat = null
                        }
                    },
                    enabled = editName.isNotBlank() && !isSaving
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingCat = null }) { Text("Batal") }
            }
        )
    }
}

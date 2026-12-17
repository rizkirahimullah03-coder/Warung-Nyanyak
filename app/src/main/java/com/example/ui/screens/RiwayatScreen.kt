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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.WarungCategories
import com.example.model.WarungCategory
import com.example.model.WarungTransaction
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.HijauPemasukan
import com.example.ui.theme.MerahLembut
import com.example.ui.theme.MerahUtama
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters
import com.example.viewmodel.HistoryTypeFilter

@Composable
fun RiwayatScreen(
    transactions: List<WarungTransaction>,
    deletedCount: Int,
    allCategories: List<WarungCategory>,
    searchQuery: String,
    typeFilter: HistoryTypeFilter,
    paymentFilter: PaymentMethod?,
    categoryFilter: String?,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onPaymentFilterChange: (PaymentMethod?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onEditTransaction: (WarungTransaction) -> Unit,
    onSoftDeleteTransaction: (String) -> Unit,
    onRestoreTransaction: (String) -> Unit,
    onDeletePermanentTransaction: (String) -> Unit,
    onPrintTransaction: (WarungTransaction) -> Unit,
    onViewPhoto: (WarungTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingSoftDelete by remember { mutableStateOf<WarungTransaction?>(null) }
    var pendingPermanentDelete by remember { mutableStateOf<WarungTransaction?>(null) }

    val availableCategories = remember(typeFilter, allCategories) {
        val dynamicNames = when (typeFilter) {
            HistoryTypeFilter.PEMASUKAN -> allCategories.filter { it.transactionType == TransactionType.PEMASUKAN }.map { it.name }
            HistoryTypeFilter.PENGELUARAN -> allCategories.filter { it.transactionType == TransactionType.PENGELUARAN }.map { it.name }
            else -> allCategories.map { it.name }
        }
        if (dynamicNames.isNotEmpty()) dynamicNames.distinct()
        else (WarungCategories.pemasukan + WarungCategories.pengeluaran).distinct()
    }

    val totalMasuk = remember(transactions) {
        transactions.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
    }
    val totalKeluar = remember(transactions) {
        transactions.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = PutihBersih,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "Cari catatan, kategori, pencatat, nominal...",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Cari", tint = MerahUtama)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Bersihkan pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryTypeFilter.entries.forEach { filter ->
                        val chipLabel = if (filter == HistoryTypeFilter.SAMPAH && deletedCount > 0) {
                            "${filter.label} ($deletedCount)"
                        } else {
                            filter.label
                        }
                        FilterChip(
                            selected = typeFilter == filter,
                            onClick = { onTypeFilterChange(filter) },
                            leadingIcon = if (filter == HistoryTypeFilter.SAMPAH) {
                                { Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(chipLabel, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MerahUtama,
                                selectedLabelColor = PutihBersih,
                                selectedLeadingIconColor = PutihBersih
                            )
                        )
                    }
                    PaymentMethod.entries.forEach { method ->
                        val selected = paymentFilter == method
                        FilterChip(
                            selected = selected,
                            onClick = { onPaymentFilterChange(if (selected) null else method) },
                            label = { Text(method.label, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MerahLembut,
                                selectedLabelColor = MerahUtama
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { onCategoryFilterChange(null) },
                        label = { Text("Semua Kategori", style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MerahLembut,
                            selectedLabelColor = MerahUtama
                        )
                    )
                    availableCategories.forEach { cat ->
                        val selected = categoryFilter == cat
                        FilterChip(
                            selected = selected,
                            onClick = { onCategoryFilterChange(if (selected) null else cat) },
                            label = { Text(cat, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MerahLembut,
                                selectedLabelColor = MerahUtama
                            )
                        )
                    }
                }
            }
        }

        if (typeFilter == HistoryTypeFilter.SAMPAH) {
            Surface(
                color = MerahLembut,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Transaksi yang dihapus masuk ke sini. Anda bisa memulihkannya kapan saja atau menghapusnya permanen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MerahUtama,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${transactions.size} transaksi",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "+${Formatters.formatCompactRupiah(totalMasuk)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = HijauPemasukan
                    )
                    Text(
                        text = "-${Formatters.formatCompactRupiah(totalKeluar)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MerahUtama
                    )
                }
            }
        }

        if (transactions.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SearchOff,
                    contentDescription = null,
                    tint = MerahUtama.copy(alpha = 0.6f),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (typeFilter == HistoryTypeFilter.SAMPAH) "Sampah kosong" else "Tidak ada transaksi ditemukan",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (typeFilter == HistoryTypeFilter.SAMPAH) {
                        "Tidak ada transaksi terhapus saat ini."
                    } else {
                        "Coba ubah kata kunci pencarian atau filter di atas."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(transactions, key = { it.id }) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        showActions = true,
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { pendingSoftDelete = tx },
                        onPrint = { onPrintTransaction(tx) },
                        onViewPhoto = if (tx.receiptPhotoBase64.isNotBlank()) {
                            { onViewPhoto(tx) }
                        } else null,
                        onRestore = { onRestoreTransaction(tx.id) },
                        onDeletePermanent = { pendingPermanentDelete = tx }
                    )
                }
            }
        }
    }

    pendingSoftDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingSoftDelete = null },
            title = {
                Text(
                    text = "Hapus Transaksi Ini?",
                    style = MaterialTheme.typography.headlineMedium
                )
            },
            text = {
                Column {
                    Text(
                        text = "${tx.transactionType.label} • ${tx.category}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = Formatters.formatRupiah(tx.amount),
                        style = MaterialTheme.typography.titleLarge,
                        color = MerahUtama
                    )
                    if (tx.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Catatan: ${tx.note}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Transaksi akan dipindahkan ke tab 'Terhapus' dan masih bisa dipulihkan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSoftDeleteTransaction(tx.id)
                        pendingSoftDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MerahUtama),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSoftDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }

    pendingPermanentDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingPermanentDelete = null },
            title = { Text("Hapus Permanen?") },
            text = {
                Text("Transaksi ${tx.category} (${Formatters.formatRupiah(tx.amount)}) akan dihapus selamanya dan tidak bisa dipulihkan lagi.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePermanentTransaction(tx.id)
                        pendingPermanentDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MerahUtama)
                ) {
                    Text("Hapus Selamanya")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPermanentDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

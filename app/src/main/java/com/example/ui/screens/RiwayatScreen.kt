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
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungCategories
import com.example.model.WarungCategory
import com.example.model.WarungTransaction
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import com.example.viewmodel.HistoryTypeFilter

@Composable
fun RiwayatScreen(
    userRole: UserRole,
    transactions: List<WarungTransaction>,
    deletedCount: Int,
    allCategories: List<WarungCategory>,
    searchQuery: String,
    typeFilter: HistoryTypeFilter,
    paymentFilter: PaymentMethod?,
    categoryFilter: String?,
    onAddPemasukan: () -> Unit,
    onAddPengeluaran: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onPaymentFilterChange: (PaymentMethod?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onEditTransaction: (WarungTransaction) -> Unit,
    onSoftDeleteTransaction: (WarungTransaction) -> Unit,
    onRestoreTransaction: (WarungTransaction) -> Unit,
    onDeletePermanentTransaction: (WarungTransaction) -> Unit,
    onPrintTransaction: (WarungTransaction) -> Unit,
    onViewPhoto: (WarungTransaction) -> Unit,
    dateFilter: String? = null,
    onClearDateFilter: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current

    // Staf hanya boleh menambah Pemasukan/Pengeluaran dan melihat & mencetak struk hari ini (tanpa riwayat hari lain, total, edit, atau hapus).
    if (userRole == UserRole.STAF) {
        val todayKey = Formatters.todayDateKey()
        val todayItems = remember(transactions, todayKey) {
            transactions.filter {
                !it.softDeleted &&
                    it.dateKey == todayKey &&
                    it.entryKindEnum == EntryKind.OPERASIONAL
            }
        }
        Column(modifier = modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Catat Transaksi Hari Ini",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = Formatters.formatDateFullIndonesian(todayKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onAddPemasukan,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.income, contentColor = PutihBersih),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("staf_add_income_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pemasukan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = onAddPengeluaran,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = PutihBersih),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("staf_add_expense_button")
                        ) {
                            Icon(Icons.Outlined.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pengeluaran", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (todayItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = palette.goldAccent,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Belum ada transaksi hari ini", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tekan + Pemasukan atau - Pengeluaran di atas. Anda bisa mencetak struk transaksi hari ini langsung dari daftar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = todayItems,
                        key = { it.id },
                        contentType = { "transaction_row" }
                    ) { tx ->
                        TransactionRowCard(
                            transaction = tx,
                            canEditOrDelete = false,
                            canDeletePermanently = false,
                            showPrintAction = true,
                            onPrint = { onPrintTransaction(tx) },
                            onViewPhoto = null
                        )
                    }
                }
            }
        }
        return
    }

    // Tampilan lengkap CEO & Owner
    var pendingSoftDelete by remember { mutableStateOf<WarungTransaction?>(null) }
    var pendingPermanentDelete by remember { mutableStateOf<WarungTransaction?>(null) }

    val availableCategories = remember(typeFilter, allCategories) {
        val dynamicNames = when (typeFilter) {
            HistoryTypeFilter.PEMASUKAN, HistoryTypeFilter.MAKOL ->
                allCategories.filter { it.transactionType == TransactionType.PEMASUKAN }.map { it.name }
            HistoryTypeFilter.PENGELUARAN ->
                allCategories.filter { it.transactionType == TransactionType.PENGELUARAN }.map { it.name }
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
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAddPemasukan,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.income, contentColor = PutihBersih),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tx_add_income_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pemasukan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onAddPengeluaran,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = PutihBersih),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tx_add_expense_button")
                    ) {
                        Icon(Icons.Outlined.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pengeluaran", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (!dateFilter.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = true,
                            onClick = { onClearDateFilter?.invoke() },
                            label = {
                                Text(
                                    text = "Tanggal: ${Formatters.formatCardDateLabel(dateFilter)} (${Formatters.formatDateIndonesian(dateFilter)})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = "Hapus filter tanggal",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("history_date_filter_chip")
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "Cari catatan, kategori, platform, pencatat...",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = "Cari", tint = MaterialTheme.colorScheme.primary)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Bersihkan pencarian")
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
                                { Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(chipLabel, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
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
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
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
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    availableCategories.forEach { cat ->
                        val selected = categoryFilter == cat
                        FilterChip(
                            selected = selected,
                            onClick = { onCategoryFilterChange(if (selected) null else cat) },
                            label = { Text(cat, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }
        }

        if (typeFilter == HistoryTypeFilter.SAMPAH) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (userRole.canDeletePermanently) {
                        "Transaksi yang dihapus masuk ke sini. CEO dapat memulihkan atau menghapus permanen."
                    } else {
                        "Transaksi yang dihapus masuk ke sini dan masih dapat dipulihkan."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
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
                        style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = palette.incomeText
                    )
                    Text(
                        text = "-${Formatters.formatCompactRupiah(totalKeluar)}",
                        style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = palette.expenseText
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
                    imageVector = Icons.Outlined.SearchOff,
                    contentDescription = null,
                    tint = palette.goldAccent,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            var visibleCount by remember(searchQuery, typeFilter, paymentFilter, categoryFilter, dateFilter) {
                androidx.compose.runtime.mutableIntStateOf(30)
            }
            val pageItems = remember(transactions, visibleCount) {
                transactions.take(visibleCount)
            }
            val remainingCount = (transactions.size - pageItems.size).coerceAtLeast(0)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = pageItems,
                    key = { it.id },
                    contentType = { "transaction_row" }
                ) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        canEditOrDelete = userRole.canEditOrSoftDelete,
                        canDeletePermanently = userRole.canDeletePermanently,
                        showPrintAction = true,
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { pendingSoftDelete = tx },
                        onPrint = { onPrintTransaction(tx) },
                        onViewPhoto = if (userRole != UserRole.STAF && tx.hasAttachments) {
                            { onViewPhoto(tx) }
                        } else null,
                        onRestore = { onRestoreTransaction(tx) },
                        onDeletePermanent = { pendingPermanentDelete = tx }
                    )
                }
                if (remainingCount > 0) {
                    item(key = "load_more_transactions") {
                        OutlinedButton(
                            onClick = { visibleCount += 30 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("load_more_transactions_button")
                        ) {
                            Text(
                                text = "Muat Lebih Banyak ($remainingCount lagi)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    pendingSoftDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingSoftDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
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
                        style = rupiahTextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Start),
                        color = MaterialTheme.colorScheme.primary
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
                        onSoftDeleteTransaction(tx)
                        pendingSoftDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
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
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Hapus Permanen?") },
            text = {
                Text("Transaksi ${tx.category} (${Formatters.formatRupiah(tx.amount)}) akan dihapus selamanya dan tidak bisa dipulihkan lagi.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePermanentTransaction(tx)
                        pendingPermanentDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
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

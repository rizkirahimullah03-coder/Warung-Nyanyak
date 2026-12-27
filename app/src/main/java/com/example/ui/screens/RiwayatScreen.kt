package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EntryKind
import com.example.model.PaymentMethod
import com.example.model.ThemeColorMath
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungCategories
import com.example.model.WarungCategory
import com.example.model.WarungTransaction
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.rememberWalletBadgeStyle
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalLowPowerMode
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
    val isDark = palette.isDark
    val lowPower = LocalLowPowerMode.current

    // Staf hanya boleh menambah Pemasukan/Pengeluaran dan melihat & mencetak struk hari ini (tanpa riwayat hari lain, total, edit, atau hapus).
    if (userRole == UserRole.STAF) {
        val todayKey = Formatters.todayDateKey()
        val todayBaseItems = remember(transactions, todayKey) {
            transactions.filter {
                !it.softDeleted &&
                    it.dateKey == todayKey &&
                    it.entryKindEnum == EntryKind.OPERASIONAL
            }
        }
        var stafQuery by remember { mutableStateOf("") }
        var stafTypeFilter by remember { mutableStateOf(HistoryTypeFilter.SEMUA) }
        var stafPaymentFilter by remember { mutableStateOf<PaymentMethod?>(null) }

        val todayItems = remember(todayBaseItems, stafQuery, stafTypeFilter, stafPaymentFilter) {
            val q = stafQuery.trim().lowercase()
            todayBaseItems.filter { tx ->
                val matchesType = when (stafTypeFilter) {
                    HistoryTypeFilter.PEMASUKAN -> tx.transactionType == TransactionType.PEMASUKAN
                    HistoryTypeFilter.PENGELUARAN -> tx.transactionType == TransactionType.PENGELUARAN
                    HistoryTypeFilter.MAKOL -> tx.isMakol
                    else -> true
                }
                val matchesPayment = stafPaymentFilter == null || tx.paymentMethodEnum == stafPaymentFilter
                val matchesQuery = q.isEmpty() ||
                    tx.category.lowercase().contains(q) ||
                    tx.platformName.lowercase().contains(q) ||
                    tx.note.lowercase().contains(q) ||
                    tx.paymentMethod.lowercase().contains(q) ||
                    tx.recorderDisplayName.lowercase().contains(q) ||
                    tx.amount.toString().contains(q)
                matchesType && matchesPayment && matchesQuery
            }
        }
        val hasStafFilters = stafQuery.isNotBlank() ||
            stafTypeFilter != HistoryTypeFilter.SEMUA ||
            stafPaymentFilter != null
        val resetStafFilters: () -> Unit = {
            stafQuery = ""
            stafTypeFilter = HistoryTypeFilter.SEMUA
            stafPaymentFilter = null
        }

        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val isWide = maxWidth >= 760.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TransaksiStafHeroCard(
                            todayKey = todayKey,
                            todayCount = todayBaseItems.size,
                            onAddPemasukan = onAddPemasukan,
                            onAddPengeluaran = onAddPengeluaran
                        )
                        TransaksiStafFilterPanelCard(
                            searchQuery = stafQuery,
                            typeFilter = stafTypeFilter,
                            paymentFilter = stafPaymentFilter,
                            hasActiveFilters = hasStafFilters,
                            onSearchQueryChange = { stafQuery = it },
                            onTypeFilterChange = { stafTypeFilter = it },
                            onPaymentFilterChange = { stafPaymentFilter = it },
                            onResetAllFilters = resetStafFilters
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TransaksiStafListHeaderStrip(
                            shownCount = todayItems.size,
                            isFiltered = hasStafFilters
                        )
                        if (todayItems.isEmpty()) {
                            TransaksiEmptyStateCard(
                                icon = if (hasStafFilters) Icons.Outlined.SearchOff else Icons.AutoMirrored.Outlined.ReceiptLong,
                                title = if (hasStafFilters) "Tidak ada transaksi cocok" else "Belum ada transaksi hari ini",
                                subtitle = if (hasStafFilters) {
                                    "Coba ubah kata kunci pencarian atau filter di samping."
                                } else {
                                    "Tekan + Pemasukan atau - Pengeluaran untuk mencatat. Struk hari ini bisa dicetak langsung dari daftar."
                                },
                                showResetButton = hasStafFilters,
                                onResetFilters = resetStafFilters
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    item(key = "staf_tx_hero") {
                        TransaksiStafHeroCard(
                            todayKey = todayKey,
                            todayCount = todayBaseItems.size,
                            onAddPemasukan = onAddPemasukan,
                            onAddPengeluaran = onAddPengeluaran
                        )
                    }
                    item(key = "staf_tx_filter") {
                        TransaksiStafFilterPanelCard(
                            searchQuery = stafQuery,
                            typeFilter = stafTypeFilter,
                            paymentFilter = stafPaymentFilter,
                            hasActiveFilters = hasStafFilters,
                            onSearchQueryChange = { stafQuery = it },
                            onTypeFilterChange = { stafTypeFilter = it },
                            onPaymentFilterChange = { stafPaymentFilter = it },
                            onResetAllFilters = resetStafFilters
                        )
                    }
                    item(key = "staf_tx_section_header") {
                        TransaksiStafListHeaderStrip(
                            shownCount = todayItems.size,
                            isFiltered = hasStafFilters
                        )
                    }
                    if (todayItems.isEmpty()) {
                        item(key = "staf_tx_empty") {
                            TransaksiEmptyStateCard(
                                icon = if (hasStafFilters) Icons.Outlined.SearchOff else Icons.AutoMirrored.Outlined.ReceiptLong,
                                title = if (hasStafFilters) "Tidak ada transaksi cocok" else "Belum ada transaksi hari ini",
                                subtitle = if (hasStafFilters) {
                                    "Coba ubah kata kunci pencarian atau filter di atas."
                                } else {
                                    "Tekan + Pemasukan atau - Pengeluaran di atas. Anda bisa mencetak struk transaksi hari ini langsung dari daftar."
                                },
                                showResetButton = hasStafFilters,
                                onResetFilters = resetStafFilters
                            )
                        }
                    } else {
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
    val selisih = totalMasuk - totalKeluar

    val hasActiveFilters = searchQuery.isNotBlank() ||
        typeFilter != HistoryTypeFilter.SEMUA ||
        paymentFilter != null ||
        categoryFilter != null ||
        !dateFilter.isNullOrBlank()

    val onResetAllFilters: () -> Unit = {
        onSearchQueryChange("")
        onTypeFilterChange(HistoryTypeFilter.SEMUA)
        onPaymentFilterChange(null)
        onCategoryFilterChange(null)
        onClearDateFilter?.invoke()
    }

    var visibleCount by remember(searchQuery, typeFilter, paymentFilter, categoryFilter, dateFilter) {
        mutableIntStateOf(30)
    }
    val pageItems = remember(transactions, visibleCount) {
        transactions.take(visibleCount)
    }
    val remainingCount = (transactions.size - pageItems.size).coerceAtLeast(0)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Kolom kiri tablet: Ringkasan warna + Tombol aksi + Pencarian & Filter
                Column(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TransaksiHeroSummaryCard(
                        transactionCount = transactions.size,
                        totalMasuk = totalMasuk,
                        totalKeluar = totalKeluar,
                        selisih = selisih,
                        onAddPemasukan = onAddPemasukan,
                        onAddPengeluaran = onAddPengeluaran
                    )
                    TransaksiFilterPanelCard(
                        searchQuery = searchQuery,
                        typeFilter = typeFilter,
                        paymentFilter = paymentFilter,
                        categoryFilter = categoryFilter,
                        availableCategories = availableCategories,
                        deletedCount = deletedCount,
                        dateFilter = dateFilter,
                        hasActiveFilters = hasActiveFilters,
                        onSearchQueryChange = onSearchQueryChange,
                        onTypeFilterChange = onTypeFilterChange,
                        onPaymentFilterChange = onPaymentFilterChange,
                        onCategoryFilterChange = onCategoryFilterChange,
                        onClearDateFilter = onClearDateFilter,
                        onResetAllFilters = onResetAllFilters
                    )
                }

                // Kolom kanan tablet: Daftar transaksi modern
                Column(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TransaksiListHeaderStrip(
                        count = transactions.size,
                        typeFilter = typeFilter,
                        canDeletePermanently = userRole.canDeletePermanently
                    )
                    if (transactions.isEmpty()) {
                        TransaksiEmptyStateCard(
                            icon = if (typeFilter == HistoryTypeFilter.SAMPAH) Icons.Outlined.DeleteSweep else Icons.Outlined.SearchOff,
                            title = if (typeFilter == HistoryTypeFilter.SAMPAH) "Sampah kosong" else "Tidak ada transaksi ditemukan",
                            subtitle = if (typeFilter == HistoryTypeFilter.SAMPAH) {
                                "Tidak ada transaksi terhapus saat ini."
                            } else {
                                "Coba ubah kata kunci pencarian atau filter di samping."
                            },
                            showResetButton = hasActiveFilters,
                            onResetFilters = onResetAllFilters
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    onViewPhoto = if (tx.hasAttachments) {
                                        { onViewPhoto(tx) }
                                    } else null,
                                    onRestore = { onRestoreTransaction(tx) },
                                    onDeletePermanent = { pendingPermanentDelete = tx }
                                )
                            }
                            if (remainingCount > 0) {
                                item(key = "load_more_transactions") {
                                    LoadMoreTransactionsButton(
                                        remainingCount = remainingCount,
                                        onClick = { visibleCount += 30 }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Ponsel: satu kolom gulir mulus agar ruang daftar transaksi lega
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                item(key = "tx_hero_summary") {
                    TransaksiHeroSummaryCard(
                        transactionCount = transactions.size,
                        totalMasuk = totalMasuk,
                        totalKeluar = totalKeluar,
                        selisih = selisih,
                        onAddPemasukan = onAddPemasukan,
                        onAddPengeluaran = onAddPengeluaran
                    )
                }

                item(key = "tx_filter_panel") {
                    TransaksiFilterPanelCard(
                        searchQuery = searchQuery,
                        typeFilter = typeFilter,
                        paymentFilter = paymentFilter,
                        categoryFilter = categoryFilter,
                        availableCategories = availableCategories,
                        deletedCount = deletedCount,
                        dateFilter = dateFilter,
                        hasActiveFilters = hasActiveFilters,
                        onSearchQueryChange = onSearchQueryChange,
                        onTypeFilterChange = onTypeFilterChange,
                        onPaymentFilterChange = onPaymentFilterChange,
                        onCategoryFilterChange = onCategoryFilterChange,
                        onClearDateFilter = onClearDateFilter,
                        onResetAllFilters = onResetAllFilters
                    )
                }

                item(key = "tx_list_header") {
                    TransaksiListHeaderStrip(
                        count = transactions.size,
                        typeFilter = typeFilter,
                        canDeletePermanently = userRole.canDeletePermanently
                    )
                }

                if (transactions.isEmpty()) {
                    item(key = "tx_empty_state") {
                        TransaksiEmptyStateCard(
                            icon = if (typeFilter == HistoryTypeFilter.SAMPAH) Icons.Outlined.DeleteSweep else Icons.Outlined.SearchOff,
                            title = if (typeFilter == HistoryTypeFilter.SAMPAH) "Sampah kosong" else "Tidak ada transaksi ditemukan",
                            subtitle = if (typeFilter == HistoryTypeFilter.SAMPAH) {
                                "Tidak ada transaksi terhapus saat ini."
                            } else {
                                "Coba ubah kata kunci pencarian atau filter di atas."
                            },
                            showResetButton = hasActiveFilters,
                            onResetFilters = onResetAllFilters
                        )
                    }
                } else {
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
                            onViewPhoto = if (tx.hasAttachments) {
                                { onViewPhoto(tx) }
                            } else null,
                            onRestore = { onRestoreTransaction(tx) },
                            onDeletePermanent = { pendingPermanentDelete = tx }
                        )
                    }
                    if (remainingCount > 0) {
                        item(key = "load_more_transactions") {
                            LoadMoreTransactionsButton(
                                remainingCount = remainingCount,
                                onClick = { visibleCount += 30 }
                            )
                        }
                    }
                }

                item(key = "tx_bottom_spacer") {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    pendingSoftDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingSoftDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            icon = {
                Surface(
                    shape = CircleShape,
                    color = palette.expenseContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = palette.expenseText,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = "Hapus Transaksi Ini?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "${tx.transactionType.label} • ${tx.category}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = Formatters.formatRupiah(tx.amount),
                                style = rupiahTextStyle(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Start
                                ).copy(fontFamily = InterFamily, fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (tx.note.isNotBlank()) {
                                Text(
                                    text = tx.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Text(
                        text = "Transaksi akan dipindahkan ke tab 'Terhapus' dan masih bisa dipulihkan kapan saja.",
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
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) Color(0xFFB54131) else Color(0xFFD44E3B),
                        contentColor = PutihBersih
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_delete_button")
                ) {
                    Text("Ya, Hapus", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingSoftDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal", fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    pendingPermanentDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingPermanentDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(22.dp),
            icon = {
                Surface(
                    shape = CircleShape,
                    color = if (isDark) Color(0xFF421A1A) else Color(0xFFFFEBEE),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteForever,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFFEF9A9A) else Color(0xFFC62828),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = "Hapus Permanen?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = "Transaksi ${tx.category} (${Formatters.formatRupiah(tx.amount)}) akan dihapus selamanya dan tidak bisa dipulihkan lagi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePermanentTransaction(tx)
                        pendingPermanentDelete = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (lowPower) MaterialTheme.colorScheme.error else Color(0xFFB71C1C),
                        contentColor = PutihBersih
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Hapus Selamanya", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingPermanentDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Batal", fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun TransaksiStafHeroCard(
    todayKey: String,
    todayCount: Int,
    onAddPemasukan: () -> Unit,
    onAddPengeluaran: () -> Unit
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryDark = palette.primaryDark
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val accent = palette.goldAccent

    val startColor = remember(primaryDark, primary) { primaryDark }
    val endColor = remember(primary, accent) { ThemeColorMath.blend(primary, accent, 0.22f) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = startColor,
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        border = BorderStroke(1.dp, onPrimary.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(startColor, endColor)))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = onPrimary.copy(alpha = 0.18f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                            contentDescription = null,
                            tint = onPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Catat Transaksi Hari Ini",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = Formatters.formatDateFullIndonesian(todayKey),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = onPrimary.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = onPrimary.copy(alpha = 0.20f)
                ) {
                    Text(
                        text = "$todayCount tx",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = onPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            TransaksiQuickActionButtons(
                incomeTestTag = "staf_add_income_button",
                expenseTestTag = "staf_add_expense_button",
                onAddPemasukan = onAddPemasukan,
                onAddPengeluaran = onAddPengeluaran
            )
        }
    }
}

@Composable
private fun TransaksiStafFilterPanelCard(
    searchQuery: String,
    typeFilter: HistoryTypeFilter,
    paymentFilter: PaymentMethod?,
    hasActiveFilters: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onPaymentFilterChange: (PaymentMethod?) -> Unit,
    onResetAllFilters: () -> Unit
) {
    val palette = LocalWarungColors.current
    val isDark = palette.isDark
    val lowPower = LocalLowPowerMode.current
    val allowedTypes = remember {
        listOf(
            HistoryTypeFilter.SEMUA,
            HistoryTypeFilter.PEMASUKAN,
            HistoryTypeFilter.PENGELUARAN,
            HistoryTypeFilter.MAKOL
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        shadowElevation = if (lowPower) 0.dp else 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Cari & Filter Hari Ini",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (hasActiveFilters) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onResetAllFilters)
                            .testTag("staf_tx_reset_filter_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = "Reset filter",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Cari kategori, catatan, atau metode bayar...",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Cari transaksi hari ini",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Bersihkan pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("staf_tx_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                allowedTypes.forEach { filter ->
                    val (chipIcon, selectedBg) = when (filter) {
                        HistoryTypeFilter.PEMASUKAN -> Icons.AutoMirrored.Outlined.TrendingUp to (if (isDark) Color(0xFF1A7F5B) else Color(0xFF1E9B6E))
                        HistoryTypeFilter.PENGELUARAN -> Icons.AutoMirrored.Outlined.TrendingDown to (if (isDark) Color(0xFFB54131) else Color(0xFFD44E3B))
                        HistoryTypeFilter.MAKOL -> Icons.Outlined.DeliveryDining to (if (isDark) Color(0xFFB57A12) else Color(0xFFD99416))
                        else -> Icons.AutoMirrored.Outlined.ReceiptLong to MaterialTheme.colorScheme.primary
                    }
                    FilterChip(
                        selected = typeFilter == filter,
                        onClick = { onTypeFilterChange(filter) },
                        leadingIcon = {
                            Icon(
                                imageVector = chipIcon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = selectedBg,
                            selectedLabelColor = PutihBersih,
                            selectedLeadingIconColor = PutihBersih
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = typeFilter == filter,
                            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            selectedBorderColor = selectedBg
                        ),
                        modifier = Modifier.testTag("staf_tx_filter_${filter.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    val selected = paymentFilter == method
                    val walletStyle = rememberWalletBadgeStyle(method.label)
                    FilterChip(
                        selected = selected,
                        onClick = { onPaymentFilterChange(if (selected) null else method) },
                        leadingIcon = {
                            Icon(
                                imageVector = walletStyle.icon,
                                contentDescription = null,
                                tint = if (selected) walletStyle.content else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = method.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = walletStyle.bg,
                            selectedLabelColor = walletStyle.content
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            selectedBorderColor = walletStyle.content.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.testTag("staf_tx_payment_${method.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
private fun TransaksiStafListHeaderStrip(
    shownCount: Int,
    isFiltered: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isFiltered) "Hasil Transaksi Hari Ini" else "Daftar Transaksi Hari Ini",
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = "$shownCount catatan",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun TransaksiHeroSummaryCard(
    transactionCount: Int,
    totalMasuk: Long,
    totalKeluar: Long,
    selisih: Long,
    onAddPemasukan: () -> Unit,
    onAddPengeluaran: () -> Unit
) {
    val palette = LocalWarungColors.current
    val isDark = palette.isDark
    val lowPower = LocalLowPowerMode.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryDark = palette.primaryDark
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val accent = palette.goldAccent

    val heroStart = remember(primaryDark) { primaryDark }
    val heroEnd = remember(primary, accent) { ThemeColorMath.blend(primary, accent, 0.20f) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Kartu header gradasi mengikuti tema aplikasi + tombol + Pemasukan / - Pengeluaran
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = heroStart,
            shadowElevation = if (lowPower) 0.dp else 4.dp,
            border = BorderStroke(1.dp, onPrimary.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(heroStart, heroEnd)))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = onPrimary.copy(alpha = 0.18f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = onPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Riwayat Transaksi",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = onPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Pantau pemasukan, pengeluaran & bukti nota",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = onPrimary.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = onPrimary.copy(alpha = 0.20f)
                    ) {
                        Text(
                            text = "$transactionCount item",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = onPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                TransaksiQuickActionButtons(
                    incomeTestTag = "tx_add_income_button",
                    expenseTestTag = "tx_add_expense_button",
                    onAddPemasukan = onAddPemasukan,
                    onAddPengeluaran = onAddPengeluaran
                )
            }
        }

        // 3 kartu ringkasan berwarna (gaya baru serasi Ringkasan Hari Ini)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TransaksiMiniGradientTile(
                label = "Masuk",
                amount = totalMasuk,
                prefix = "+",
                icon = Icons.AutoMirrored.Outlined.TrendingUp,
                startColor = if (isDark) Color(0xFF1A7F5B) else Color(0xFF1E9B6E),
                endColor = if (isDark) Color(0xFF115E42) else Color(0xFF147754),
                modifier = Modifier.weight(1f)
            )
            TransaksiMiniGradientTile(
                label = "Keluar",
                amount = totalKeluar,
                prefix = "-",
                icon = Icons.AutoMirrored.Outlined.TrendingDown,
                startColor = if (isDark) Color(0xFFB54131) else Color(0xFFD44E3B),
                endColor = if (isDark) Color(0xFF8C2A1E) else Color(0xFFAB3526),
                modifier = Modifier.weight(1f)
            )
            TransaksiMiniGradientTile(
                label = "Selisih",
                amount = kotlin.math.abs(selisih),
                prefix = if (selisih < 0L) "-" else "",
                icon = Icons.Outlined.AccountBalanceWallet,
                startColor = if (selisih < 0L) {
                    if (isDark) Color(0xFFA62C2C) else Color(0xFFC83737)
                } else {
                    if (isDark) Color(0xFF0C5B6A) else Color(0xFF0E6E80)
                },
                endColor = if (selisih < 0L) {
                    if (isDark) Color(0xFF7A1B1B) else Color(0xFF962222)
                } else {
                    if (isDark) Color(0xFF083F4A) else Color(0xFF0B5261)
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TransaksiQuickActionButtons(
    incomeTestTag: String,
    expenseTestTag: String,
    onAddPemasukan: () -> Unit,
    onAddPengeluaran: () -> Unit
) {
    val isDark = LocalWarungColors.current.isDark
    val lowPower = LocalLowPowerMode.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isDark) Color(0xFF1A7F5B) else Color(0xFF1E9B6E),
            shadowElevation = if (lowPower) 0.dp else 2.dp,
            border = BorderStroke(1.dp, PutihBersih.copy(alpha = 0.24f)),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onAddPemasukan)
                .testTag(incomeTestTag)
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            if (isDark) listOf(Color(0xFF1E8E66), Color(0xFF14694B))
                            else listOf(Color(0xFF22AA79), Color(0xFF157F58))
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = PutihBersih,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Pemasukan",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = PutihBersih,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isDark) Color(0xFFB54131) else Color(0xFFD44E3B),
            shadowElevation = if (lowPower) 0.dp else 2.dp,
            border = BorderStroke(1.dp, PutihBersih.copy(alpha = 0.24f)),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onAddPengeluaran)
                .testTag(expenseTestTag)
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            if (isDark) listOf(Color(0xFFC24837), Color(0xFF942D20))
                            else listOf(Color(0xFFE05A45), Color(0xFFB43828))
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Remove,
                    contentDescription = null,
                    tint = PutihBersih,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Pengeluaran",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = PutihBersih,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TransaksiMiniGradientTile(
    label: String,
    amount: Long,
    prefix: String,
    icon: ImageVector,
    startColor: Color,
    endColor: Color,
    modifier: Modifier = Modifier
) {
    val lowPower = LocalLowPowerMode.current
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = startColor,
        shadowElevation = if (lowPower) 0.dp else 2.dp,
        border = BorderStroke(1.dp, PutihBersih.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(startColor, endColor)))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = PutihBersih.copy(alpha = 0.22f),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = PutihBersih,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PutihBersih.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = prefix + Formatters.formatCompactRupiah(amount),
                style = rupiahTextStyle(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Start
                ).copy(
                    fontFamily = InterFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = PutihBersih,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TransaksiFilterPanelCard(
    searchQuery: String,
    typeFilter: HistoryTypeFilter,
    paymentFilter: PaymentMethod?,
    categoryFilter: String?,
    availableCategories: List<String>,
    deletedCount: Int,
    dateFilter: String?,
    hasActiveFilters: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onPaymentFilterChange: (PaymentMethod?) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onClearDateFilter: (() -> Unit)?,
    onResetAllFilters: () -> Unit
) {
    val palette = LocalWarungColors.current
    val isDark = palette.isDark
    val lowPower = LocalLowPowerMode.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        shadowElevation = if (lowPower) 0.dp else 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Cari & Filter Menu",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (hasActiveFilters) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onResetAllFilters)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = "Reset semua filter",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (!dateFilter.isNullOrBlank()) {
                FilterChip(
                    selected = true,
                    onClick = { onClearDateFilter?.invoke() },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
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
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                        selectedTrailingIconColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("history_date_filter_chip")
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Cari catatan, kategori, platform, pencatat...",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Cari",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Bersihkan pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input")
            )

            // Filter Jenis Transaksi
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "Jenis Transaksi",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    HistoryTypeFilter.entries.forEach { filter ->
                        val chipLabel = if (filter == HistoryTypeFilter.SAMPAH && deletedCount > 0) {
                            "${filter.label} ($deletedCount)"
                        } else {
                            filter.label
                        }
                        val (chipIcon, selectedBg) = when (filter) {
                            HistoryTypeFilter.SEMUA -> Icons.AutoMirrored.Outlined.ReceiptLong to MaterialTheme.colorScheme.primary
                            HistoryTypeFilter.PEMASUKAN -> Icons.AutoMirrored.Outlined.TrendingUp to (if (isDark) Color(0xFF1A7F5B) else Color(0xFF1E9B6E))
                            HistoryTypeFilter.PENGELUARAN -> Icons.AutoMirrored.Outlined.TrendingDown to (if (isDark) Color(0xFFB54131) else Color(0xFFD44E3B))
                            HistoryTypeFilter.MAKOL -> Icons.Outlined.DeliveryDining to (if (isDark) Color(0xFFB57A12) else Color(0xFFD99416))
                            HistoryTypeFilter.NON_LABA -> Icons.Outlined.SwapHoriz to (if (isDark) Color(0xFF1C6DC2) else Color(0xFF2186EB))
                            HistoryTypeFilter.SAMPAH -> Icons.Outlined.DeleteSweep to (if (isDark) Color(0xFF8C2A1E) else Color(0xFFB71C1C))
                        }
                        FilterChip(
                            selected = typeFilter == filter,
                            onClick = { onTypeFilterChange(filter) },
                            leadingIcon = {
                                Icon(
                                    imageVector = chipIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = chipLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = selectedBg,
                                selectedLabelColor = PutihBersih,
                                selectedLeadingIconColor = PutihBersih
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = typeFilter == filter,
                                borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                selectedBorderColor = selectedBg
                            )
                        )
                    }
                }
            }

            // Filter Metode Pembayaran (warna serasi dengan Saldo Dompet)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "Dompet / Metode Bayar",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        val selected = paymentFilter == method
                        val walletStyle = rememberWalletBadgeStyle(method.label)
                        FilterChip(
                            selected = selected,
                            onClick = { onPaymentFilterChange(if (selected) null else method) },
                            leadingIcon = {
                                Icon(
                                    imageVector = walletStyle.icon,
                                    contentDescription = null,
                                    tint = if (selected) walletStyle.content else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = method.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = walletStyle.bg,
                                selectedLabelColor = walletStyle.content
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                selectedBorderColor = walletStyle.content.copy(alpha = 0.5f)
                            )
                        )
                    }
                }
            }

            // Filter Kategori
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Label,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Kategori",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { onCategoryFilterChange(null) },
                        label = { Text("Semua Kategori", style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(12.dp),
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
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransaksiListHeaderStrip(
    count: Int,
    typeFilter: HistoryTypeFilter,
    canDeletePermanently: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (typeFilter == HistoryTypeFilter.SAMPAH) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (canDeletePermanently) {
                            "Transaksi yang dihapus masuk ke sini. CEO dapat memulihkan atau menghapus permanen."
                        } else {
                            "Transaksi yang dihapus masuk ke sini dan masih dapat dipulihkan."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (typeFilter == HistoryTypeFilter.SAMPAH) "Daftar Transaksi Terhapus" else "Daftar Transaksi",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "$count transaksi",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun TransaksiEmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    showResetButton: Boolean,
    onResetFilters: () -> Unit
) {
    val palette = LocalWarungColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.goldContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.gold,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (showResetButton) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onResetFilters,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset Filter", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LoadMoreTransactionsButton(
    remainingCount: Int,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("load_more_transactions_button")
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Muat Lebih Banyak ($remainingCount lagi)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

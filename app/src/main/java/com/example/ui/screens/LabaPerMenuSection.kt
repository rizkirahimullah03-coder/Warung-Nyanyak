package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.MASKED_RUPIAH
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import com.example.viewmodel.MenuProfitRow
import com.example.viewmodel.MenuProfitSort
import com.example.viewmodel.MenuProfitSummary
import java.util.Locale

fun LazyListScope.labaPerMenuItems(
    summary: MenuProfitSummary,
    periodSubtitle: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    sort: MenuProfitSort,
    onSortChange: (MenuProfitSort) -> Unit,
    deductMakolFee: Boolean,
    onToggleDeductMakolFee: (Boolean) -> Unit,
    visibleLimit: Int,
    onLoadMore: () -> Unit,
    balancesVisible: Boolean,
    onToggleBalances: () -> Unit,
    onSelectRow: (MenuProfitRow) -> Unit
) {
    item(key = "laba_menu_controls") {
        val palette = LocalWarungColors.current
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("laba_menu_controls_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Cari nama menu atau kategori...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Hapus pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cari_menu_laba_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MenuProfitSort.entries.forEach { option ->
                        FilterChip(
                            selected = sort == option,
                            onClick = { onSortChange(option) },
                            label = { Text(option.label, maxLines = 1) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sort_laba_menu_${option.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kurangi potongan platform Makol",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (deductMakolFee) {
                                "Potongan platform dibagi proporsional ke menu pesanan Makol."
                            } else {
                                "Laba dihitung dari penjualan setelah diskon tanpa potongan platform."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = deductMakolFee,
                        onCheckedChange = onToggleDeductMakolFee,
                        modifier = Modifier.testTag("deduct_makol_fee_switch")
                    )
                }

                if (summary.missingCostMenuCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.goldContainer,
                        border = BorderStroke(1.dp, palette.goldAccent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = palette.gold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${summary.missingCostMenuCount} menu belum memiliki harga modal lengkap. Penjualan tanpa modal tidak dihitung sebagai laba penuh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    if (summary.rows.isEmpty()) {
        item(key = "laba_menu_empty") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (searchQuery.isNotBlank()) {
                            "Menu \"$searchQuery\" tidak ditemukan pada $periodSubtitle."
                        } else {
                            "Belum ada penjualan menu yang sah pada $periodSubtitle."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        val visibleRows = summary.rows.take(visibleLimit)
        items(
            items = visibleRows,
            key = { "laba_row_${it.menuId.ifBlank { it.menuName }}" }
        ) { row ->
            MenuProfitItemCard(
                row = row,
                balancesVisible = balancesVisible,
                onToggleBalances = onToggleBalances,
                onClick = { onSelectRow(row) }
            )
        }

        if (summary.rows.size > visibleLimit) {
            item(key = "laba_menu_load_more") {
                OutlinedButton(
                    onClick = onLoadMore,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("laba_menu_load_more_button")
                ) {
                    Text("Tampilkan lebih banyak (${summary.rows.size - visibleLimit} menu tersisa)")
                }
            }
        }

        // Baris Total di paling bawah
        item(key = "laba_menu_total_footer") {
            val palette = LocalWarungColors.current
            val marginLabel = summary.totalMarginPercent?.let {
                String.format(Locale.US, "%.1f%%", it)
            } ?: "-"
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("laba_menu_total_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleBalances)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTAL (${summary.totalQtySold} terjual)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            text = "Margin $marginLabel",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if ((summary.totalMarginPercent ?: 0f) < 10f) palette.expenseText else palette.incomeText
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProfitStatMini(
                            label = "Penjualan",
                            value = if (balancesVisible) Formatters.formatRupiah(summary.totalNetSales) else MASKED_RUPIAH,
                            valueColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        ProfitStatMini(
                            label = "Modal (HPP)",
                            value = if (balancesVisible) Formatters.formatRupiah(summary.totalCost) else MASKED_RUPIAH,
                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        ProfitStatMini(
                            label = "Laba Kotor",
                            value = if (balancesVisible) Formatters.formatRupiah(summary.totalGrossProfit) else MASKED_RUPIAH,
                            valueColor = if (summary.totalGrossProfit < 0L) palette.expenseText else palette.incomeText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (deductMakolFee && summary.totalMakolFeeApplied > 0L) {
                        Text(
                            text = "Termasuk potongan platform Makol: -${if (balancesVisible) Formatters.formatRupiah(summary.totalMakolFeeApplied) else MASKED_RUPIAH}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuProfitItemCard(
    row: MenuProfitRow,
    balancesVisible: Boolean,
    onToggleBalances: () -> Unit,
    onClick: () -> Unit
) {
    val palette = LocalWarungColors.current
    val isAlert = row.isLoss || row.isLowMargin
    val borderColor = when {
        isAlert -> palette.expense.copy(alpha = 0.55f)
        row.isTopThreeProfit -> palette.income.copy(alpha = 0.55f)
        row.hasMissingCost -> palette.goldAccent.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val containerTint = when {
        isAlert -> palette.expense.copy(alpha = 0.04f)
        row.isTopThreeProfit -> palette.income.copy(alpha = 0.05f)
        else -> MaterialTheme.colorScheme.surface
    }
    val marginText = row.marginPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-"

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = containerTint),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("laba_menu_row_${row.menuId.ifBlank { row.menuName }}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.menuName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${row.category} • ${row.qtySold} terjual",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (row.isTopThreeProfit) {
                        StatusChipBadge("Paling Untung", palette.income, palette.incomeText)
                    }
                    if (row.isLoss) {
                        StatusChipBadge("Rugi", palette.expense, palette.expenseText)
                    } else if (row.isLowMargin) {
                        StatusChipBadge("Margin rendah", palette.expense, palette.expenseText)
                    }
                    if (row.hasMissingCost) {
                        StatusChipBadge("Modal belum diisi", palette.goldAccent, palette.gold)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleBalances),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProfitStatMini(
                    label = "Penjualan",
                    value = if (balancesVisible) Formatters.formatRupiah(row.netSales) else MASKED_RUPIAH,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                ProfitStatMini(
                    label = "Modal (HPP)",
                    value = if (row.isFullyMissingCost) "-" else if (balancesVisible) Formatters.formatRupiah(row.totalCost) else MASKED_RUPIAH,
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                ProfitStatMini(
                    label = "Laba Kotor",
                    value = if (row.isFullyMissingCost) "-" else if (balancesVisible) Formatters.formatRupiah(row.grossProfit) else MASKED_RUPIAH,
                    valueColor = when {
                        row.isFullyMissingCost -> MaterialTheme.colorScheme.onSurfaceVariant
                        row.isLoss || row.isLowMargin -> palette.expenseText
                        else -> palette.incomeText
                    },
                    modifier = Modifier.weight(1f)
                )
                ProfitStatMini(
                    label = "Margin",
                    value = marginText,
                    valueColor = when {
                        row.marginPercent == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        row.isLoss || row.isLowMargin -> palette.expenseText
                        else -> palette.incomeText
                    },
                    modifier = Modifier.weight(0.68f)
                )
            }
        }
    }
}

@Composable
private fun StatusChipBadge(
    label: String,
    bgBase: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgBase.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ProfitStatMini(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = rupiahTextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuProfitDetailSheet(
    row: MenuProfitRow,
    periodSubtitle: String,
    balancesVisible: Boolean,
    onToggleBalances: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = row.menuName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    Text(
                        text = "${row.category} • $periodSubtitle • ${row.qtySold} terjual",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (row.hasMissingCost) {
                        Text(
                            text = "Peringatan: ${row.missingCostQty} porsi belum memiliki harga modal.",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.gold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            item {
                Text(
                    text = "Rincian per Jenis Pesanan",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            items(row.orderTypeBreakdown, key = { "type_${it.label}" }) { b ->
                BreakdownDetailRow(
                    label = b.label,
                    qty = b.qty,
                    netSales = b.netSales,
                    costTotal = b.totalCost,
                    profit = b.grossProfit,
                    allMissing = b.missingCostQty >= b.qty,
                    balancesVisible = balancesVisible,
                    onToggleBalances = onToggleBalances
                )
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Rincian per Hari",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            items(row.dailyBreakdown, key = { "day_${it.label}" }) { b ->
                BreakdownDetailRow(
                    label = b.label,
                    qty = b.qty,
                    netSales = b.netSales,
                    costTotal = b.totalCost,
                    profit = b.grossProfit,
                    allMissing = b.missingCostQty >= b.qty,
                    balancesVisible = balancesVisible,
                    onToggleBalances = onToggleBalances
                )
            }
        }
    }
}

@Composable
private fun BreakdownDetailRow(
    label: String,
    qty: Int,
    netSales: Long,
    costTotal: Long,
    profit: Long,
    allMissing: Boolean,
    balancesVisible: Boolean,
    onToggleBalances: () -> Unit
) {
    val palette = LocalWarungColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleBalances)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$label ($qty)",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Jual ${if (balancesVisible) Formatters.formatRupiah(netSales) else MASKED_RUPIAH} • Modal ${if (allMissing) "-" else if (balancesVisible) Formatters.formatRupiah(costTotal) else MASKED_RUPIAH}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (allMissing) "Modal?" else if (balancesVisible) Formatters.formatRupiah(profit) else MASKED_RUPIAH,
                style = rupiahTextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = when {
                    allMissing -> palette.gold
                    profit < 0L -> palette.expenseText
                    else -> palette.incomeText
                }
            )
        }
    }
}

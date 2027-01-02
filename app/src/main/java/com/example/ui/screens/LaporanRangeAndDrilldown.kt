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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.ui.components.MASKED_RUPIAH
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import com.example.viewmodel.DateRangePreset
import com.example.viewmodel.MetricComparison
import com.example.viewmodel.ReportDateRangeHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDateRangePickerCard(
    startDateKey: String,
    endDateKey: String,
    rangeError: String?,
    todayKey: String,
    onSelectRange: (start: String, end: String) -> Unit,
    onSelectPreset: (DateRangePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    var pickerTarget by remember { mutableStateOf<String?>(null) } // "START" | "END"

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (rangeError != null) palette.expense else MaterialTheme.colorScheme.outline
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("report_date_range_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RangeDateField(
                    label = "Dari",
                    dateKey = startDateKey,
                    testTag = "range_start_button",
                    onClick = { pickerTarget = "START" },
                    modifier = Modifier.weight(1f)
                )
                RangeDateField(
                    label = "Sampai",
                    dateKey = endDateKey,
                    testTag = "range_end_button",
                    onClick = { pickerTarget = "END" },
                    modifier = Modifier.weight(1f)
                )
            }

            // Pintasan cepat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateRangePreset.entries.forEach { preset ->
                    val presetPair = remember(preset, todayKey) {
                        ReportDateRangeHelper.presetRange(preset, todayKey)
                    }
                    val isSelected = startDateKey == presetPair.first && endDateKey == presetPair.second
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectPreset(preset) },
                        label = {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("range_preset_${preset.name.lowercase()}")
                    )
                }
            }

            if (!rangeError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.expense.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, palette.expense.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("range_validation_error")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = palette.expenseText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = rangeError,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.expenseText
                        )
                    }
                }
            }
        }
    }

    pickerTarget?.let { target ->
        val initialKey = if (target == "START") startDateKey else endDateKey
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.dateKeyToUtcMidnightMillis(initialKey)
        )
        DatePickerDialog(
            onDismissRequest = { pickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val pickedKey = Formatters.utcMidnightMillisToDateKey(utcMillis)
                            if (target == "START") {
                                onSelectRange(pickedKey, endDateKey)
                            } else {
                                onSelectRange(startDateKey, pickedKey)
                            }
                        }
                        pickerTarget = null
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { pickerTarget = null }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun RangeDateField(
    label: String,
    dateKey: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = ReportDateRangeHelper.formatSingleIndonesianShort(dateKey),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ComparisonBadgePill(
    comparison: MetricComparison,
    invertColors: Boolean = false,
    onDarkSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val good = if (invertColors) comparison.isNegative else comparison.isPositive
    val bad = if (invertColors) comparison.isPositive else comparison.isNegative

    val textColor: Color
    val bgColor: Color
    if (onDarkSurface) {
        textColor = Color.White
        bgColor = Color.White.copy(alpha = if (good || bad) 0.2f else 0.14f)
    } else {
        textColor = when {
            good -> palette.incomeText
            bad -> palette.expenseText
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        bgColor = when {
            good -> palette.income.copy(alpha = 0.12f)
            bad -> palette.expense.copy(alpha = 0.12f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        }
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Text(
            text = comparison.badgeLabel(invertColors),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodTransactionsSheet(
    title: String,
    subtitle: String,
    type: TransactionType,
    transactions: List<WarungTransaction>,
    balancesVisible: Boolean,
    onToggleBalances: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    val filtered = remember(transactions, type) {
        transactions
            .filter { it.transactionType == type }
            .sortedWith(compareByDescending<WarungTransaction> { it.dateKey }.thenByDescending { it.transactionAtMillis })
    }
    val totalAmount = remember(filtered) { filtered.sumOf { it.amount } }
    val valueColor = if (type == TransactionType.PEMASUKAN) palette.incomeText else palette.expenseText

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
            )
            Text(
                text = "$subtitle • ${filtered.size} transaksi",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = (if (type == TransactionType.PEMASUKAN) palette.income else palette.expense).copy(alpha = 0.09f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleBalances)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (type == TransactionType.PEMASUKAN) "Total Pemasukan" else "Total Pengeluaran",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (balancesVisible) Formatters.formatRupiah(totalAmount) else MASKED_RUPIAH,
                        style = rupiahTextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                        color = valueColor
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Belum ada transaksi pada rentang ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .testTag("period_tx_drilldown_list")
            ) {
                items(filtered, key = { it.id.ifBlank { "${it.dateKey}_${it.transactionAtMillis}_${it.amount}" } }) { tx ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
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
                                    text = if (tx.platformName.isNotBlank()) "${tx.category} • ${tx.platformName}" else tx.category,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${ReportDateRangeHelper.formatSingleIndonesianShort(tx.dateKey)} • ${tx.paymentMethod}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (tx.note.isNotBlank()) {
                                    Text(
                                        text = tx.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (balancesVisible) Formatters.formatRupiah(tx.amount) else MASKED_RUPIAH,
                                style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                color = valueColor,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onToggleBalances)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.InterBranchTransfer
import com.example.ui.theme.WarungColorVars
import com.example.util.Formatters
import com.example.viewmodel.MultiBranchReportSummary
import kotlin.math.max

@Composable
fun BranchComparisonCard(
    summary: MultiBranchReportSummary,
    onSettleTransfer: ((InterBranchTransfer) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val incomeColor = WarungColorVars.LightIncome
    val expenseColor = WarungColorVars.LightExpense
    val profitColor = MaterialTheme.colorScheme.primary

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("branch_comparison_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Perbandingan Antar Cabang",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Total gabungan & angka tiap cabang tetap terpisah",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Ringkasan gabungan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryMiniMetric(
                    label = "Pemasukan Gab.",
                    value = Formatters.formatCompactRupiah(summary.combinedPemasukan),
                    color = incomeColor,
                    modifier = Modifier.weight(1f)
                )
                SummaryMiniMetric(
                    label = "Pengeluaran Gab.",
                    value = Formatters.formatCompactRupiah(summary.combinedPengeluaran),
                    color = expenseColor,
                    modifier = Modifier.weight(1f)
                )
                SummaryMiniMetric(
                    label = "Laba Gab.",
                    value = Formatters.formatCompactRupiah(summary.combinedLaba),
                    color = if (summary.combinedLaba >= 0) incomeColor else expenseColor,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(14.dp))

            // Grafik batang perbandingan antar cabang
            if (summary.comparisons.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = incomeColor, label = "Pemasukan")
                    LegendDot(color = expenseColor, label = "Pengeluaran")
                    LegendDot(color = profitColor, label = "Laba")
                }
                Spacer(Modifier.height(8.dp))

                val maxVal = summary.comparisons.maxOfOrNull {
                    max(max(it.pemasukan, it.pengeluaran), max(0L, it.laba))
                }?.coerceAtLeast(1L) ?: 1L

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                ) {
                    val count = summary.comparisons.size
                    val groupWidth = size.width / count.toFloat()
                    val innerPad = groupWidth * 0.16f
                    val barsArea = groupWidth - innerPad * 2f
                    val barGap = 4.dp.toPx()
                    val barWidth = ((barsArea - barGap * 2f) / 3f).coerceAtLeast(6f)
                    val bottomY = size.height - 6.dp.toPx()
                    val maxBarHeight = size.height - 14.dp.toPx()

                    drawLine(
                        color = Color.LightGray.copy(alpha = 0.6f),
                        start = Offset(0f, bottomY),
                        end = Offset(size.width, bottomY),
                        strokeWidth = 1.dp.toPx()
                    )

                    summary.comparisons.forEachIndexed { idx, bc ->
                        val startX = idx * groupWidth + innerPad
                        val vals = listOf(
                            bc.pemasukan.coerceAtLeast(0L) to incomeColor,
                            bc.pengeluaran.coerceAtLeast(0L) to expenseColor,
                            bc.laba.coerceAtLeast(0L) to profitColor
                        )
                        vals.forEachIndexed { bIdx, (v, col) ->
                            val h = (v.toFloat() / maxVal.toFloat()) * maxBarHeight
                            val left = startX + bIdx * (barWidth + barGap)
                            if (h > 0f) {
                                drawRoundRect(
                                    color = col,
                                    topLeft = Offset(left, bottomY - h),
                                    size = Size(barWidth, h),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    summary.comparisons.forEach { bc ->
                        Text(
                            text = bc.cabangName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            // Rincian angka per cabang (terpisah)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                summary.comparisons.forEach { bc ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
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
                                    text = bc.cabangName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${bc.paidOrdersCount} order",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Pemasukan", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    Formatters.formatRupiah(bc.pemasukan),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = incomeColor
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Pengeluaran", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    Formatters.formatRupiah(bc.pengeluaran),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = expenseColor
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Laba Bersih", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text(
                                    Formatters.formatRupiah(bc.laba),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (bc.laba >= 0) incomeColor else expenseColor
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Makol Bersih", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    Formatters.formatRupiah(bc.makolNet),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Menu Terlaris", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    if (bc.topMenuName.isNotBlank()) "${bc.topMenuName} (${bc.topMenuQty}x)" else "-",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Saldo Operasional: ${Formatters.formatRupiah(bc.wallets.total)} • Uang Laci: ${Formatters.formatRupiah(bc.uangLaci)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (summary.unsettledTransfers.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Pinjaman / Utang Antar Cabang (${Formatters.formatRupiah(summary.unsettledTransferTotal)})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                summary.unsettledTransfers.forEach { tr ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${tr.fromCabangName} → ${tr.toCabangName} (${tr.itemKindEnum.label})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${Formatters.formatRupiah(tr.remainingAmount)} • ${tr.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (onSettleTransfer != null) {
                            OutlinedButton(
                                onClick = { onSettleTransfer(tr) },
                                modifier = Modifier.testTag("comparison_settle_${tr.id}")
                            ) {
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

@Composable
private fun SummaryMiniMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

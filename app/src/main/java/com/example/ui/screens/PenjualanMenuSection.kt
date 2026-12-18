package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters
import com.example.viewmodel.HourlySalesPoint
import com.example.viewmodel.MenuCategorySalesRow
import com.example.viewmodel.MenuSalesRow
import com.example.viewmodel.SalesReportSummary
import java.util.Locale

fun LazyListScope.penjualanMenuItems(
    summary: SalesReportSummary,
    onPrintOrder: (SalesOrder) -> Unit,
    onRequestCancelOrReturn: (SalesOrder, OrderStatus) -> Unit
) {
    // 1. Ringkasan Omzet & Laba Kotor (Harga Jual - Harga Modal)
    item {
        SalesOverviewCard(summary = summary)
    }

    // 2. Grafik Penjualan per Jam
    item {
        HourlySalesCard(points = summary.hourlyPoints)
    }

    // 3. Penjualan per Kategori Menu
    item {
        CategorySalesCard(rows = summary.categoryRows)
    }

    // 4. Menu Terlaris & Penjualan per Menu
    item {
        MenuRankingCard(rows = summary.menuRows)
    }

    // 5. Daftar Pesanan Kasir Periode Ini
    item {
        Text(
            text = "Riwayat Pesanan Kasir (${summary.periodOrders.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(top = 4.dp)
        )
    }

    if (summary.periodOrders.isEmpty()) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Belum ada penjualan kasir pada periode ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }
        }
    } else {
        itemsIndexed(summary.periodOrders.take(40), key = { _, o -> o.id }) { _, order ->
            SalesOrderReportRow(
                order = order,
                onPrint = { onPrintOrder(order) },
                onCancel = { onRequestCancelOrReturn(order, OrderStatus.CANCELLED) },
                onReturn = { onRequestCancelOrReturn(order, OrderStatus.RETURNED) }
            )
        }
    }
}

@Composable
private fun SalesOverviewCard(summary: SalesReportSummary) {
    val palette = LocalWarungColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Penjualan Bersih",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = Formatters.formatRupiah(summary.netRevenue),
                        style = rupiahTextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = palette.incomeText,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${summary.paidOrdersCount} order • ${summary.totalItemsSold} porsi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Total Harga Modal",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = Formatters.formatRupiah(summary.totalCost),
                        style = rupiahTextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = palette.expenseText,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (summary.cancelledOrReturnedCount > 0) {
                        Text(
                            text = "${summary.cancelledOrReturnedCount} batal/retur",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.expenseText
                        )
                    } else {
                        Text(
                            text = "Sesuai modal menu",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Surface(
            color = if (summary.grossProfit >= 0) palette.incomeContainer else palette.expenseContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                (if (summary.grossProfit >= 0) palette.income else palette.expense).copy(alpha = 0.35f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Laba Kotor Penjualan",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    val marginFmt = String.format(Locale.forLanguageTag("id-ID"), "%.1f%%", summary.profitMarginPercent)
                    Text(
                        text = "Harga jual bersih dikurangi modal • Margin $marginFmt",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = Formatters.formatRupiah(summary.grossProfit),
                    style = rupiahTextStyle(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (summary.grossProfit >= 0) palette.incomeText else palette.expenseText
                )
            }
        }
    }
}

@Composable
private fun HourlySalesCard(points: List<HourlySalesPoint>) {
    val palette = LocalWarungColors.current
    val maxVal = remember(points) { (points.maxOfOrNull { it.revenue } ?: 0L).coerceAtLeast(1L) }
    val peakHour = remember(points) { points.filter { it.revenue > 0L }.maxByOrNull { it.revenue } }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Penjualan per Jam", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = if (peakHour != null) {
                            "Jam tersibuk ${peakHour.label} (${Formatters.formatRupiah(peakHour.revenue)} • ${peakHour.orderCount} order)"
                        } else {
                            "Distribusi omzet harian berdasarkan jam transaksi"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (points.all { it.revenue == 0L }) {
                Text(
                    text = "Belum ada penjualan tercatat di periode ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val barColor = MaterialTheme.colorScheme.primary
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    points.forEach { pt ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(38.dp)
                        ) {
                            if (pt.revenue > 0L) {
                                Text(
                                    text = Formatters.formatCompactRupiah(pt.revenue),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.incomeText,
                                    maxLines = 1
                                )
                            } else {
                                Text("", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Canvas(
                                modifier = Modifier
                                    .width(20.dp)
                                    .height(100.dp)
                            ) {
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset.Zero,
                                    size = size,
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                                val ratio = (pt.revenue.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                                if (ratio > 0f) {
                                    val barH = (size.height * ratio).coerceAtLeast(6.dp.toPx())
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(0f, size.height - barH),
                                        size = Size(size.width, barH),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = String.format(Locale.US, "%02d", pt.hour),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySalesCard(rows: List<MenuCategorySalesRow>) {
    val palette = LocalWarungColors.current
    val totalRev = remember(rows) { rows.sumOf { it.netRevenue }.coerceAtLeast(1L) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Penjualan per Kategori Menu", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }

            if (rows.isEmpty()) {
                Text(
                    text = "Belum ada data kategori menu terjual.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                rows.forEach { row ->
                    val ratio = (row.netRevenue.toFloat() / totalRev.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${row.category} (${row.qtySold} item)",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = Formatters.formatRupiah(row.netRevenue),
                                style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = palette.income,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = "Modal ${Formatters.formatRupiah(row.totalCost)} • Laba Kotor ${Formatters.formatRupiah(row.grossProfit)}",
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
private fun MenuRankingCard(rows: List<MenuSalesRow>) {
    val palette = LocalWarungColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Menu Terlaris & Laba per Menu", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }

            if (rows.isEmpty()) {
                Text(
                    text = "Belum ada menu terjual pada periode ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                rows.forEachIndexed { idx, row ->
                    if (idx > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = if (idx < 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (idx < 3) PutihBersih else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.menuName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${row.category} • ${row.qtySold} terjual • Modal ${Formatters.formatRupiah(row.totalCost)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatRupiah(row.netRevenue),
                                style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Laba ${Formatters.formatRupiah(row.grossProfit)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (row.grossProfit >= 0) palette.incomeText else palette.expenseText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SalesOrderReportRow(
    order: SalesOrder,
    onPrint: () -> Unit,
    onCancel: () -> Unit,
    onReturn: () -> Unit
) {
    val palette = LocalWarungColors.current
    val items = remember(order.itemsJson) { order.parseItems() }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${order.receiptNumber} • ${order.orderTypeEnum.label}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Surface(
                    color = when (order.orderStatusEnum) {
                        OrderStatus.PAID -> palette.incomeContainer
                        OrderStatus.DRAFT -> palette.goldContainer
                        else -> palette.expenseContainer
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = order.orderStatusEnum.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = when (order.orderStatusEnum) {
                            OrderStatus.PAID -> palette.incomeText
                            OrderStatus.DRAFT -> palette.gold
                            else -> palette.expenseText
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = items.joinToString(", ") { "${it.qty}x ${it.menuName}" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${Formatters.formatDateTimeFromMillis(order.orderAtMillis)} • ${order.cashierName}",
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    text = Formatters.formatRupiah(order.finalTotal),
                    style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold)
                )
            }
            if (order.orderStatusEnum == OrderStatus.PAID) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onPrint,
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cetak")
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Cancel, contentDescription = null, tint = palette.expenseText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Batal", color = palette.expenseText)
                    }
                    OutlinedButton(
                        onClick = onReturn,
                        colors = secondaryOutlinedColors(),
                        border = BorderStroke(1.dp, palette.goldAccent),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = null, tint = palette.gold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retur", color = palette.gold)
                    }
                }
            }
        }
    }
}

@Composable
fun CancelOrReturnOrderDialog(
    order: SalesOrder,
    targetStatus: OrderStatus,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = LocalWarungColors.current
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${targetStatus.label} ${order.receiptNumber}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Transaksi kas terkait akan dipindahkan ke Terhapus dan stok menu yang dilacak dikembalikan.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 120) reason = it },
                    label = { Text("Alasan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.expense)
            ) { Text("Konfirmasi") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

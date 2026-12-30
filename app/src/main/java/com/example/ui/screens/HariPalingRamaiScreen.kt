package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FullPeakDayAnalytics
import com.example.model.PeakDayMetric
import com.example.model.PeakDayPeriod
import com.example.model.PeakHourInfo
import com.example.model.SalesOrder
import com.example.model.WarungTransaction
import com.example.model.WeekdayAnalyticsBucket
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters

private val PeakGoldStart = Color(0xFFE3B04B)
private val PeakGoldEnd = Color(0xFFC48B22)
private val PeakGoldInk = Color(0xFF2B2214)

private val ForestStart = Color(0xFF3A664F)
private val ForestEnd = Color(0xFF2B4D3B)

@Composable
fun HariPalingRamaiScreen(
    branchLabel: String,
    salesOrders: List<SalesOrder>,
    transactions: List<WarungTransaction>,
    todayDateKey: String = Formatters.todayDateKey(),
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current

    var selectedMetric by remember { mutableStateOf(PeakDayMetric.JUMLAH_PESANAN) }
    var selectedPeriod by remember { mutableStateOf(PeakDayPeriod.EMPAT_MINGGU) }
    var selectedDayOfWeek by remember { mutableStateOf<Int?>(null) }

    // Dihitung hanya saat halaman dibuka / filter berubah (mengikuti cabang aktif)
    val report = remember(salesOrders, transactions, selectedMetric, selectedPeriod, todayDateKey) {
        FullPeakDayAnalytics.compute(
            salesOrders = salesOrders,
            transactions = transactions,
            metric = selectedMetric,
            period = selectedPeriod,
            todayDateKey = todayDateKey
        )
    }

    val activeDetailBucket: WeekdayAnalyticsBucket? = remember(report, selectedDayOfWeek) {
        report.buckets.firstOrNull { it.calendarDayOfWeek == selectedDayOfWeek }
            ?: report.busiestDay
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("hari_paling_ramai_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header kartu hijau hutan + kalimat ringkas hari paling ramai & paling sepi
        item(key = "peak_hero_summary") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ForestStart,
                shadowElevation = if (lowPower) 0.dp else 4.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .testTag("peak_page_hero")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(ForestStart, ForestEnd)))
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    tint = PeakGoldStart,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "HARI PALING RAMAI",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.2.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.5.sp
                                ),
                                color = Color.White.copy(alpha = 0.70f)
                            )
                            Text(
                                text = branchLabel.ifBlank { "Cabang 1" } + " • WIB (Asia/Jakarta)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (report.hasData && report.busiestDay != null) {
                        val busy = report.busiestDay
                        val quiet = report.quietestDay
                        val summaryAnnotated = buildAnnotatedString {
                            append("Paling ramai hari ")
                            withStyle(SpanStyle(color = PeakGoldStart, fontWeight = FontWeight.ExtraBold)) {
                                append(busy.fullLabel)
                            }
                            append(" (rata-rata ${busy.formattedAvg(selectedMetric)})")
                            if (quiet != null && quiet.calendarDayOfWeek != busy.calendarDayOfWeek) {
                                append(", paling sepi hari ")
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(quiet.fullLabel)
                                }
                                append(" (rata-rata ${quiet.formattedAvg(selectedMetric)})")
                            }
                            append(".")
                        }
                        Text(
                            text = summaryAnnotated,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.testTag("peak_page_summary_text")
                        )
                    } else {
                        Text(
                            text = "Belum ada pesanan selesai pada periode ini untuk menghitung hari paling ramai.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.testTag("peak_page_empty_text")
                        )
                    }

                    Text(
                        text = if (report.usesSalesOrders) {
                            "Dihitung dari pesanan lunas (tanpa batal/retur) • rata-rata per hari"
                        } else {
                            "Dihitung dari transaksi pemasukan operasional • rata-rata per hari"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }
        }

        // Pilihan Ukuran: Jumlah Pesanan, Jumlah Item, Omzet
        item(key = "peak_metric_selector") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Ukuran",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PeakDayMetric.entries.forEach { metric ->
                        val selected = selectedMetric == metric
                        FilterChip(
                            selected = selected,
                            onClick = { selectedMetric = metric },
                            label = {
                                Text(
                                    text = metric.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ForestStart,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("peak_metric_${metric.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Pilihan Periode: 4 Minggu, 3 Bulan, 12 Bulan, Semua
        item(key = "peak_period_selector") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Periode",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PeakDayPeriod.entries.forEach { period ->
                        val selected = selectedPeriod == period
                        FilterChip(
                            selected = selected,
                            onClick = { selectedPeriod = period },
                            label = {
                                Text(
                                    text = period.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PeakGoldStart,
                                selectedLabelColor = PeakGoldInk
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("peak_period_${period.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = "Rentang: ${Formatters.formatDateIndonesian(report.startDateKey)} – ${Formatters.formatDateIndonesian(report.endDateKey)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Grafik batang Senin sampai Minggu (hari tertinggi berwarna emas + label "Paling Ramai")
        item(key = "peak_bar_chart") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                elevation = CardDefaults.cardElevation(defaultElevation = if (lowPower) 0.dp else 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("peak_bar_chart_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Rata-rata ${selectedMetric.label}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (report.hasData) {
                            Text(
                                text = "Ketuk batang",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val maxAvg = remember(report, selectedMetric) {
                        report.buckets.maxOfOrNull { it.avgValueFor(selectedMetric) }?.coerceAtLeast(1.0) ?: 1.0
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        report.buckets.forEach { bucket ->
                            val value = bucket.avgValueFor(selectedMetric)
                            val isBusiest = report.hasData &&
                                report.busiestDay?.calendarDayOfWeek == bucket.calendarDayOfWeek
                            val isSelected = activeDetailBucket?.calendarDayOfWeek == bucket.calendarDayOfWeek
                            val ratio = if (value > 0.0) {
                                (value / maxAvg).toFloat().coerceIn(0.10f, 1f)
                            } else {
                                0.04f
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        else Color.Transparent
                                    )
                                    .clickable { selectedDayOfWeek = bucket.calendarDayOfWeek }
                                    .padding(horizontal = 2.dp, vertical = 6.dp)
                                    .testTag("peak_bar_${bucket.shortLabel.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                if (isBusiest) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = PeakGoldStart,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    ) {
                                        Text(
                                            text = "Paling\nRamai",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                lineHeight = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = PeakGoldInk,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = bucket.formattedAvgCompact(selectedMetric),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        fontWeight = if (isBusiest || isSelected) FontWeight.Bold else FontWeight.Normal,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isBusiest) PeakGoldEnd else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.76f)
                                        .weight(1f, fill = false)
                                        .height(124.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(ratio)
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                                            .background(
                                                when {
                                                    isBusiest -> Brush.verticalGradient(listOf(PeakGoldStart, PeakGoldEnd))
                                                    isSelected -> Brush.verticalGradient(listOf(ForestStart, ForestEnd))
                                                    else -> Brush.verticalGradient(
                                                        listOf(
                                                            ForestStart.copy(alpha = 0.55f),
                                                            ForestEnd.copy(alpha = 0.42f)
                                                        )
                                                    )
                                                }
                                            )
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = bucket.shortLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isBusiest || isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                    ),
                                    color = if (isBusiest) {
                                        if (palette.isDark) PeakGoldStart else PeakGoldEnd
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Rincian saat batang diketuk
        if (activeDetailBucket != null) {
            item(key = "peak_day_detail") {
                val isBusiest = report.busiestDay?.calendarDayOfWeek == activeDetailBucket.calendarDayOfWeek && report.hasData
                val avgPeakHourText = activeDetailBucket.peakHour?.let { PeakHourInfo(it, activeDetailBucket.peakHourCount).label } ?: "-"
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (isBusiest) 1.5.dp else 1.dp,
                        color = if (isBusiest) PeakGoldStart else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (lowPower) 0.dp else 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("peak_day_detail_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                                if (isBusiest) {
                                    Icon(
                                        imageVector = Icons.Outlined.Star,
                                        contentDescription = null,
                                        tint = PeakGoldEnd,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = "Rincian Hari ${activeDetailBucket.fullLabel}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (isBusiest) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = PeakGoldStart.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = "Paling Ramai",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (palette.isDark) PeakGoldStart else PeakGoldEnd,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Muncul ${activeDetailBucket.dayOccurrences}× dalam periode ${selectedPeriod.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DetailMiniStat(
                                label = "Rata-rata Pesanan",
                                value = activeDetailBucket.formattedAvgCompact(PeakDayMetric.JUMLAH_PESANAN),
                                sub = "Total ${activeDetailBucket.totalOrders}",
                                modifier = Modifier.weight(1f)
                            )
                            DetailMiniStat(
                                label = "Rata-rata Item",
                                value = if (report.usesSalesOrders) {
                                    activeDetailBucket.formattedAvgCompact(PeakDayMetric.JUMLAH_ITEM)
                                } else "-",
                                sub = if (report.usesSalesOrders) "Total ${activeDetailBucket.totalItems}" else "Perlu data Kasir",
                                modifier = Modifier.weight(1f)
                            )
                            DetailMiniStat(
                                label = "Rata-rata Omzet",
                                value = Formatters.formatCompactRupiah(activeDetailBucket.avgRevenue),
                                sub = Formatters.formatRupiah(activeDetailBucket.totalRevenue),
                                modifier = Modifier.weight(1.25f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Jam paling ramai hari ${activeDetailBucket.fullLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = avgPeakHourText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Baris "Jam paling ramai" (keseluruhan periode)
        item(key = "peak_hour_overall") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                elevation = CardDefaults.cardElevation(defaultElevation = if (lowPower) 0.dp else 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("peak_hour_overall_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = PeakGoldStart.copy(alpha = 0.22f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = if (palette.isDark) PeakGoldStart else PeakGoldEnd,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Jam paling ramai",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (report.peakHourOverall != null) {
                                "${report.peakHourOverall.eventCount} pesanan tercatat pada jam tersebut"
                            } else {
                                "Belum cukup data waktu pesanan"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = report.peakHourOverall?.label ?: "-",
                        style = rupiahTextStyle(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.End
                        ).copy(fontFamily = InterFamily, fontFeatureSettings = "tnum"),
                        color = if (palette.isDark) PeakGoldStart else PeakGoldEnd,
                        modifier = Modifier.testTag("peak_hour_overall_value")
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailMiniStat(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

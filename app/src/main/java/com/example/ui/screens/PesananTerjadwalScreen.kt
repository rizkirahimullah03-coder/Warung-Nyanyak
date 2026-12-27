package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.model.KitchenItemSummary
import com.example.model.PaymentMethod
import com.example.model.ScheduledOrder
import com.example.model.ScheduledOrderCalculations
import com.example.model.ScheduledOrderStatus
import com.example.model.ScheduledOrderTab
import com.example.model.ScheduledOrderType
import com.example.model.UserRole
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernEmptyCard
import com.example.ui.components.ModernIconBadge
import com.example.ui.components.ModernMiniStatTile
import com.example.ui.components.ModernSectionHeroHeader
import com.example.ui.components.NyanyakPalette
import com.example.ui.components.rememberModernAccentColors
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import java.io.File
import java.util.Calendar
import java.util.Locale

@Composable
fun PesananTerjadwalSection(
    userRole: UserRole,
    branchName: String,
    orders: List<ScheduledOrder>,
    todayKey: String = Formatters.todayDateKey(),
    isSaving: Boolean,
    onCreateNew: (defaultDateKey: String) -> Unit,
    onEdit: (ScheduledOrder) -> Unit,
    onDuplicate: (ScheduledOrder) -> Unit,
    onUpdateStatus: (ScheduledOrder, ScheduledOrderStatus, PaymentMethod) -> Unit,
    onCreateBon: (ScheduledOrder) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalWarungColors.current
    val isStaf = userRole == UserRole.STAF
    val tomorrowKey = remember(todayKey) { ScheduledOrderCalculations.offsetDateKey(todayKey, 1) }
    val weekEndKey = remember(todayKey) { ScheduledOrderCalculations.offsetDateKey(todayKey, 6) }

    val availableTabs = remember(isStaf) {
        if (isStaf) listOf(ScheduledOrderTab.HARI_INI, ScheduledOrderTab.BESOK)
        else ScheduledOrderTab.entries
    }
    var selectedTab by remember { mutableStateOf(ScheduledOrderTab.HARI_INI) }
    var searchQuery by remember { mutableStateOf("") }
    var showCalendar by remember { mutableStateOf(false) }
    var selectedCalendarDateKey by remember { mutableStateOf<String?>(null) }

    val todayParts = todayKey.split("-")
    var calYear by remember { mutableIntStateOf(todayParts.getOrNull(0)?.toIntOrNull() ?: 2026) }
    var calMonth by remember { mutableIntStateOf((todayParts.getOrNull(1)?.toIntOrNull() ?: 1) - 1) }

    var settleOrderTarget by remember { mutableStateOf<ScheduledOrder?>(null) }
    var cancelOrderTarget by remember { mutableStateOf<ScheduledOrder?>(null) }

    val activeSummaryDateKey = remember(selectedCalendarDateKey, selectedTab, todayKey, tomorrowKey) {
        selectedCalendarDateKey ?: when (selectedTab) {
            ScheduledOrderTab.BESOK -> tomorrowKey
            else -> todayKey
        }
    }

    val orderCountsByDate = remember(orders) { ScheduledOrderCalculations.orderCountsByDate(orders) }
    val filteredOrders = remember(orders, selectedTab, todayKey, tomorrowKey, weekEndKey, selectedCalendarDateKey, searchQuery) {
        ScheduledOrderCalculations.filterOrders(
            orders = orders,
            tab = selectedTab,
            todayKey = todayKey,
            tomorrowKey = tomorrowKey,
            weekEndKey = weekEndKey,
            selectedCalendarDateKey = selectedCalendarDateKey,
            searchQuery = searchQuery
        )
    }
    val kitchenSummary = remember(orders, activeSummaryDateKey) {
        ScheduledOrderCalculations.computeKitchenSummary(orders, activeSummaryDateKey)
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("scheduled_orders_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header_controls") {
                val activeCount = remember(orders) {
                    orders.count { it.statusEnum != ScheduledOrderStatus.BATAL && it.statusEnum != ScheduledOrderStatus.SELESAI }
                }
                val todayCount = remember(orders, todayKey) {
                    orders.count { it.dateKey == todayKey && it.statusEnum != ScheduledOrderStatus.BATAL }
                }
                val tomorrowCount = remember(orders, tomorrowKey) {
                    orders.count { it.dateKey == tomorrowKey && it.statusEnum != ScheduledOrderStatus.BATAL }
                }
                val tealColors = rememberModernAccentColors(ModernAccent.TEAL)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernSectionHeroHeader(
                        title = "Pesanan Terjadwal",
                        subtitle = if (branchName.isNotBlank()) "$branchName • Pre-order, DP & pengingat dapur" else "Kelola pre-order, DP otomatis & pengingat dapur",
                        icon = Icons.Outlined.CalendarMonth,
                        accent = ModernAccent.TEAL,
                        badgeText = "$activeCount Aktif"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModernMiniStatTile(
                                label = "Hari Ini",
                                value = "$todayCount order",
                                icon = Icons.Outlined.Event,
                                accent = ModernAccent.EMERALD,
                                modifier = Modifier.weight(1f)
                            )
                            ModernMiniStatTile(
                                label = "Besok",
                                value = "$tomorrowCount order",
                                icon = Icons.Outlined.CalendarMonth,
                                accent = ModernAccent.AMBER,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari pelanggan, HP, menu...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scheduled_search_input")
                        )
                        Surface(
                            onClick = { showCalendar = !showCalendar },
                            shape = RoundedCornerShape(14.dp),
                            color = if (showCalendar) tealColors.start else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (showCalendar) tealColors.start else tealColors.tintContent.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("scheduled_toggle_calendar_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (showCalendar) Icons.Outlined.FormatListBulleted else Icons.Outlined.CalendarMonth,
                                    contentDescription = if (showCalendar) "Tampilan daftar" else "Tampilan kalender",
                                    tint = if (showCalendar) PutihBersih else tealColors.tintContent
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableTabs.forEach { tab ->
                            val isSelected = selectedCalendarDateKey == null && selectedTab == tab
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedCalendarDateKey = null
                                    selectedTab = tab
                                },
                                label = { Text(tab.label, fontWeight = FontWeight.SemiBold) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("scheduled_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (showCalendar) {
                item(key = "calendar_view") {
                    MonthlyOrderCalendarCard(
                        year = calYear,
                        monthZeroBased = calMonth,
                        selectedDateKey = selectedCalendarDateKey ?: activeSummaryDateKey,
                        todayKey = todayKey,
                        orderCounts = orderCountsByDate,
                        onPrevMonth = {
                            if (calMonth == 0) {
                                calMonth = 11; calYear--
                            } else {
                                calMonth--
                            }
                        },
                        onNextMonth = {
                            if (calMonth == 11) {
                                calMonth = 0; calYear++
                            } else {
                                calMonth++
                            }
                        },
                        onSelectDate = { picked ->
                            selectedCalendarDateKey = picked
                        }
                    )
                }
            }

            // Ringkasan Dapur
            item(key = "kitchen_summary") {
                KitchenSummaryCard(
                    dateKey = activeSummaryDateKey,
                    summary = kitchenSummary
                )
            }

            if (filteredOrders.isEmpty()) {
                item(key = "empty_scheduled") {
                    ModernEmptyCard(
                        icon = Icons.Outlined.Event,
                        title = "Belum ada pesanan terjadwal",
                        subtitle = "Tekan + Pesanan Terjadwal untuk mencatat pesanan, DP otomatis, dan pengingat.",
                        accent = ModernAccent.TEAL
                    )
                }
            } else {
                items(filteredOrders, key = { it.id.ifBlank { "${it.dateKey}_${it.timeSlot}_${it.customerName}" } }) { order ->
                    ScheduledOrderCard(
                        order = order,
                        showFinancialDetails = !isStaf,
                        isSaving = isSaving,
                        onOpenWhatsApp = {
                            val url = ScheduledOrderCalculations.buildWhatsAppUrl(order.customerPhone)
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            } catch (_: Exception) {
                                onFeedback("Tidak dapat membuka WhatsApp di perangkat ini.")
                            }
                        },
                        onShareWhatsApp = {
                            val text = ScheduledOrderCalculations.buildWhatsAppShareText(order, branchName)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Bagikan Pesanan ke WhatsApp"))
                        },
                        onAddToCalendar = {
                            val exported = exportOrOpenIcs(context, order, branchName)
                            onFeedback(
                                if (exported) "File kalender (.ics) dibuka dengan pengingat 2 jam & 1 hari sebelumnya."
                                else "Membuka Google Kalender..."
                            )
                        },
                        onCreateBon = { onCreateBon(order) },
                        onEdit = { onEdit(order) },
                        onDuplicate = { onDuplicate(order) },
                        onMarkStatus = { target ->
                            if (target == ScheduledOrderStatus.SELESAI && order.remainingAmount > 0L && !order.isPaidOff) {
                                settleOrderTarget = order
                            } else {
                                onUpdateStatus(order, target, PaymentMethod.TUNAI)
                            }
                        },
                        onRequestCancel = { cancelOrderTarget = order }
                    )
                }
            }
        }

        val fabTeal = rememberModernAccentColors(ModernAccent.TEAL)
        ExtendedFloatingActionButton(
            onClick = { onCreateNew(selectedCalendarDateKey ?: tomorrowKey) },
            containerColor = fabTeal.start,
            contentColor = PutihBersih,
            shape = RoundedCornerShape(16.dp),
            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
            text = { Text("+ Pesanan Terjadwal", fontWeight = FontWeight.Bold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .heightIn(min = 52.dp)
                .testTag("scheduled_fab_add")
        )
    }

    settleOrderTarget?.let { order ->
        var chosenWallet by remember(order.id) { mutableStateOf(PaymentMethod.TUNAI) }
        AlertDialog(
            onDismissRequest = { settleOrderTarget = null },
            title = { Text("Pelunasan Pesanan", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tandai pesanan ${order.customerName} Selesai dan catat sisa bayar ${Formatters.formatRupiah(order.remainingAmount)} sebagai Pemasukan kategori Pesanan?")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(PaymentMethod.TUNAI, PaymentMethod.QRIS, PaymentMethod.TRANSFER, PaymentMethod.SALDO_PLATFORM).forEach { m ->
                            FilterChip(
                                selected = chosenWallet == m,
                                onClick = { chosenWallet = m },
                                label = { Text(m.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateStatus(order, ScheduledOrderStatus.SELESAI, chosenWallet)
                    settleOrderTarget = null
                }) {
                    Text("Selesai & Lunasi")
                }
            },
            dismissButton = {
                TextButton(onClick = { settleOrderTarget = null }) { Text("Batal") }
            }
        )
    }

    cancelOrderTarget?.let { order ->
        AlertDialog(
            onDismissRequest = { cancelOrderTarget = null },
            title = { Text("Batalkan Pesanan?", fontWeight = FontWeight.Bold) },
            text = { Text("Pesanan ${order.customerName} (${order.dateKey} ${order.timeSlot}) akan diubah ke status Batal.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onUpdateStatus(order, ScheduledOrderStatus.BATAL, PaymentMethod.TUNAI)
                        cancelOrderTarget = null
                    }
                ) {
                    Text("Ya, Batalkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelOrderTarget = null }) { Text("Kembali") }
            }
        )
    }
}

@Composable
private fun KitchenSummaryCard(
    dateKey: String,
    summary: List<KitchenItemSummary>
) {
    val palette = LocalWarungColors.current
    val amberColors = rememberModernAccentColors(ModernAccent.AMBER)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, amberColors.tintContent.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scheduled_kitchen_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModernIconBadge(
                        icon = Icons.Outlined.Restaurant,
                        accent = ModernAccent.AMBER,
                        sizeDp = 32
                    )
                    Text(
                        text = "Ringkasan Dapur • ${Formatters.formatDateShort(dateKey)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = amberColors.tintBg
                ) {
                    Text(
                        text = "${summary.sumOf { it.totalQty }} porsi",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = amberColors.tintContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (summary.isEmpty()) {
                Text(
                    text = "Belum ada menu yang harus disiapkan untuk tanggal ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    summary.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(item.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "x ${item.totalQty}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = palette.incomeText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyOrderCalendarCard(
    year: Int,
    monthZeroBased: Int,
    selectedDateKey: String,
    todayKey: String,
    orderCounts: Map<String, Int>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit
) {
    val monthNames = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )
    val dayHeaders = listOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1 // 0..6
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scheduled_calendar_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPrevMonth) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
                }
                Text(
                    text = "${monthNames.getOrElse(monthZeroBased) { "" }} $year",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val totalCells = ((firstDayOfWeek + daysInMonth + 6) / 7) * 7
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0 until totalCells / 7) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNum = cellIndex - firstDayOfWeek + 1
                            if (dayNum in 1..daysInMonth) {
                                val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, dayNum)
                                val count = orderCounts[dateKey] ?: 0
                                val isSelected = dateKey == selectedDateKey
                                val isToday = dateKey == todayKey
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> NyanyakPalette.BrickRed
                                                isToday -> NyanyakPalette.SoftGold.copy(alpha = 0.35f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable { onSelectDate(dateKey) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSelected || isToday || count > 0) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (isSelected) PutihBersih else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (count > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) PutihBersih else NyanyakPalette.BrickRed)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduledOrderCard(
    order: ScheduledOrder,
    showFinancialDetails: Boolean,
    isSaving: Boolean,
    onOpenWhatsApp: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onAddToCalendar: () -> Unit,
    onCreateBon: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMarkStatus: (ScheduledOrderStatus) -> Unit,
    onRequestCancel: () -> Unit
) {
    val palette = LocalWarungColors.current
    val status = order.statusEnum
    val (statusBg, statusFg) = when (status) {
        ScheduledOrderStatus.DIJADWALKAN -> Color(0xFFFFF0D9) to Color(0xFF9A5600)
        ScheduledOrderStatus.DIPROSES -> Color(0xFFE3F2FD) to Color(0xFF0D47A1)
        ScheduledOrderStatus.SIAP -> Color(0xFFE6F7ED) to Color(0xFF0E6F39)
        ScheduledOrderStatus.SELESAI -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        ScheduledOrderStatus.BATAL -> palette.expenseContainer to palette.expenseText
    }

    val cardAccent = when (status) {
        ScheduledOrderStatus.DIJADWALKAN -> ModernAccent.AMBER
        ScheduledOrderStatus.DIPROSES -> ModernAccent.BLUE
        ScheduledOrderStatus.SIAP -> ModernAccent.EMERALD
        ScheduledOrderStatus.SELESAI -> ModernAccent.SLATE
        ScheduledOrderStatus.BATAL -> ModernAccent.ROSE
    }
    val cardAccentColors = rememberModernAccentColors(cardAccent)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, cardAccentColors.tintContent.copy(alpha = 0.22f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scheduled_order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = cardAccentColors.start,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = ScheduledOrderCalculations.normalizeTimeSlot(order.timeSlot),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = PutihBersih,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = order.customerName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatters.formatDateShort(order.dateKey)} • ${order.orderTypeEnum.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(color = statusBg, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = status.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (order.orderTypeEnum == ScheduledOrderType.ANTAR && order.deliveryAddress.isNotBlank()) {
                Text(
                    text = "Alamat: ${order.deliveryAddress}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (order.items.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    order.items.forEach { item ->
                        Text(
                            text = "• ${item.name} x${item.qty}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            if (order.note.isNotBlank()) {
                Text(
                    text = "Catatan: ${order.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Ringkasan pembayaran (tetap ringkas untuk Staf, lengkap untuk CEO/Owner)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (order.isPaidOff) "Lunas" else "DP ${Formatters.formatRupiah(order.dpAmount)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.incomeText
                )
                if (showFinancialDetails) {
                    Text(
                        text = "Total ${Formatters.formatRupiah(order.totalAmount)} • Sisa ${Formatters.formatRupiah(order.remainingAmount)}",
                        style = rupiahTextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = if (order.remainingAmount > 0L) palette.expenseText else palette.incomeText
                    )
                } else if (order.remainingAmount > 0L) {
                    Text(
                        text = "Belum Lunas",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.expenseText
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            // Aksi cepat: WA, Bagikan, Kalender, Bon, Ubah, Duplikat
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (order.customerPhone.isNotBlank()) {
                    OutlinedButton(onClick = onOpenWhatsApp, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF0E8A44))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("WA", maxLines = 1)
                    }
                }
                OutlinedButton(onClick = onShareWhatsApp, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Bagikan WA", maxLines = 1)
                }
                OutlinedButton(onClick = onAddToCalendar, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kalender HP", maxLines = 1)
                }
                OutlinedButton(onClick = onCreateBon, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Buat Bon", maxLines = 1)
                }
                OutlinedButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ubah", maxLines = 1)
                }
                OutlinedButton(onClick = onDuplicate, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Duplikat", maxLines = 1)
                }
            }

            if (status != ScheduledOrderStatus.BATAL && status != ScheduledOrderStatus.SELESAI) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val nextStatus = when (status) {
                        ScheduledOrderStatus.DIJADWALKAN -> ScheduledOrderStatus.DIPROSES
                        ScheduledOrderStatus.DIPROSES -> ScheduledOrderStatus.SIAP
                        ScheduledOrderStatus.SIAP -> ScheduledOrderStatus.SELESAI
                        else -> ScheduledOrderStatus.SELESAI
                    }
                    Button(
                        enabled = !isSaving,
                        onClick = { onMarkStatus(nextStatus) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0E8A44),
                            contentColor = PutihBersih
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("scheduled_status_next_${order.id}")
                    ) {
                        Text("→ ${nextStatus.label}", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        enabled = !isSaving,
                        onClick = onRequestCancel,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.expenseText.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.expenseText),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("scheduled_btn_batal_${order.id}")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Batal", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Batal")
                    }
                }
            }
        }
    }
}

private fun exportOrOpenIcs(
    context: android.content.Context,
    order: ScheduledOrder,
    branchName: String
): Boolean {
    return try {
        val dir = File(context.cacheDir, "calendar").apply { mkdirs() }
        val file = File(dir, "pesanan_${order.id.ifBlank { order.dateKey }}.ics")
        file.writeText(ScheduledOrderCalculations.buildIcsContent(order, branchName))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/calendar")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Tambahkan ke Kalender"))
        true
    } catch (_: Exception) {
        try {
            val url = ScheduledOrderCalculations.buildGoogleCalendarUrl(order, branchName)
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
        }
        false
    }
}

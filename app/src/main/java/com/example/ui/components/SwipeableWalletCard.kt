package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DrawerMovement
import com.example.model.WarungTransaction
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import com.example.viewmodel.DailyWalletAnalytics
import com.example.viewmodel.DailyWalletSnapshot
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableWalletCard(
    allTransactions: List<WarungTransaction>,
    drawerInitialAmount: Long,
    drawerMovements: List<DrawerMovement>,
    balancesVisible: Boolean,
    balanceCountdownSeconds: Int,
    canSwipeHistory: Boolean,
    onToggleBalances: () -> Unit,
    onHideBalances: () -> Unit,
    onOpenDayTransactions: ((String) -> Unit)? = null,
    branchLabel: String = "",
    tagPrefix: String = "wallet_card",
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val scope = rememberCoroutineScope()
    val todayKey = remember { Formatters.todayDateKey() }

    var extraMinDays by remember { mutableIntStateOf(30) }
    var showDatePicker by remember { mutableStateOf(false) }

    val dateKeys = remember(allTransactions, todayKey, canSwipeHistory, extraMinDays) {
        if (!canSwipeHistory) {
            listOf(todayKey)
        } else {
            DailyWalletAnalytics.buildAvailableDateKeys(
                allTransactions = allTransactions,
                todayKey = todayKey,
                minDays = extraMinDays
            )
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { dateKeys.size }
    )

    // Sembunyikan saldo otomatis saat berpindah ke hari lain
    var lastSettledPage by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (page != lastSettledPage) {
                    lastSettledPage = page
                    onHideBalances()
                }
            }
    }

    val activeDateKey = dateKeys.getOrElse(pagerState.currentPage) { todayKey }
    val isOnToday = pagerState.currentPage == 0

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            reverseLayout = true,
            userScrollEnabled = canSwipeHistory && dateKeys.size > 1,
            pageSpacing = 12.dp,
            contentPadding = PaddingValues(horizontal = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_pager")
        ) { pageIndex ->
            val cardDateKey = dateKeys.getOrElse(pageIndex) { todayKey }
            val snapshot = remember(
                cardDateKey,
                allTransactions,
                drawerInitialAmount,
                drawerMovements
            ) {
                DailyWalletAnalytics.calculateSnapshotForDate(
                    dateKey = cardDateKey,
                    allTransactions = allTransactions,
                    drawerInitialAmount = drawerInitialAmount,
                    drawerMovements = drawerMovements
                )
            }

            BankingWalletDayCard(
                snapshot = snapshot,
                todayKey = todayKey,
                branchLabel = branchLabel,
                balancesVisible = balancesVisible,
                balanceCountdownSeconds = balanceCountdownSeconds,
                canSwipeHistory = canSwipeHistory,
                onToggleBalances = onToggleBalances,
                onOpenCalendar = if (canSwipeHistory) {
                    { showDatePicker = true }
                } else null,
                onOpenDayTransactions = if (canSwipeHistory && onOpenDayTransactions != null) {
                    { onOpenDayTransactions(cardDateKey) }
                } else null,
                tagPrefix = tagPrefix
            )
        }

        // Indikator titik posisi & tombol cepat "Hari Ini" (khusus CEO / Owner)
        if (canSwipeHistory && dateKeys.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.testTag("${tagPrefix}_dots")
                ) {
                    val maxDots = 7
                    val totalPages = dateKeys.size
                    val windowStart = (pagerState.currentPage - maxDots / 2)
                        .coerceIn(0, (totalPages - maxDots).coerceAtLeast(0))
                    val windowEnd = (windowStart + maxDots - 1).coerceAtMost(totalPages - 1)
                    // Urutkan kiri (terlama) -> kanan (Hari Ini) sesuai arah reverseLayout
                    for (p in windowEnd downTo windowStart) {
                        val isActive = p == pagerState.currentPage
                        val isTodayDot = p == 0
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(if (isActive) 22.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isActive -> MaterialTheme.colorScheme.primary
                                        isTodayDot -> palette.goldAccent
                                        else -> MaterialTheme.colorScheme.outline
                                    }
                                )
                        )
                    }
                }

                if (!isOnToday) {
                    Surface(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(0)
                            }
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.testTag("${tagPrefix}_today_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Today,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Hari Ini",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Geser kanan untuk hari sebelumnya →",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (showDatePicker && canSwipeHistory) {
        val todayUtcMillis = remember(todayKey) { Formatters.dateKeyToUtcMidnightMillis(todayKey) }
        val initialSelectedMillis = remember(activeDateKey) { Formatters.dateKeyToUtcMidnightMillis(activeDateKey) }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialSelectedMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= todayUtcMillis
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedMillis = datePickerState.selectedDateMillis
                        showDatePicker = false
                        if (pickedMillis != null) {
                            val pickedKey = Formatters.utcMidnightMillisToDateKey(pickedMillis)
                            val clampedKey = if (pickedKey > todayKey) todayKey else pickedKey
                            val offsetDays = Formatters.daysBetween(clampedKey, todayKey).coerceAtLeast(0)
                            if (offsetDays >= extraMinDays) {
                                extraMinDays = (offsetDays + 7).coerceAtMost(730)
                            }
                            val targetPage = offsetDays.coerceAtMost(729)
                            scope.launch {
                                if (targetPage != pagerState.currentPage) {
                                    onHideBalances()
                                }
                                pagerState.animateScrollToPage(targetPage)
                            }
                        }
                    }
                ) {
                    Text("Pilih Tanggal")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun BankingWalletDayCard(
    snapshot: DailyWalletSnapshot,
    todayKey: String,
    branchLabel: String,
    balancesVisible: Boolean,
    balanceCountdownSeconds: Int,
    canSwipeHistory: Boolean,
    onToggleBalances: () -> Unit,
    onOpenCalendar: (() -> Unit)?,
    onOpenDayTransactions: (() -> Unit)?,
    tagPrefix: String
) {
    val palette = LocalWarungColors.current
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        Formatters.formatCardDateLabel(snapshot.dateKey, todayKey)
    }
    val goldSoft = Color(0xFFF6D98B)
    val cardGradient = remember(palette.heroStart, palette.heroEnd) {
        Brush.linearGradient(
            colors = listOf(
                palette.heroStart,
                palette.heroEnd,
                Color(0xFF631715)
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 900f)
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, palette.goldAccent.copy(alpha = 0.85f)),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .then(
                if (onOpenDayTransactions != null) {
                    Modifier.clickable(onClick = onOpenDayTransactions)
                } else {
                    Modifier
                }
            )
            .testTag("${tagPrefix}_day_${snapshot.dateKey}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
        ) {
            // Dekorasi lengkung emas halus bergaya kartu perbankan
            Canvas(modifier = Modifier.matchParentSize()) {
                val arcColor = Color(0xFFE3B04B).copy(alpha = 0.16f)
                val arcColorSoft = Color(0xFFFFFFFF).copy(alpha = 0.06f)
                drawCircle(
                    color = arcColor,
                    radius = size.minDimension * 0.62f,
                    center = Offset(size.width * 0.92f, size.height * 0.08f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = arcColorSoft,
                    radius = size.minDimension * 0.48f,
                    center = Offset(size.width * 0.95f, size.height * 0.12f)
                )
                drawCircle(
                    color = arcColor,
                    radius = size.minDimension * 0.40f,
                    center = Offset(size.width * 0.02f, size.height * 0.96f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header kartu: judul, cabang (jika multi-cabang), tanggal, kalender, ikon mata
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Saldo Dompet",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = PutihBersih,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (branchLabel.isNotBlank()) {
                                Surface(
                                    color = goldSoft.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(0.8.dp, goldSoft.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Storefront,
                                            contentDescription = null,
                                            tint = goldSoft,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = branchLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = goldSoft,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dateTitle,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = goldSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("${tagPrefix}_date_label")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (onOpenCalendar != null) {
                            IconButton(
                                onClick = onOpenCalendar,
                                modifier = Modifier.testTag("${tagPrefix}_calendar_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = "Pilih tanggal saldo dompet",
                                    tint = goldSoft,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        BalanceEyePill(
                            isVisible = balancesVisible,
                            countdownSeconds = balanceCountdownSeconds,
                            onToggle = onToggleBalances,
                            onLightBackground = false,
                            modifier = Modifier.testTag("${tagPrefix}_eye_toggle")
                        )
                    }
                }

                // Total Saldo Dompet Akhir Hari
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Total Saldo Akhir",
                        style = MaterialTheme.typography.labelSmall,
                        color = PutihBersih.copy(alpha = 0.78f)
                    )
                    MaskedCardAmount(
                        amount = snapshot.closingBalance,
                        isVisible = balancesVisible,
                        onToggle = onToggleBalances,
                        color = PutihBersih,
                        fontSize = 27,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("${tagPrefix}_total_balance")
                    )
                }

                // Ringkasan Harian: Saldo Awal, Uang Masuk, Uang Keluar, Saldo Akhir
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PutihBersih.copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, PutihBersih.copy(alpha = 0.18f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CardFlowMetric(
                                label = "Saldo Awal",
                                amount = snapshot.openingBalance,
                                isVisible = balancesVisible,
                                valueColor = PutihBersih,
                                modifier = Modifier.weight(1f)
                            )
                            CardFlowMetric(
                                label = "Uang Masuk",
                                amount = snapshot.cashIn,
                                isVisible = balancesVisible,
                                valueColor = Color(0xFFA7F3D0),
                                prefixSign = "+",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CardFlowMetric(
                                label = "Uang Keluar",
                                amount = snapshot.cashOut,
                                isVisible = balancesVisible,
                                valueColor = Color(0xFFFDE68A),
                                prefixSign = "-",
                                modifier = Modifier.weight(1f)
                            )
                            CardFlowMetric(
                                label = "Saldo Akhir",
                                amount = snapshot.closingBalance,
                                isVisible = balancesVisible,
                                valueColor = goldSoft,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Rincian per Dompet
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardWalletRow(
                        label = "Tunai",
                        amount = snapshot.wallets.tunai,
                        icon = Icons.Outlined.Payments,
                        isVisible = balancesVisible,
                        onToggle = onToggleBalances
                    )
                    CardWalletRow(
                        label = "QRIS",
                        amount = snapshot.wallets.qris,
                        icon = Icons.Outlined.QrCode2,
                        isVisible = balancesVisible,
                        onToggle = onToggleBalances
                    )
                    CardWalletRow(
                        label = "Rekening",
                        amount = snapshot.wallets.rekening,
                        icon = Icons.Outlined.AccountBalance,
                        isVisible = balancesVisible,
                        onToggle = onToggleBalances
                    )
                    CardWalletRow(
                        label = "Saldo Platform",
                        amount = snapshot.wallets.saldoPlatform,
                        icon = Icons.Outlined.DeliveryDining,
                        isVisible = balancesVisible,
                        onToggle = onToggleBalances,
                        accentTint = goldSoft
                    )
                    HorizontalDivider(color = PutihBersih.copy(alpha = 0.16f))
                    CardWalletRow(
                        label = "Uang Laci",
                        subtitle = "Tidak masuk pemasukan",
                        amount = snapshot.uangLaci,
                        icon = Icons.Outlined.AccountBalanceWallet,
                        isVisible = balancesVisible,
                        onToggle = onToggleBalances,
                        accentTint = goldSoft
                    )
                }

                // Footer: jumlah transaksi & tombol Lihat Rincian (khusus CEO / Owner)
                if (canSwipeHistory && onOpenDayTransactions != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${snapshot.transactionCount} transaksi tercatat",
                            style = MaterialTheme.typography.labelSmall,
                            color = PutihBersih.copy(alpha = 0.80f)
                        )
                        Surface(
                            onClick = onOpenDayTransactions,
                            shape = RoundedCornerShape(14.dp),
                            color = PutihBersih.copy(alpha = 0.18f),
                            border = BorderStroke(0.8.dp, goldSoft.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("${tagPrefix}_detail_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "Lihat Rincian",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = PutihBersih
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                    contentDescription = null,
                                    tint = goldSoft,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardFlowMetric(
    label: String,
    amount: Long,
    isVisible: Boolean,
    valueColor: Color,
    prefixSign: String = "",
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PutihBersih.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        AnimatedContent(
            targetState = isVisible,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
            label = "card_metric_$label"
        ) { revealed ->
            val displayText = if (!revealed) {
                MASKED_RUPIAH
            } else if (prefixSign.isNotEmpty() && amount > 0L) {
                "$prefixSign${Formatters.formatRupiah(amount)}"
            } else {
                Formatters.formatRupiah(amount)
            }
            Text(
                text = displayText,
                style = rupiahTextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Start
                ),
                color = if (revealed) valueColor else PutihBersih.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CardWalletRow(
    label: String,
    amount: Long,
    icon: ImageVector,
    isVisible: Boolean,
    onToggle: () -> Unit,
    subtitle: String? = null,
    accentTint: Color = PutihBersih
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PutihBersih.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = PutihBersih,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentTint.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        MaskedCardAmount(
            amount = amount,
            isVisible = isVisible,
            onToggle = onToggle,
            color = if (isVisible && amount < 0L) Color(0xFFFCA5A5) else accentTint,
            fontSize = 14,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MaskedCardAmount(
    amount: Long,
    isVisible: Boolean,
    onToggle: () -> Unit,
    color: Color,
    fontSize: Int,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 1.dp)
    ) {
        AnimatedContent(
            targetState = isVisible,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
            label = "masked_card_amount"
        ) { revealed ->
            Text(
                text = if (revealed) Formatters.formatRupiah(amount) else MASKED_RUPIAH,
                style = rupiahTextStyle(
                    fontSize = fontSize.sp,
                    fontWeight = fontWeight,
                    textAlign = TextAlign.End
                ).copy(
                    fontFamily = InterFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End
            )
        }
    }
}

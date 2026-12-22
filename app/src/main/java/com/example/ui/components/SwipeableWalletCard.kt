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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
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
import com.example.model.PaymentMethod
import com.example.model.WarungTransaction
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import com.example.viewmodel.DailyWalletAnalytics
import com.example.viewmodel.DailyWalletFlow
import com.example.viewmodel.DailyWalletSnapshot
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val WalletMasukGreen = Color(0xFF86EFAC)
private val WalletKeluarTerracotta = Color(0xFFFDBA74)
private val WalletGoldSoft = Color(0xFFF6D98B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableWalletCard(
    allTransactions: List<WarungTransaction>,
    drawerMovements: List<DrawerMovement>,
    balancesVisible: Boolean,
    balanceCountdownSeconds: Int,
    canSwipeHistory: Boolean,
    onToggleBalances: () -> Unit,
    onHideBalances: () -> Unit,
    onOpenWalletDayTransactions: ((dateKey: String, paymentMethod: PaymentMethod?) -> Unit)? = null,
    showTotalUangCard: Boolean = canSwipeHistory,
    showUangMasukCard: Boolean = canSwipeHistory,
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
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_pager")
        ) { pageIndex ->
            val cardDateKey = dateKeys.getOrElse(pageIndex) { todayKey }
            val snapshot = remember(cardDateKey, allTransactions, drawerMovements) {
                DailyWalletAnalytics.calculateSnapshotForDate(
                    dateKey = cardDateKey,
                    allTransactions = allTransactions,
                    drawerMovements = drawerMovements
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Kartu paling atas: "Total Uang" (khusus CEO / Owner, ikut hari yang sedang digeser)
                if (showTotalUangCard) {
                    TotalUangHeroCard(
                        snapshot = snapshot,
                        todayKey = todayKey,
                        branchLabel = branchLabel,
                        balancesVisible = balancesVisible,
                        balanceCountdownSeconds = balanceCountdownSeconds,
                        onToggleBalances = onToggleBalances,
                        tagPrefix = tagPrefix
                    )
                }

                // Kartu kedua: ringkas "Uang Masuk" (khusus CEO / Owner, ikut hari yang sedang digeser)
                if (showUangMasukCard) {
                    UangMasukDayCard(
                        snapshot = snapshot,
                        todayKey = todayKey,
                        branchLabel = branchLabel,
                        balancesVisible = balancesVisible,
                        balanceCountdownSeconds = balanceCountdownSeconds,
                        onToggleBalances = onToggleBalances,
                        tagPrefix = tagPrefix
                    )
                }

                BankingDailyWalletFlowCard(
                    snapshot = snapshot,
                    todayKey = todayKey,
                    branchLabel = branchLabel,
                    balancesVisible = balancesVisible,
                    balanceCountdownSeconds = balanceCountdownSeconds,
                    canOpenDetail = canSwipeHistory && onOpenWalletDayTransactions != null,
                    onToggleBalances = onToggleBalances,
                    onOpenCalendar = if (canSwipeHistory) {
                        { showDatePicker = true }
                    } else null,
                    onTapWalletRow = { method ->
                        if (canSwipeHistory && onOpenWalletDayTransactions != null) {
                            onOpenWalletDayTransactions(cardDateKey, method)
                        } else {
                            onToggleBalances()
                        }
                    },
                    tagPrefix = tagPrefix
                )

                // Bagian kecil Pindah Dana di bawah kartu (tidak dihitung sebagai pemasukan/pengeluaran)
                if (snapshot.pindahDanaItems.isNotEmpty()) {
                    PindahDanaDailySection(
                        items = snapshot.pindahDanaItems,
                        isVisible = balancesVisible,
                        canOpenDetail = canSwipeHistory && onOpenWalletDayTransactions != null,
                        onToggleBalances = onToggleBalances,
                        onOpenTransfers = {
                            if (canSwipeHistory && onOpenWalletDayTransactions != null) {
                                onOpenWalletDayTransactions(cardDateKey, null)
                            }
                        },
                        tagPrefix = tagPrefix
                    )
                }
            }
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
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("${tagPrefix}_today_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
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
private fun TotalUangHeroCard(
    snapshot: DailyWalletSnapshot,
    todayKey: String,
    branchLabel: String,
    balancesVisible: Boolean,
    balanceCountdownSeconds: Int,
    onToggleBalances: () -> Unit,
    tagPrefix: String
) {
    val palette = LocalWarungColors.current
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        Formatters.formatCardDateLabel(snapshot.dateKey, todayKey)
    }
    val heroGradient = remember(palette.heroStart, palette.heroEnd) {
        Brush.linearGradient(
            colors = listOf(
                palette.heroStart,
                palette.heroEnd,
                Color(0xFF5A1513)
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 500f)
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.6.dp, palette.goldAccent),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onToggleBalances)
            .testTag("${tagPrefix}_total_uang_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroGradient)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val goldArc = Color(0xFFE3B04B).copy(alpha = 0.22f)
                val softGlow = Color(0xFFFFFFFF).copy(alpha = 0.07f)
                drawCircle(
                    color = goldArc,
                    radius = size.minDimension * 0.78f,
                    center = Offset(size.width * 0.94f, size.height * 0.14f),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = softGlow,
                    radius = size.minDimension * 0.62f,
                    center = Offset(size.width * 0.96f, size.height * 0.20f)
                )
                drawCircle(
                    color = goldArc,
                    radius = size.minDimension * 0.44f,
                    center = Offset(size.width * 0.04f, size.height * 0.98f),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(WalletGoldSoft.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = WalletGoldSoft,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = "Total Uang",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PutihBersih,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (branchLabel.isNotBlank()) {
                            Surface(
                                color = WalletGoldSoft.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.8.dp, WalletGoldSoft.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = branchLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = WalletGoldSoft,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    BalanceEyePill(
                        isVisible = balancesVisible,
                        countdownSeconds = balanceCountdownSeconds,
                        onToggle = onToggleBalances,
                        onLightBackground = false,
                        modifier = Modifier.testTag("${tagPrefix}_total_uang_eye_toggle")
                    )
                }

                AnimatedContent(
                    targetState = balancesVisible,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "total_uang_value_anim"
                ) { revealed ->
                    Text(
                        text = if (revealed) Formatters.formatRupiah(snapshot.totalUang) else MASKED_RUPIAH,
                        style = rupiahTextStyle(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Start
                        ).copy(
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (revealed && snapshot.totalUang < 0L) Color(0xFFFCA5A5) else PutihBersih,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("${tagPrefix}_total_uang_value")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Gabungan semua dompet",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = PutihBersih.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateTitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = WalletGoldSoft,
                        maxLines = 1,
                        modifier = Modifier.testTag("${tagPrefix}_total_uang_date")
                    )
                }
            }
        }
    }
}

@Composable
private fun UangMasukDayCard(
    snapshot: DailyWalletSnapshot,
    todayKey: String,
    branchLabel: String,
    balancesVisible: Boolean,
    balanceCountdownSeconds: Int,
    onToggleBalances: () -> Unit,
    tagPrefix: String
) {
    val palette = LocalWarungColors.current
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        Formatters.formatCardDateLabel(snapshot.dateKey, todayKey)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.incomeContainer.copy(alpha = if (palette.isDark) 0.50f else 0.72f),
        border = BorderStroke(1.dp, palette.income.copy(alpha = 0.55f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleBalances)
            .testTag("${tagPrefix}_uang_masuk_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.income.copy(alpha = 0.18f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                                contentDescription = null,
                                tint = palette.incomeText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "Uang Masuk",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (branchLabel.isNotBlank()) {
                        Surface(
                            color = palette.income.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = branchLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = palette.incomeText,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                BalanceEyePill(
                    isVisible = balancesVisible,
                    countdownSeconds = balanceCountdownSeconds,
                    onToggle = onToggleBalances,
                    onLightBackground = true,
                    modifier = Modifier.testTag("${tagPrefix}_uang_masuk_eye_toggle")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$dateTitle • Semua metode",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${tagPrefix}_uang_masuk_date")
                )
                Spacer(modifier = Modifier.width(8.dp))
                AnimatedContent(
                    targetState = balancesVisible,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "uang_masuk_total_anim"
                ) { revealed ->
                    Text(
                        text = if (revealed) Formatters.formatRupiah(snapshot.totalUangMasuk) else MASKED_RUPIAH,
                        style = rupiahTextStyle(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.End
                        ).copy(
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.incomeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("${tagPrefix}_uang_masuk_total")
                    )
                }
            }
        }
    }
}

@Composable
private fun BankingDailyWalletFlowCard(
    snapshot: DailyWalletSnapshot,
    todayKey: String,
    branchLabel: String,
    balancesVisible: Boolean,
    balanceCountdownSeconds: Int,
    canOpenDetail: Boolean,
    onToggleBalances: () -> Unit,
    onOpenCalendar: (() -> Unit)?,
    onTapWalletRow: (PaymentMethod) -> Unit,
    tagPrefix: String
) {
    val palette = LocalWarungColors.current
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        Formatters.formatCardDateLabel(snapshot.dateKey, todayKey)
    }
    val cardGradient = remember(palette.heroEnd) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF6B1E1B),
                Color(0xFF4F1614),
                Color(0xFF3E1110)
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 900f)
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, palette.goldAccent.copy(alpha = 0.55f)),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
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
                    radius = size.minDimension * 0.38f,
                    center = Offset(size.width * 0.02f, size.height * 0.96f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header kartu: judul, label cabang (multi-cabang), tanggal, kalender, ikon mata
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
                                    color = WalletGoldSoft.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(0.8.dp, WalletGoldSoft.copy(alpha = 0.55f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Storefront,
                                            contentDescription = null,
                                            tint = WalletGoldSoft,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = branchLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = WalletGoldSoft,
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
                            color = WalletGoldSoft,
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
                                    tint = WalletGoldSoft,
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

                // Judul kolom kartu per dompet (Saldo bersih = Masuk - Keluar)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Dompet (hari ini saja)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = PutihBersih.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Saldo (Masuk - Keluar)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = WalletGoldSoft.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Daftar per dompet — masing-masing berdiri sendiri, TANPA baris total gabungan
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PutihBersih.copy(alpha = 0.10f),
                    border = BorderStroke(0.8.dp, PutihBersih.copy(alpha = 0.16f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val operationalFlows = listOf(
                            snapshot.tunai to Icons.Outlined.Payments,
                            snapshot.qris to Icons.Outlined.QrCode2,
                            snapshot.transfer to Icons.Outlined.AccountBalance,
                            snapshot.saldoPlatform to Icons.Outlined.DeliveryDining
                        )
                        operationalFlows.forEachIndexed { idx, (flow, icon) ->
                            DailyWalletFlowRow(
                                flow = flow,
                                icon = icon,
                                isVisible = balancesVisible,
                                canOpenDetail = canOpenDetail,
                                onClick = { onTapWalletRow(flow.method) },
                                tagPrefix = tagPrefix
                            )
                            if (idx < operationalFlows.lastIndex) {
                                HorizontalDivider(
                                    color = PutihBersih.copy(alpha = 0.12f),
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                            }
                        }

                        // Pemisah tegas untuk Uang Laci (tetap tampil terpisah dari pemasukan harian)
                        HorizontalDivider(
                            color = WalletGoldSoft.copy(alpha = 0.45f),
                            thickness = 1.dp,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                        DailyWalletFlowRow(
                            flow = snapshot.uangLaci,
                            icon = Icons.Outlined.AccountBalanceWallet,
                            isVisible = balancesVisible,
                            canOpenDetail = canOpenDetail,
                            subtitle = "Terpisah dari pemasukan harian",
                            accentTint = WalletGoldSoft,
                            onClick = { onTapWalletRow(PaymentMethod.UANG_LACI) },
                            tagPrefix = tagPrefix
                        )
                    }
                }

                if (canOpenDetail) {
                    Text(
                        text = "Ketuk baris dompet untuk melihat transaksi dompet hari ini.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PutihBersih.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

private val WalletNegativeRed = Color(0xFFFCA5A5)

@Composable
private fun DailyWalletFlowRow(
    flow: DailyWalletFlow,
    icon: ImageVector,
    isVisible: Boolean,
    canOpenDetail: Boolean,
    onClick: () -> Unit,
    tagPrefix: String,
    subtitle: String? = null,
    accentTint: Color = PutihBersih
) {
    val methodKey = flow.method.name.lowercase()
    val saldoColor = if (flow.saldo < 0L) WalletNegativeRed else accentTint
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("${tagPrefix}_row_${methodKey}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Baris atas: ikon + nama dompet (kiri) dan angka utama Saldo (kanan, besar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(PutihBersih.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = flow.label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = PutihBersih,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = accentTint.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                AnimatedContent(
                    targetState = isVisible,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "saldo_amount_anim_$methodKey"
                ) { revealed ->
                    Text(
                        text = if (revealed) Formatters.formatRupiah(flow.saldo) else MASKED_RUPIAH,
                        style = rupiahTextStyle(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.End
                        ).copy(
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (revealed) saldoColor else PutihBersih.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.testTag("${tagPrefix}_${methodKey}_saldo")
                    )
                }
            }

            // Baris bawah: rincian kecil Masuk (hijau) dan Keluar (terakota)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 39.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Masuk",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = WalletMasukGreen.copy(alpha = 0.85f)
                    )
                    FlowAmountText(
                        amount = flow.masuk,
                        isVisible = isVisible,
                        color = WalletMasukGreen,
                        textTag = "${tagPrefix}_${methodKey}_masuk"
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Keluar",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = WalletKeluarTerracotta.copy(alpha = 0.85f)
                    )
                    FlowAmountText(
                        amount = flow.keluar,
                        isVisible = isVisible,
                        color = WalletKeluarTerracotta,
                        textTag = "${tagPrefix}_${methodKey}_keluar"
                    )
                }
            }
        }

        if (canOpenDetail) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Lihat transaksi ${flow.label}",
                tint = PutihBersih.copy(alpha = 0.65f),
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(16.dp)
            )
        }
    }
}

@Composable
private fun FlowAmountText(
    amount: Long,
    isVisible: Boolean,
    color: Color,
    textTag: String,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = isVisible,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
        modifier = modifier,
        label = "flow_amount_anim"
    ) { revealed ->
        Text(
            text = if (revealed) Formatters.formatRupiah(amount) else MASKED_RUPIAH,
            style = rupiahTextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End
            ).copy(
                fontFamily = InterFamily,
                fontFeatureSettings = "tnum"
            ),
            color = if (revealed) color else PutihBersih.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.testTag(textTag)
        )
    }
}

@Composable
private fun PindahDanaDailySection(
    items: List<WarungTransaction>,
    isVisible: Boolean,
    canOpenDetail: Boolean,
    onToggleBalances: () -> Unit,
    onOpenTransfers: () -> Unit,
    tagPrefix: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = if (canOpenDetail) onOpenTransfers else onToggleBalances)
            .testTag("${tagPrefix}_pindah_dana_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Pindah Dana",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Bukan pemasukan/pengeluaran",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            items.forEach { tx ->
                val srcLabel = tx.paymentMethodEnum.walletTitle
                val dstLabel = tx.targetPaymentMethodEnum?.walletTitle ?: "Lainnya"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$srcLabel → $dstLabel",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                    AnimatedContent(
                        targetState = isVisible,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                        label = "pindah_dana_amount_${tx.id}"
                    ) { revealed ->
                        Text(
                            text = if (revealed) Formatters.formatRupiah(tx.amount) else MASKED_RUPIAH,
                            style = rupiahTextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End
                            ).copy(
                                fontFamily = InterFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

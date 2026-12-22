package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import com.example.viewmodel.DailyWalletAnalytics
import com.example.viewmodel.DailyWalletFlow
import com.example.viewmodel.DailyWalletSnapshot
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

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
    todayKeyOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val scope = rememberCoroutineScope()
    val fallbackTodayKey = remember { Formatters.todayDateKey() }
    val todayKey = todayKeyOverride ?: fallbackTodayKey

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

    // Saat jam 00:00 WIB lewat (ganti hari), otomatis kembali ke halaman Hari Ini baru
    var previousTodayKey by remember { mutableStateOf(todayKey) }
    LaunchedEffect(todayKey) {
        if (todayKey != previousTodayKey) {
            previousTodayKey = todayKey
            onHideBalances()
            if (pagerState.currentPage != 0) {
                pagerState.scrollToPage(0)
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
                        canSwipeHistory = canSwipeHistory && dateKeys.size > 1,
                        currentPageIndex = pagerState.currentPage,
                        totalPages = dateKeys.size,
                        onToggleBalances = onToggleBalances,
                        onOpenDetail = if (canSwipeHistory && onOpenWalletDayTransactions != null) {
                            { onOpenWalletDayTransactions(cardDateKey, null) }
                        } else null,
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

        // Tombol cepat "Hari Ini" & petunjuk geser (penanda posisi vertikal ada di tepi kanan kartu Total Uang)
        if (canSwipeHistory && dateKeys.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (!isOnToday) Arrangement.SpaceBetween else Arrangement.End
            ) {
                if (!isOnToday) {
                    Text(
                        text = "Menampilkan hari sebelumnya",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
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
    canSwipeHistory: Boolean,
    currentPageIndex: Int,
    totalPages: Int,
    onToggleBalances: () -> Unit,
    onOpenDetail: (() -> Unit)? = null,
    tagPrefix: String
) {
    val palette = LocalWarungColors.current
    val waveColors = rememberWaveCardColors(palette.isDark)
    val context = LocalContext.current
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        formatBalanceCardDate(snapshot.dateKey, todayKey)
    }

    val copySummary: () -> Unit = {
        val branchHeader = if (branchLabel.isNotBlank()) " • $branchLabel" else ""
        val summaryText = buildString {
            appendLine("Ringkasan Warung Nyanyak$branchHeader")
            appendLine("Tanggal: $dateTitle")
            appendLine("Total Uang: ${Formatters.formatRupiah(snapshot.totalUang)}")
            appendLine("Uang Masuk: ${Formatters.formatRupiah(snapshot.totalUangMasuk)}")
            appendLine("Tunai: ${Formatters.formatRupiah(snapshot.tunai.saldo)} (Masuk ${Formatters.formatRupiah(snapshot.tunai.masuk)} / Keluar ${Formatters.formatRupiah(snapshot.tunai.keluar)})")
            appendLine("QRIS: ${Formatters.formatRupiah(snapshot.qris.saldo)} (Masuk ${Formatters.formatRupiah(snapshot.qris.masuk)} / Keluar ${Formatters.formatRupiah(snapshot.qris.keluar)})")
            appendLine("Transfer: ${Formatters.formatRupiah(snapshot.transfer.saldo)} (Masuk ${Formatters.formatRupiah(snapshot.transfer.masuk)} / Keluar ${Formatters.formatRupiah(snapshot.transfer.keluar)})")
            append("Saldo Platform: ${Formatters.formatRupiah(snapshot.saldoPlatform.saldo)} (Masuk ${Formatters.formatRupiah(snapshot.saldoPlatform.masuk)} / Keluar ${Formatters.formatRupiah(snapshot.saldoPlatform.keluar)})")
        }
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Ringkasan Saldo", summaryText))
        Toast.makeText(context, "Ringkasan saldo disalin", Toast.LENGTH_SHORT).show()
    }

    WaveSurfaceCard(
        colors = waveColors,
        waveVariant = WaveAccentVariant.PRIMARY_HERO,
        shape = NyanyakPalette.HeroCardShape,
        onClick = onOpenDetail ?: onToggleBalances,
        modifier = Modifier.testTag("${tagPrefix}_total_uang_card")
    ) {
        // Penanda geser vertikal (pil putih memanjang untuk hari aktif + titik abu transparan)
        if (canSwipeHistory && totalPages > 1) {
            val maxDots = 5
            val windowStart = (currentPageIndex - maxDots / 2)
                .coerceIn(0, (totalPages - maxDots).coerceAtLeast(0))
            val windowEnd = (windowStart + maxDots - 1).coerceAtMost(totalPages - 1)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2B2220).copy(alpha = if (waveColors.isDark) 0.40f else 0.24f))
                    .padding(horizontal = 4.dp, vertical = 7.dp)
                    .testTag("${tagPrefix}_dots")
            ) {
                for (p in windowStart..windowEnd) {
                    val isActive = p == currentPageIndex
                    Box(
                        modifier = Modifier
                            .width(5.dp)
                            .height(if (isActive) 18.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isActive) Color.White
                                else Color.White.copy(alpha = 0.52f)
                            )
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 34.dp, top = 22.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Bagian atas: judul "Total Uang >", cabang kecil (bila Semua Cabang), tanggal + ikon salin
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth(0.72f)
                ) {
                    Text(
                        text = "Total Uang",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = waveColors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "Lihat rincian dompet",
                        tint = waveColors.ink.copy(alpha = 0.75f),
                        modifier = Modifier.size(20.dp)
                    )
                    if (branchLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = if (waveColors.isDark) NyanyakPalette.GoldBadgeBgDark else NyanyakPalette.GoldBadgeBg,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = branchLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = if (waveColors.isDark) NyanyakPalette.SoftGold else NyanyakPalette.InkLight,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Text(
                        text = dateTitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp
                        ),
                        color = waveColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("${tagPrefix}_total_uang_date")
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = copySummary)
                            .testTag("${tagPrefix}_copy_summary_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Salin ringkasan saldo",
                            tint = waveColors.muted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Bagian bawah: angka saldo besar + ikon mata tipis + keterangan kecil
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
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
                            color = if (revealed && snapshot.totalUang < 0L) {
                                waveColors.negativeText
                            } else {
                                waveColors.ink
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("${tagPrefix}_total_uang_value")
                        )
                    }

                    ThinEyeToggleButton(
                        isVisible = balancesVisible,
                        countdownSeconds = balanceCountdownSeconds,
                        showCountdown = true,
                        onToggle = onToggleBalances,
                        tint = waveColors.muted,
                        contentDescriptionLabel = if (balancesVisible) "Sembunyikan semua saldo" else "Tampilkan semua saldo",
                        modifier = Modifier.testTag("${tagPrefix}_total_uang_eye_toggle")
                    )
                }

                Text(
                    text = "Gabungan semua dompet",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = waveColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    val waveColors = rememberWaveCardColors(palette.isDark)
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        formatBalanceCardDate(snapshot.dateKey, todayKey)
    }

    WaveSurfaceCard(
        colors = waveColors,
        waveVariant = WaveAccentVariant.INCOME_GREEN_GOLD,
        onClick = onToggleBalances,
        modifier = Modifier.testTag("${tagPrefix}_uang_masuk_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(0.75f)
                ) {
                    Text(
                        text = "Uang Masuk",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = waveColors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (branchLabel.isNotBlank()) {
                        Surface(
                            color = NyanyakPalette.LeafGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = branchLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = waveColors.incomeText,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "$dateTitle • Semua metode",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = waveColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("${tagPrefix}_uang_masuk_date")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                AnimatedContent(
                    targetState = balancesVisible,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "uang_masuk_total_anim"
                ) { revealed ->
                    Text(
                        text = if (revealed) Formatters.formatRupiah(snapshot.totalUangMasuk) else MASKED_RUPIAH,
                        style = rupiahTextStyle(
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Start
                        ).copy(
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (revealed) waveColors.incomeText else waveColors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("${tagPrefix}_uang_masuk_total")
                    )
                }

                ThinEyeToggleButton(
                    isVisible = balancesVisible,
                    countdownSeconds = balanceCountdownSeconds,
                    showCountdown = false,
                    onToggle = onToggleBalances,
                    tint = waveColors.muted,
                    contentDescriptionLabel = if (balancesVisible) "Sembunyikan uang masuk" else "Tampilkan uang masuk",
                    modifier = Modifier.testTag("${tagPrefix}_uang_masuk_eye_toggle")
                )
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
    val waveColors = rememberWaveCardColors(palette.isDark)
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        formatBalanceCardDate(snapshot.dateKey, todayKey)
    }

    WaveSurfaceCard(
        colors = waveColors,
        waveVariant = WaveAccentVariant.WALLET_COMPACT,
        modifier = Modifier.testTag("${tagPrefix}_day_${snapshot.dateKey}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header kartu: judul, cabang, tanggal, kalender, dan ikon mata tipis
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
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = waveColors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (branchLabel.isNotBlank()) {
                            Surface(
                                color = if (waveColors.isDark) NyanyakPalette.GoldBadgeBgDark else NyanyakPalette.GoldBadgeBg,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Storefront,
                                        contentDescription = null,
                                        tint = if (waveColors.isDark) NyanyakPalette.SoftGold else NyanyakPalette.InkLight,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = branchLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (waveColors.isDark) NyanyakPalette.SoftGold else NyanyakPalette.InkLight,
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
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp
                        ),
                        color = waveColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("${tagPrefix}_date_label")
                    )
                }

                // Tombol kalender & mata dengan pil krem lembut agar tetap kontras di atas gelombang
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = waveColors.cardBg.copy(alpha = 0.88f),
                    border = BorderStroke(0.8.dp, waveColors.divider)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        if (onOpenCalendar != null) {
                            IconButton(
                                onClick = onOpenCalendar,
                                modifier = Modifier.testTag("${tagPrefix}_calendar_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = "Pilih tanggal saldo dompet",
                                    tint = waveColors.ink,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        ThinEyeToggleButton(
                            isVisible = balancesVisible,
                            countdownSeconds = balanceCountdownSeconds,
                            showCountdown = false,
                            onToggle = onToggleBalances,
                            tint = waveColors.ink,
                            contentDescriptionLabel = if (balancesVisible) "Sembunyikan saldo dompet" else "Tampilkan saldo dompet",
                            modifier = Modifier.testTag("${tagPrefix}_eye_toggle")
                        )
                    }
                }
            }

            // Judul kolom kartu per dompet (Saldo bersih = Masuk - Keluar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Dompet (hari ini saja)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = waveColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Saldo (Masuk - Keluar)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = waveColors.accentBrick,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = waveColors.divider, thickness = 1.dp)

            // Daftar per dompet — masing-masing berdiri sendiri, TANPA baris total gabungan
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
                        waveColors = waveColors,
                        isVisible = balancesVisible,
                        canOpenDetail = canOpenDetail,
                        onClick = { onTapWalletRow(flow.method) },
                        tagPrefix = tagPrefix
                    )
                    if (idx < operationalFlows.lastIndex) {
                        HorizontalDivider(
                            color = waveColors.divider,
                            thickness = 1.dp
                        )
                    }
                }

                // Pemisah tegas untuk Uang Laci (tetap tampil terpisah dari pemasukan harian)
                HorizontalDivider(
                    color = NyanyakPalette.SoftGold.copy(alpha = 0.65f),
                    thickness = 1.2.dp,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
                DailyWalletFlowRow(
                    flow = snapshot.uangLaci,
                    icon = Icons.Outlined.AccountBalanceWallet,
                    waveColors = waveColors,
                    isVisible = balancesVisible,
                    canOpenDetail = canOpenDetail,
                    subtitle = "Terpisah dari pemasukan harian",
                    iconTint = if (waveColors.isDark) NyanyakPalette.SoftGold else Color(0xFF9A6B11),
                    iconBgOverride = if (waveColors.isDark) NyanyakPalette.GoldBadgeBgDark else Color(0xFFFAF0D6),
                    onClick = { onTapWalletRow(PaymentMethod.UANG_LACI) },
                    tagPrefix = tagPrefix
                )
            }

            if (canOpenDetail) {
                Text(
                    text = "Ketuk baris dompet untuk melihat transaksi hari ini.",
                    style = MaterialTheme.typography.labelSmall,
                    color = waveColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DailyWalletFlowRow(
    flow: DailyWalletFlow,
    icon: ImageVector,
    waveColors: WaveCardColors,
    isVisible: Boolean,
    canOpenDetail: Boolean,
    onClick: () -> Unit,
    tagPrefix: String,
    subtitle: String? = null,
    iconTint: Color = waveColors.accentBrick,
    iconBgOverride: Color? = null
) {
    val methodKey = flow.method.name.lowercase()
    val saldoColor = if (flow.saldo < 0L) waveColors.negativeText else waveColors.ink
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
            .testTag("${tagPrefix}_row_${methodKey}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Baris atas: ikon bulat krem + nama dompet (kiri) dan angka utama Saldo (kanan, besar)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(iconBgOverride ?: waveColors.iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = flow.label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = waveColors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = if (waveColors.isDark) NyanyakPalette.SoftGold else Color(0xFF8C6214),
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
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.End
                        ).copy(
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (revealed) saldoColor else waveColors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.testTag("${tagPrefix}_${methodKey}_saldo")
                    )
                }
            }

            // Baris bawah: rincian kecil Masuk (hijau daun) dan Keluar (terakota)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 46.dp),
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
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = waveColors.incomeText.copy(alpha = 0.85f)
                    )
                    FlowAmountText(
                        amount = flow.masuk,
                        isVisible = isVisible,
                        color = waveColors.incomeText,
                        maskedColor = waveColors.muted,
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
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = waveColors.expenseText.copy(alpha = 0.85f)
                    )
                    FlowAmountText(
                        amount = flow.keluar,
                        isVisible = isVisible,
                        color = waveColors.expenseText,
                        maskedColor = waveColors.muted,
                        textTag = "${tagPrefix}_${methodKey}_keluar"
                    )
                }
            }
        }

        if (canOpenDetail) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = "Lihat transaksi ${flow.label}",
                tint = waveColors.muted.copy(alpha = 0.70f),
                modifier = Modifier
                    .padding(start = 4.dp)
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
    maskedColor: Color,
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
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End
            ).copy(
                fontFamily = InterFamily,
                fontFeatureSettings = "tnum"
            ),
            color = if (revealed) color else maskedColor,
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

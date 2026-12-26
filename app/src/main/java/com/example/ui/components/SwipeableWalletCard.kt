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
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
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
import androidx.compose.ui.graphics.Brush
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
import com.example.model.ThemeColorMath
import com.example.model.WarungTransaction
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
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
    afterUangMasukContent: (@Composable (cardDateKey: String) -> Unit)? = null,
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
                    afterUangMasukContent?.invoke(cardDateKey)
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

        // Tombol cepat "Hari Ini" & petunjuk geser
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
    onToggleBalances: () -> Unit,
    onOpenDetail: (() -> Unit)? = null,
    tagPrefix: String
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryDark = palette.primaryDark
    val accent = palette.goldAccent
    val onCard = MaterialTheme.colorScheme.onPrimary
    val context = LocalContext.current
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        formatBalanceCardDate(snapshot.dateKey, todayKey)
    }

    val gradStart = remember(primaryDark, palette.isDark) {
        if (palette.isDark) ThemeColorMath.darken(primaryDark, 0.20f) else primaryDark
    }
    val gradEnd = remember(primary, accent) {
        ThemeColorMath.blend(primary, accent, 0.22f)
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

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = gradStart,
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        border = BorderStroke(1.dp, onCard.copy(alpha = 0.14f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenDetail ?: onToggleBalances)
            .testTag("${tagPrefix}_total_uang_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(gradStart, gradEnd)))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Baris atas: ikon bulat transparan + judul "Total Uang >", cabang, tanggal + salin
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = onCard.copy(alpha = 0.18f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = onCard,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Total Uang",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = onCard,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Lihat rincian dompet",
                            tint = onCard.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                        if (branchLabel.isNotBlank()) {
                            Surface(
                                color = accent.copy(alpha = 0.90f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = branchLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = ThemeColorMath.pickOnColor(accent),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = dateTitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp
                            ),
                            color = onCard.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("${tagPrefix}_total_uang_date")
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable(onClick = copySummary)
                                .testTag("${tagPrefix}_copy_summary_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Salin ringkasan saldo",
                                tint = onCard.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Bagian bawah: angka saldo besar putih + pil mata + keterangan
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedContent(
                        targetState = balancesVisible,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                        label = "total_uang_value_anim"
                    ) { revealed ->
                        Text(
                            text = if (revealed) Formatters.formatRupiah(snapshot.totalUang) else MASKED_RUPIAH,
                            style = rupiahTextStyle(
                                fontSize = 27.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Start
                            ).copy(
                                fontFamily = InterFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (revealed && snapshot.totalUang < 0L) {
                                Color(0xFFFFD5D5)
                            } else {
                                onCard
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("${tagPrefix}_total_uang_value")
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = onCard.copy(alpha = 0.16f)
                    ) {
                        ThinEyeToggleButton(
                            isVisible = balancesVisible,
                            countdownSeconds = balanceCountdownSeconds,
                            showCountdown = true,
                            onToggle = onToggleBalances,
                            tint = onCard,
                            contentDescriptionLabel = if (balancesVisible) "Sembunyikan semua saldo" else "Tampilkan semua saldo",
                            modifier = Modifier.testTag("${tagPrefix}_total_uang_eye_toggle")
                        )
                    }
                }

                Text(
                    text = "Gabungan semua dompet",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = onCard.copy(alpha = 0.80f),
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
    val lowPower = LocalLowPowerMode.current
    val gradStart = if (palette.isDark) Color(0xFF1A7F5B) else Color(0xFF1E9B6E)
    val gradEnd = if (palette.isDark) Color(0xFF115E42) else Color(0xFF147754)
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        formatBalanceCardDate(snapshot.dateKey, todayKey)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = gradStart,
        shadowElevation = if (lowPower) 0.dp else 3.dp,
        border = BorderStroke(1.dp, PutihBersih.copy(alpha = 0.14f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggleBalances)
            .testTag("${tagPrefix}_uang_masuk_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(gradStart, gradEnd)))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = PutihBersih.copy(alpha = 0.22f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                        contentDescription = null,
                        tint = PutihBersih,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Uang Masuk",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PutihBersih,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (branchLabel.isNotBlank()) {
                        Surface(
                            color = PutihBersih.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = branchLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp
                                ),
                                color = PutihBersih,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "$dateTitle • Semua metode",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = PutihBersih.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("${tagPrefix}_uang_masuk_date")
                )
                AnimatedContent(
                    targetState = balancesVisible,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                    label = "uang_masuk_total_anim"
                ) { revealed ->
                    Text(
                        text = if (revealed) Formatters.formatRupiah(snapshot.totalUangMasuk) else MASKED_RUPIAH,
                        style = rupiahTextStyle(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Start
                        ).copy(
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = PutihBersih,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("${tagPrefix}_uang_masuk_total")
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = PutihBersih.copy(alpha = 0.18f)
            ) {
                ThinEyeToggleButton(
                    isVisible = balancesVisible,
                    countdownSeconds = balanceCountdownSeconds,
                    showCountdown = false,
                    onToggle = onToggleBalances,
                    tint = PutihBersih,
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
    val lowPower = LocalLowPowerMode.current
    val waveColors = rememberWaveCardColors(palette.isDark)
    val dateTitle = remember(snapshot.dateKey, todayKey) {
        formatBalanceCardDate(snapshot.dateKey, todayKey)
    }

    val headerStart = if (palette.isDark) Color(0xFF174368) else Color(0xFF1D5B8A)
    val headerEnd = if (palette.isDark) Color(0xFF0F2E49) else Color(0xFF134063)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)),
        shadowElevation = if (lowPower) 0.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}_day_${snapshot.dateKey}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header gradasi biru-slate modern seperti seri kartu dashboard baru
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(headerStart, headerEnd)))
                    .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = PutihBersih.copy(alpha = 0.18f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = PutihBersih,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Saldo Dompet",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = PutihBersih,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (branchLabel.isNotBlank()) {
                                Surface(
                                    color = PutihBersih.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(7.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Storefront,
                                            contentDescription = null,
                                            tint = PutihBersih,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = branchLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.5.sp
                                            ),
                                            color = PutihBersih,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "$dateTitle • Masuk - Keluar",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp
                            ),
                            color = PutihBersih.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("${tagPrefix}_date_label")
                        )
                    }
                }

                // Pil aksi kalender & mata transparan kontras tinggi di atas header gelap
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = PutihBersih.copy(alpha = 0.16f)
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
                                    tint = PutihBersih,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        ThinEyeToggleButton(
                            isVisible = balancesVisible,
                            countdownSeconds = balanceCountdownSeconds,
                            showCountdown = false,
                            onToggle = onToggleBalances,
                            tint = PutihBersih,
                            contentDescriptionLabel = if (balancesVisible) "Sembunyikan saldo dompet" else "Tampilkan saldo dompet",
                            modifier = Modifier.testTag("${tagPrefix}_eye_toggle")
                        )
                    }
                }
            }

            // Isi dompet dalam mini-tile berwarna lembut yang rapi
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DailyWalletFlowRow(
                    flow = snapshot.tunai,
                    icon = Icons.Outlined.Payments,
                    waveColors = waveColors,
                    isVisible = balancesVisible,
                    canOpenDetail = canOpenDetail,
                    tileBg = if (palette.isDark) Color(0xFF152F26) else Color(0xFFEEF9F4),
                    tileBorder = if (palette.isDark) Color(0xFF235241) else Color(0xFFCDECE0),
                    iconTint = if (palette.isDark) Color(0xFF6EE7B7) else Color(0xFF1A7F5B),
                    iconBgOverride = if (palette.isDark) Color(0xFF1D4436) else Color(0xFFD5F2E6),
                    onClick = { onTapWalletRow(PaymentMethod.TUNAI) },
                    tagPrefix = tagPrefix
                )
                DailyWalletFlowRow(
                    flow = snapshot.qris,
                    icon = Icons.Outlined.QrCode2,
                    waveColors = waveColors,
                    isVisible = balancesVisible,
                    canOpenDetail = canOpenDetail,
                    tileBg = if (palette.isDark) Color(0xFF152940) else Color(0xFFEDF5FD),
                    tileBorder = if (palette.isDark) Color(0xFF23466D) else Color(0xFFCCE1F8),
                    iconTint = if (palette.isDark) Color(0xFF64B5F6) else Color(0xFF1565C0),
                    iconBgOverride = if (palette.isDark) Color(0xFF1D3B5E) else Color(0xFFD7E9FC),
                    onClick = { onTapWalletRow(PaymentMethod.QRIS) },
                    tagPrefix = tagPrefix
                )
                DailyWalletFlowRow(
                    flow = snapshot.transfer,
                    icon = Icons.Outlined.AccountBalance,
                    waveColors = waveColors,
                    isVisible = balancesVisible,
                    canOpenDetail = canOpenDetail,
                    tileBg = if (palette.isDark) Color(0xFF1E2240) else Color(0xFFF0F2FD),
                    tileBorder = if (palette.isDark) Color(0xFF31386B) else Color(0xFFD4DAF8),
                    iconTint = if (palette.isDark) Color(0xFF9FA8DA) else Color(0xFF3949AB),
                    iconBgOverride = if (palette.isDark) Color(0xFF2A315B) else Color(0xFFDCE1FA),
                    onClick = { onTapWalletRow(PaymentMethod.TRANSFER) },
                    tagPrefix = tagPrefix
                )
                DailyWalletFlowRow(
                    flow = snapshot.saldoPlatform,
                    icon = Icons.Outlined.DeliveryDining,
                    waveColors = waveColors,
                    isVisible = balancesVisible,
                    canOpenDetail = canOpenDetail,
                    tileBg = if (palette.isDark) Color(0xFF361D1C) else Color(0xFFFDF0EF),
                    tileBorder = if (palette.isDark) Color(0xFF5D312F) else Color(0xFFF6D2CF),
                    iconTint = if (palette.isDark) Color(0xFFEF9A9A) else Color(0xFFB3342F),
                    iconBgOverride = if (palette.isDark) Color(0xFF4C2826) else Color(0xFFF9DDDB),
                    onClick = { onTapWalletRow(PaymentMethod.SALDO_PLATFORM) },
                    tagPrefix = tagPrefix
                )

                // Uang Laci dipisahkan tegas dengan nuansa emas lembut
                DailyWalletFlowRow(
                    flow = snapshot.uangLaci,
                    icon = Icons.Outlined.AccountBalanceWallet,
                    waveColors = waveColors,
                    isVisible = balancesVisible,
                    canOpenDetail = canOpenDetail,
                    subtitle = "Terpisah dari pemasukan harian",
                    tileBg = if (palette.isDark) Color(0xFF352811) else Color(0xFFFDF6E4),
                    tileBorder = if (palette.isDark) Color(0xFF5E471F) else Color(0xFFF0DCA9),
                    iconTint = if (palette.isDark) Color(0xFFF2C86B) else Color(0xFF9A6B11),
                    iconBgOverride = if (palette.isDark) Color(0xFF4C3A1A) else Color(0xFFF8E8BE),
                    onClick = { onTapWalletRow(PaymentMethod.UANG_LACI) },
                    tagPrefix = tagPrefix
                )

                if (canOpenDetail) {
                    Text(
                        text = "Ketuk kartu dompet untuk melihat transaksi hari ini.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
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
    tileBg: Color,
    tileBorder: Color,
    iconTint: Color = waveColors.accentBrick,
    iconBgOverride: Color? = null
) {
    val methodKey = flow.method.name.lowercase()
    val saldoColor = if (flow.saldo < 0L) waveColors.negativeText else waveColors.ink
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = tileBg,
        border = BorderStroke(0.8.dp, tileBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("${tagPrefix}_row_${methodKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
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
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconBgOverride ?: waveColors.iconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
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
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = iconTint,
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
                                fontSize = 16.sp,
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

                // Baris rincian kecil Masuk (hijau) dan Keluar (terakota)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 43.dp),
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
                            color = waveColors.incomeText.copy(alpha = 0.88f)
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
                            color = waveColors.expenseText.copy(alpha = 0.88f)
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
                    tint = waveColors.muted.copy(alpha = 0.72f),
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(16.dp)
                )
            }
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

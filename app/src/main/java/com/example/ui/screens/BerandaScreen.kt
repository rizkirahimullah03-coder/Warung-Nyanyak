package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.model.ALL_CABANG_ID
import com.example.model.Cabang
import com.example.model.CardAppearanceSetting
import com.example.model.CardAppearanceTarget
import com.example.model.DashboardKpiSummary
import com.example.model.DrawerMovement
import com.example.model.MakolQueueOrder
import com.example.model.MenuCabangOverride
import com.example.model.MenuItem
import com.example.model.PaymentMethod
import com.example.model.PeakDayAnalytics
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.components.BerandaGradientHeaderContent
import com.example.ui.components.BerandaHeaderState
import com.example.ui.components.BerandaMenuGridCard
import com.example.ui.components.BukaKasirBannerCard
import com.example.ui.components.CardThemeAndPhotoSheet
import com.example.ui.components.CollapsingHeaderLayout
import com.example.ui.components.FinancialSummaryHeroCard
import com.example.ui.components.HiddenBalanceText
import com.example.ui.components.LocalCompactLandscape
import com.example.ui.components.MASKED_RUPIAH
import com.example.ui.components.MenuQuickEditDialog
import com.example.ui.components.MenuTerlarisEmptyCard
import com.example.ui.components.MenuTerlarisHeader
import com.example.ui.components.MenuTerlarisPullUpHandle
import com.example.ui.components.MenuTerlarisRowCard
import com.example.ui.components.PeakDayHeroCard
import com.example.ui.components.RingkasanHariIniGrid
import com.example.ui.components.WarungPhotoBannerCard
import com.example.ui.components.rememberBerandaMenuTiles
import com.example.ui.components.SwipeableWalletCard
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.WaveAccentVariant
import com.example.ui.components.WaveSurfaceCard
import com.example.ui.components.formatBalanceCardDate
import com.example.ui.components.rememberWaveCardColors
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters
import com.example.viewmodel.BestSellerPeriod
import com.example.viewmodel.DailyWalletAnalytics
import com.example.viewmodel.DashboardSummary
import com.example.viewmodel.MenuRankingAnalytics

@Composable
fun BerandaScreen(
    userRole: UserRole,
    summary: DashboardSummary,
    balancesVisible: Boolean,
    balanceCountdownSeconds: Int,
    onToggleBalances: () -> Unit,
    onAddPemasukan: () -> Unit,
    onAddPengeluaran: () -> Unit,
    onEditTransaction: (WarungTransaction) -> Unit,
    onSoftDeleteTransaction: (WarungTransaction) -> Unit,
    onPrintTransaction: (WarungTransaction) -> Unit,
    onViewPhoto: (WarungTransaction) -> Unit,
    onSeeAllHistory: () -> Unit,
    onOpenKasir: () -> Unit,
    onOpenKelolaTab: (KelolaSubTab) -> Unit,
    uangLaciBalance: Long = 0L,
    drawerInitialAmount: Long = 0L,
    onEditDrawerInitial: (() -> Unit)? = null,
    onAddToDrawer: (() -> Unit)? = null,
    onTakeFromDrawer: (() -> Unit)? = null,
    hideRecentHistory: Boolean = false,
    allTransactions: List<WarungTransaction> = emptyList(),
    drawerMovements: List<DrawerMovement> = emptyList(),
    cabangList: List<Cabang> = emptyList(),
    isAllCabangSelected: Boolean = false,
    drawerInitialByCabang: Map<String, Long> = emptyMap(),
    onHideBalances: () -> Unit = {},
    onOpenDayTransactions: ((String) -> Unit)? = null,
    onOpenWalletDayTransactions: ((String, PaymentMethod?) -> Unit)? = null,
    headerState: BerandaHeaderState? = null,
    todayDateKey: String = Formatters.todayDateKey(),
    dashboardKpi: DashboardKpiSummary? = null,
    labaErrorMessage: String? = null,
    onRetryLaba: (() -> Unit)? = null,
    salesTargetSlot: (@Composable () -> Unit)? = null,
    onOpenMakol: (() -> Unit)? = null,
    onOpenLaporan: (() -> Unit)? = null,
    lowStockCount: Int = 0,
    readyMenuCount: Int = 0,
    menus: List<MenuItem> = emptyList(),
    salesOrders: List<SalesOrder> = emptyList(),
    makolOrders: List<MakolQueueOrder> = emptyList(),
    selectedCabangId: String = ALL_CABANG_ID,
    selectedBranchLabel: String = "",
    menuCabangOverrides: Map<String, MenuCabangOverride> = emptyMap(),
    menuCosts: Map<String, Long> = emptyMap(),
    isMenuSaving: Boolean = false,
    onQuickUpdateMenu: ((menu: MenuItem, newName: String, newSellPrice: Long, onDone: () -> Unit) -> Unit)? = null,
    onQuickUpdateMenuDetailed: ((menu: MenuItem, newName: String, newSellPrice: Long, newCostPrice: Long?, applyToBranchOnly: Boolean, onDone: () -> Unit) -> Unit)? = null,
    selectedBranchAddress: String = "",
    warungPhotoCardSetting: CardAppearanceSetting = CardAppearanceSetting.defaults(target = CardAppearanceTarget.WARUNG_PHOTO),
    summaryCardThemeSetting: CardAppearanceSetting = CardAppearanceSetting.defaults(target = CardAppearanceTarget.SUMMARY_CARD),
    isSavingCardAppearance: Boolean = false,
    onSaveCardAppearance: ((target: CardAppearanceTarget, setting: CardAppearanceSetting, onDone: (Boolean) -> Unit) -> Unit)? = null,
    onResetCardAppearance: ((target: CardAppearanceTarget, applyToAllBranches: Boolean, onDone: (Boolean) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val uiPrefs = remember(context) {
        context.getSharedPreferences("warung_ui_prefs", android.content.Context.MODE_PRIVATE)
    }
    var labaBreakdownExpanded by remember { mutableStateOf(false) }
    var bestSellerPeriod by remember { mutableStateOf(BestSellerPeriod.HARI_INI) }
    var menuTerlarisExpanded by remember {
        mutableStateOf(uiPrefs.getBoolean("menu_terlaris_expanded", true))
    }
    val setMenuTerlarisExpanded: (Boolean) -> Unit = { expanded ->
        menuTerlarisExpanded = expanded
        uiPrefs.edit().putBoolean("menu_terlaris_expanded", expanded).apply()
    }
    var quickEditMenuTarget by remember { mutableStateOf<MenuItem?>(null) }
    var activeCardEditorTarget by remember { mutableStateOf<CardAppearanceTarget?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val canQuickEditMenu = userRole != UserRole.STAF &&
        (onQuickUpdateMenuDetailed != null || onQuickUpdateMenu != null)
    val canCustomizeHeroCards = userRole != UserRole.STAF && onSaveCardAppearance != null
    val isCompactLandscape = LocalCompactLandscape.current
    val waveColors = rememberWaveCardColors(palette.isDark)
    val isStaf = userRole == UserRole.STAF
    val effectiveBestSellerPeriod = if (isStaf) BestSellerPeriod.HARI_INI else bestSellerPeriod
    val canSwipeHistory = !isStaf && userRole.canViewReportsAndHistory
    val effectiveTransactions = allTransactions.ifEmpty { summary.transaksiTerbaru }
    val todayKey = todayDateKey
    val todayCardDate = formatBalanceCardDate(todayKey, todayKey)
    val yesterdayKey = remember(todayKey) { Formatters.shiftDateKey(todayKey, -1) }
    val todayHeroSnapshot = remember(todayKey, effectiveTransactions, drawerMovements) {
        DailyWalletAnalytics.calculateSnapshotForDate(todayKey, effectiveTransactions, drawerMovements)
    }
    val yesterdayHeroSnapshot = remember(yesterdayKey, effectiveTransactions) {
        DailyWalletAnalytics.calculateSnapshotForDate(yesterdayKey, effectiveTransactions)
    }
    val yesterdayLaba = remember(yesterdayKey, effectiveTransactions) {
        com.example.viewmodel.WarungViewModel.calculateDashboardSummary(effectiveTransactions, yesterdayKey).labaHariIni
    }
    val peakDaySummary = remember(effectiveTransactions, salesOrders, todayKey) {
        PeakDayAnalytics.compute(
            transactions = effectiveTransactions,
            salesOrders = salesOrders,
            todayDateKey = todayKey
        )
    }
    val menuRankingRows = remember(
        menus,
        salesOrders,
        makolOrders,
        effectiveBestSellerPeriod,
        todayKey,
        selectedCabangId,
        isAllCabangSelected
    ) {
        MenuRankingAnalytics.computeRanking(
            menus = menus,
            salesOrders = salesOrders,
            makolOrders = makolOrders,
            period = effectiveBestSellerPeriod,
            todayDateKey = todayKey,
            selectedCabangId = selectedCabangId,
            isAllCabangSelected = isAllCabangSelected
        )
    }
    val collapsedMenuSummary = remember(menuRankingRows) {
        val top = menuRankingRows.firstOrNull()
        if (top != null && top.qtySold > 0) {
            "#1 ${top.menu.name} • ${top.qtySold} terjual"
        } else {
            "Belum ada penjualan"
        }
    }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val headerScrollOffsetPx by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset
            } else {
                20000
            }
        }
    }
    val menuTiles = rememberBerandaMenuTiles(
        userRole = userRole,
        onOpenKasir = onOpenKasir,
        onOpenMakol = onOpenMakol,
        onSeeAllHistory = onSeeAllHistory,
        onOpenLaporan = onOpenLaporan,
        onOpenKelolaTab = onOpenKelolaTab
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(waveColors.screenBg)
    ) {
        val isWideTabletLayout = maxWidth >= 760.dp

        val renderBodyRow: @Composable (Modifier) -> Unit = { rowModifier ->
            Row(
                modifier = rowModifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .weight(if (isWideTabletLayout) 1.15f else 1f)
                        .fillMaxHeight()
                ) {
                    if (!isWideTabletLayout && headerState != null) {
                        // Gradasi penuh melengkung halus menutupi status bar sampai belakang separuh atas kartu pertama
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    translationY = -headerScrollOffsetPx.toFloat()
                                }
                                .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            waveColors.headerTop,
                                            waveColors.headerMid,
                                            waveColors.headerBottom
                                        )
                                    )
                                )
                        ) {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .height(236.dp)
                            )
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("beranda_list"),
                        contentPadding = PaddingValues(
                            start = if (isWideTabletLayout) 20.dp else 16.dp,
                            end = if (isWideTabletLayout) 12.dp else 16.dp,
                            top = if (!isWideTabletLayout && headerState != null) 0.dp else if (isCompactLandscape) 8.dp else 12.dp,
                            bottom = if (isWideTabletLayout) 24.dp else 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) 10.dp else 12.dp)
                    ) {
                        if (!isWideTabletLayout && headerState != null) {
                            item(key = "beranda_gradient_header") {
                                BerandaGradientHeaderContent(
                                    state = headerState,
                                    modifier = Modifier.layout { measurable, constraints ->
                                        val extra = 16.dp.roundToPx()
                                        val placeable = measurable.measure(
                                            constraints.copy(maxWidth = constraints.maxWidth + extra * 2)
                                        )
                                        layout(constraints.maxWidth, placeable.height) {
                                            placeable.place(-extra, 0)
                                        }
                                    }
                                )
                            }
                        }

                        // 1. Kartu Foto Warung (28dp rounded, jam berjalan & tanggal lengkap, Ganti foto CEO/Owner)
                        item(key = "warung_photo_banner") {
                            WarungPhotoBannerCard(
                                warungName = "Warung Nyanyak",
                                branchName = selectedBranchLabel.ifBlank { "Cabang 1" },
                                branchAddress = selectedBranchAddress,
                                setting = warungPhotoCardSetting,
                                canEditPhoto = canCustomizeHeroCards,
                                onClickChangePhoto = {
                                    activeCardEditorTarget = CardAppearanceTarget.WARUNG_PHOTO
                                }
                            )
                        }

                        // 2. Kartu Ringkasan Keuangan (hijau hutan kalem #3A664F -> #2B4D3B bawaan)
                        item(key = "financial_summary_hero") {
                            FinancialSummaryHeroCard(
                                todayDateKey = todayKey,
                                totalUang = todayHeroSnapshot.totalUang,
                                uangMasukToday = todayHeroSnapshot.totalUangMasuk,
                                uangMasukYesterday = yesterdayHeroSnapshot.totalUangMasuk,
                                labaToday = summary.labaHariIni,
                                labaYesterday = yesterdayLaba,
                                walletBalances = todayHeroSnapshot.cumulativeWallets,
                                balancesVisible = balancesVisible,
                                isStaf = isStaf,
                                setting = summaryCardThemeSetting,
                                canCustomizeTheme = canCustomizeHeroCards,
                                onToggleBalances = onToggleBalances,
                                onClickTheme = {
                                    activeCardEditorTarget = CardAppearanceTarget.SUMMARY_CARD
                                },
                                onClickSeeDetails = {
                                    val targetIndex = listState.layoutInfo.totalItemsCount.let { total ->
                                        val walletIdx = listState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.key.toString().startsWith("wallet_branch_") || it.key == "wallet_card_section" }?.index
                                        walletIdx ?: 6.coerceAtMost((total - 1).coerceAtLeast(0))
                                    }
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(targetIndex)
                                    }
                                }
                            )
                        }

                        // 3. Kartu "Hari Paling Ramai" (mengikuti tema yang sama dengan kartu Ringkasan)
                        item(key = "peak_day_hero") {
                            PeakDayHeroCard(
                                summary = peakDaySummary,
                                setting = summaryCardThemeSetting,
                                balancesVisible = balancesVisible,
                                onToggleBalances = onToggleBalances
                            )
                        }

                        // Banner aksi utama "Tap untuk mulai kasir" & seksi berwarna "Ringkasan Hari Ini"
                        item(key = "buka_kasir_banner") {
                            BukaKasirBannerCard(
                                readyMenuCount = readyMenuCount,
                                onClick = onOpenKasir
                            )
                        }
                        item(key = "ringkasan_hari_ini_colored") {
                            RingkasanHariIniGrid(
                                uangLaciBalance = uangLaciBalance,
                                drawerInitialAmount = drawerInitialAmount,
                                pemasukanHariIni = summary.pemasukanHariIni,
                                pengeluaranHariIni = summary.pengeluaranHariIni,
                                transaksiHariIniCount = summary.transaksiHariIniCount,
                                lowStockCount = lowStockCount,
                                balancesVisible = balancesVisible,
                                balanceCountdownSeconds = balanceCountdownSeconds,
                                isStaf = isStaf,
                                showUangLaciCard = !(userRole == UserRole.CEO && isAllCabangSelected && cabangList.size > 1),
                                showIncomeTile = !canSwipeHistory,
                                onToggleBalances = onToggleBalances,
                                onOpenUangLaci = { onOpenKelolaTab(KelolaSubTab.UANG_LACI) },
                                onOpenPenjualan = onAddPemasukan,
                                onOpenTransaksi = onSeeAllHistory,
                                onOpenStok = {
                                    onOpenKelolaTab(
                                        if (isStaf) KelolaSubTab.DAPUR else KelolaSubTab.STOK
                                    )
                                },
                                onOpenPengeluaran = onAddPengeluaran,
                                onEditDrawerInitial = if (!isStaf) onEditDrawerInitial else null,
                                onAddToDrawer = if (!isStaf) onAddToDrawer else null,
                                onTakeFromDrawer = if (!isStaf) onTakeFromDrawer else null,
                                onOpenTransfer = if (!isStaf) {
                                    { onOpenKelolaTab(KelolaSubTab.PINDAH_PRIBADI) }
                                } else null,
                                onOpenTutupKas = if (isStaf) {
                                    { onOpenKelolaTab(KelolaSubTab.TUTUP_KAS) }
                                } else null
                            )
                        }
            val effectiveOpenWalletDay: ((String, PaymentMethod?) -> Unit)? =
                onOpenWalletDayTransactions ?: onOpenDayTransactions?.let { cb ->
                    { dateKey, _ -> cb(dateKey) }
                }

        val showAllBranchesWallet = userRole == UserRole.CEO && isAllCabangSelected && cabangList.isNotEmpty()
        val renderLabaHariIniCard: @Composable () -> Unit = {
            val hasLabaError = !labaErrorMessage.isNullOrBlank()
            val isPositive = !hasLabaError && summary.labaHariIni >= 0L
            val lowPower = com.example.ui.theme.LocalLowPowerMode.current
            val gradStart = when {
                isPositive && palette.isDark -> Color(0xFF0C6B58)
                isPositive -> Color(0xFF0E826B)
                palette.isDark -> Color(0xFFA62C2C)
                else -> Color(0xFFC83737)
            }
            val gradEnd = when {
                isPositive && palette.isDark -> Color(0xFF08473A)
                isPositive -> Color(0xFF0A5C4C)
                palette.isDark -> Color(0xFF7A1B1B)
                else -> Color(0xFF962222)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = gradStart,
                shadowElevation = if (lowPower) 0.dp else 3.dp,
                border = BorderStroke(1.dp, PutihBersih.copy(alpha = 0.14f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        if (hasLabaError) {
                            onRetryLaba?.invoke()
                        } else {
                            labaBreakdownExpanded = !labaBreakdownExpanded
                        }
                    }
                    .testTag("laba_hari_ini_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(gradStart, gradEnd)))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = PutihBersih.copy(alpha = 0.22f),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        hasLabaError -> Icons.Outlined.ErrorOutline
                                        isPositive -> Icons.AutoMirrored.Outlined.TrendingUp
                                        else -> Icons.AutoMirrored.Outlined.TrendingDown
                                    },
                                    contentDescription = null,
                                    tint = PutihBersih,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = "Laba Hari Ini",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PutihBersih,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    hasLabaError -> "Ketuk untuk memuat ulang"
                                    userRole == UserRole.STAF -> "$todayCardDate • Ketuk untuk rincian"
                                    else -> "$todayCardDate • ${summary.transaksiHariIniCount} transaksi operasional"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = PutihBersih.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!hasLabaError) {
                            Surface(
                                shape = CircleShape,
                                color = PutihBersih.copy(alpha = 0.16f),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (labaBreakdownExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = if (labaBreakdownExpanded) "Tutup rincian laba" else "Lihat rincian laba",
                                        tint = PutihBersih,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (hasLabaError) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("laba_hari_ini_error")
                        ) {
                            Text(
                                text = labaErrorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = PutihBersih,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(start = 46.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onToggleBalances)
                                .semantics { contentDescription = "Tampilkan atau sembunyikan saldo" }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            AnimatedContent(
                                targetState = balancesVisible,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                                label = "laba_hari_ini_anim"
                            ) { revealed ->
                                Text(
                                    text = if (revealed) Formatters.formatRupiah(summary.labaHariIni) else MASKED_RUPIAH,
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
                                    modifier = Modifier.testTag("laba_hari_ini_value")
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = labaBreakdownExpanded,
                            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(160)) + fadeOut(tween(150))
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PutihBersih.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                                    .testTag("laba_hari_ini_breakdown")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Pemasukan",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = PutihBersih.copy(alpha = 0.88f)
                                        )
                                        Text(
                                            text = if (balancesVisible) Formatters.formatRupiah(summary.pemasukanHariIni) else MASKED_RUPIAH,
                                            style = rupiahTextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.End
                                            ),
                                            color = PutihBersih,
                                            modifier = Modifier.testTag("laba_breakdown_pemasukan")
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Pengeluaran",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = PutihBersih.copy(alpha = 0.88f)
                                        )
                                        Text(
                                            text = if (balancesVisible) Formatters.formatRupiah(summary.pengeluaranHariIni) else MASKED_RUPIAH,
                                            style = rupiahTextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.End
                                            ),
                                            color = Color(0xFFFFE0DA),
                                            modifier = Modifier.testTag("laba_breakdown_pengeluaran")
                                        )
                                    }
                                    HorizontalDivider(color = PutihBersih.copy(alpha = 0.24f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Laba",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.ExtraBold),
                                            color = PutihBersih
                                        )
                                        Text(
                                            text = if (balancesVisible) Formatters.formatRupiah(summary.labaHariIni) else MASKED_RUPIAH,
                                            style = rupiahTextStyle(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                textAlign = TextAlign.End
                                            ),
                                            color = PutihBersih,
                                            modifier = Modifier.testTag("laba_breakdown_laba")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Kartu Saldo Dompet Bergaya Perbankan (Masuk/Keluar hari itu per metode bayar, tanpa total gabungan)
        if (showAllBranchesWallet) {
            val txByCabang = effectiveTransactions.groupBy { it.effectiveCabangId }
            val drawerByCabang = drawerMovements.groupBy {
                it.cabangId.ifBlank { com.example.model.DEFAULT_CABANG_ID }
            }
            items(
                items = cabangList,
                key = { "wallet_branch_${it.effectiveId}" },
                contentType = { "wallet_branch_card" }
            ) { cabang ->
                val branchId = cabang.effectiveId
                val branchTx = txByCabang[branchId].orEmpty()
                val branchDrawerMovements = drawerByCabang[branchId].orEmpty()
                SwipeableWalletCard(
                    allTransactions = branchTx,
                    drawerMovements = branchDrawerMovements,
                    balancesVisible = balancesVisible,
                    balanceCountdownSeconds = balanceCountdownSeconds,
                    canSwipeHistory = true,
                    showTotalUangCard = true,
                    showUangMasukCard = true,
                    onToggleBalances = onToggleBalances,
                    onHideBalances = onHideBalances,
                    onOpenWalletDayTransactions = effectiveOpenWalletDay,
                    branchLabel = cabang.displayName,
                    tagPrefix = "wallet_card_${branchId}",
                    todayKeyOverride = todayKey
                )
            }
            item(key = "wallet_all_branches_combined_row") {
                val combinedAllBranches = cabangList.sumOf { cabang ->
                    val branchId = cabang.effectiveId
                    val branchTx = effectiveTransactions.filter { it.effectiveCabangId == branchId }
                    DailyWalletAnalytics.calculateSnapshotForDate(todayKey, branchTx).totalUang
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.goldContainer.copy(alpha = if (palette.isDark) 0.28f else 0.48f),
                    border = BorderStroke(1.dp, palette.goldAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onToggleBalances)
                        .testTag("gabungan_semua_cabang_row")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gabungan semua cabang",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${cabangList.size} cabang • Tanpa Uang Laci",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onToggleBalances)
                                .semantics { contentDescription = "Tampilkan atau sembunyikan saldo" }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            AnimatedContent(
                                targetState = balancesVisible,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                                label = "gabungan_semua_cabang_anim"
                            ) { revealed ->
                                Text(
                                    text = if (revealed) Formatters.formatRupiah(combinedAllBranches) else MASKED_RUPIAH,
                                    style = rupiahTextStyle(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.End
                                    ),
                                    color = if (revealed && combinedAllBranches < 0L) palette.expenseText else palette.gold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.testTag("gabungan_semua_cabang_value")
                                )
                            }
                        }
                    }
                }
            }
            item(key = "laba_hari_ini_all_branches") {
                renderLabaHariIniCard()
            }
        } else {
            if (!canSwipeHistory) {
                item(key = "laba_hari_ini_staf") {
                    renderLabaHariIniCard()
                }
            }
            item(key = "wallet_card_section") {
                SwipeableWalletCard(
                    allTransactions = effectiveTransactions,
                    drawerMovements = drawerMovements,
                    balancesVisible = balancesVisible,
                    balanceCountdownSeconds = balanceCountdownSeconds,
                    canSwipeHistory = canSwipeHistory,
                    showTotalUangCard = canSwipeHistory,
                    showUangMasukCard = canSwipeHistory,
                    afterUangMasukContent = if (canSwipeHistory) {
                        { cardDateKey ->
                            if (cardDateKey == todayKey) {
                                renderLabaHariIniCard()
                            }
                        }
                    } else null,
                    onToggleBalances = onToggleBalances,
                    onHideBalances = onHideBalances,
                    onOpenWalletDayTransactions = effectiveOpenWalletDay,
                    todayKeyOverride = todayKey
                )
            }
        }

        // Ringkasan KPI Dasbor khusus CEO & Owner (tanpa mengulang Transaksi yang sudah ada di Ringkasan Hari Ini)
        if (!isStaf && dashboardKpi != null) {
            item(key = "beranda_kpi_grid") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiMetricCard(
                        label = "Rata-rata",
                        value = if (balancesVisible) Formatters.formatRupiah(dashboardKpi.averageOrderValue) else MASKED_RUPIAH,
                        subtitle = "Per order kasir",
                        icon = Icons.Outlined.Payments,
                        onClick = onToggleBalances,
                        testTag = "kpi_avg_order_card",
                        modifier = Modifier
                            .weight(1.1f)
                            .semantics { contentDescription = "Tampilkan atau sembunyikan saldo" }
                    )
                    KpiMetricCard(
                        label = "Terlaris",
                        value = dashboardKpi.bestSellerName.ifBlank { "-" },
                        subtitle = if (dashboardKpi.bestSellerQty > 0) "${dashboardKpi.bestSellerQty} terjual" else "Belum ada",
                        icon = Icons.Outlined.RestaurantMenu,
                        testTag = "kpi_top_menu_card",
                        modifier = Modifier.weight(1.1f)
                    )
                    KpiMetricCard(
                        label = "Terjadwal",
                        value = "${dashboardKpi.scheduledTodayCount}",
                        subtitle = "Aktif hari ini",
                        icon = Icons.AutoMirrored.Outlined.EventNote,
                        onClick = { onOpenKelolaTab(KelolaSubTab.PESANAN_TERJADWAL) },
                        testTag = "kpi_scheduled_today_card",
                        modifier = Modifier.weight(0.95f)
                    )
                }
            }
        }
        if (!isStaf && salesTargetSlot != null) {
            item(key = "beranda_sales_target_slot") {
                salesTargetSlot()
            }
        }

        // Bagian Menu Terlaris (di bawah kartu ringkasan, bisa ditarik ke atas/disembunyikan; Staf hanya Hari Ini)
        item(key = "menu_terlaris_header") {
            MenuTerlarisHeader(
                selectedPeriod = effectiveBestSellerPeriod,
                isStaf = isStaf,
                branchLabel = selectedBranchLabel,
                totalMenuCount = menus.size,
                isExpanded = menuTerlarisExpanded,
                collapsedSummary = collapsedMenuSummary,
                onToggleExpanded = { setMenuTerlarisExpanded(!menuTerlarisExpanded) },
                onSelectPeriod = { if (!isStaf) bestSellerPeriod = it }
            )
        }
        item(key = "menu_terlaris_body") {
            val lowPower = com.example.ui.theme.LocalLowPowerMode.current
            androidx.compose.animation.AnimatedVisibility(
                visible = menuTerlarisExpanded,
                enter = expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = tween(durationMillis = if (lowPower) 0 else 260)
                ) + fadeIn(animationSpec = tween(durationMillis = if (lowPower) 0 else 180)),
                exit = shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = tween(durationMillis = if (lowPower) 0 else 240)
                ) + fadeOut(animationSpec = tween(durationMillis = if (lowPower) 0 else 160))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (menuRankingRows.isEmpty()) {
                        MenuTerlarisEmptyCard()
                    } else {
                        menuRankingRows.forEach { row ->
                            androidx.compose.runtime.key(row.menu.id) {
                                MenuTerlarisRowCard(
                                    row = row,
                                    onEditMenu = if (canQuickEditMenu) {
                                        { quickEditMenuTarget = row.menu }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                    MenuTerlarisPullUpHandle(
                        onCollapse = { setMenuTerlarisExpanded(false) }
                    )
                }
            }
        }

        // Dua Tombol Besar + Pemasukan (Hijau Daun) & - Pengeluaran (Merah Bata)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onAddPemasukan,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.income,
                        contentColor = PutihBersih
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 58.dp)
                        .testTag("add_income_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pemasukan",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onAddPengeluaran,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = PutihBersih
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 58.dp)
                        .testTag("add_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pengeluaran",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Grid Menu Cepat berwarna (pada HP tampil di sini; pada tablet tampil di panel kanan!)
        if (!isWideTabletLayout) {
            item(key = "beranda_menu_grid_compact") {
                BerandaMenuGridCard(
                    items = menuTiles,
                    columns = 4,
                    title = "Menu Warung",
                    subtitle = "Pintasan cepat seluruh fitur",
                    tileSize = 48.dp
                )
            }
        }



        if (!hideRecentHistory) {
            // Transaksi Terbaru (CEO/Owner) atau Catatan Hari Ini (Staf)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isStaf) "Catatan Hari Ini" else "Transaksi Terbaru",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onSeeAllHistory) {
                        Text(
                            text = if (isStaf) "Lihat Hari Ini" else "Lihat Semua",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (summary.transaksiTerbaru.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (isStaf) "Belum ada catatan hari ini" else "Belum ada catatan transaksi",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tekan tombol + Pemasukan atau - Pengeluaran di atas untuk mulai mencatat.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = summary.transaksiTerbaru,
                    key = { it.id },
                    contentType = { "transaction_row" }
                ) { tx ->
                    TransactionRowCard(
                        transaction = tx,
                        canEditOrDelete = userRole.canEditOrSoftDelete,
                        canDeletePermanently = userRole.canDeletePermanently,
                        showPrintAction = true,
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { onSoftDeleteTransaction(tx) },
                        onPrint = { onPrintTransaction(tx) },
                        onViewPhoto = if (userRole != UserRole.STAF && tx.hasAttachments) {
                            { onViewPhoto(tx) }
                        } else null
                    )
                }
            }
        }
        }
        }
        if (isWideTabletLayout) {
            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BerandaMenuGridCard(
                    items = menuTiles,
                    columns = 3,
                    title = "Menu Warung",
                    subtitle = "Akses cepat seluruh fitur aplikasi",
                    tileSize = 58.dp
                )
            }
        }
        }
        }
        if (isWideTabletLayout && headerState != null) {
            CollapsingHeaderLayout(
                modifier = Modifier.fillMaxSize(),
                pinnedContent = {},
                collapsibleContent = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        waveColors.headerTop,
                                        waveColors.headerMid,
                                        waveColors.headerBottom
                                    )
                                )
                            )
                            .padding(
                                horizontal = 20.dp,
                                vertical = if (isCompactLandscape) 2.dp else 6.dp
                            )
                    ) {
                        BerandaGradientHeaderContent(state = headerState)
                    }
                },
                resetKey = "beranda_tablet"
            ) {
                renderBodyRow(Modifier.fillMaxSize())
            }
        } else {
            renderBodyRow(Modifier.fillMaxSize())
        }
    }

    val editingTarget = quickEditMenuTarget
    if (canQuickEditMenu && editingTarget != null) {
        val hasBranchPriceOv = !isAllCabangSelected && (menuCabangOverrides[editingTarget.id]?.sellPriceOverride ?: 0L) > 0L
        val canScopeBranch = !isAllCabangSelected && selectedBranchLabel.isNotBlank() && onQuickUpdateMenuDetailed != null
        MenuQuickEditDialog(
            menu = editingTarget,
            initialCostPrice = menuCosts[editingTarget.id] ?: 0L,
            allMenus = menus,
            isSaving = isMenuSaving,
            branchLabel = selectedBranchLabel,
            hasBranchPriceOverride = hasBranchPriceOv,
            canSelectBranchScope = canScopeBranch,
            onDismiss = { quickEditMenuTarget = null },
            onSave = { newName, newSellPrice ->
                if (onQuickUpdateMenuDetailed != null) {
                    onQuickUpdateMenuDetailed(editingTarget, newName, newSellPrice, menuCosts[editingTarget.id], false) {
                        quickEditMenuTarget = null
                    }
                } else {
                    onQuickUpdateMenu?.invoke(editingTarget, newName, newSellPrice) {
                        quickEditMenuTarget = null
                    }
                }
            },
            onSaveDetailed = if (onQuickUpdateMenuDetailed != null) {
                { newName, newSellPrice, newCostPrice, applyToBranchOnly ->
                    onQuickUpdateMenuDetailed(editingTarget, newName, newSellPrice, newCostPrice, applyToBranchOnly) {
                        quickEditMenuTarget = null
                    }
                }
            } else {
                null
            }
        )
    }

    val editorTarget = activeCardEditorTarget
    if (canCustomizeHeroCards && editorTarget != null) {
        val currentSetting = if (editorTarget == CardAppearanceTarget.WARUNG_PHOTO) {
            warungPhotoCardSetting
        } else {
            summaryCardThemeSetting
        }
        CardThemeAndPhotoSheet(
            target = editorTarget,
            initialSetting = currentSetting,
            branchLabel = selectedBranchLabel,
            isAllCabangSelected = isAllCabangSelected,
            isSaving = isSavingCardAppearance,
            onDismiss = { activeCardEditorTarget = null },
            onSave = { updated ->
                onSaveCardAppearance?.invoke(editorTarget, updated) { ok ->
                    if (ok) activeCardEditorTarget = null
                }
            },
            onResetToDefault = { applyAll ->
                onResetCardAppearance?.invoke(editorTarget, applyAll) { ok ->
                    if (ok) activeCardEditorTarget = null
                }
            }
        )
    }
}

@Composable
private fun KpiMetricCard(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val baseModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    } else {
        modifier
    }
    val lowPower = com.example.ui.theme.LocalLowPowerMode.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        shadowElevation = if (lowPower) 0.dp else 2.dp,
        modifier = baseModifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.5.sp,
                    letterSpacing = (-0.2).sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WalletBalanceRow(
    title: String,
    amount: Long,
    icon: ImageVector,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    highlightGold: Boolean = false
) {
    val palette = LocalWarungColors.current
    val badgeBg = if (highlightGold) palette.goldContainer else MaterialTheme.colorScheme.primaryContainer
    val badgeTint = if (highlightGold) palette.gold else MaterialTheme.colorScheme.primary

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(11.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = badgeTint, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            HiddenBalanceText(
                amount = amount,
                isVisible = isVisible,
                onToggleVisibility = onToggleVisibility,
                style = rupiahTextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                ),
                color = if (!isVisible || amount >= 0) MaterialTheme.colorScheme.onSurface else palette.expenseText,
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun QuickShortcutButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lowPower = com.example.ui.theme.LocalLowPowerMode.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)),
        shadowElevation = if (lowPower) 0.dp else 2.dp,
        modifier = modifier
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                shape = RoundedCornerShape(11.dp),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TodayStatCard(
    title: String,
    amount: Long,
    isIncome: Boolean,
    cardTag: String = "",
    valueTag: String = "",
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = com.example.ui.theme.LocalLowPowerMode.current
    val bgColor = if (isIncome) palette.incomeContainer else palette.expenseContainer
    val textColor = if (isIncome) palette.incomeText else palette.expenseText
    val iconTint = if (isIncome) palette.income else palette.expense
    val icon = if (isIncome) Icons.AutoMirrored.Outlined.TrendingUp else Icons.AutoMirrored.Outlined.TrendingDown

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(0.9.dp, iconTint.copy(alpha = 0.22f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (lowPower) 0.dp else 3.dp),
        modifier = if (cardTag.isNotEmpty()) modifier.testTag(cardTag) else modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = Formatters.formatRupiah(amount),
                style = rupiahTextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                ),
                color = textColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (valueTag.isNotEmpty()) Modifier.testTag(valueTag) else Modifier)
            )
        }
    }
}

private fun isVisibleColorCheck(isVisible: Boolean, amount: Long): Boolean = !isVisible || amount >= 0L

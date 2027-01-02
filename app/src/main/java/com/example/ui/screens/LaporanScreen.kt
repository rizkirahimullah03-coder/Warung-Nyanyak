package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ActivityLogEntry
import com.example.model.CashClosingRecord
import com.example.model.DebtRecord
import com.example.model.InterBranchTransfer
import com.example.model.MakolPlatform
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungCategory
import com.example.model.WarungTransaction
import com.example.model.WarungUser
import androidx.compose.ui.graphics.Brush
import com.example.ui.components.BranchComparisonCard
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernIconBadge
import com.example.ui.components.ModernMiniStatTile
import com.example.ui.components.ModernSectionHeroHeader
import com.example.ui.components.rememberModernAccentColors
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters
import com.example.util.ReportExporter
import com.example.ui.components.MASKED_RUPIAH
import com.example.viewmodel.CategoryBreakdown
import com.example.viewmodel.ChartBarPoint
import com.example.viewmodel.DateRangePreset
import com.example.viewmodel.MakolPlatformBreakdown
import com.example.viewmodel.MenuProfitAnalytics
import com.example.viewmodel.MenuProfitRow
import com.example.viewmodel.MenuProfitSort
import com.example.viewmodel.MultiBranchReportSummary
import com.example.viewmodel.ReportDateRangeHelper
import com.example.viewmodel.ReportFinancialComparison
import com.example.viewmodel.ReportPeriod
import com.example.viewmodel.SalesReportSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

private enum class LaporanTab(val label: String) {
    KEUANGAN("Keuangan"),
    PENJUALAN("Penjualan"),
    LABA_MENU("Laba Menu")
}

private data class GeneratedReportFile(
    val file: File,
    val mimeType: String,
    val label: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaporanScreen(
    userRole: UserRole,
    period: ReportPeriod,
    selectedDateKey: String,
    selectedMonthYear: Pair<Int, Int>,
    selectedYear: Int,
    periodTransactions: List<WarungTransaction>,
    chartPoints: List<ChartBarPoint>,
    incomeBreakdown: List<CategoryBreakdown>,
    expenseBreakdown: List<CategoryBreakdown>,
    makolBreakdown: List<MakolPlatformBreakdown>,
    users: List<WarungUser>,
    platforms: List<MakolPlatform>,
    allCategories: List<WarungCategory>,
    allTransactions: List<WarungTransaction>,
    cashClosings: List<CashClosingRecord>,
    debts: List<DebtRecord>,
    activityLogs: List<ActivityLogEntry>,
    salesReportSummary: SalesReportSummary,
    onPeriodChange: (ReportPeriod) -> Unit,
    onDateKeyChange: (String) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onShiftYear: (Int) -> Unit,
    onPrintReport: (periodTitle: String, periodSubtitle: String) -> Unit,
    onPrintPosOrder: (SalesOrder) -> Unit,
    onCancelOrReturnPosOrder: (SalesOrder, OrderStatus, String) -> Unit,
    onLogBackupDownload: () -> Unit,
    onSaveBackupToDrive: (() -> Unit)? = null,
    branchLabel: String = "",
    multiBranchSummary: MultiBranchReportSummary? = null,
    interBranchTransfers: List<InterBranchTransfer> = emptyList(),
    onSettleInterBranchTransfer: ((InterBranchTransfer) -> Unit)? = null,
    rangeStartDateKey: String = selectedDateKey,
    rangeEndDateKey: String = selectedDateKey,
    rangeError: String? = null,
    todayDateKey: String = Formatters.todayDateKey(),
    periodComparison: ReportFinancialComparison? = null,
    salesOrders: List<SalesOrder> = emptyList(),
    menuCosts: Map<String, Long> = emptyMap(),
    balancesVisible: Boolean = true,
    onToggleBalances: () -> Unit = {},
    onSelectDateRange: (String, String) -> Unit = { _, _ -> },
    onSelectDateRangePreset: (DateRangePreset) -> Unit = {},
    chartTitleOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalWarungColors.current

    var activeTab by remember { mutableStateOf(LaporanTab.KEUANGAN) }
    var pendingCancelOrder by remember { mutableStateOf<Pair<SalesOrder, OrderStatus>?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var readyReportFile by remember { mutableStateOf<GeneratedReportFile?>(null) }
    var drilldownType by remember { mutableStateOf<TransactionType?>(null) }
    var profitSearchQuery by remember { mutableStateOf("") }
    var profitSort by remember { mutableStateOf(MenuProfitSort.LABA_TERBESAR) }
    var deductMakolFee by remember { mutableStateOf(false) }
    var profitVisibleLimit by remember { mutableIntStateOf(20) }
    var selectedProfitRow by remember { mutableStateOf<MenuProfitRow?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val pending = readyReportFile
        if (uri != null && pending != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        ReportExporter.copyFileToUri(context, pending.file, uri)
                    }
                    Toast.makeText(context, "${pending.label} berhasil disimpan ke HP", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "Gagal menyimpan file: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val totalPemasukan = remember(periodTransactions) {
        periodTransactions.filter { it.transactionType == TransactionType.PEMASUKAN }.sumOf { it.amount }
    }
    val totalPengeluaran = remember(periodTransactions) {
        periodTransactions.filter { it.transactionType == TransactionType.PENGELUARAN }.sumOf { it.amount }
    }
    val labaBersih = totalPemasukan - totalPengeluaran

    val periodSubtitle = remember(period, selectedDateKey, selectedMonthYear, selectedYear, rangeStartDateKey, rangeEndDateKey) {
        when (period) {
            ReportPeriod.HARIAN -> Formatters.formatDateFullIndonesian(selectedDateKey)
            ReportPeriod.BULANAN -> Formatters.formatMonthYear(selectedMonthYear.first, selectedMonthYear.second)
            ReportPeriod.TAHUNAN -> "Tahun $selectedYear"
            ReportPeriod.RENTANG -> ReportDateRangeHelper.formatRangeTitle(rangeStartDateKey, rangeEndDateKey)
        }
    }

    val effectiveRange = remember(period, selectedDateKey, selectedMonthYear, selectedYear, rangeStartDateKey, rangeEndDateKey) {
        ReportDateRangeHelper.resolveEffectiveRange(
            period = period,
            selectedDateKey = selectedDateKey,
            selectedMonthYear = selectedMonthYear,
            selectedYear = selectedYear,
            customStart = rangeStartDateKey,
            customEnd = rangeEndDateKey
        )
    }

    // Dimuat hanya saat tab "Laba Menu" dibuka agar ringan
    val menuProfitSummary = remember(
        activeTab,
        salesOrders,
        menuCosts,
        effectiveRange,
        deductMakolFee,
        profitSort,
        profitSearchQuery
    ) {
        if (activeTab == LaporanTab.LABA_MENU && (userRole == UserRole.CEO || userRole == UserRole.OWNER)) {
            MenuProfitAnalytics.buildMenuProfitReport(
                orders = salesOrders,
                currentMenuCosts = menuCosts,
                startDateKey = effectiveRange.first,
                endDateKey = effectiveRange.second,
                deductMakolFee = deductMakolFee,
                sort = profitSort,
                searchQuery = profitSearchQuery
            )
        } else {
            null
        }
    }

    val laporanListState = androidx.compose.runtime.saveable.rememberSaveable(
        saver = androidx.compose.foundation.lazy.LazyListState.Saver
    ) { androidx.compose.foundation.lazy.LazyListState() }
    LazyColumn(
        state = laporanListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ModernSectionHeroHeader(
                title = "Laporan Keuangan",
                subtitle = buildString {
                    if (branchLabel.isNotBlank()) append("$branchLabel • ")
                    append(periodSubtitle)
                },
                icon = Icons.Outlined.BarChart,
                accent = ModernAccent.PURPLE,
                badgeText = period.label
            )
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                LaporanTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = LaporanTab.entries.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = PutihBersih,
                            inactiveContainerColor = MaterialTheme.colorScheme.surface,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("laporan_tab_${tab.name.lowercase()}")
                    ) {
                        Text(tab.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ReportPeriod.entries.forEachIndexed { index, item ->
                    SegmentedButton(
                        selected = period == item,
                        onClick = { onPeriodChange(item) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ReportPeriod.entries.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = PutihBersih,
                            inactiveContainerColor = MaterialTheme.colorScheme.surface,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("period_tab_${item.name.lowercase()}")
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            if (period == ReportPeriod.RENTANG) {
                ReportDateRangePickerCard(
                    startDateKey = rangeStartDateKey,
                    endDateKey = rangeEndDateKey,
                    rangeError = rangeError,
                    todayKey = todayDateKey,
                    onSelectRange = onSelectDateRange,
                    onSelectPreset = onSelectDateRangePreset
                )
            } else {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                when (period) {
                                    ReportPeriod.HARIAN -> {
                                        val cal = Calendar.getInstance().apply {
                                            timeInMillis = Formatters.millisFromDateKey(selectedDateKey)
                                            add(Calendar.DAY_OF_MONTH, -1)
                                        }
                                        onDateKeyChange(Formatters.dateKeyFromMillis(cal.timeInMillis))
                                    }
                                    ReportPeriod.BULANAN -> onShiftMonth(-1)
                                    ReportPeriod.TAHUNAN -> onShiftYear(-1)
                                    ReportPeriod.RENTANG -> Unit
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Sebelumnya")
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = period == ReportPeriod.HARIAN) { showDatePicker = true }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            if (period == ReportPeriod.HARIAN) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = periodSubtitle,
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                        }

                        IconButton(
                            onClick = {
                                when (period) {
                                    ReportPeriod.HARIAN -> {
                                        val cal = Calendar.getInstance().apply {
                                            timeInMillis = Formatters.millisFromDateKey(selectedDateKey)
                                            add(Calendar.DAY_OF_MONTH, 1)
                                        }
                                        onDateKeyChange(Formatters.dateKeyFromMillis(cal.timeInMillis))
                                    }
                                    ReportPeriod.BULANAN -> onShiftMonth(1)
                                    ReportPeriod.TAHUNAN -> onShiftYear(1)
                                    ReportPeriod.RENTANG -> Unit
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Berikutnya")
                        }
                    }
                }
            }
        }

        if (activeTab == LaporanTab.PENJUALAN) {
            penjualanMenuItems(
                summary = salesReportSummary,
                onPrintOrder = onPrintPosOrder,
                onRequestCancelOrReturn = { order, status ->
                    pendingCancelOrder = order to status
                }
            )
        } else if (activeTab == LaporanTab.LABA_MENU) {
            val loadedSummary = menuProfitSummary
            if (loadedSummary != null) {
                labaPerMenuItems(
                    summary = loadedSummary,
                    periodSubtitle = periodSubtitle,
                    searchQuery = profitSearchQuery,
                    onSearchQueryChange = {
                        profitSearchQuery = it
                        profitVisibleLimit = 20
                    },
                    sort = profitSort,
                    onSortChange = { profitSort = it },
                    deductMakolFee = deductMakolFee,
                    onToggleDeductMakolFee = { deductMakolFee = it },
                    visibleLimit = profitVisibleLimit,
                    onLoadMore = { profitVisibleLimit += 20 },
                    balancesVisible = balancesVisible,
                    onToggleBalances = onToggleBalances,
                    onSelectRow = { selectedProfitRow = it }
                )
            }
        } else {
        item {
            val netAccentColors = rememberModernAccentColors(
                if (labaBersih >= 0) ModernAccent.TEAL else ModernAccent.ROSE
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, palette.income.copy(alpha = 0.35f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { drilldownType = TransactionType.PEMASUKAN }
                            .testTag("report_total_income_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Total Pemasukan",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (balancesVisible) Formatters.formatRupiah(totalPemasukan) else MASKED_RUPIAH,
                                style = rupiahTextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                                color = palette.incomeText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clickable(onClick = onToggleBalances)
                                    .testTag("report_total_income_value")
                            )
                            periodComparison?.pemasukan?.let { cmp ->
                                ComparisonBadgePill(comparison = cmp, invertColors = false)
                            }
                            Text(
                                text = "Ketuk kartu untuk rincian",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, palette.expense.copy(alpha = 0.35f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { drilldownType = TransactionType.PENGELUARAN }
                            .testTag("report_total_expense_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Total Pengeluaran",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (balancesVisible) Formatters.formatRupiah(totalPengeluaran) else MASKED_RUPIAH,
                                style = rupiahTextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                                color = palette.expenseText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clickable(onClick = onToggleBalances)
                                    .testTag("report_total_expense_value")
                            )
                            periodComparison?.pengeluaran?.let { cmp ->
                                ComparisonBadgePill(comparison = cmp, invertColors = true)
                            }
                            Text(
                                text = "Ketuk kartu untuk rincian",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Surface(
                    color = netAccentColors.start,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 3.dp,
                    border = BorderStroke(1.dp, PutihBersih.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onToggleBalances)
                        .testTag("report_total_profit_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(netAccentColors.start, netAccentColors.end)))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (labaBersih >= 0) "Laba Bersih" else "Rugi Bersih",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = PutihBersih
                                )
                                Text(
                                    text = "${periodTransactions.size} transaksi operasional (tanpa pindah dana/uang laci)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PutihBersih.copy(alpha = 0.85f)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (balancesVisible) Formatters.formatRupiah(labaBersih) else MASKED_RUPIAH,
                                style = rupiahTextStyle(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                                color = PutihBersih,
                                modifier = Modifier.testTag("report_total_profit_value")
                            )
                        }
                        periodComparison?.laba?.let { cmp ->
                            ComparisonBadgePill(comparison = cmp, invertColors = false, onDarkSurface = true)
                        }
                    }
                }
            }
        }

        // Baris / Kartu Khusus Makol (Makan Online) & Potongan per Platform
        item {
            MakolSummaryCard(makolBreakdown = makolBreakdown)
        }

        if (multiBranchSummary != null) {
            item {
                BranchComparisonCard(
                    summary = multiBranchSummary,
                    onSettleTransfer = onSettleInterBranchTransfer
                )
            }
        }

        item {
            val chartTitle = chartTitleOverride ?: when (period) {
                ReportPeriod.HARIAN -> "Grafik 7 Hari Terakhir"
                ReportPeriod.BULANAN -> "Grafik Mingguan (${Formatters.formatMonthYear(selectedMonthYear.first, selectedMonthYear.second)})"
                ReportPeriod.TAHUNAN -> "Grafik Bulanan ($selectedYear)"
                ReportPeriod.RENTANG -> "Grafik Rentang ($periodSubtitle)"
            }
            ReportBarChartCard(
                title = chartTitle,
                points = chartPoints
            )
        }

        // Ekspor Excel, PDF, Cetak (A4/58mm), dan Cadangan Data JSON (CEO)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModernIconBadge(
                            icon = Icons.Outlined.Download,
                            accent = ModernAccent.PURPLE,
                            sizeDp = 38
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (userRole.canBackupData) "Ekspor, Cetak & Cadangan Data" else "Ekspor & Cetak Laporan",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                            )
                            Text(
                                text = if (userRole.canBackupData) {
                                    "Cetak laporan (A4 / 58 mm), ekspor ke Excel/PDF, atau unduh cadangan data lengkap."
                                } else {
                                    "Cetak laporan (A4 / 58 mm) atau ekspor ringkasan & rincian ke Excel/PDF."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (isExporting) return@Button
                                isExporting = true
                                scope.launch {
                                    try {
                                        val file = withContext(Dispatchers.IO) {
                                            ReportExporter.exportToExcelXlsx(
                                                context = context,
                                                periodTitle = period.label,
                                                periodSubtitle = periodSubtitle,
                                                transactions = periodTransactions,
                                                branchLabel = branchLabel,
                                                branchComparisons = multiBranchSummary?.comparisons.orEmpty(),
                                                interBranchTransfers = interBranchTransfers
                                            )
                                        }
                                        readyReportFile = GeneratedReportFile(
                                            file = file,
                                            mimeType = ReportExporter.MIME_XLSX,
                                            label = "Excel (.xlsx)"
                                        )
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Gagal membuat Excel: ${e.message}", Toast.LENGTH_LONG).show()
                                    } finally {
                                        isExporting = false
                                    }
                                }
                            },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.income,
                                contentColor = PutihBersih
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
                                .testTag("export_excel_button")
                        ) {
                            Icon(Icons.Outlined.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ekspor Excel",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                if (isExporting) return@Button
                                isExporting = true
                                scope.launch {
                                    try {
                                        val file = withContext(Dispatchers.IO) {
                                            ReportExporter.exportToPdf(
                                                context = context,
                                                periodTitle = period.label,
                                                periodSubtitle = periodSubtitle,
                                                transactions = periodTransactions,
                                                branchLabel = branchLabel,
                                                branchComparisons = multiBranchSummary?.comparisons.orEmpty(),
                                                interBranchTransfers = interBranchTransfers
                                            )
                                        }
                                        readyReportFile = GeneratedReportFile(
                                            file = file,
                                            mimeType = ReportExporter.MIME_PDF,
                                            label = "PDF"
                                        )
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Gagal membuat PDF: ${e.message}", Toast.LENGTH_LONG).show()
                                    } finally {
                                        isExporting = false
                                    }
                                }
                            },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = PutihBersih
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
                                .testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ekspor PDF",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { onPrintReport(period.label, periodSubtitle) },
                        shape = RoundedCornerShape(14.dp),
                        border = secondaryOutlinedBorder(),
                        colors = secondaryOutlinedColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("print_report_button")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cetak Laporan (A4 / Thermal 58 mm)")
                    }

                    if (userRole.canBackupData) {
                        if (onSaveBackupToDrive != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onSaveBackupToDrive,
                                enabled = !isExporting,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("laporan_save_to_drive_button")
                            ) {
                                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Simpan Cadangan ke Google Drive")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                if (isExporting) return@OutlinedButton
                                isExporting = true
                                scope.launch {
                                    try {
                                        val file = withContext(Dispatchers.IO) {
                                            ReportExporter.exportBackupJson(
                                                context = context,
                                                users = users,
                                                platforms = platforms,
                                                categories = allCategories,
                                                transactions = allTransactions,
                                                cashClosings = cashClosings,
                                                debts = debts,
                                                activityLogs = activityLogs
                                            )
                                        }
                                        onLogBackupDownload()
                                        readyReportFile = GeneratedReportFile(
                                            file = file,
                                            mimeType = ReportExporter.MIME_JSON,
                                            label = "Cadangan Data (.json)"
                                        )
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Gagal membuat cadangan: ${e.message}", Toast.LENGTH_LONG).show()
                                    } finally {
                                        isExporting = false
                                    }
                                }
                            },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(14.dp),
                            border = secondaryOutlinedBorder(enabled = !isExporting),
                            colors = secondaryOutlinedColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("download_backup_button")
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Unduh Cadangan Data Lengkap (.json)")
                        }
                    }
                }
            }
        }

        item {
            CategoryBreakdownCard(
                title = "Rincian Pemasukan per Kategori",
                items = incomeBreakdown,
                accentColor = palette.income,
                textColor = palette.incomeText
            )
        }

        item {
            CategoryBreakdownCard(
                title = "Rincian Pengeluaran per Kategori",
                items = expenseBreakdown,
                accentColor = palette.expense,
                textColor = palette.expenseText
            )
        }
        }
    }

    pendingCancelOrder?.let { (order, status) ->
        CancelOrReturnOrderDialog(
            order = order,
            targetStatus = status,
            onDismiss = { pendingCancelOrder = null },
            onConfirm = { reason ->
                onCancelOrReturnPosOrder(order, status, reason)
                pendingCancelOrder = null
            }
        )
    }

    drilldownType?.let { type ->
        PeriodTransactionsSheet(
            title = if (type == TransactionType.PEMASUKAN) "Daftar Pemasukan" else "Daftar Pengeluaran",
            subtitle = periodSubtitle,
            type = type,
            transactions = periodTransactions,
            balancesVisible = balancesVisible,
            onToggleBalances = onToggleBalances,
            onDismiss = { drilldownType = null }
        )
    }

    selectedProfitRow?.let { row ->
        MenuProfitDetailSheet(
            row = row,
            periodSubtitle = periodSubtitle,
            balancesVisible = balancesVisible,
            onToggleBalances = onToggleBalances,
            onDismiss = { selectedProfitRow = null }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.millisFromDateKey(selectedDateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onDateKeyChange(Formatters.dateKeyFromMillis(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    readyReportFile?.let { report ->
        AlertDialog(
            onDismissRequest = { readyReportFile = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            },
            title = {
                Text("${report.label} Siap")
            },
            text = {
                Text("Pilih kirim/buka file langsung atau simpan ke folder unduhan HP Anda.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val intent = ReportExporter.buildShareIntent(context, report.file, report.mimeType, report.label)
                        context.startActivity(intent)
                        readyReportFile = null
                    }
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kirim / Buka")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        saveDocumentLauncher.launch(report.file.name)
                    },
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder()
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan ke HP")
                }
            }
        )
    }
}

@Composable
private fun MakolSummaryCard(
    makolBreakdown: List<MakolPlatformBreakdown>
) {
    val palette = LocalWarungColors.current
    val totalGross = remember(makolBreakdown) { makolBreakdown.sumOf { it.grossTotal } }
    val totalFee = remember(makolBreakdown) { makolBreakdown.sumOf { it.feeTotal } }
    val totalNet = remember(makolBreakdown) { makolBreakdown.sumOf { it.netTotal } }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, palette.goldAccent.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("makol_report_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = palette.goldContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.DeliveryDining,
                            contentDescription = null,
                            tint = palette.gold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Makol (Makan Online)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Kotor, potongan platform & bersih per platform",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (makolBreakdown.isEmpty()) {
                Text(
                    text = "Belum ada transaksi Makol pada periode ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Surface(
                    color = palette.goldContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MakolMetricLine("Total Kotor Makol", Formatters.formatRupiah(totalGross), MaterialTheme.colorScheme.onSurface)
                        MakolMetricLine("Total Potongan Platform", "-${Formatters.formatRupiah(totalFee)}", palette.expenseText)
                        HorizontalDivider(color = palette.goldAccent.copy(alpha = 0.35f))
                        MakolMetricLine("Total Bersih Makol", Formatters.formatRupiah(totalNet), palette.incomeText, bold = true)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                makolBreakdown.forEachIndexed { idx, row ->
                    if (idx > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${row.platformName} (${row.count}x)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Kotor ${Formatters.formatRupiah(row.grossTotal)} • Pot -${Formatters.formatRupiah(row.feeTotal)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Bersih",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Formatters.formatRupiah(row.netTotal),
                                style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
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
private fun MakolMetricLine(
    label: String,
    value: String,
    color: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = rupiahTextStyle(
                fontSize = 14.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = color
        )
    }
}

@Composable
private fun ReportMetricBox(
    label: String,
    amount: Long,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = Formatters.formatRupiah(amount),
                style = rupiahTextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ReportBarChartCard(
    title: String,
    points: List<ChartBarPoint>
) {
    val palette = LocalWarungColors.current
    var selectedIdx by remember(points) { mutableIntStateOf(-1) }
    val maxVal = remember(points) {
        points.maxOfOrNull { maxOf(it.pemasukan, it.pengeluaran) }?.coerceAtLeast(1L) ?: 1L
    }
    val hasAnyValue = remember(points) {
        points.any { it.pemasukan > 0L || it.pengeluaran > 0L }
    }
    val baselineColor = MaterialTheme.colorScheme.outline
    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot("Pemasukan", palette.income)
                LegendDot("Pengeluaran", palette.expense)
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!hasAnyValue) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = null,
                        tint = palette.goldAccent,
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Belum ada data untuk ditampilkan di grafik",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                if (selectedIdx in points.indices) {
                    val p = points[selectedIdx]
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(p.label, style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "+${Formatters.formatCompactRupiah(p.pemasukan)} / -${Formatters.formatCompactRupiah(p.pengeluaran)}",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    points.forEachIndexed { idx, point ->
                        val isSelected = selectedIdx == idx
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedIdx = if (isSelected) -1 else idx }
                                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .width(if (points.size > 7) 34.dp else 40.dp)
                                    .height(140.dp)
                            ) {
                                val chartH = size.height
                                val barW = (size.width - 6.dp.toPx()) / 2f
                                val incH = ((point.pemasukan.toFloat() / maxVal.toFloat()) * chartH).coerceAtLeast(
                                    if (point.pemasukan > 0) 6.dp.toPx() else 2.dp.toPx()
                                )
                                val expH = ((point.pengeluaran.toFloat() / maxVal.toFloat()) * chartH).coerceAtLeast(
                                    if (point.pengeluaran > 0) 6.dp.toPx() else 2.dp.toPx()
                                )

                                drawLine(
                                    color = baselineColor,
                                    start = Offset(0f, chartH),
                                    end = Offset(size.width, chartH),
                                    strokeWidth = 2f
                                )

                                drawRoundRect(
                                    color = if (point.pemasukan > 0) palette.income else emptyBarColor,
                                    topLeft = Offset(0f, chartH - incH),
                                    size = Size(barW, incH),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )

                                drawRoundRect(
                                    color = if (point.pengeluaran > 0) palette.expense else emptyBarColor,
                                    topLeft = Offset(barW + 6.dp.toPx(), chartH - expH),
                                    size = Size(barW, expH),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = point.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CategoryBreakdownCard(
    title: String,
    items: List<CategoryBreakdown>,
    accentColor: Color,
    textColor: Color = accentColor
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (items.isEmpty()) {
                Text(
                    text = "Belum ada catatan pada periode ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEach { item ->
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${Formatters.formatRupiah(item.total)} (${(item.percentage * 100).toInt()}%)",
                                style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                color = textColor
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { item.percentage.coerceIn(0f, 1f) },
                            color = accentColor,
                            trackColor = accentColor.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                    }
                }
            }
        }
    }
}

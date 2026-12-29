package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.MakolCalculations
import com.example.model.MakolDailyReportSummary
import com.example.model.MakolOrderStatus
import com.example.model.MakolPlatformBalanceRow
import com.example.model.MakolPlatformKey
import com.example.model.MakolQueueOrder
import com.example.model.UserRole
import com.example.ui.components.CollapsingHeaderLayout
import com.example.ui.components.LocalCompactLandscape
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernEmptyCard
import com.example.ui.components.ModernIconBadge
import com.example.ui.components.ModernSoftPillButton
import com.example.ui.components.NyanyakPalette
import com.example.ui.components.rememberModernAccentColors
import com.example.ui.components.rememberWaveCardColors
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import kotlinx.coroutines.delay

@Composable
fun AntrianMakolContent(
    userRole: UserRole,
    branchName: String,
    orders: List<MakolQueueOrder>,
    platformBalances: List<MakolPlatformBalanceRow>,
    dailyReport: MakolDailyReportSummary,
    soundEnabled: Boolean,
    isSaving: Boolean,
    isScanningScreenshot: Boolean,
    embeddedInKasir: Boolean = false,
    onToggleSound: () -> Unit,
    onOpenQuickAdd: () -> Unit,
    onPickScreenshots: () -> Unit,
    onOpenFeeSettings: () -> Unit,
    onOpenPindahDana: () -> Unit,
    onOpenPenyesuaianSaldo: () -> Unit,
    onMarkStatus: (MakolQueueOrder, MakolOrderStatus) -> Unit,
    onRequestCancel: (MakolQueueOrder) -> Unit,
    onOpenDrawer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val waveColors = rememberWaveCardColors(palette.isDark)
    val canSeePlatformBalance = userRole != UserRole.STAF
    val canManageFees = userRole.canManageCategoriesAndPlatforms

    var selectedFilter by remember { mutableStateOf<MakolOrderStatus?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val counts = remember(orders) {
        MakolOrderStatus.entries.associateWith { st -> orders.count { it.statusEnum == st } }
    }
    val filteredOrders = remember(orders, selectedFilter) {
        val list = if (selectedFilter == null) orders else orders.filter { it.statusEnum == selectedFilter }
        list.sortedWith(
            compareBy<MakolQueueOrder> {
                when (it.statusEnum) {
                    MakolOrderStatus.BARU -> 0
                    MakolOrderStatus.DIPROSES -> 1
                    MakolOrderStatus.SIAP -> 2
                    MakolOrderStatus.SELESAI -> 3
                    MakolOrderStatus.BATAL -> 4
                }
            }.thenByDescending { it.createdAtMillis }
        )
    }

    val headerGradient = remember(waveColors.headerTop, waveColors.headerMid, waveColors.headerBottom) {
        Brush.verticalGradient(
            colors = listOf(waveColors.headerTop, waveColors.headerMid, waveColors.headerBottom)
        )
    }

    val compact = LocalCompactLandscape.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    val listBody: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isScanningScreenshot) {
                Surface(
                    color = palette.goldContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Membaca screenshot pesanan dengan Gemini AI...",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.gold
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("makol_queue_list"),
                contentPadding = PaddingValues(
                    start = if (compact) 10.dp else 12.dp,
                    end = if (compact) 10.dp else 12.dp,
                    top = if (compact) 8.dp else 10.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
            ) {
                // Tombol cepat screenshot + pengaturan saat tertanam di tab Kasir
                if (embeddedInKasir) {
                    item(key = "embedded_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPickScreenshots,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("makol_embedded_screenshot_button")
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Dari Screenshot", maxLines = 1)
                            }
                            if (canManageFees) {
                                OutlinedButton(
                                    onClick = onOpenFeeSettings,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Outlined.Tune, contentDescription = "Potongan", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Potongan", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Saldo Platform per Platform (Grab & GoFood) — khusus CEO & Owner, TERSEMBUNYI dari Staf
                if (canSeePlatformBalance) {
                    item(key = "platform_balances") {
                        MakolPlatformBalancesCard(
                            balances = platformBalances,
                            dailyReport = dailyReport,
                            onCairkan = onOpenPindahDana,
                            onSesuaikan = onOpenPenyesuaianSaldo
                        )
                    }
                }

                // Filter Status Antrian
                item(key = "status_filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == null,
                            onClick = { selectedFilter = null },
                            label = { Text("Semua (${orders.size})") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("makol_filter_all")
                        )
                        MakolOrderStatus.entries.forEach { st ->
                            val cnt = counts[st] ?: 0
                            FilterChip(
                                selected = selectedFilter == st,
                                onClick = { selectedFilter = st },
                                label = { Text("${st.label} ($cnt)") },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("makol_filter_${st.value.lowercase()}")
                            )
                        }
                    }
                }

                if (filteredOrders.isEmpty()) {
                    item(key = "empty_state") {
                        ModernEmptyCard(
                            icon = Icons.Outlined.DeliveryDining,
                            title = if (selectedFilter == null) "Belum ada pesanan Makol hari ini"
                            else "Tidak ada pesanan berstatus ${selectedFilter!!.label}",
                            subtitle = "Tekan + Pesanan Makol atau Tambah dari Screenshot. Saldo Platform otomatis terisi saat pesanan ditandai Siap.",
                            accent = ModernAccent.BRAND
                        )
                    }
                } else {
                    items(filteredOrders, key = { it.id.ifBlank { "${it.platform}_${it.createdAtMillis}" } }) { order ->
                        MakolOrderQueueCard(
                            order = order,
                            nowMillis = nowMillis,
                            isSaving = isSaving,
                            onProses = { onMarkStatus(order, MakolOrderStatus.DIPROSES) },
                            onSiap = { onMarkStatus(order, MakolOrderStatus.SIAP) },
                            onSelesai = { onMarkStatus(order, MakolOrderStatus.SELESAI) },
                            onBatal = { onRequestCancel(order) }
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(waveColors.screenBg)
    ) {
        if (embeddedInKasir) {
            listBody()
        } else {
            CollapsingHeaderLayout(
                pinnedContent = {
                    // Baris tipis tetap menempel: menu samping + judul Antrian Makol + aksi utama
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(waveColors.headerTop)
                            .statusBarsPadding()
                            .padding(
                                start = if (onOpenDrawer != null) 4.dp else 14.dp,
                                end = 8.dp,
                                top = if (compact) 2.dp else 4.dp,
                                bottom = if (compact) 2.dp else 4.dp
                            )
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
                                if (onOpenDrawer != null) {
                                    IconButton(
                                        onClick = onOpenDrawer,
                                        modifier = Modifier.testTag("makol_open_drawer_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Menu,
                                            contentDescription = "Buka menu samping",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Antrian Makol",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = if (compact) 16.sp else 17.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = PutihBersih,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onToggleSound,
                                    modifier = Modifier.testTag("makol_toggle_sound_button")
                                ) {
                                    Icon(
                                        imageVector = if (soundEnabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                                        contentDescription = if (soundEnabled) "Matikan bunyi pesanan baru" else "Aktifkan bunyi pesanan baru",
                                        tint = PutihBersih,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onPickScreenshots,
                                    modifier = Modifier.testTag("makol_header_screenshot_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoLibrary,
                                        contentDescription = "Tambah dari Screenshot",
                                        tint = PutihBersih,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                if (canManageFees) {
                                    IconButton(
                                        onClick = onOpenFeeSettings,
                                        modifier = Modifier.testTag("makol_fee_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Tune,
                                            contentDescription = "Atur Potongan Platform",
                                            tint = PutihBersih,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                collapsibleContent = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(headerGradient)
                            .padding(
                                horizontal = 14.dp,
                                vertical = if (compact) 6.dp else 10.dp
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PutihBersih,
                                border = BorderStroke(1.dp, NyanyakPalette.SoftGold.copy(alpha = 0.7f)),
                                modifier = Modifier.size(if (compact) 32.dp else 38.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_warung_logo_nyanyak),
                                    contentDescription = "Logo Warung Nyanyak",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Column {
                                Text(
                                    text = if (branchName.isNotBlank()) branchName else "Antrian Pesanan Online",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = PutihBersih,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${orders.size} pesanan hari ini • ${userRole.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PutihBersih.copy(alpha = 0.88f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                },
                content = listBody
            )
        }

        ExtendedFloatingActionButton(
            onClick = onOpenQuickAdd,
            containerColor = NyanyakPalette.BrickRed,
            contentColor = PutihBersih,
            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
            text = { Text("+ Pesanan Makol", fontWeight = FontWeight.Bold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .heightIn(min = 52.dp)
                .testTag("makol_fab_add")
        )
    }
}

@Composable
private fun MakolPlatformBalancesCard(
    balances: List<MakolPlatformBalanceRow>,
    dailyReport: MakolDailyReportSummary,
    onCairkan: () -> Unit,
    onSesuaikan: () -> Unit
) {
    val palette = LocalWarungColors.current
    val amberAccent = rememberModernAccentColors(ModernAccent.AMBER)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, amberAccent.tintContent.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("makol_platform_balances_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accent = ModernAccent.BRAND,
                        sizeDp = 34
                    )
                    Text(
                        text = "Saldo Platform",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = amberAccent.tintBg
                ) {
                    Text(
                        text = "Hari ini: ${dailyReport.orderCount}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = amberAccent.tintContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                balances.forEach { row ->
                    val key = MakolPlatformKey.fromRaw(row.platform)
                    val brandColor = Color(key.brandColorHex)
                    val softBg = if (palette.isDark) MaterialTheme.colorScheme.surfaceVariant else Color(key.softBgHex)
                    Surface(
                        color = softBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, brandColor.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .width(152.dp)
                            .testTag("makol_balance_chip_${key.shortLabel.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = key.shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = brandColor
                            )
                            Text(
                                text = Formatters.formatRupiah(row.saldo),
                                style = rupiahTextStyle(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                                color = if (row.saldo < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = "Masuk ${Formatters.formatRupiah(row.masuk)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (dailyReport.orderCount > 0) {
                Surface(
                    color = palette.goldContainer.copy(alpha = if (palette.isDark) 0.25f else 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Kotor ${Formatters.formatRupiah(dailyReport.grossTotal)}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = "Pot -${Formatters.formatRupiah(dailyReport.feeTotal)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.expenseText
                        )
                        Text(
                            text = "Bersih ${Formatters.formatRupiah(dailyReport.netTotal)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.incomeText
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModernSoftPillButton(
                    label = "Cairkan / Pindah",
                    icon = Icons.Outlined.SwapHoriz,
                    accent = ModernAccent.BLUE,
                    testTag = "makol_cairkan_button",
                    modifier = Modifier.weight(1f),
                    onClick = onCairkan
                )
                ModernSoftPillButton(
                    label = "Cek / Sesuaikan",
                    icon = Icons.Outlined.Tune,
                    accent = ModernAccent.AMBER,
                    testTag = "makol_adjust_balance_button",
                    modifier = Modifier.weight(1f),
                    onClick = onSesuaikan
                )
            }
        }
    }
}

@Composable
private fun MakolOrderQueueCard(
    order: MakolQueueOrder,
    nowMillis: Long,
    isSaving: Boolean,
    onProses: () -> Unit,
    onSiap: () -> Unit,
    onSelesai: () -> Unit,
    onBatal: () -> Unit
) {
    val palette = LocalWarungColors.current
    val platKey = order.platformKey
    val brandColor = Color(platKey.brandColorHex)
    val status = order.statusEnum
    val elapsedMin = MakolCalculations.elapsedMinutes(order.createdAtMillis, nowMillis)
    val showDelayWarning = status.isActiveQueue && elapsedMin >= MakolCalculations.DEFAULT_DELAY_WARNING_MINUTES
    val isUrgentDelay = status.isActiveQueue && elapsedMin >= MakolCalculations.DEFAULT_DELAY_URGENT_MINUTES

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(
            width = if (isUrgentDelay) 1.5.dp else 1.dp,
            color = when {
                isUrgentDelay -> MaterialTheme.colorScheme.error
                status == MakolOrderStatus.SIAP -> Color(0xFF0E8A44).copy(alpha = 0.6f)
                else -> brandColor.copy(alpha = 0.25f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("makol_order_card_${order.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Strip warna platform di kiri
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .heightIn(min = 120.dp)
                    .fillMaxHeight()
                    .background(if (status == MakolOrderStatus.BATAL) MaterialTheme.colorScheme.outline else brandColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header: Badge Platform + Nomor Pesanan + Waktu + Status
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
                            color = brandColor,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = platKey.shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = PutihBersih,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = order.orderNumber.ifBlank { "Tanpa Nomor" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Badge status
                    val (statusBg, statusFg) = when (status) {
                        MakolOrderStatus.BARU -> Color(0xFFFFF0D9) to Color(0xFF9A5600)
                        MakolOrderStatus.DIPROSES -> Color(0xFFE3F2FD) to Color(0xFF0D47A1)
                        MakolOrderStatus.SIAP -> Color(0xFFE6F7ED) to Color(0xFF0E6F39)
                        MakolOrderStatus.SELESAI -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        MakolOrderStatus.BATAL -> palette.expenseContainer to palette.expenseText
                    }
                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = status.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Jam masuk & penanda waktu tunggu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = if (isUrgentDelay) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Masuk ${Formatters.formatTimeDotFromMillis(order.createdAtMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (status.isActiveQueue) {
                        val timerColor = when {
                            isUrgentDelay -> MaterialTheme.colorScheme.error
                            showDelayWarning -> Color(0xFFD98A1F)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            color = timerColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (elapsedMin <= 0L) "Baru saja" else "$elapsedMin mnt",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = timerColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (order.needsReview) {
                        Surface(
                            color = Color(0xFFFFF4E0),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = Color(0xFFD98A1F),
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Cek OCR",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF7A4B00)
                                )
                            }
                        }
                    }
                }

                // Nominal Bersih Besar + Rincian Kotor & Potongan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bersih",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = Formatters.formatRupiah(order.netAmount),
                            style = rupiahTextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold),
                            color = if (status == MakolOrderStatus.BATAL) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                palette.incomeText
                            },
                            modifier = Modifier.testTag("makol_order_net_${order.id}")
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Kotor ${Formatters.formatRupiah(order.grossAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Pot -${Formatters.formatRupiah(order.platformFee)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.expenseText
                        )
                    }
                }

                if (order.effectiveItemsSummary.isNotBlank()) {
                    Text(
                        text = order.effectiveItemsSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (order.hasRecordedTransaction && status != MakolOrderStatus.BATAL) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF0E8A44),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Tercatat otomatis di Saldo Platform (${order.platform})",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF0E8A44)
                        )
                    }
                }

                if (status == MakolOrderStatus.BATAL) {
                    Text(
                        text = "Alasan: ${order.cancelReason.ifBlank { "-" }}" +
                            if (order.hasRecordedTransaction) " • Saldo dibalik otomatis" else "",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.expenseText
                    )
                }

                // Tombol Status Besar (>= 48dp touch target)
                if (status != MakolOrderStatus.BATAL && status != MakolOrderStatus.SELESAI) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (status) {
                            MakolOrderStatus.BARU -> {
                                OutlinedButton(
                                    enabled = !isSaving,
                                    onClick = onProses,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("makol_btn_proses_${order.id}")
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Proses", maxLines = 1)
                                }
                                Button(
                                    enabled = !isSaving,
                                    onClick = onSiap,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF0E8A44),
                                        contentColor = PutihBersih
                                    ),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .heightIn(min = 48.dp)
                                        .testTag("makol_btn_siap_${order.id}")
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Siap", fontWeight = FontWeight.Bold)
                                }
                            }
                            MakolOrderStatus.DIPROSES -> {
                                Button(
                                    enabled = !isSaving,
                                    onClick = onSiap,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF0E8A44),
                                        contentColor = PutihBersih
                                    ),
                                    modifier = Modifier
                                        .weight(1.6f)
                                        .heightIn(min = 48.dp)
                                        .testTag("makol_btn_siap_${order.id}")
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Siap (Catat Saldo)", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            MakolOrderStatus.SIAP -> {
                                Button(
                                    enabled = !isSaving,
                                    onClick = onSelesai,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .heightIn(min = 48.dp)
                                        .testTag("makol_btn_selesai_${order.id}")
                                ) {
                                    Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Selesai", fontWeight = FontWeight.Bold)
                                }
                            }
                            else -> Unit
                        }

                        OutlinedButton(
                            enabled = !isSaving,
                            onClick = onBatal,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.expenseText.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.expenseText),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("makol_btn_batal_${order.id}")
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Batal", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Batal", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

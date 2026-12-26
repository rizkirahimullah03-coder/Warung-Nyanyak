package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SoupKitchen
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TableRestaurant
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CashierPanelCalculations
import com.example.model.DailySummaryRecord
import com.example.model.MenuItem
import com.example.model.MenuPerformanceItem
import com.example.model.MenuStockStatus
import com.example.model.SalesOrder
import com.example.model.SalesSummaryPeriod
import com.example.model.SalesSummaryPoint
import com.example.model.SalesSummaryStats
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.components.MASKED_RUPIAH
import com.example.ui.components.readableContentColor
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters
import com.example.viewmodel.DashboardSummary
import kotlinx.coroutines.delay

@Composable
fun ModernDasborScreen(
    userRole: UserRole,
    isStaffModeActive: Boolean,
    userDisplayName: String,
    userPhotoUrl: String,
    branchLabel: String,
    summary: DashboardSummary,
    todayDailySummary: DailySummaryRecord?,
    todayDateKey: String,
    allTransactions: List<WarungTransaction>,
    salesOrders: List<SalesOrder>,
    menus: List<MenuItem>,
    cartItemCount: Int,
    balancesVisible: Boolean,
    unreadNotificationCount: Int,
    showDrawerButton: Boolean,
    showOpenCartSheetButton: Boolean,
    onToggleBalances: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenKasir: () -> Unit,
    onOpenLaporan: () -> Unit,
    onOpenKelolaMenu: () -> Unit,
    onOpenTransaksi: () -> Unit,
    onOpenCartSheet: () -> Unit,
    onAddMenuToCart: (MenuItem) -> Unit,
    onOpenReceipt: (SalesOrder) -> Unit,
    onAddPemasukan: () -> Unit,
    onAddPengeluaran: () -> Unit,
    onOpenDapur: () -> Unit,
    onOpenMeja: () -> Unit,
    onOpenTerjadwal: () -> Unit,
    onOpenUangLaci: () -> Unit,
    uangLaciBalance: Long,
    salesTargetSlot: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val effectiveRole = if (isStaffModeActive) UserRole.STAF else userRole
    val isExecutiveView = effectiveRole == UserRole.CEO || effectiveRole == UserRole.OWNER
    var selectedPeriod by remember { mutableStateOf(SalesSummaryPeriod.HARIAN) }
    var searchQuery by remember { mutableStateOf("") }

    val availableMenuCount = remember(menus) {
        menus.count { CashierPanelCalculations.resolveStockStatus(it) != MenuStockStatus.HABIS }
    }

    val salesStats = remember(
        isExecutiveView,
        selectedPeriod,
        todayDateKey,
        todayDailySummary,
        allTransactions,
        salesOrders
    ) {
        if (!isExecutiveView) null
        else CashierPanelCalculations.computeSalesSummary(
            period = selectedPeriod,
            todayKey = todayDateKey,
            dailySummary = todayDailySummary,
            transactions = allTransactions,
            salesOrders = salesOrders
        )
    }

    val topMenus = remember(isExecutiveView, menus, salesOrders, todayDateKey) {
        if (!isExecutiveView) emptyList()
        else CashierPanelCalculations.computeMenuPerformance(
            menus = menus,
            salesOrders = salesOrders,
            dateKeyPrefix = todayDateKey,
            limit = 3
        )
    }

    val staffStockMenus = remember(isExecutiveView, menus) {
        if (isExecutiveView) emptyList()
        else menus.sortedWith(
            compareBy<MenuItem> {
                when (CashierPanelCalculations.resolveStockStatus(it)) {
                    MenuStockStatus.HABIS -> 0
                    MenuStockStatus.MENIPIS -> 1
                    MenuStockStatus.TERSEDIA -> 2
                }
            }.thenBy { it.name.lowercase() }
        ).take(8)
    }

    val normalizedQuery = searchQuery.trim().lowercase()
    val matchedMenus = remember(normalizedQuery, menus) {
        if (normalizedQuery.isBlank()) emptyList()
        else menus.filter {
            it.name.lowercase().contains(normalizedQuery) ||
                it.category.lowercase().contains(normalizedQuery)
        }.take(5)
    }
    val matchedOrders = remember(normalizedQuery, salesOrders) {
        if (normalizedQuery.isBlank()) emptyList()
        else salesOrders.filter {
            it.receiptNumber.lowercase().contains(normalizedQuery) ||
                it.queueNumber.lowercase().contains(normalizedQuery)
        }.take(4)
    }

    val rolePillText = when (effectiveRole) {
        UserRole.CEO -> "CEO"
        UserRole.OWNER -> "Owner"
        UserRole.STAF -> "Staf"
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("modern_dasbor_screen")
    ) {
        val isCompact = maxWidth < 600.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isCompact) Modifier.statusBarsPadding() else Modifier),
            contentPadding = PaddingValues(
                start = if (isCompact) 14.dp else 18.dp,
                end = if (isCompact) 14.dp else 18.dp,
                top = if (isCompact) 12.dp else 14.dp,
                bottom = if (isCompact) 96.dp else 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: Title + role pill + search + profile chip
            item(key = "top_header") {
                ModernDasborHeader(
                    rolePillText = rolePillText,
                    userDisplayName = userDisplayName,
                    userPhotoUrl = userPhotoUrl,
                    branchLabel = branchLabel,
                    searchQuery = searchQuery,
                    isCompact = isCompact,
                    balancesVisible = balancesVisible,
                    showBell = isExecutiveView,
                    unreadNotificationCount = unreadNotificationCount,
                    showDrawerButton = showDrawerButton,
                    onSearchChange = { searchQuery = it },
                    onToggleBalances = onToggleBalances,
                    onOpenDrawer = onOpenDrawer,
                    onOpenNotifications = onOpenNotifications,
                    onOpenProfile = onOpenProfile
                )
            }

            // Inline search results when typing
            if (normalizedQuery.isNotBlank()) {
                item(key = "search_results") {
                    DashboardSearchResultsCard(
                        query = searchQuery,
                        matchedMenus = matchedMenus,
                        matchedOrders = matchedOrders,
                        balancesVisible = balancesVisible,
                        onAddMenu = { menu ->
                            onAddMenuToCart(menu)
                            searchQuery = ""
                        },
                        onOpenOrder = { order ->
                            onOpenReceipt(order)
                            searchQuery = ""
                        },
                        onClear = { searchQuery = "" }
                    )
                }
            }

            // Medium screen button to open Panel Kasir sheet
            if (showOpenCartSheetButton) {
                item(key = "open_cart_sheet_bar") {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onOpenCartSheet)
                            .testTag("dasbor_lihat_pesanan_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ShoppingBag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (cartItemCount > 0) "Lihat Pesanan ($cartItemCount item)" else "Lihat Panel Kasir",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "Buka panel kasir",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            if (!isExecutiveView) {
                // STAF VIEW: strictly ONLY Buka Kasir Cepat, Saldo Hari Ini, and menu stock status list (NO sales rankings / omzet / Ringkasan Penjualan)
                item(key = "staf_quick_kasir") {
                    QuickKasirCreamCard(
                        availableMenuCount = availableMenuCount,
                        onClick = onOpenKasir
                    )
                }
                item(key = "staf_saldo_hari_ini") {
                    StaffTodayBalanceCard(
                        saldoHariIni = summary.wallets.total,
                        uangLaciBalance = uangLaciBalance,
                        balancesVisible = balancesVisible,
                        onToggleBalances = onToggleBalances
                    )
                }
                item(key = "staf_quick_ops") {
                    DashboardQuickShortcutsRow(
                        isExecutive = false,
                        onAddPemasukan = onAddPemasukan,
                        onAddPengeluaran = onAddPengeluaran,
                        onOpenDapur = onOpenDapur,
                        onOpenMeja = onOpenMeja,
                        onOpenTerjadwal = onOpenTerjadwal,
                        onOpenUangLaci = onOpenUangLaci,
                        onOpenTransaksi = onOpenTransaksi
                    )
                }
                item(key = "staf_menu_stock_list") {
                    StaffMenuStockStatusCard(
                        menus = staffStockMenus,
                        onOpenKasir = onOpenKasir
                    )
                }
            } else if (isCompact) {
                // COMPACT PHONE (< 600dp): Vertical order: Omzet Hari Ini -> Buka Kasir Cepat -> Ringkasan Penjualan -> Performa Menu
                item(key = "compact_omzet") {
                    TodayOmzetGradientCard(
                        todayOmzet = summary.pemasukanHariIni,
                        txCount = summary.transaksiHariIniCount,
                        balancesVisible = balancesVisible,
                        onClick = onOpenLaporan
                    )
                }
                item(key = "compact_quick_kasir") {
                    QuickKasirCreamCard(
                        availableMenuCount = availableMenuCount,
                        onClick = onOpenKasir
                    )
                }
                if (salesStats != null) {
                    item(key = "compact_sales_summary") {
                        SalesSummaryGradientCard(
                            stats = salesStats,
                            selectedPeriod = selectedPeriod,
                            balancesVisible = balancesVisible,
                            onSelectPeriod = { selectedPeriod = it }
                        )
                    }
                }
                item(key = "compact_menu_perf") {
                    MenuPerformanceCard(
                        items = topMenus,
                        onKelolaMenu = onOpenKelolaMenu,
                        onSelectMenu = onAddMenuToCart
                    )
                }
                if (salesTargetSlot != null) {
                    item(key = "compact_sales_target") {
                        salesTargetSlot()
                    }
                }
                item(key = "compact_shortcuts") {
                    DashboardQuickShortcutsRow(
                        isExecutive = true,
                        onAddPemasukan = onAddPemasukan,
                        onAddPengeluaran = onAddPengeluaran,
                        onOpenDapur = onOpenDapur,
                        onOpenMeja = onOpenMeja,
                        onOpenTerjadwal = onOpenTerjadwal,
                        onOpenUangLaci = onOpenUangLaci,
                        onOpenTransaksi = onOpenTransaksi
                    )
                }
            } else {
                // WIDE / MEDIUM (>= 600dp): Ringkasan Penjualan -> Row(Buka Kasir Cepat, Omzet Hari Ini) -> Performa Menu
                if (salesStats != null) {
                    item(key = "wide_sales_summary") {
                        SalesSummaryGradientCard(
                            stats = salesStats,
                            selectedPeriod = selectedPeriod,
                            balancesVisible = balancesVisible,
                            onSelectPeriod = { selectedPeriod = it }
                        )
                    }
                }
                item(key = "wide_action_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        QuickKasirCreamCard(
                            availableMenuCount = availableMenuCount,
                            onClick = onOpenKasir,
                            modifier = Modifier.weight(1f)
                        )
                        TodayOmzetGradientCard(
                            todayOmzet = summary.pemasukanHariIni,
                            txCount = summary.transaksiHariIniCount,
                            balancesVisible = balancesVisible,
                            onClick = onOpenLaporan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item(key = "wide_menu_perf") {
                    MenuPerformanceCard(
                        items = topMenus,
                        onKelolaMenu = onOpenKelolaMenu,
                        onSelectMenu = onAddMenuToCart
                    )
                }
                if (salesTargetSlot != null) {
                    item(key = "wide_sales_target") {
                        salesTargetSlot()
                    }
                }
                item(key = "wide_shortcuts") {
                    DashboardQuickShortcutsRow(
                        isExecutive = true,
                        onAddPemasukan = onAddPemasukan,
                        onAddPengeluaran = onAddPengeluaran,
                        onOpenDapur = onOpenDapur,
                        onOpenMeja = onOpenMeja,
                        onOpenTerjadwal = onOpenTerjadwal,
                        onOpenUangLaci = onOpenUangLaci,
                        onOpenTransaksi = onOpenTransaksi
                    )
                }
            }
        }
    }
}

@Composable
private fun ModernDasborHeader(
    rolePillText: String,
    userDisplayName: String,
    userPhotoUrl: String,
    branchLabel: String,
    searchQuery: String,
    isCompact: Boolean,
    balancesVisible: Boolean,
    showBell: Boolean,
    unreadNotificationCount: Int,
    showDrawerButton: Boolean,
    onSearchChange: (String) -> Unit,
    onToggleBalances: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val palette = LocalWarungColors.current
    val initials = remember(userDisplayName) {
        userDisplayName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.take(1).uppercase() }
            .ifBlank { "WN" }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showDrawerButton) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("dasbor_open_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "Buka menu samping",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Column(modifier = if (isCompact) Modifier.weight(1f) else Modifier) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Dasbor",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        color = palette.goldContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = rolePillText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = readableContentColor(palette.goldContainer),
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                                .testTag("dasbor_role_badge")
                        )
                    }
                }
                Text(
                    text = branchLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isCompact) {
                DashboardSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchChange,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
            }

            // Eye toggle for privacy masking
            IconButton(
                onClick = onToggleBalances,
                modifier = Modifier.testTag("dasbor_toggle_balance_eye")
            ) {
                Icon(
                    imageVector = if (balancesVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = if (balancesVisible) "Sembunyikan nominal" else "Tampilkan nominal",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (showBell) {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("dasbor_notifications_button")
                ) {
                    if (unreadNotificationCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ) {
                                    Text(if (unreadNotificationCount > 99) "99+" else unreadNotificationCount.toString())
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifikasi",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Notifikasi",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }

            // Profile chip
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenProfile)
                    .testTag("dasbor_profile_chip")
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = if (isCompact) 8.dp else 12.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        if (userPhotoUrl.isNotBlank()) {
                            AsyncImage(
                                model = userPhotoUrl,
                                contentDescription = "Foto profil $userDisplayName",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    if (!isCompact) {
                        Column {
                            Text(
                                text = userDisplayName.ifBlank { "Warung Nyanyak" },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = rolePillText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        if (isCompact) {
            DashboardSearchField(
                query = searchQuery,
                onQueryChange = onSearchChange,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DashboardSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = "Cari menu atau nomor struk",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotBlank()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Hapus pencarian"
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(999.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("dasbor_search_input")
    )
}

@Composable
private fun DashboardSearchResultsCard(
    query: String,
    matchedMenus: List<MenuItem>,
    matchedOrders: List<SalesOrder>,
    balancesVisible: Boolean,
    onAddMenu: (MenuItem) -> Unit,
    onOpenOrder: (SalesOrder) -> Unit,
    onClear: () -> Unit
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dasbor_search_results")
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
                Text(
                    text = "Hasil pencarian \"$query\"",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onClear) {
                    Text("Tutup")
                }
            }

            if (matchedMenus.isEmpty() && matchedOrders.isEmpty()) {
                Text(
                    text = "Tidak ada menu atau nomor struk yang cocok.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                matchedMenus.forEach { menu ->
                    val status = CashierPanelCalculations.resolveStockStatus(menu)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = status != MenuStockStatus.HABIS) { onAddMenu(menu) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = menu.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${menu.category} • ${if (balancesVisible) Formatters.formatRupiah(menu.sellPrice) else MASKED_RUPIAH}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StockStatusBadge(status = status)
                    }
                }
                if (matchedOrders.isNotEmpty() && matchedMenus.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
                matchedOrders.forEach { order ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenOrder(order) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = palette.gold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = order.receiptNumber,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (balancesVisible) Formatters.formatRupiah(order.finalTotal) else MASKED_RUPIAH,
                            style = rupiahTextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SalesSummaryGradientCard(
    stats: SalesSummaryStats,
    selectedPeriod: SalesSummaryPeriod,
    balancesVisible: Boolean,
    onSelectPeriod: (SalesSummaryPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryDark = palette.primaryDark
    val goldAccent = palette.goldAccent
    val fg = readableContentColor(primaryDark)

    // Defer chart draw slightly for lighter initial frame
    var chartReady by remember { mutableStateOf(lowPower) }
    LaunchedEffect(lowPower) {
        if (!chartReady) {
            delay(40L)
            chartReady = true
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = if (lowPower) 0.dp else 6.dp,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("dasbor_sales_summary_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(primaryDark, primary)
                    )
                )
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Ringkasan Penjualan",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        ),
                        color = fg
                    )
                    Icon(
                        imageVector = Icons.Outlined.TrendingUp,
                        contentDescription = null,
                        tint = goldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Period selector chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SalesSummaryPeriod.entries.forEach { period ->
                        val selected = period == selectedPeriod
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectPeriod(period) },
                            label = {
                                Text(
                                    text = period.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = fg.copy(alpha = 0.14f),
                                labelColor = fg,
                                selectedContainerColor = goldAccent,
                                selectedLabelColor = readableContentColor(goldAccent)
                            ),
                            border = null,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sales_period_chip_${period.name.lowercase()}")
                        )
                    }
                }

                // Lightweight deferred bar + line chart
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(fg.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    if (chartReady) {
                        SalesTrendCanvas(
                            points = stats.points,
                            barColor = fg.copy(alpha = 0.28f),
                            lineColor = goldAccent,
                            labelColor = fg.copy(alpha = 0.85f),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // 3 KPI numbers below chart
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMiniKpi(
                        label = "Total Transaksi",
                        value = stats.totalTransactions.toString(),
                        fg = fg,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMiniKpi(
                        label = "Total Omzet",
                        value = if (balancesVisible) Formatters.formatCompactRupiah(stats.totalOmzet) else "•••••",
                        fg = fg,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMiniKpi(
                        label = "Item Terjual",
                        value = stats.totalItemsSold.toString(),
                        fg = fg,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniKpi(
    label: String,
    value: String,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = fg.copy(alpha = 0.12f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = fg.copy(alpha = 0.84f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = rupiahTextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Start
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SalesTrendCanvas(
    points: List<SalesSummaryPoint>,
    barColor: Color,
    lineColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (points.isEmpty()) return@Canvas
            val maxVal = points.maxOf { it.amount }.coerceAtLeast(1L).toFloat()
            val slotW = size.width / points.size.toFloat()
            val barW = (slotW * 0.44f).coerceIn(8f, 36f)
            val usableH = size.height - 14f

            val linePath = Path()
            points.forEachIndexed { idx, p ->
                val cx = slotW * idx + slotW / 2f
                val ratio = (p.amount.toFloat() / maxVal).coerceIn(0f, 1f)
                val barH = (usableH * ratio).coerceAtLeast(if (p.amount > 0L) 6f else 3f)
                val topY = usableH - barH + 6f

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(cx - barW / 2f, topY),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                if (idx == 0) {
                    linePath.moveTo(cx, topY)
                } else {
                    linePath.lineTo(cx, topY)
                }
            }
            if (points.size >= 2) {
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
            }
            points.forEachIndexed { idx, p ->
                val cx = slotW * idx + slotW / 2f
                val ratio = (p.amount.toFloat() / maxVal).coerceIn(0f, 1f)
                val barH = (usableH * ratio).coerceAtLeast(if (p.amount > 0L) 6f else 3f)
                val topY = usableH - barH + 6f
                drawCircle(
                    color = lineColor,
                    radius = if (p.amount > 0L) 5.5f else 3f,
                    center = Offset(cx, topY)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { p ->
                Text(
                    text = p.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = labelColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun QuickKasirCreamCard(
    availableMenuCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    val container = palette.goldContainer
    val ink = readableContentColor(container)

    Surface(
        color = container,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 124.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("dasbor_buka_kasir_cepat_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.PointOfSale,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = "Buka Kasir",
                    tint = ink
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Buka Kasir Cepat",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                ),
                color = ink
            )
            Text(
                text = "$availableMenuCount menu siap dijual",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = ink.copy(alpha = 0.80f)
            )
        }
    }
}

@Composable
fun TodayOmzetGradientCard(
    todayOmzet: Long,
    txCount: Int,
    balancesVisible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    val startColor = palette.goldAccent
    val endColor = palette.expense
    val fg = readableContentColor(endColor)

    Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 124.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("dasbor_omzet_hari_ini_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = listOf(startColor, endColor)))
                .padding(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Omzet Hari Ini",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = fg
                    )
                    Surface(
                        shape = CircleShape,
                        color = fg.copy(alpha = 0.22f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "Lihat Laporan",
                                tint = fg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (balancesVisible) Formatters.formatRupiah(todayOmzet) else MASKED_RUPIAH,
                    style = rupiahTextStyle(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Start
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$txCount transaksi hari ini",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = fg.copy(alpha = 0.88f)
                )
            }
        }
    }
}

@Composable
private fun StaffTodayBalanceCard(
    saldoHariIni: Long,
    uangLaciBalance: Long,
    balancesVisible: Boolean,
    onToggleBalances: () -> Unit
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    val fg = readableContentColor(palette.primaryDark)
    Surface(
        shape = RoundedCornerShape(24.dp),
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dasbor_staf_saldo_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(palette.primaryDark, MaterialTheme.colorScheme.primary)))
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saldo Hari Ini",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = fg
                    )
                    IconButton(onClick = onToggleBalances) {
                        Icon(
                            imageVector = if (balancesVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                            contentDescription = "Tampilkan atau sembunyikan saldo",
                            tint = fg
                        )
                    }
                }
                Text(
                    text = if (balancesVisible) Formatters.formatRupiah(saldoHariIni) else MASKED_RUPIAH,
                    style = rupiahTextStyle(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Start
                    ),
                    color = fg
                )
                Text(
                    text = "Uang Laci: ${if (balancesVisible) Formatters.formatRupiah(uangLaciBalance) else MASKED_RUPIAH}",
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
fun MenuPerformanceCard(
    items: List<MenuPerformanceItem>,
    onKelolaMenu: () -> Unit,
    onSelectMenu: (MenuItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dasbor_performa_menu_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Performa Menu dan Ketersediaan Stok",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onKelolaMenu,
                    modifier = Modifier.testTag("dasbor_kelola_menu_link")
                ) {
                    Text(
                        text = "Kelola Menu",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            if (items.isEmpty()) {
                Text(
                    text = "Belum ada data penjualan menu hari ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEachIndexed { idx, perf ->
                    val rankBg = when (perf.rank) {
                        1 -> palette.goldAccent
                        2 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    }
                    val rankFg = readableContentColor(rankBg)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                            .clickable(enabled = perf.status != MenuStockStatus.HABIS) {
                                onSelectMenu(perf.menu)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(rankBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "#${perf.rank}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = rankFg
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = perf.menu.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${perf.soldQty} terjual",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StockStatusBadge(status = perf.status)
                    }
                    if (idx < items.lastIndex) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffMenuStockStatusCard(
    menus: List<MenuItem>,
    onOpenKasir: () -> Unit
) {
    val lowPower = LocalLowPowerMode.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dasbor_staf_stock_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ketersediaan Stok Menu",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(onClick = onOpenKasir) {
                    Text("Buka Kasir")
                }
            }
            if (menus.isEmpty()) {
                Text(
                    text = "Belum ada menu terdaftar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                menus.forEach { menu ->
                    val status = CashierPanelCalculations.resolveStockStatus(menu)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = menu.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = menu.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StockStatusBadge(status = status)
                    }
                }
            }
        }
    }
}

@Composable
fun StockStatusBadge(
    status: MenuStockStatus,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val (bg, fg) = when (status) {
        MenuStockStatus.TERSEDIA -> palette.incomeContainer to palette.incomeText
        MenuStockStatus.MENIPIS -> palette.warningContainer to palette.warningText
        MenuStockStatus.HABIS -> palette.expenseContainer to palette.expenseText
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            ),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun DashboardQuickShortcutsRow(
    isExecutive: Boolean,
    onAddPemasukan: () -> Unit,
    onAddPengeluaran: () -> Unit,
    onOpenDapur: () -> Unit,
    onOpenMeja: () -> Unit,
    onOpenTerjadwal: () -> Unit,
    onOpenUangLaci: () -> Unit,
    onOpenTransaksi: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ShortcutChipButton(Icons.Outlined.Add, "Pemasukan", "shortcut_pemasukan", onAddPemasukan)
        ShortcutChipButton(Icons.Outlined.Remove, "Pengeluaran", "shortcut_pengeluaran", onAddPengeluaran)
        ShortcutChipButton(Icons.Outlined.SoupKitchen, "Dapur", "shortcut_dapur", onOpenDapur)
        ShortcutChipButton(Icons.Outlined.TableRestaurant, "Meja", "shortcut_meja", onOpenMeja)
        ShortcutChipButton(Icons.Outlined.EventNote, "Terjadwal", "shortcut_terjadwal", onOpenTerjadwal)
        ShortcutChipButton(Icons.Outlined.Storefront, "Uang Laci", "shortcut_uang_laci", onOpenUangLaci)
        if (isExecutive) {
            ShortcutChipButton(Icons.Outlined.ReceiptLong, "Riwayat", "shortcut_riwayat", onOpenTransaksi)
        }
    }
}

@Composable
private fun ShortcutChipButton(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = secondaryOutlinedColors(),
        border = secondaryOutlinedBorder(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), maxLines = 1)
    }
}

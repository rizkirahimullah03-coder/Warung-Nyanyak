package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TableRestaurant
import androidx.compose.material.icons.outlined.TakeoutDining
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.MenuCabangOverride
import com.example.model.MenuItem
import com.example.model.MenuOptionChoice
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.ui.components.CollapsingHeaderLayout
import com.example.ui.components.EditableQtyField
import com.example.ui.components.KasirOrderPanel
import com.example.ui.components.LocalCompactLandscape
import com.example.ui.components.MenuQuickEditDialog
import com.example.ui.components.NyanyakPalette
import com.example.ui.components.QuickAddQuantityDialog
import com.example.ui.components.WaveCardColors
import com.example.ui.components.rememberWaveCardColors
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import com.example.util.ReceiptImageHelper

private val GrayscaleColorFilter: ColorFilter =
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
fun KasirScreen(
    userRole: UserRole,
    menus: List<MenuItem>,
    visibleMenuCategories: List<String>,
    cartItems: List<OrderItemLine>,
    editingDraftOrder: SalesOrder?,
    salesOrders: List<SalesOrder>,
    onAddToCart: (
        menu: MenuItem,
        qty: Int,
        variantsExtraPrice: Long,
        variantsLabel: String,
        note: String
    ) -> Unit,
    onClearDraft: () -> Unit,
    onOpenCartSheet: () -> Unit,
    onOpenOrdersSheet: () -> Unit,
    onOpenMenuProduk: () -> Unit,
    selectedOrderType: OrderType = OrderType.MAKAN_DI_TEMPAT,
    onSelectOrderType: (OrderType) -> Unit = {},
    onUpdateCartQty: (cartKey: String, delta: Int) -> Unit = { _, _ -> },
    onSetCartItemQty: (cartKey: String, newQty: Int) -> Unit = { _, _ -> },
    onUpdateCartItemNote: (cartKey: String, note: String) -> Unit = { _, _ -> },
    onDecrementMenuFromCart: (menuId: String) -> Unit = {},
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    branchName: String = "",
    makolActiveQueueCount: Int = 0,
    makolTabContent: (@Composable () -> Unit)? = null,
    onOpenScheduledOrders: (() -> Unit)? = null,
    onOpenDapur: (() -> Unit)? = null,
    dapurActiveCount: Int = 0,
    onOpenMeja: (() -> Unit)? = null,
    mejaOccupiedCount: Int = 0,
    onOpenDrawer: (() -> Unit)? = null,
    topSellerMenuIds: Set<String> = emptySet(),
    soldQtyByMenuId: Map<String, Int> = emptyMap(),
    menuCosts: Map<String, Long> = emptyMap(),
    branchOverrideByMenuId: Map<String, MenuCabangOverride> = emptyMap(),
    isAllCabangSelected: Boolean = false,
    isMenuSaving: Boolean = false,
    onQuickUpdateMenuDetailed: ((MenuItem, String, Long, Long?, Boolean, () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val waveColors = rememberWaveCardColors(palette.isDark)
    val isCompactLandscape = LocalCompactLandscape.current
    val canQuickEditMenu = (userRole == UserRole.CEO || userRole == UserRole.OWNER) &&
        onQuickUpdateMenuDetailed != null
    var searchQuery by remember { mutableStateOf("") }
    var debouncedSearchQuery by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedSearchQuery = ""
        } else {
            kotlinx.coroutines.delay(250L)
            debouncedSearchQuery = searchQuery
        }
    }
    var selectedCategory by remember { mutableStateOf("Semua Kategori") }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var isGridView by rememberSaveable { mutableStateOf(true) }
    var sortByBestSeller by rememberSaveable { mutableStateOf(false) }
    var pickingVariantMenu by remember { mutableStateOf<MenuItem?>(null) }
    var quickAddQtyMenu by remember { mutableStateOf<MenuItem?>(null) }
    var quickEditMenuTarget by remember { mutableStateOf<MenuItem?>(null) }
    var showBarcodeDialog by remember { mutableStateOf(false) }
    val gridState = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState() }
    val menuListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    val quickBestSellers = remember(menus, soldQtyByMenuId) {
        val ranked = menus
            .filter { !it.isOutOfStock && (soldQtyByMenuId[it.id] ?: 0) > 0 }
            .sortedByDescending { soldQtyByMenuId[it.id] ?: 0 }
        when {
            ranked.isNotEmpty() -> ranked.take(8)
            else -> {
                val flagged = menus.filter { it.bestSeller && !it.isOutOfStock }
                if (flagged.isNotEmpty()) flagged.take(8)
                else menus.filter { it.favorite && !it.isOutOfStock }.take(8)
            }
        }
    }

    val onHeaderFg = MaterialTheme.colorScheme.onPrimary

    val draftCount = remember(salesOrders) {
        salesOrders.count { it.orderStatusEnum == OrderStatus.DRAFT }
    }
    val totalCartCount = remember(cartItems) { cartItems.sumOf { it.qty } }
    val cartSubtotal = remember(cartItems) { cartItems.sumOf { it.lineTotal } }
    val qtyByMenuId = remember(cartItems) {
        buildMap<String, Int>(cartItems.size) {
            cartItems.forEach { line ->
                put(line.menuId, (get(line.menuId) ?: 0) + line.qty)
            }
        }
    }

    val filteredMenus = remember(menus, debouncedSearchQuery, selectedCategory, sortByBestSeller, soldQtyByMenuId, topSellerMenuIds) {
        val q = debouncedSearchQuery.trim().lowercase()
        val matched = menus.filter { menu ->
            val matchQ = q.isEmpty() ||
                menu.name.lowercase().contains(q) ||
                menu.category.lowercase().contains(q)
            val matchCat = when (selectedCategory) {
                "Semua Kategori", "Semua" -> true
                "Favorit" -> menu.favorite
                "Terlaris" -> menu.id in topSellerMenuIds || menu.bestSeller
                else -> menu.category.equals(selectedCategory, ignoreCase = true)
            }
            matchQ && matchCat
        }
        if (sortByBestSeller) {
            matched.sortedWith(
                compareByDescending<MenuItem> { soldQtyByMenuId[it.id] ?: 0 }
                    .thenBy { it.name.lowercase() }
            )
        } else {
            matched
        }
    }

    val categoryOptions = remember(visibleMenuCategories) {
        (listOf("Semua Kategori") + visibleMenuCategories + listOf("Favorit", "Terlaris")).distinct()
    }

    val headerGradient = remember(waveColors.headerTop, waveColors.headerMid, waveColors.headerBottom) {
        Brush.verticalGradient(
            colors = listOf(waveColors.headerTop, waveColors.headerMid, waveColors.headerBottom)
        )
    }

    val isMakolQueueMode = selectedOrderType == OrderType.MAKOL && makolTabContent != null

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(waveColors.screenBg)
    ) {
        val isWidePos = maxWidth >= 680.dp
        val totalScreenWidth = maxWidth

        CollapsingHeaderLayout(
            modifier = Modifier.fillMaxSize(),
            resetKey = isMakolQueueMode,
            pinnedContent = {
                // Baris atas tipis selalu menempel: tombol menu + logo + Kasir + aksi cepat
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerGradient)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (!isFullscreen) Modifier.statusBarsPadding() else Modifier)
                            .padding(start = if (onOpenDrawer != null) 4.dp else 12.dp, end = 12.dp)
                            .padding(
                                top = if (isCompactLandscape) 2.dp else 6.dp,
                                bottom = if (isCompactLandscape) 2.dp else 6.dp
                            )
                    ) {
                    // Baris atas: Logo Warung Nyanyak + judul Kasir + badge cabang (kiri), Pesanan + Kelola Menu + Layar Penuh (kanan)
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
                                    modifier = Modifier.testTag("kasir_open_drawer_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Menu,
                                        contentDescription = "Buka menu samping",
                                        tint = onHeaderFg,
                                        modifier = Modifier.size(25.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PutihBersih,
                                shadowElevation = 2.dp,
                                border = BorderStroke(1.dp, palette.goldAccent.copy(alpha = 0.7f)),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_warung_logo_nyanyak),
                                    contentDescription = "Logo Warung Nyanyak",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kasir",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = onHeaderFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (branchName.isNotBlank()) {
                                    Text(
                                        text = branchName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = onHeaderFg.copy(alpha = 0.88f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("kasir_branch_badge")
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = onOpenOrdersSheet,
                                modifier = Modifier.testTag("kasir_orders_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (draftCount > 0) {
                                            Badge(
                                                containerColor = NyanyakPalette.BellDotRed,
                                                contentColor = PutihBersih
                                            ) {
                                                Text(draftCount.toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.ReceiptLong,
                                        contentDescription = "Pesanan & Draft",
                                        tint = PutihBersih,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }

                            if (onOpenScheduledOrders != null) {
                                IconButton(
                                    onClick = onOpenScheduledOrders,
                                    modifier = Modifier.testTag("kasir_scheduled_orders_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.EventNote,
                                        contentDescription = "Pesanan Terjadwal",
                                        tint = PutihBersih,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            if (onOpenDapur != null) {
                                IconButton(
                                    onClick = onOpenDapur,
                                    modifier = Modifier.testTag("kasir_dapur_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (dapurActiveCount > 0) {
                                                Badge(
                                                    containerColor = NyanyakPalette.BellDotRed,
                                                    contentColor = PutihBersih
                                                ) { Text(dapurActiveCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Restaurant,
                                            contentDescription = "Layar Dapur",
                                            tint = PutihBersih,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            if (onOpenMeja != null) {
                                IconButton(
                                    onClick = onOpenMeja,
                                    modifier = Modifier.testTag("kasir_meja_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (mejaOccupiedCount > 0) {
                                                Badge(
                                                    containerColor = palette.gold,
                                                    contentColor = PutihBersih
                                                ) { Text(mejaOccupiedCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.TableRestaurant,
                                            contentDescription = "Meja & Bill Terbuka",
                                            tint = PutihBersih,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            if (userRole.canManageCategoriesAndPlatforms) {
                                IconButton(
                                    onClick = onOpenMenuProduk,
                                    modifier = Modifier.testTag("kasir_manage_menu_button")
                                ) {
                                    Icon(
                                        Icons.Outlined.RestaurantMenu,
                                        contentDescription = "Kelola Menu Produk",
                                        tint = PutihBersih,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onToggleFullscreen,
                                modifier = Modifier.testTag("kasir_fullscreen_button")
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                    contentDescription = if (isFullscreen) "Keluar Layar Penuh" else "Layar Penuh",
                                    tint = PutihBersih,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        }
                    }

                    }
                }
            },
            collapsibleContent = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(waveColors.screenBg),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) 4.dp else 6.dp)
                ) {
                    // Kolom pencarian putih bersih menimpa tepi bawah gradasi emas
                    if (!isMakolQueueMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(waveColors.screenBg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .padding(bottom = 22.dp)
                                    .background(headerGradient)
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = waveColors.cardBg,
                                border = BorderStroke(1.dp, waveColors.border),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = if (isCompactLandscape) 4.dp else 6.dp)
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = {
                                        Text(
                                            text = "Cari menu...",
                                            color = waveColors.muted
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.Search,
                                            contentDescription = null,
                                            tint = waveColors.accentBrick
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = { showBarcodeDialog = true },
                                            modifier = Modifier.testTag("kasir_scan_barcode_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.QrCodeScanner,
                                                contentDescription = "Scan barcode / cari kode SKU",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedBorderColor = Color.Transparent,
                                        unfocusedBorderColor = Color.Transparent,
                                        focusedTextColor = waveColors.ink,
                                        unfocusedTextColor = waveColors.ink,
                                        cursorColor = waveColors.accentBrick
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("kasir_search_input")
                                )
                            }
                        }
                    }

                    // 1. Pill Jenis Pesanan
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OrderType.entries.forEach { type ->
                            val selected = selectedOrderType == type
                            Surface(
                                onClick = { onSelectOrderType(type) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else waveColors.cardBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else waveColors.border
                                ),
                                shadowElevation = if (selected) 1.dp else 0.dp,
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("kasir_order_type_${type.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = orderTypeIcon(type),
                                        contentDescription = null,
                                        tint = if (selected) onHeaderFg else waveColors.muted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = type.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) onHeaderFg else waveColors.ink,
                                        maxLines = 1
                                    )
                                    if (type == OrderType.MAKOL && makolActiveQueueCount > 0) {
                                        Surface(
                                            color = if (selected) PutihBersih else NyanyakPalette.BellDotRed,
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = makolActiveQueueCount.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 10.sp
                                                ),
                                                color = if (selected) NyanyakPalette.BrickRed else PutihBersih,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!isMakolQueueMode && quickBestSellers.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp)
                                .testTag("kasir_quick_bestsellers_row"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cepat:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = waveColors.muted,
                                modifier = Modifier.padding(end = 2.dp)
                            )
                            quickBestSellers.forEach { menu ->
                                Surface(
                                    onClick = {
                                        if (menu.parseVariantGroups().isNotEmpty()) {
                                            pickingVariantMenu = menu
                                        } else {
                                            onAddToCart(menu, 1, 0L, "", "")
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("kasir_quick_chip_${menu.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (menu.bestSeller) Icons.Outlined.LocalFireDepartment else Icons.Outlined.Star,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = menu.name,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!isMakolQueueMode && editingDraftOrder != null) {
                        Surface(
                            color = palette.goldContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.goldAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Melanjutkan Draft ${editingDraftOrder.receiptNumber}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.gold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearDraft) {
                                    Text("Batalkan Draft")
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(if (isCompactLandscape) 2.dp else 4.dp))
                }
            }
        ) {

            Row(
                modifier = Modifier.fillMaxSize()
            ) {
                // Panel Kiri (68% di tablet/laptop, penuh di HP)
                Column(
                    modifier = Modifier
                        .weight(if (isWidePos) 0.68f else 1f)
                        .fillMaxHeight()
                        .background(waveColors.screenBg)
                ) {
                    if (!isMakolQueueMode) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 10.dp,
                                    end = 10.dp,
                                    top = if (isCompactLandscape) 2.dp else 4.dp,
                                    bottom = if (isCompactLandscape) 2.dp else 4.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // 3. Baris Dropdown Kategori + Toggle Tampilan List / Grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    onClick = { showCategoryMenu = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = waveColors.cardBg,
                                    border = BorderStroke(1.dp, waveColors.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("kasir_category_dropdown")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                Icons.Outlined.Category,
                                                contentDescription = null,
                                                tint = waveColors.accentBrick,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = selectedCategory,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = waveColors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            Icons.Outlined.KeyboardArrowDown,
                                            contentDescription = "Pilih kategori",
                                            tint = waveColors.muted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showCategoryMenu,
                                    onDismissRequest = { showCategoryMenu = false }
                                ) {
                                    categoryOptions.forEach { cat ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = cat,
                                                    fontWeight = if (selectedCategory == cat) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selectedCategory == cat) {
                                                        waveColors.accentBrick
                                                    } else {
                                                        waveColors.ink
                                                    }
                                                )
                                            },
                                            onClick = {
                                                selectedCategory = cat
                                                showCategoryMenu = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Pilihan urutan "Terlaris"
                            Surface(
                                onClick = { sortByBestSeller = !sortByBestSeller },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sortByBestSeller) MaterialTheme.colorScheme.primary else waveColors.cardBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (sortByBestSeller) MaterialTheme.colorScheme.primary else waveColors.border
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .testTag("kasir_sort_terlaris_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (sortByBestSeller) onHeaderFg else waveColors.accentBrick,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Terlaris",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (sortByBestSeller) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (sortByBestSeller) onHeaderFg else waveColors.ink,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Toggle List / Grid
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = waveColors.cardBg,
                                border = BorderStroke(1.dp, waveColors.border)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .background(
                                                if (!isGridView) waveColors.iconBg else waveColors.cardBg
                                            )
                                            .clickable { isGridView = false }
                                            .testTag("kasir_view_list_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Outlined.FormatListBulleted,
                                            contentDescription = "Tampilan Daftar",
                                            tint = if (!isGridView) waveColors.accentBrick else waveColors.muted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    VerticalDivider(
                                        modifier = Modifier.height(28.dp),
                                        color = waveColors.divider
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .background(
                                                if (isGridView) waveColors.iconBg else waveColors.cardBg
                                            )
                                            .clickable { isGridView = true }
                                            .testTag("kasir_view_grid_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.GridView,
                                            contentDescription = "Tampilan Kotak",
                                            tint = if (isGridView) waveColors.accentBrick else waveColors.muted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isMakolQueueMode) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            makolTabContent?.invoke()
                        }
                    } else {
                    // 4. Area Daftar / Grid Kartu Menu
                    val onMenuTap: (MenuItem) -> Unit = { menu ->
                        if (!menu.isOutOfStock) {
                            val variants = menu.parseVariantGroups()
                            if (variants.isNotEmpty()) {
                                pickingVariantMenu = menu
                            } else {
                                onAddToCart(menu, 1, 0L, "", "")
                            }
                        }
                    }

                    if (isGridView) {
                        val columnCount = when {
                            isWidePos && totalScreenWidth >= 1200.dp -> 6
                            isWidePos && totalScreenWidth >= 1000.dp -> 5
                            isWidePos && totalScreenWidth >= 820.dp -> 4
                            isWidePos -> 3
                            totalScreenWidth >= 560.dp -> 3
                            else -> 2
                        }
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(columnCount),
                            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            if (filteredMenus.isEmpty()) {
                                item(
                                    span = { GridItemSpan(columnCount) },
                                    contentType = "empty_state"
                                ) {
                                    EmptyKasirCard(
                                        waveColors = waveColors,
                                        hasAnyMenu = menus.isNotEmpty(),
                                        canManageMenu = userRole.canManageCategoriesAndPlatforms,
                                        onOpenMenuProduk = onOpenMenuProduk
                                    )
                                }
                            } else {
                                items(
                                    items = filteredMenus,
                                    key = { it.id },
                                    contentType = { "menu_grid_item" }
                                ) { menu ->
                                    KasirGridMenuCard(
                                        menu = menu,
                                        qtyInCart = qtyByMenuId[menu.id] ?: 0,
                                        isTopSeller = menu.id in topSellerMenuIds,
                                        waveColors = waveColors,
                                        allowLongPressWhenOutOfStock = canQuickEditMenu,
                                        onTap = { onMenuTap(menu) },
                                        onLongPress = {
                                            if (canQuickEditMenu) {
                                                quickEditMenuTarget = menu
                                            } else if (!menu.isOutOfStock) {
                                                if (menu.parseVariantGroups().isNotEmpty()) {
                                                    pickingVariantMenu = menu
                                                } else {
                                                    quickAddQtyMenu = menu
                                                }
                                            }
                                        },
                                        onAddClick = { onMenuTap(menu) },
                                        onDecrementClick = { onDecrementMenuFromCart(menu.id) }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = menuListState,
                            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            if (filteredMenus.isEmpty()) {
                                item(contentType = "empty_state") {
                                    EmptyKasirCard(
                                        waveColors = waveColors,
                                        hasAnyMenu = menus.isNotEmpty(),
                                        canManageMenu = userRole.canManageCategoriesAndPlatforms,
                                        onOpenMenuProduk = onOpenMenuProduk
                                    )
                                }
                            } else {
                                items(
                                    items = filteredMenus,
                                    key = { it.id },
                                    contentType = { "menu_list_item" }
                                ) { menu ->
                                    KasirListMenuRow(
                                        menu = menu,
                                        qtyInCart = qtyByMenuId[menu.id] ?: 0,
                                        isTopSeller = menu.id in topSellerMenuIds,
                                        waveColors = waveColors,
                                        allowLongPressWhenOutOfStock = canQuickEditMenu,
                                        onTap = { onMenuTap(menu) },
                                        onLongPress = {
                                            if (canQuickEditMenu) {
                                                quickEditMenuTarget = menu
                                            } else if (!menu.isOutOfStock) {
                                                if (menu.parseVariantGroups().isNotEmpty()) {
                                                    pickingVariantMenu = menu
                                                } else {
                                                    quickAddQtyMenu = menu
                                                }
                                            }
                                        },
                                        onAddClick = { onMenuTap(menu) },
                                        onDecrementClick = { onDecrementMenuFromCart(menu.id) }
                                    )
                                }
                            }
                        }
                    }

                    // Bar Bawah Keranjang Aktif (hanya mode HP / compact)
                    if (!isWidePos) {
                        AnimatedVisibility(
                            visible = cartItems.isNotEmpty(),
                            enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                            exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 2 }
                        ) {
                            Surface(
                                color = waveColors.cardBg,
                                shadowElevation = 4.dp,
                                border = BorderStroke(1.dp, waveColors.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenCartSheet)
                                    .testTag("kasir_cart_bar")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "$totalCartCount item di keranjang",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = waveColors.muted
                                        )
                                        Text(
                                            text = Formatters.formatRupiah(cartSubtotal),
                                            style = rupiahTextStyle(
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                textAlign = TextAlign.Start
                                            ),
                                            color = waveColors.accentBrick
                                        )
                                    }
                                    Button(
                                        onClick = onOpenCartSheet,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NyanyakPalette.BrickRed,
                                            contentColor = PutihBersih
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 50.dp)
                                            .testTag("open_kasir_cart_button")
                                    ) {
                                        Icon(Icons.Outlined.ShoppingCart, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Bayar",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                // Panel Kanan Daftar Pesan (32% di layar lebar / tablet / laptop)
                if (isWidePos && !isMakolQueueMode) {
                    VerticalDivider(color = waveColors.divider)
                    KasirOrderPanel(
                        cartItems = cartItems,
                        totalCartCount = totalCartCount,
                        cartSubtotal = cartSubtotal,
                        onUpdateQty = onUpdateCartQty,
                        onSetQty = onSetCartItemQty,
                        onUpdateItemNote = onUpdateCartItemNote,
                        onClearCart = onClearDraft,
                        onHoldOrDraft = onOpenCartSheet,
                        onCheckout = onOpenCartSheet,
                        modifier = Modifier.weight(0.32f)
                    )
                }
            }
        }
    }
    }

    pickingVariantMenu?.let { menu ->
        MenuVariantPickerDialog(
            menu = menu,
            onDismiss = { pickingVariantMenu = null },
            onConfirm = { qty, extra, label, note ->
                onAddToCart(menu, qty, extra, label, note)
                pickingVariantMenu = null
            }
        )
    }

    quickAddQtyMenu?.let { menu ->
        QuickAddQuantityDialog(
            menu = menu,
            onDismiss = { quickAddQtyMenu = null },
            onConfirm = { qty ->
                onAddToCart(menu, qty, 0L, "", "")
                quickAddQtyMenu = null
            }
        )
    }

    if (showBarcodeDialog) {
        KasirBarcodeLookupDialog(
            menus = menus,
            onAddMenu = { menu ->
                if (menu.parseVariantGroups().isNotEmpty()) {
                    pickingVariantMenu = menu
                } else {
                    onAddToCart(menu, 1, 0L, "", "")
                }
                showBarcodeDialog = false
            },
            onDismiss = { showBarcodeDialog = false }
        )
    }

    val editingTarget = quickEditMenuTarget
    if (canQuickEditMenu && editingTarget != null && onQuickUpdateMenuDetailed != null) {
        val hasBranchPriceOv = !isAllCabangSelected && (branchOverrideByMenuId[editingTarget.id]?.sellPriceOverride ?: 0L) > 0L
        MenuQuickEditDialog(
            menu = editingTarget,
            initialCostPrice = menuCosts[editingTarget.id] ?: 0L,
            allMenus = menus,
            isSaving = isMenuSaving,
            branchLabel = branchName,
            hasBranchPriceOverride = hasBranchPriceOv,
            canSelectBranchScope = !isAllCabangSelected && branchName.isNotBlank(),
            onDismiss = { quickEditMenuTarget = null },
            onSave = { newName, newSellPrice ->
                onQuickUpdateMenuDetailed(editingTarget, newName, newSellPrice, menuCosts[editingTarget.id], false) {
                    quickEditMenuTarget = null
                }
            },
            onSaveDetailed = { newName, newSellPrice, newCostPrice, applyToBranchOnly ->
                onQuickUpdateMenuDetailed(editingTarget, newName, newSellPrice, newCostPrice, applyToBranchOnly) {
                    quickEditMenuTarget = null
                }
            }
        )
    }
}

@Composable
private fun KasirBarcodeLookupDialog(
    menus: List<MenuItem>,
    onAddMenu: (MenuItem) -> Unit,
    onDismiss: () -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    val trimmed = codeInput.trim().lowercase()
    val matches = remember(menus, trimmed) {
        if (trimmed.isEmpty()) menus.filter { !it.isOutOfStock }.take(8)
        else menus.filter {
            !it.isOutOfStock && (
                it.id.lowercase().contains(trimmed) ||
                    it.name.lowercase().contains(trimmed) ||
                    it.category.lowercase().contains(trimmed)
                )
        }.take(10)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Scan Barcode / Cari Kode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Arahkan pemindai barcode USB/Bluetooth ke kolom ini atau ketik kode/nama menu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { raw ->
                        if (raw.contains('\n')) {
                            val clean = raw.replace("\n", "").trim().lowercase()
                            val hit = menus.firstOrNull {
                                !it.isOutOfStock && (
                                    it.id.equals(clean, ignoreCase = true) ||
                                        it.name.equals(clean, ignoreCase = true)
                                    )
                            }
                            if (hit != null) {
                                onAddMenu(hit)
                                return@OutlinedTextField
                            }
                            codeInput = raw.replace("\n", "")
                        } else {
                            codeInput = raw
                        }
                    },
                    label = { Text("Kode SKU / Barcode / Nama Menu") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.QrCodeScanner, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kasir_barcode_input")
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (matches.isEmpty()) {
                        Text(
                            text = "Menu tidak ditemukan untuk \"$codeInput\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        matches.forEach { menu ->
                            Surface(
                                onClick = { onAddMenu(menu) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = menu.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = menu.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatRupiah(menu.sellPrice),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { matches.firstOrNull()?.let(onAddMenu) },
                enabled = matches.isNotEmpty(),
                modifier = Modifier.testTag("kasir_barcode_add_first_button")
            ) {
                Text("Tambah")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun EmptyKasirCard(
    waveColors: WaveCardColors,
    hasAnyMenu: Boolean,
    canManageMenu: Boolean,
    onOpenMenuProduk: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = waveColors.cardBg),
        border = BorderStroke(1.dp, waveColors.border),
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
                Icons.Outlined.Fastfood,
                contentDescription = null,
                tint = waveColors.accentGold,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (!hasAnyMenu) "Belum ada menu" else "Menu tidak cocok",
                style = MaterialTheme.typography.titleMedium,
                color = waveColors.ink
            )
            if (!hasAnyMenu && canManageMenu) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onOpenMenuProduk,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NyanyakPalette.BrickRed,
                        contentColor = PutihBersih
                    )
                ) {
                    Text("Tambah Menu Sekarang")
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KasirGridMenuCard(
    menu: MenuItem,
    qtyInCart: Int,
    isTopSeller: Boolean = false,
    waveColors: WaveCardColors,
    allowLongPressWhenOutOfStock: Boolean = false,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onAddClick: () -> Unit,
    onDecrementClick: () -> Unit
) {
    val palette = LocalWarungColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val thumbSource = menu.listThumbBase64
    val decodedPhoto = remember(menu.id, menu.updatedAtMillis, thumbSource) {
        val cacheKey = "${menu.id}_thumb_${menu.updatedAtMillis}"
        com.example.util.MenuPhotoCache.loadBitmapFromKey(context, cacheKey, thumbSource)
    }
    val initials = remember(menu.name) { computeMenuInitials(menu.name) }
    val stockLabel = remember(menu.available, menu.trackStock, menu.stockQty) {
        when {
            menu.isOutOfStock -> "Habis"
            !menu.trackStock -> "Tanpa Stok"
            else -> "Stok: ${menu.stockQty}"
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (menu.isOutOfStock) palette.disabledCard else waveColors.cardBg
        ),
        border = BorderStroke(
            width = if (qtyInCart > 0 && !menu.isOutOfStock) 1.5.dp else 1.dp,
            color = if (qtyInCart > 0 && !menu.isOutOfStock) {
                NyanyakPalette.BrickRed
            } else {
                waveColors.border
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (menu.isOutOfStock) 0.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(
                enabled = !menu.isOutOfStock || allowLongPressWhenOutOfStock,
                onClick = { if (!menu.isOutOfStock) onTap() },
                onLongClick = onLongPress
            )
            .testTag("kasir_menu_tile_${menu.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Area Foto / Inisial + tombol + / - bulat di kanan bawah
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        if (menu.isOutOfStock) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            waveColors.iconBg
                        }
                    )
            ) {
                if (decodedPhoto != null) {
                    Image(
                        bitmap = decodedPhoto,
                        contentDescription = menu.name,
                        contentScale = ContentScale.Crop,
                        colorFilter = if (menu.isOutOfStock) GrayscaleColorFilter else null,
                        alpha = if (menu.isOutOfStock) 0.5f else 1f,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("kasir_tile_photo_${menu.id}")
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("kasir_tile_fallback_icon_${menu.id}")
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (menu.isOutOfStock) {
                                waveColors.muted.copy(alpha = 0.5f)
                            } else {
                                waveColors.accentBrick.copy(alpha = 0.85f)
                            }
                        )
                    }
                }

                // Lencana Terlaris / Favorit kiri atas
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isTopSeller && !menu.isOutOfStock) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("kasir_badge_terlaris_${menu.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.LocalFireDepartment,
                                    contentDescription = "Terlaris",
                                    tint = PutihBersih,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "Terlaris",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = PutihBersih,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    if (menu.favorite && !menu.isOutOfStock) {
                        Surface(color = palette.goldAccent, shape = RoundedCornerShape(6.dp)) {
                            Icon(
                                Icons.Outlined.Star,
                                contentDescription = "Favorit",
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.padding(4.dp).size(13.dp)
                            )
                        }
                    }
                }

                // Lencana jumlah di keranjang (kanan atas)
                if (qtyInCart > 0 && !menu.isOutOfStock) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "${qtyInCart}x",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PutihBersih,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Tombol - (merah) dan + (hijau) di kanan bawah foto
                if (!menu.isOutOfStock) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy((-6).dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(enabled = qtyInCart > 0, onClick = onDecrementClick)
                                .testTag("kasir_menu_minus_${menu.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (qtyInCart > 0) palette.expense else palette.expense.copy(alpha = 0.55f),
                                border = BorderStroke(1.5.dp, PutihBersih),
                                shadowElevation = if (qtyInCart > 0) 3.dp else 1.dp,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.Remove,
                                        contentDescription = "Kurangi ${menu.name}",
                                        tint = PutihBersih,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onAddClick)
                                .testTag("kasir_menu_options_${menu.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = palette.income,
                                border = BorderStroke(1.5.dp, PutihBersih),
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.Add,
                                        contentDescription = "Tambah ${menu.name}",
                                        tint = PutihBersih,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = "HABIS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PutihBersih,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        )
                    }
                }
            }

            // Detail nama, status stok, dan harga merah bata tebal
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = menu.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (menu.isOutOfStock) waveColors.muted else waveColors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stockLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        menu.isOutOfStock -> waveColors.negativeText
                        menu.isLowStock -> palette.warningText
                        else -> waveColors.muted
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = Formatters.formatRupiah(menu.sellPrice),
                    style = rupiahTextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Start
                    ),
                    color = if (menu.isOutOfStock) waveColors.muted else waveColors.accentBrick
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KasirListMenuRow(
    menu: MenuItem,
    qtyInCart: Int,
    isTopSeller: Boolean = false,
    waveColors: WaveCardColors,
    allowLongPressWhenOutOfStock: Boolean = false,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onAddClick: () -> Unit,
    onDecrementClick: () -> Unit
) {
    val palette = LocalWarungColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val thumbSource = menu.listThumbBase64
    val decodedPhoto = remember(menu.id, menu.updatedAtMillis, thumbSource) {
        val cacheKey = "${menu.id}_thumb_${menu.updatedAtMillis}"
        com.example.util.MenuPhotoCache.loadBitmapFromKey(context, cacheKey, thumbSource)
    }
    val initials = remember(menu.name) { computeMenuInitials(menu.name) }
    val stockLabel = remember(menu.available, menu.trackStock, menu.stockQty) {
        when {
            menu.isOutOfStock -> "Habis"
            !menu.trackStock -> "Tanpa Stok"
            else -> "Stok: ${menu.stockQty}"
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (menu.isOutOfStock) palette.disabledCard else waveColors.cardBg
        ),
        border = BorderStroke(
            width = if (qtyInCart > 0 && !menu.isOutOfStock) 1.5.dp else 1.dp,
            color = if (qtyInCart > 0 && !menu.isOutOfStock) NyanyakPalette.BrickRed else waveColors.border
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (menu.isOutOfStock) 0.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                enabled = !menu.isOutOfStock || allowLongPressWhenOutOfStock,
                onClick = { if (!menu.isOutOfStock) onTap() },
                onLongClick = onLongPress
            )
            .testTag("kasir_menu_tile_${menu.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (menu.isOutOfStock) MaterialTheme.colorScheme.surfaceVariant
                        else waveColors.iconBg
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (decodedPhoto != null) {
                    Image(
                        bitmap = decodedPhoto,
                        contentDescription = menu.name,
                        contentScale = ContentScale.Crop,
                        colorFilter = if (menu.isOutOfStock) GrayscaleColorFilter else null,
                        alpha = if (menu.isOutOfStock) 0.55f else 1f,
                        modifier = Modifier.fillMaxSize().testTag("kasir_tile_photo_${menu.id}")
                    )
                } else {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (menu.isOutOfStock) {
                            waveColors.muted.copy(alpha = 0.5f)
                        } else {
                            waveColors.accentBrick
                        },
                        modifier = Modifier.testTag("kasir_tile_fallback_icon_${menu.id}")
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = menu.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (menu.isOutOfStock) waveColors.muted else waveColors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isTopSeller && !menu.isOutOfStock) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.testTag("kasir_badge_terlaris_${menu.id}")
                        ) {
                            Text(
                                text = "Terlaris",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PutihBersih,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                    if (qtyInCart > 0 && !menu.isOutOfStock) {
                        Surface(color = NyanyakPalette.BrickRed, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                text = "${qtyInCart}x",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = PutihBersih,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "$stockLabel • ${menu.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = waveColors.muted,
                    maxLines = 1
                )
                Text(
                    text = Formatters.formatRupiah(menu.sellPrice),
                    style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Start),
                    color = if (menu.isOutOfStock) waveColors.muted else waveColors.accentBrick
                )
            }

            if (!menu.isOutOfStock) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((-4).dp)
                ) {
                    IconButton(
                        onClick = onDecrementClick,
                        enabled = qtyInCart > 0,
                        modifier = Modifier.testTag("kasir_menu_minus_${menu.id}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (qtyInCart > 0) palette.expense else palette.expense.copy(alpha = 0.50f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Remove,
                                    contentDescription = "Kurangi ${menu.name}",
                                    tint = PutihBersih,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onAddClick,
                        modifier = Modifier.testTag("kasir_menu_options_${menu.id}")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.income,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "Tambah ${menu.name}",
                                    tint = PutihBersih,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "HABIS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PutihBersih,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

private fun orderTypeIcon(type: OrderType): ImageVector = when (type) {
    OrderType.MAKAN_DI_TEMPAT -> Icons.Outlined.Restaurant
    OrderType.BAWA_PULANG -> Icons.Outlined.TakeoutDining
    OrderType.MAKOL -> Icons.Outlined.DeliveryDining
    OrderType.PRE_ORDER -> Icons.Outlined.EventNote
}

private fun computeMenuInitials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "M"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

@Composable
private fun MenuVariantPickerDialog(
    menu: MenuItem,
    onDismiss: () -> Unit,
    onConfirm: (qty: Int, extraPrice: Long, variantsLabel: String, note: String) -> Unit
) {
    val groups = remember(menu.variantsJson) { menu.parseVariantGroups() }
    var qty by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }

    val singleSelections = remember(menu.id) {
        mutableStateMapOf<Int, MenuOptionChoice>().apply {
            groups.forEachIndexed { idx, g ->
                if (!g.multiSelect && g.options.isNotEmpty()) {
                    this[idx] = g.options.first()
                }
            }
        }
    }
    val multiSelections = remember(menu.id) {
        mutableStateMapOf<Int, Set<MenuOptionChoice>>()
    }

    val extraPrice = remember(singleSelections.toMap(), multiSelections.toMap()) {
        singleSelections.values.sumOf { it.extraPrice } +
            multiSelections.values.flatten().sumOf { it.extraPrice }
    }

    val variantsSummary = remember(singleSelections.toMap(), multiSelections.toMap()) {
        buildList {
            groups.forEachIndexed { idx, g ->
                if (g.multiSelect) {
                    multiSelections[idx].orEmpty().forEach { add(it.label) }
                } else {
                    singleSelections[idx]?.let { add(it.label) }
                }
            }
        }.joinToString(", ")
    }

    val unitTotal = menu.sellPrice + extraPrice

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(menu.name, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = Formatters.formatRupiah(unitTotal) + " / porsi",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                groups.forEachIndexed { gIdx, group ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = group.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        group.options.forEach { choice ->
                            if (group.multiSelect) {
                                val currentSet = multiSelections[gIdx].orEmpty()
                                val checked = choice in currentSet
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            multiSelections[gIdx] = if (checked) currentSet - choice else currentSet + choice
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            multiSelections[gIdx] = if (checked) currentSet - choice else currentSet + choice
                                        }
                                    )
                                    Text(
                                        text = if (choice.extraPrice > 0L) {
                                            "${choice.label} (+${Formatters.formatRupiah(choice.extraPrice)})"
                                        } else choice.label,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                val selected = singleSelections[gIdx] == choice
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { singleSelections[gIdx] = choice }
                                        .padding(vertical = 4.dp)
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { singleSelections[gIdx] = choice }
                                    )
                                    Text(
                                        text = if (choice.extraPrice > 0L) {
                                            "${choice.label} (+${Formatters.formatRupiah(choice.extraPrice)})"
                                        } else choice.label,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 100) note = it },
                    label = { Text("Catatan Menu (Opsional)") },
                    placeholder = { Text("Contoh: tidak pedas / tanpa bawang") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Jumlah", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (qty > 1) qty-- }) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Kurangi")
                        }
                        EditableQtyField(
                            qty = qty,
                            itemName = menu.name,
                            onQtyChanged = { newQty -> qty = newQty.coerceIn(1, 999) },
                            testTag = "kasir_variant_qty_input",
                            itemKey = "variant_${menu.id}"
                        )
                        IconButton(onClick = { if (qty < 999) qty++ }) {
                            Icon(Icons.Outlined.Add, contentDescription = "Tambah")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(qty, extraPrice, variantsSummary, note) }) {
                Text("Tambah (${Formatters.formatRupiah(unitTotal * qty)})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

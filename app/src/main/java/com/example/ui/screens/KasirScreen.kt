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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Star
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MenuItem
import com.example.model.MenuOptionChoice
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.ui.components.KasirOrderPanel
import com.example.ui.components.QuickAddQuantityDialog
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters
import com.example.util.ReceiptImageHelper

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
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua Kategori") }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var isGridView by rememberSaveable { mutableStateOf(true) }
    var pickingVariantMenu by remember { mutableStateOf<MenuItem?>(null) }
    var quickAddQtyMenu by remember { mutableStateOf<MenuItem?>(null) }

    val draftCount = remember(salesOrders) {
        salesOrders.count { it.orderStatusEnum == OrderStatus.DRAFT }
    }
    val totalCartCount = remember(cartItems) { cartItems.sumOf { it.qty } }
    val cartSubtotal = remember(cartItems) { cartItems.sumOf { it.lineTotal } }

    val filteredMenus = remember(menus, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        menus.filter { menu ->
            val matchQ = q.isEmpty() ||
                menu.name.lowercase().contains(q) ||
                menu.category.lowercase().contains(q)
            val matchCat = when (selectedCategory) {
                "Semua Kategori", "Semua" -> true
                "Favorit" -> menu.favorite
                "Terlaris" -> menu.bestSeller
                else -> menu.category.equals(selectedCategory, ignoreCase = true)
            }
            matchQ && matchCat
        }
    }

    val categoryOptions = remember(visibleMenuCategories) {
        (listOf("Semua Kategori") + visibleMenuCategories + listOf("Favorit", "Terlaris")).distinct()
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWidePos = maxWidth >= 680.dp
        val totalScreenWidth = maxWidth

        Row(modifier = Modifier.fillMaxSize()) {
            // Panel Kiri (68% di tablet/laptop, penuh di HP): Pill Jenis Pesanan + Cari + Dropdown Kategori + Toggle Grid/List + Menu
            Column(
                modifier = Modifier
                    .weight(if (isWidePos) 0.68f else 1f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // 1. Pill Jenis Pesanan + Tombol Layar Penuh
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OrderType.entries.forEach { type ->
                                val selected = selectedOrderType == type
                                Surface(
                                    onClick = { onSelectOrderType(type) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    ),
                                    shadowElevation = if (selected) 2.dp else 0.dp,
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("kasir_order_type_${type.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = orderTypeIcon(type),
                                            contentDescription = null,
                                            tint = if (selected) PutihBersih else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = type.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (selected) PutihBersih else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (branchName.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.testTag("kasir_branch_badge")
                            ) {
                                Text(
                                    text = branchName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onToggleFullscreen,
                            shape = RoundedCornerShape(10.dp),
                            color = if (isFullscreen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isFullscreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("kasir_fullscreen_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                    contentDescription = if (isFullscreen) "Keluar Layar Penuh" else "Layar Penuh",
                                    tint = if (isFullscreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (isWidePos) {
                                    Text(
                                        text = if (isFullscreen) "Keluar" else "Layar Penuh",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isFullscreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // 2. Baris Pencarian + Tombol Pesanan/Draft (+ Kelola Menu untuk CEO/Owner)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari menu...") },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kasir_search_input")
                        )

                        OutlinedButton(
                            onClick = onOpenOrdersSheet,
                            shape = RoundedCornerShape(14.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("kasir_orders_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (draftCount > 0) {
                                        Badge { Text(draftCount.toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.ReceiptLong,
                                    contentDescription = "Pesanan & Draft",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (isWidePos) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pesanan", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        if (userRole.canManageCategoriesAndPlatforms) {
                            Surface(
                                onClick = onOpenMenuProduk,
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("kasir_manage_menu_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.RestaurantMenu,
                                        contentDescription = "Kelola Menu Produk",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 3. Banner Draft jika melanjutkan pesanan sementara
                    if (editingDraftOrder != null) {
                        Surface(
                            color = palette.goldContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.goldAccent),
                            modifier = Modifier.fillMaxWidth()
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

                    // 4. Baris Dropdown Kategori + Toggle Tampilan List / Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                onClick = { showCategoryMenu = true },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = selectedCategory,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = "Pilih kategori",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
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

                        // Toggle List / Grid
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(
                                            if (!isGridView) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                        )
                                        .clickable { isGridView = false }
                                        .testTag("kasir_view_list_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.FormatListBulleted,
                                        contentDescription = "Tampilan Daftar",
                                        tint = if (!isGridView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                VerticalDivider(
                                    modifier = Modifier.height(28.dp),
                                    color = MaterialTheme.colorScheme.outline
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(
                                            if (isGridView) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                        )
                                        .clickable { isGridView = true }
                                        .testTag("kasir_view_grid_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.GridView,
                                        contentDescription = "Tampilan Kotak",
                                        tint = if (isGridView) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Area Daftar / Grid Kartu Menu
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
                        columns = GridCells.Fixed(columnCount),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        if (filteredMenus.isEmpty()) {
                            item(span = { GridItemSpan(columnCount) }) {
                                EmptyKasirCard(
                                    hasAnyMenu = menus.isNotEmpty(),
                                    canManageMenu = userRole.canManageCategoriesAndPlatforms,
                                    onOpenMenuProduk = onOpenMenuProduk
                                )
                            }
                        } else {
                            items(filteredMenus, key = { it.id }) { menu ->
                                val qtyInCart = remember(cartItems, menu.id) {
                                    cartItems.filter { it.menuId == menu.id }.sumOf { it.qty }
                                }
                                KasirGridMenuCard(
                                    menu = menu,
                                    qtyInCart = qtyInCart,
                                    onTap = { onMenuTap(menu) },
                                    onLongPress = {
                                        if (!menu.isOutOfStock) {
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
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        if (filteredMenus.isEmpty()) {
                            item {
                                EmptyKasirCard(
                                    hasAnyMenu = menus.isNotEmpty(),
                                    canManageMenu = userRole.canManageCategoriesAndPlatforms,
                                    onOpenMenuProduk = onOpenMenuProduk
                                )
                            }
                        } else {
                            items(filteredMenus, key = { it.id }) { menu ->
                                val qtyInCart = remember(cartItems, menu.id) {
                                    cartItems.filter { it.menuId == menu.id }.sumOf { it.qty }
                                }
                                KasirListMenuRow(
                                    menu = menu,
                                    qtyInCart = qtyInCart,
                                    onTap = { onMenuTap(menu) },
                                    onLongPress = {
                                        if (!menu.isOutOfStock) {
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
                        enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 2 },
                        exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 }
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 8.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = Formatters.formatRupiah(cartSubtotal),
                                        style = rupiahTextStyle(
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            textAlign = TextAlign.Start
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Button(
                                    onClick = onOpenCartSheet,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = PutihBersih
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 52.dp)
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

            // Panel Kanan Daftar Pesan (32% di layar lebar / tablet / laptop)
            if (isWidePos) {
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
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
}

@Composable
private fun EmptyKasirCard(
    hasAnyMenu: Boolean,
    canManageMenu: Boolean,
    onOpenMenuProduk: () -> Unit
) {
    val palette = LocalWarungColors.current
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                tint = palette.goldAccent,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (!hasAnyMenu) "Belum ada menu" else "Menu tidak cocok",
                style = MaterialTheme.typography.titleMedium
            )
            if (!hasAnyMenu && canManageMenu) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(onClick = onOpenMenuProduk) {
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
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onAddClick: () -> Unit,
    onDecrementClick: () -> Unit
) {
    val palette = LocalWarungColors.current
    val decodedPhoto = remember(menu.effectivePhotoBase64) {
        ReceiptImageHelper.decodeBase64ToImageBitmap(menu.effectivePhotoBase64)
    }
    val initials = remember(menu.name) { computeMenuInitials(menu.name) }
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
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
            containerColor = if (menu.isOutOfStock) palette.disabledCard else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (qtyInCart > 0 && !menu.isOutOfStock) 1.5.dp else 1.dp,
            color = if (qtyInCart > 0 && !menu.isOutOfStock) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (menu.isOutOfStock) 0.dp else 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                enabled = !menu.isOutOfStock,
                onClick = onTap,
                onLongClick = onLongPress
            )
            .testTag("kasir_menu_tile_${menu.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Area Foto / Inisial (seperti screenshot referensi) + tombol + bulat di kanan bawah
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp)
                    .background(
                        if (menu.isOutOfStock) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        }
                    )
            ) {
                if (decodedPhoto != null) {
                    Image(
                        bitmap = decodedPhoto,
                        contentDescription = menu.name,
                        contentScale = ContentScale.Crop,
                        colorFilter = if (menu.isOutOfStock) grayscaleFilter else null,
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
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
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
                    if (menu.bestSeller && !menu.isOutOfStock) {
                        Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(6.dp)) {
                            Icon(
                                Icons.Outlined.LocalFireDepartment,
                                contentDescription = "Terlaris",
                                tint = PutihBersih,
                                modifier = Modifier.padding(4.dp).size(13.dp)
                            )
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
                    color = if (menu.isOutOfStock) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stockLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        menu.isOutOfStock -> palette.expenseText
                        menu.isLowStock -> palette.warningText
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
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
                    color = if (menu.isOutOfStock) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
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
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onAddClick: () -> Unit,
    onDecrementClick: () -> Unit
) {
    val palette = LocalWarungColors.current
    val decodedPhoto = remember(menu.effectivePhotoBase64) {
        ReceiptImageHelper.decodeBase64ToImageBitmap(menu.effectivePhotoBase64)
    }
    val initials = remember(menu.name) { computeMenuInitials(menu.name) }
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    val stockLabel = when {
        menu.isOutOfStock -> "Habis"
        !menu.trackStock -> "Tanpa Stok"
        else -> "Stok: ${menu.stockQty}"
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (menu.isOutOfStock) palette.disabledCard else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (qtyInCart > 0 && !menu.isOutOfStock) 1.5.dp else 1.dp,
            color = if (qtyInCart > 0 && !menu.isOutOfStock) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (menu.isOutOfStock) 0.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                enabled = !menu.isOutOfStock,
                onClick = onTap,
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
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (decodedPhoto != null) {
                    Image(
                        bitmap = decodedPhoto,
                        contentDescription = menu.name,
                        contentScale = ContentScale.Crop,
                        colorFilter = if (menu.isOutOfStock) grayscaleFilter else null,
                        alpha = if (menu.isOutOfStock) 0.55f else 1f,
                        modifier = Modifier.fillMaxSize().testTag("kasir_tile_photo_${menu.id}")
                    )
                } else {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (menu.isOutOfStock) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.primary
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
                        color = if (menu.isOutOfStock) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (qtyInCart > 0 && !menu.isOutOfStock) {
                        Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(999.dp)) {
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = Formatters.formatRupiah(menu.sellPrice),
                    style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Start),
                    color = if (menu.isOutOfStock) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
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
                        Text(
                            text = qty.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(onClick = { qty++ }) {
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

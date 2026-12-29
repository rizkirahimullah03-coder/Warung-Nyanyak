package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MenuCabangOverride
import com.example.model.MenuCategory
import com.example.model.MenuItem
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.ui.components.MenuFormSheet
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernEmptyCard
import com.example.ui.components.ModernInfoBanner
import com.example.ui.components.ModernMiniStatTile
import com.example.ui.components.ModernSectionHeroHeader
import com.example.ui.components.rememberModernAccentColors
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters
import com.example.util.ReceiptImageHelper

private enum class MenuFilterPreset(val label: String) {
    SEMUA("Semua"),
    FAVORIT("Favorit"),
    TERLARIS("Terlaris"),
    STOK_MENIPIS("Stok Menipis")
}

private enum class MenuSortOption(val label: String) {
    TERLARIS("Urut: Terlaris"),
    NAMA("Urut: Nama A-Z")
}

@Composable
fun MenuProdukScreen(
    userRole: UserRole,
    menus: List<MenuItem>,
    menuCosts: Map<String, Long>,
    menuCategories: List<MenuCategory>,
    visibleCategories: List<String>,
    salesOrders: List<SalesOrder> = emptyList(),
    isSaving: Boolean,
    saveError: String? = null,
    onClearSaveError: () -> Unit = {},
    onAddCategory: (String, (String) -> Unit) -> Unit,
    onUpdateCategory: (catId: String, newName: String, hidden: Boolean) -> Unit,
    onSaveMenu: (
        existingId: String?,
        name: String,
        category: String,
        sellPrice: Long,
        costPrice: Long,
        available: Boolean,
        favorite: Boolean,
        bestSeller: Boolean,
        trackStock: Boolean,
        stockQty: Int,
        lowStockThreshold: Int,
        photoBase64: String,
        variantsJson: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onToggleAvailability: (MenuItem) -> Unit,
    onToggleFavorite: (MenuItem) -> Unit,
    onToggleBestSeller: (MenuItem) -> Unit,
    onDeleteMenu: (MenuItem) -> Unit,
    branchName: String = "",
    menuCabangOverrides: Map<String, MenuCabangOverride> = emptyMap(),
    onSaveBranchOverride: ((
        menuId: String,
        enabled: Boolean,
        sellPriceOverride: Long,
        costPriceOverride: Long,
        available: Boolean,
        trackStock: Boolean,
        stockQty: Int,
        lowStockThreshold: Int
    ) -> Unit)? = null,
    onLoadFullPhoto: (suspend (String) -> String?)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val canManageMenu = userRole == UserRole.CEO || userRole == UserRole.OWNER

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedPreset by remember { mutableStateOf(MenuFilterPreset.SEMUA) }
    var sortOption by remember { mutableStateOf(MenuSortOption.TERLARIS) }

    var showMenuForm by remember { mutableStateOf(false) }
    var editingMenu by remember { mutableStateOf<MenuItem?>(null) }
    var confirmDeleteMenu by remember { mutableStateOf<MenuItem?>(null) }
    var showCategoryManager by remember { mutableStateOf(false) }

    val soldQtyByMenuId = remember(salesOrders) {
        val counts = mutableMapOf<String, Int>()
        salesOrders
            .filter { it.orderStatusEnum == OrderStatus.PAID }
            .forEach { order ->
                order.parseItems().forEach { line ->
                    if (line.menuId.isNotBlank()) {
                        counts[line.menuId] = (counts[line.menuId] ?: 0) + line.qty
                    }
                }
            }
        counts.toMap()
    }

    val filteredMenus = remember(menus, searchQuery, selectedCategory, selectedPreset, sortOption, soldQtyByMenuId) {
        val q = searchQuery.trim().lowercase()
        val filtered = menus.filter { menu ->
            val matchQ = q.isEmpty() ||
                menu.name.lowercase().contains(q) ||
                menu.category.lowercase().contains(q)
            val matchCat = selectedCategory == null || menu.category.equals(selectedCategory, ignoreCase = true)
            val matchPreset = when (selectedPreset) {
                MenuFilterPreset.SEMUA -> true
                MenuFilterPreset.FAVORIT -> menu.favorite
                MenuFilterPreset.TERLARIS -> menu.bestSeller || (soldQtyByMenuId[menu.id] ?: 0) > 0
                MenuFilterPreset.STOK_MENIPIS -> menu.isLowStock || (menu.trackStock && menu.stockQty <= 0)
            }
            matchQ && matchCat && matchPreset
        }
        when (sortOption) {
            MenuSortOption.NAMA -> filtered.sortedBy { it.name.lowercase() }
            MenuSortOption.TERLARIS -> filtered.sortedWith(
                compareByDescending<MenuItem> { soldQtyByMenuId[it.id] ?: 0 }
                    .thenByDescending { it.bestSeller }
                    .thenByDescending { it.favorite }
                    .thenBy { it.name.lowercase() }
            )
        }
    }

    val lowStockCount = remember(menus) {
        menus.count { it.isLowStock || (it.trackStock && it.stockQty <= 0) }
    }
    var visibleMenuCount by remember(searchQuery, selectedCategory, selectedPreset, sortOption) {
        androidx.compose.runtime.mutableIntStateOf(30)
    }
    val pageMenus = remember(filteredMenus, visibleMenuCount) {
        filteredMenus.take(visibleMenuCount)
    }
    val remainingMenus = (filteredMenus.size - pageMenus.size).coerceAtLeast(0)

    val menuListState = androidx.compose.runtime.saveable.rememberSaveable(
        saver = androidx.compose.foundation.lazy.LazyListState.Saver
    ) { androidx.compose.foundation.lazy.LazyListState() }
    val isCompactLandscape = com.example.ui.components.LocalCompactLandscape.current
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = menuListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = if (isCompactLandscape) 8.dp else 12.dp,
                end = 16.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) 8.dp else 12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val activeMenusCount = remember(menus) { menus.count { it.available } }
                    ModernSectionHeroHeader(
                        title = "Daftar Menu Produk",
                        subtitle = if (canManageMenu) {
                            "${menus.size} menu${if (branchName.isNotBlank()) " • $branchName" else ""} • Kelola harga jual, modal, varian & stok"
                        } else {
                            "${menus.size} menu • Tampilan harga jual & ketersediaan"
                        },
                        icon = Icons.Outlined.Fastfood,
                        accent = ModernAccent.INDIGO,
                        badgeText = "${menus.size} Menu"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModernMiniStatTile(
                                label = "Tersedia",
                                value = "$activeMenusCount menu",
                                icon = Icons.Outlined.Fastfood,
                                accent = ModernAccent.EMERALD,
                                modifier = Modifier.weight(1f)
                            )
                            ModernMiniStatTile(
                                label = "Stok Tipis",
                                value = "$lowStockCount menu",
                                icon = Icons.Outlined.Inventory2,
                                accent = if (lowStockCount > 0) ModernAccent.AMBER else ModernAccent.TEAL,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (canManageMenu && lowStockCount > 0) {
                        ModernInfoBanner(
                            text = "$lowStockCount menu stok menipis atau habis",
                            icon = Icons.Outlined.Inventory2,
                            accent = ModernAccent.AMBER
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari menu makanan/minuman...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_search_input")
                    )

                    // Urutan & Preset filter
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MenuSortOption.entries.forEach { option ->
                            FilterChip(
                                selected = sortOption == option,
                                onClick = { sortOption = option },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (option == MenuSortOption.NAMA) {
                                            Icons.AutoMirrored.Outlined.Sort
                                        } else {
                                            Icons.Outlined.LocalFireDepartment
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(option.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                                ),
                                modifier = Modifier.testTag("menu_sort_${option.name.lowercase()}")
                            )
                        }
                        if (canManageMenu) {
                            OutlinedButton(
                                onClick = { showCategoryManager = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("manage_menu_categories_button")
                            ) {
                                Text("Kelola Kategori Menu")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MenuFilterPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedPreset == preset,
                                onClick = { selectedPreset = preset },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = PutihBersih
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("Semua Kategori") }
                        )
                        visibleCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    selectedCategory = if (selectedCategory == cat) null else cat
                                },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
            }

            if (filteredMenus.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            com.example.ui.components.ModernIconBadge(
                                icon = Icons.Outlined.Fastfood,
                                accent = ModernAccent.INDIGO,
                                sizeDp = 58
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (menus.isEmpty()) "Belum ada menu" else "Menu tidak ditemukan",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            if (canManageMenu && menus.isEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tambahkan makanan & minuman warung beserta harga jual, modal, dan variannya.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                val indigoBtn = rememberModernAccentColors(ModernAccent.INDIGO)
                                Button(
                                    onClick = {
                                        onClearSaveError()
                                        editingMenu = null
                                        showMenuForm = true
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = indigoBtn.start,
                                        contentColor = PutihBersih
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .heightIn(min = 50.dp)
                                        .testTag("add_first_menu_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tambah Menu Pertama", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                items(pageMenus, key = { it.id }) { menu ->
                    MenuProdukCard(
                        menu = menu,
                        soldQty = soldQtyByMenuId[menu.id] ?: 0,
                        canManageMenu = canManageMenu,
                        costPrice = if (canManageMenu) (menuCosts[menu.id] ?: 0L) else null,
                        onEdit = {
                            onClearSaveError()
                            editingMenu = menu
                            showMenuForm = true
                        },
                        onDelete = { confirmDeleteMenu = menu },
                        onToggleAvailable = { onToggleAvailability(menu) },
                        onToggleFavorite = { onToggleFavorite(menu) },
                        onToggleBestSeller = { onToggleBestSeller(menu) }
                    )
                }
                if (remainingMenus > 0) {
                    item(key = "load_more_menus") {
                        OutlinedButton(
                            onClick = { visibleMenuCount += 30 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("load_more_menus_button")
                        ) {
                            Text("Muat Lebih Banyak ($remainingMenus lagi)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (canManageMenu) {
            val indigoFab = rememberModernAccentColors(ModernAccent.INDIGO)
            ExtendedFloatingActionButton(
                onClick = {
                    onClearSaveError()
                    editingMenu = null
                    showMenuForm = true
                },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("Tambah Menu", fontWeight = FontWeight.Bold) },
                containerColor = indigoFab.start,
                contentColor = PutihBersih,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("add_menu_fab")
            )
        }
    }

    if (showMenuForm && canManageMenu) {
        val currentCost = editingMenu?.let { menuCosts[it.id] ?: 0L } ?: 0L
        MenuFormSheet(
            editingMenu = editingMenu,
            initialCostPrice = currentCost,
            visibleCategories = visibleCategories,
            isSaving = isSaving,
            saveError = saveError,
            onClearSaveError = onClearSaveError,
            onAddCategory = onAddCategory,
            onLoadFullPhoto = onLoadFullPhoto,
            onDismiss = {
                onClearSaveError()
                showMenuForm = false
                editingMenu = null
            },
            onSave = { existingId, name, category, sellPrice, costPrice, available, favorite, bestSeller, trackStock, stockQty, lowStockThreshold, photoBase64, variantsJson ->
                onSaveMenu(
                    existingId,
                    name,
                    category,
                    sellPrice,
                    costPrice,
                    available,
                    favorite,
                    bestSeller,
                    trackStock,
                    stockQty,
                    lowStockThreshold,
                    photoBase64,
                    variantsJson
                ) {
                    showMenuForm = false
                    editingMenu = null
                }
            },
            branchName = branchName,
            branchOverride = editingMenu?.let { menuCabangOverrides[it.id] },
            onSaveBranchOverride = if (onSaveBranchOverride != null && editingMenu != null) {
                { enabled, sellOv, costOv, avail, trackStk, stkQty, lowThr ->
                    val target = editingMenu
                    if (target != null) {
                        onSaveBranchOverride(target.id, enabled, sellOv, costOv, avail, trackStk, stkQty, lowThr)
                        showMenuForm = false
                        editingMenu = null
                    }
                }
            } else {
                null
            }
        )
    }

    confirmDeleteMenu?.let { menu ->
        AlertDialog(
            onDismissRequest = { confirmDeleteMenu = null },
            title = { Text("Hapus Menu?") },
            text = { Text("Menu \"${menu.name}\" akan dihapus dari daftar produk kasir.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMenu(menu)
                        confirmDeleteMenu = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.expense),
                    modifier = Modifier.testTag("confirm_delete_menu_button")
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteMenu = null }) { Text("Batal") }
            }
        )
    }

    if (showCategoryManager && canManageMenu) {
        MenuCategoryManagerDialog(
            categories = menuCategories,
            onAddCategory = { name -> onAddCategory(name) {} },
            onUpdateCategory = onUpdateCategory,
            onDismiss = { showCategoryManager = false }
        )
    }
}

@Composable
private fun MenuProdukCard(
    menu: MenuItem,
    soldQty: Int,
    canManageMenu: Boolean,
    costPrice: Long?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleAvailable: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleBestSeller: () -> Unit
) {
    val palette = LocalWarungColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val thumbSource = menu.listThumbBase64
    val decodedPhoto = remember(menu.id, menu.updatedAtMillis, thumbSource) {
        val cacheKey = "${menu.id}_thumb_${menu.updatedAtMillis}"
        com.example.util.MenuPhotoCache.loadBitmapFromKey(context, cacheKey, thumbSource)
    }
    val isDrinkCategory = menu.category.equals("Minuman", ignoreCase = true)
    val variants = remember(menu.variantsJson) { menu.parseVariantGroups() }

    val cardAccentColors = rememberModernAccentColors(
        if (!menu.available) ModernAccent.SLATE
        else if (menu.isLowStock || (menu.trackStock && menu.stockQty <= 0)) ModernAccent.AMBER
        else if (isDrinkCategory) ModernAccent.TEAL
        else ModernAccent.INDIGO
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, cardAccentColors.tintContent.copy(alpha = 0.22f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("menu_card_${menu.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (canManageMenu) Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onEdit) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    if (decodedPhoto != null) {
                        Image(
                            bitmap = decodedPhoto,
                            contentDescription = menu.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("menu_card_photo_${menu.id}")
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = if (isDrinkCategory) Icons.Outlined.LocalCafe else Icons.Outlined.Fastfood,
                                contentDescription = if (isDrinkCategory) "Ikon minuman ${menu.name}" else "Ikon makanan ${menu.name}",
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("menu_card_fallback_icon_${menu.id}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = menu.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = if (menu.isOutOfStock) palette.expenseContainer else palette.incomeContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (menu.isOutOfStock) "Habis" else "Tersedia",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (menu.isOutOfStock) palette.expenseText else palette.incomeText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val metaParts = buildList {
                        add(menu.category)
                        if (variants.isNotEmpty()) add("${variants.size} varian")
                        if (soldQty > 0) add("Terjual $soldQty")
                    }
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.formatRupiah(menu.sellPrice),
                            style = rupiahTextStyle(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Start
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (canManageMenu && costPrice != null) {
                            val laba = menu.sellPrice - costPrice
                            Text(
                                text = "Modal ${Formatters.formatRupiah(costPrice)} • Laba ${Formatters.formatRupiah(laba)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (menu.trackStock) {
                        val stockColor = when {
                            menu.stockQty <= 0 -> palette.expenseText
                            menu.isLowStock -> palette.warningText
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(
                            text = when {
                                menu.stockQty <= 0 -> "Stok habis (0)"
                                menu.isLowStock -> "Stok menipis: ${menu.stockQty} tersisa"
                                else -> "Stok: ${menu.stockQty}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = stockColor
                        )
                    }
                }
            }

            if (canManageMenu) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onToggleFavorite) {
                                Icon(
                                    imageVector = Icons.Outlined.Star,
                                    contentDescription = if (menu.favorite) "Hapus dari favorit" else "Tandai favorit",
                                    tint = if (menu.favorite) palette.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                            IconButton(onClick = onToggleBestSeller) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalFireDepartment,
                                    contentDescription = if (menu.bestSeller) "Hapus tanda terlaris" else "Tandai terlaris",
                                    tint = if (menu.bestSeller) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (menu.available) "Tersedia" else "Habis",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (menu.available) palette.incomeText else palette.expenseText
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Switch(
                                checked = menu.available,
                                onCheckedChange = { onToggleAvailable() },
                                modifier = Modifier.testTag("toggle_available_${menu.id}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onEdit,
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_menu_${menu.id}")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ubah Nama & Harga", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_menu_${menu.id}")
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus menu ${menu.name}", tint = palette.expense)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuCategoryManagerDialog(
    categories: List<MenuCategory>,
    onAddCategory: (String) -> Unit,
    onUpdateCategory: (catId: String, newName: String, hidden: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    var newName by remember { mutableStateOf("") }
    var editingCat by remember { mutableStateOf<MenuCategory?>(null) }
    var editCatName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kelola Kategori Menu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { if (it.length <= 40) newName = it },
                        label = { Text("Kategori Baru") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = newName.trim()
                            if (clean.isNotBlank()) {
                                onAddCategory(clean)
                                newName = ""
                            }
                        },
                        enabled = newName.isNotBlank(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Tambah") }
                }

                categories.forEach { cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = if (cat.hidden) "Disembunyikan" else "Aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cat.hidden) palette.expense else palette.income
                            )
                        }
                        IconButton(
                            onClick = {
                                editingCat = cat
                                editCatName = cat.name
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Ubah nama kategori ${cat.name}",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onUpdateCategory(cat.id, cat.name, !cat.hidden) }) {
                            Icon(
                                imageVector = if (cat.hidden) Icons.Outlined.DoNotDisturbOn else Icons.Outlined.CheckCircle,
                                contentDescription = if (cat.hidden) "Tampilkan kategori" else "Sembunyikan kategori",
                                tint = if (cat.hidden) palette.expense else palette.income
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )

    editingCat?.let { target ->
        AlertDialog(
            onDismissRequest = { editingCat = null },
            title = { Text("Ubah Kategori Menu") },
            text = {
                OutlinedTextField(
                    value = editCatName,
                    onValueChange = { if (it.length <= 40) editCatName = it },
                    label = { Text("Nama Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = editCatName.trim()
                        if (cleaned.isNotBlank()) {
                            onUpdateCategory(target.id, cleaned, target.hidden)
                            editingCat = null
                        }
                    },
                    enabled = editCatName.isNotBlank()
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingCat = null }) { Text("Batal") }
            }
        )
    }
}

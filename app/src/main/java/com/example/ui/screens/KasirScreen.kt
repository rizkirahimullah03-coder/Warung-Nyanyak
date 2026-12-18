package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MenuItem
import com.example.model.MenuOptionChoice
import com.example.model.OrderItemLine
import com.example.model.OrderStatus
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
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
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var pickingVariantMenu by remember { mutableStateOf<MenuItem?>(null) }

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
                "Semua" -> true
                "Favorit" -> menu.favorite
                "Terlaris" -> menu.bestSeller
                else -> menu.category.equals(selectedCategory, ignoreCase = true)
            }
            matchQ && matchCat
        }
    }

    val categoryTabs = remember(visibleMenuCategories) {
        (listOf("Semua") + visibleMenuCategories + listOf("Favorit", "Terlaris")).distinct()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header Pencarian & Aksi Kasir
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari menu...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kasir_search_input")
                    )
                    OutlinedButton(
                        onClick = onOpenOrdersSheet,
                        shape = RoundedCornerShape(14.dp),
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
                            Icon(Icons.Default.ReceiptLong, contentDescription = "Pesanan & Draft", modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pesanan", style = MaterialTheme.typography.labelLarge)
                    }
                    if (userRole.canManageCategoriesAndPlatforms) {
                        IconButton(
                            onClick = onOpenMenuProduk,
                            modifier = Modifier.testTag("kasir_manage_menu_button")
                        ) {
                            Icon(
                                Icons.Default.RestaurantMenu,
                                contentDescription = "Kelola Menu Produk",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (editingDraftOrder != null) {
                    Surface(
                        color = palette.goldContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.gold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categoryTabs.forEach { cat ->
                        val selected = selectedCategory == cat
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = cat },
                            label = {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = PutihBersih
                            ),
                            modifier = Modifier.testTag("kasir_category_${cat.lowercase()}")
                        )
                    }
                }
            }
        }

        // Grid Kartu Menu
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val columnCount = when {
                maxWidth >= 700.dp -> 4
                maxWidth >= 520.dp -> 3
                else -> 2
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columnCount),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (filteredMenus.isEmpty()) {
                    item(span = { GridItemSpan(columnCount) }) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Fastfood,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (menus.isEmpty()) "Belum ada menu" else "Menu tidak cocok",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (menus.isEmpty() && userRole.canManageCategoriesAndPlatforms) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(onClick = onOpenMenuProduk) {
                                        Text("Tambah Menu Sekarang")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredMenus, key = { it.id }) { menu ->
                        val qtyInCart = remember(cartItems, menu.id) {
                            cartItems.filter { it.menuId == menu.id }.sumOf { it.qty }
                        }
                        KasirMenuTile(
                            menu = menu,
                            qtyInCart = qtyInCart,
                            onTap = {
                                if (!menu.isOutOfStock) {
                                    val variants = menu.parseVariantGroups()
                                    if (variants.isNotEmpty()) {
                                        pickingVariantMenu = menu
                                    } else {
                                        onAddToCart(menu, 1, 0L, "", "")
                                    }
                                }
                            },
                            onOpenOptions = {
                                if (!menu.isOutOfStock) {
                                    pickingVariantMenu = menu
                                }
                            }
                        )
                    }
                }
            }
        }

        // Bar Bawah Keranjang Aktif
        if (cartItems.isNotEmpty()) {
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
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = onOpenCartSheet,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = PutihBersih
                        ),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("open_kasir_cart_button")
                    ) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(20.dp))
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
}

@Composable
private fun KasirMenuTile(
    menu: MenuItem,
    qtyInCart: Int,
    onTap: () -> Unit,
    onOpenOptions: () -> Unit
) {
    val palette = LocalWarungColors.current
    val decodedPhoto = remember(menu.photoBase64) {
        ReceiptImageHelper.decodeBase64ToImageBitmap(menu.photoBase64)
    }
    val hasVariants = remember(menu.variantsJson) { menu.parseVariantGroups().isNotEmpty() }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (qtyInCart > 0) 2.dp else 1.dp,
            color = if (qtyInCart > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (menu.isOutOfStock) 0.55f else 1f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !menu.isOutOfStock, onClick = onTap)
            .testTag("kasir_menu_tile_${menu.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (decodedPhoto != null) {
                    Image(
                        bitmap = decodedPhoto,
                        contentDescription = menu.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            Icons.Default.Fastfood,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (menu.bestSeller) {
                        Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(6.dp)) {
                            Icon(
                                Icons.Default.LocalFireDepartment,
                                contentDescription = "Terlaris",
                                tint = PutihBersih,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                    if (menu.favorite) {
                        Surface(color = palette.gold, shape = RoundedCornerShape(6.dp)) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = "Favorit",
                                tint = PutihBersih,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                }

                if (qtyInCart > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "${qtyInCart}x",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PutihBersih,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (menu.isOutOfStock) {
                    Surface(
                        color = palette.expense.copy(alpha = 0.9f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = "HABIS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PutihBersih,
                            modifier = Modifier.padding(vertical = 3.dp).align(Alignment.Center)
                        )
                    }
                } else if (menu.isLowStock) {
                    Surface(
                        color = palette.gold.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = "Sisa ${menu.stockQty}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PutihBersih,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = menu.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    minLines = 2
                )
                Text(
                    text = menu.category + if (hasVariants) " • Varian" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = Formatters.formatRupiah(menu.sellPrice),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (!menu.isOutOfStock) {
                    IconButton(
                        onClick = onOpenOptions,
                        modifier = Modifier.testTag("kasir_menu_options_${menu.id}")
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Atur varian & catatan ${menu.name}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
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

    val extraPrice = remember(
        singleSelections.toMap(),
        multiSelections.toMap()
    ) {
        val singleSum = singleSelections.values.sumOf { it.extraPrice }
        val multiSum = multiSelections.values.flatten().sumOf { it.extraPrice }
        singleSum + multiSum
    }

    val variantsSummary = remember(
        singleSelections.toMap(),
        multiSelections.toMap()
    ) {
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
                                        } else {
                                            choice.label
                                        },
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
                                        } else {
                                            choice.label
                                        },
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
                            Icon(Icons.Default.Remove, contentDescription = "Kurangi")
                        }
                        Text(
                            text = qty.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(onClick = { qty++ }) {
                            Icon(Icons.Default.Add, contentDescription = "Tambah")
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

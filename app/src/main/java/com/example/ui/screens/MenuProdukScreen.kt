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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MenuCategory
import com.example.model.MenuItem
import com.example.model.UserRole
import com.example.ui.components.MenuFormSheet
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters
import com.example.util.ReceiptImageHelper

private enum class MenuFilterPreset(val label: String) {
    SEMUA("Semua"),
    FAVORIT("Favorit"),
    TERLARIS("Terlaris"),
    STOK_MENIPIS("Stok Menipis")
}

@Composable
fun MenuProdukScreen(
    userRole: UserRole,
    menus: List<MenuItem>,
    menuCosts: Map<String, Long>,
    menuCategories: List<MenuCategory>,
    visibleCategories: List<String>,
    isSaving: Boolean,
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
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val canManageMenu = userRole == UserRole.CEO || userRole == UserRole.OWNER

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedPreset by remember { mutableStateOf(MenuFilterPreset.SEMUA) }

    var showMenuForm by remember { mutableStateOf(false) }
    var editingMenu by remember { mutableStateOf<MenuItem?>(null) }
    var confirmDeleteMenu by remember { mutableStateOf<MenuItem?>(null) }
    var showCategoryManager by remember { mutableStateOf(false) }

    val filteredMenus = remember(menus, searchQuery, selectedCategory, selectedPreset) {
        val q = searchQuery.trim().lowercase()
        menus.filter { menu ->
            val matchQ = q.isEmpty() ||
                menu.name.lowercase().contains(q) ||
                menu.category.lowercase().contains(q)
            val matchCat = selectedCategory == null || menu.category.equals(selectedCategory, ignoreCase = true)
            val matchPreset = when (selectedPreset) {
                MenuFilterPreset.SEMUA -> true
                MenuFilterPreset.FAVORIT -> menu.favorite
                MenuFilterPreset.TERLARIS -> menu.bestSeller
                MenuFilterPreset.STOK_MENIPIS -> menu.isLowStock || (menu.trackStock && menu.stockQty <= 0)
            }
            matchQ && matchCat && matchPreset
        }
    }

    val lowStockCount = remember(menus) {
        menus.count { it.isLowStock || (it.trackStock && it.stockQty <= 0) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daftar Menu Produk",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (canManageMenu) {
                                "${menus.size} menu • Kelola harga jual, modal, varian & stok"
                            } else {
                                "${menus.size} menu • Tampilan harga jual & ketersediaan"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (canManageMenu) {
                        Button(
                            onClick = {
                                editingMenu = null
                                showMenuForm = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = PutihBersih
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_menu_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Menu")
                        }
                    }
                }

                if (canManageMenu && lowStockCount > 0) {
                    Surface(
                        color = palette.goldContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.gold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = palette.gold,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "$lowStockCount menu stok menipis atau habis",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.gold
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari menu makanan/minuman...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Preset filter & Kategori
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
                    if (canManageMenu) {
                        OutlinedButton(
                            onClick = { showCategoryManager = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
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
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (menus.isEmpty()) "Belum ada menu produk" else "Menu tidak ditemukan",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (canManageMenu && menus.isEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tambahkan makanan & minuman beserta harga jual, modal, dan variannya.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(filteredMenus, key = { it.id }) { menu ->
                MenuProdukCard(
                    menu = menu,
                    canManageMenu = canManageMenu,
                    costPrice = if (canManageMenu) (menuCosts[menu.id] ?: 0L) else null,
                    onEdit = {
                        editingMenu = menu
                        showMenuForm = true
                    },
                    onDelete = { confirmDeleteMenu = menu },
                    onToggleAvailable = { onToggleAvailability(menu) },
                    onToggleFavorite = { onToggleFavorite(menu) },
                    onToggleBestSeller = { onToggleBestSeller(menu) }
                )
            }
        }
    }

    if (showMenuForm && canManageMenu) {
        val currentCost = editingMenu?.let { menuCosts[it.id] ?: 0L } ?: 0L
        MenuFormSheet(
            editingMenu = editingMenu,
            initialCostPrice = currentCost,
            visibleCategories = visibleCategories,
            isSaving = isSaving,
            onAddCategory = onAddCategory,
            onDismiss = {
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
                    colors = ButtonDefaults.buttonColors(containerColor = palette.expense)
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
    canManageMenu: Boolean,
    costPrice: Long?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleAvailable: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleBestSeller: () -> Unit
) {
    val palette = LocalWarungColors.current
    val decodedPhoto = remember(menu.photoBase64) {
        ReceiptImageHelper.decodeBase64ToImageBitmap(menu.photoBase64)
    }
    val variants = remember(menu.variantsJson) { menu.parseVariantGroups() }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                Icons.Default.Fastfood,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                modifier = Modifier.size(30.dp)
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
                                color = if (menu.isOutOfStock) palette.expense else palette.income,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = menu.category + if (variants.isNotEmpty()) " • ${variants.size} grup varian" else "",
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
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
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
                            menu.stockQty <= 0 -> palette.expense
                            menu.isLowStock -> palette.gold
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = if (menu.favorite) "Hapus dari favorit" else "Tandai favorit",
                                tint = if (menu.favorite) palette.gold else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                        IconButton(onClick = onToggleBestSeller) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = if (menu.bestSeller) "Hapus tanda terlaris" else "Tandai terlaris",
                                tint = if (menu.bestSeller) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Siap", style = MaterialTheme.typography.labelSmall)
                            Spacer(modifier = Modifier.width(4.dp))
                            Switch(checked = menu.available, onCheckedChange = { onToggleAvailable() })
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, contentDescription = "Ubah menu")
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus menu", tint = palette.expense)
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
    var newName by remember { mutableStateOf("") }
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
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Tambah") }
                }

                categories.forEach { cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = cat.name + if (cat.hidden) " (Tersembunyi)" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onUpdateCategory(cat.id, cat.name, !cat.hidden) }) {
                            Icon(
                                imageVector = if (cat.hidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (cat.hidden) "Tampilkan kategori" else "Sembunyikan kategori"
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
}

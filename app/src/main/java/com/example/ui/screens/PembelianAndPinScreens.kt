package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.ApprovalActionKind
import com.example.model.ApprovalPolicySettings
import com.example.model.ApprovalValidationResult
import com.example.model.MenuItem
import com.example.model.MenuRecipe
import com.example.model.PurchasePaymentMode
import com.example.model.PurchaseRecord
import com.example.model.RecipeEngine
import com.example.model.RecipeIngredientLine
import com.example.model.StockItem
import com.example.model.SupplierRecord
import com.example.model.UserRole
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernBadgePill
import com.example.ui.components.ModernIconBadge
import com.example.ui.components.ModernSectionHeroHeader
import com.example.ui.components.ModernSoftPillButton
import com.example.ui.theme.LocalWarungColors
import com.example.util.Formatters

@Composable
fun ApprovalPinDialog(
    action: ApprovalActionKind,
    referenceLabel: String,
    policy: ApprovalPolicySettings,
    subtotal: Long = 0L,
    discountAmount: Long = 0L,
    onDismiss: () -> Unit,
    onApproved: (reason: String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Lock, contentDescription = "Persetujuan PIN") },
        title = { Text("Persetujuan ${action.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    referenceLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        errorMsg = null
                    },
                    label = { Text("Alasan wajib diisi") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("approval_reason_input")
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.filter { c -> c.isDigit() }.take(8)
                        errorMsg = null
                    },
                    label = { Text("PIN Persetujuan CEO/Owner") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("approval_pin_input")
                )
                if (!policy.hasPin) {
                    Text(
                        "Belum ada PIN aktif. Atur PIN terlebih dahulu di Pengaturan > PIN Persetujuan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = com.example.model.ApprovalGuard.validate(
                        action = action,
                        policy = policy,
                        enteredPin = pin,
                        reason = reason,
                        subtotal = subtotal,
                        discountAmount = discountAmount
                    )
                    when (result) {
                        is ApprovalValidationResult.Allowed -> onApproved(reason.trim())
                        is ApprovalValidationResult.Rejected -> errorMsg = result.message
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("approval_confirm_button")
            ) { Text("Setujui") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun ApprovalPolicyCard(
    policy: ApprovalPolicySettings,
    isSaving: Boolean,
    onSave: (
        newPinRaw: String?,
        discountPercent: Int,
        discountNominal: Long,
        requireCancel: Boolean,
        requireReturn: Boolean,
        requireKitchenDelete: Boolean
    ) -> Unit
) {
    var newPin by remember { mutableStateOf("") }
    var pctText by remember(policy.discountThresholdPercent) { mutableStateOf(policy.discountThresholdPercent.toString()) }
    var nomText by remember(policy.discountThresholdNominal) { mutableStateOf(policy.discountThresholdNominal.toString()) }
    var reqCancel by remember(policy.requirePinCancel) { mutableStateOf(policy.requirePinCancel) }
    var reqReturn by remember(policy.requirePinReturn) { mutableStateOf(policy.requirePinReturn) }
    var reqKitchen by remember(policy.requirePinKitchenDelete) { mutableStateOf(policy.requirePinKitchenDelete) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        "PIN Persetujuan",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        if (policy.hasPin) "PIN aktif & terenkripsi (SHA-256)" else "Belum ada PIN — wajib diatur CEO/Owner",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedTextField(
                value = newPin,
                onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(8) },
                label = { Text(if (policy.hasPin) "PIN Baru (kosongkan jika tidak diubah)" else "Buat PIN (4–8 digit)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("policy_pin_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pctText,
                    onValueChange = { pctText = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Batas Diskon (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = nomText,
                    onValueChange = { nomText = it.filter { c -> c.isDigit() }.take(10) },
                    label = { Text("Batas Diskon (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            PolicySwitchRow("Wajib PIN saat Batal Pesanan", reqCancel) { reqCancel = it }
            PolicySwitchRow("Wajib PIN saat Retur", reqReturn) { reqReturn = it }
            PolicySwitchRow("Wajib PIN hapus item dikirim ke Dapur", reqKitchen) { reqKitchen = it }

            Button(
                onClick = {
                    onSave(
                        newPin.takeIf { it.length >= 4 },
                        pctText.toIntOrNull() ?: 10,
                        nomText.toLongOrNull() ?: 20_000L,
                        reqCancel,
                        reqReturn,
                        reqKitchen
                    )
                    newPin = ""
                },
                enabled = !isSaving && (policy.hasPin || newPin.length >= 4),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("policy_save_button")
            ) { Text("Simpan PIN Persetujuan") }
        }
    }
}

@Composable
private fun PolicySwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ResepMenuSection(
    userRole: UserRole,
    menus: List<MenuItem>,
    stockItems: List<StockItem>,
    recipes: List<MenuRecipe>,
    onSaveRecipe: (menuId: String, menuName: String, ingredients: List<RecipeIngredientLine>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val recipesByMenu = remember(recipes) { recipes.associateBy { it.menuId } }
    val stockById = remember(stockItems) { stockItems.associateBy { it.id } }
    var editingMenu by remember { mutableStateOf<MenuItem?>(null) }

    if (userRole == UserRole.STAF) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Resep & HPP khusus CEO/Owner.")
        }
        return
    }

    val resepListState = androidx.compose.runtime.saveable.rememberSaveable(
        saver = androidx.compose.foundation.lazy.LazyListState.Saver
    ) { androidx.compose.foundation.lazy.LazyListState() }
    LazyColumn(
        state = resepListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ModernSectionHeroHeader(
                title = "Resep Menu & HPP Otomatis",
                subtitle = "Menjual menu otomatis memotong stok bahan dan menandai Habis jika bahan kosong.",
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                accent = ModernAccent.EMERALD,
                badgeText = "${menus.size} Menu"
            )
        }
        items(menus, key = { it.id }) { menu ->
            val recipe = recipesByMenu[menu.id]
            val ingredients = recipe?.parseIngredients().orEmpty()
            val liveHpp = RecipeEngine.computeHpp(ingredients, stockById)
            val lowIngredient = ingredients.any { ing -> stockById[ing.stockItemId]?.isLow == true }
            Card(
                modifier = Modifier.fillMaxWidth().testTag("resep_card_${menu.id}"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (lowIngredient) palette.gold else MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(menu.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            if (ingredients.isEmpty()) "Belum ada resep"
                            else "${ingredients.size} bahan • HPP ${Formatters.formatRupiah(liveHpp)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (lowIngredient) {
                            Text(
                                "Perhatian: ada bahan menipis",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.gold
                            )
                        }
                    }
                    ModernSoftPillButton(
                        label = if (ingredients.isEmpty()) "Buat Resep" else "Atur",
                        accent = if (lowIngredient) ModernAccent.AMBER else ModernAccent.EMERALD,
                        onClick = { editingMenu = menu }
                    )
                }
            }
        }
    }

    editingMenu?.let { menu ->
        val existing = recipesByMenu[menu.id]?.parseIngredients().orEmpty()
        val draft = remember(menu.id) {
            mutableStateListOf<RecipeIngredientLine>().apply { addAll(existing) }
        }
        var selectedStockId by remember { mutableStateOf(stockItems.firstOrNull()?.id.orEmpty()) }
        var qtyText by remember { mutableStateOf("1") }

        AlertDialog(
            onDismissRequest = { editingMenu = null },
            title = { Text("Resep: ${menu.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stockItems.isEmpty()) {
                        Text("Tambahkan bahan di menu Stok (Gudang) terlebih dahulu.")
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            stockItems.forEach { st ->
                                FilterChip(
                                    selected = selectedStockId == st.id,
                                    onClick = { selectedStockId = st.id },
                                    label = { Text("${st.name} (${st.unit})") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = qtyText,
                                onValueChange = { qtyText = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("Takaran/porsi") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val st = stockById[selectedStockId] ?: return@Button
                                    val q = qtyText.toDoubleOrNull() ?: return@Button
                                    if (q > 0.0) {
                                        draft.removeAll { it.stockItemId == st.id }
                                        draft.add(
                                            RecipeIngredientLine(
                                                stockItemId = st.id,
                                                ingredientName = st.name,
                                                unit = st.unit,
                                                qtyPerServing = q,
                                                unitCost = st.unitCost
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Tambah bahan")
                            }
                        }
                    }
                    HorizontalDivider()
                    draft.forEach { ing ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ing.ingredientName} • ${Formatters.formatQty(ing.qtyPerServing)} ${ing.unit}")
                                Text(
                                    "Biaya: ${Formatters.formatRupiah(ing.lineCost(stockById[ing.stockItemId]?.unitCost))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { draft.remove(ing) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Hapus bahan", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    val totalHpp = RecipeEngine.computeHpp(draft.toList(), stockById)
                    Text(
                        "Estimasi HPP: ${Formatters.formatRupiah(totalHpp)} / porsi",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveRecipe(menu.id, menu.name, draft.toList())
                        editingMenu = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Simpan Resep") }
            },
            dismissButton = { TextButton(onClick = { editingMenu = null }) { Text("Batal") } }
        )
    }
}

@Composable
fun PembelianBahanSection(
    userRole: UserRole,
    suppliers: List<SupplierRecord>,
    stockItems: List<StockItem>,
    purchases: List<PurchaseRecord>,
    onRecordPurchase: (
        supplierId: String,
        supplierName: String,
        stockItem: StockItem,
        qty: Double,
        unitPrice: Long,
        paymentMode: PurchasePaymentMode,
        note: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    if (userRole == UserRole.STAF) {
        Column(
            modifier = modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Outlined.ShoppingCart, contentDescription = null, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Menu Pembelian khusus CEO/Owner.")
        }
        return
    }

    var selectedSupplier by remember(suppliers) { mutableStateOf(suppliers.firstOrNull()) }
    var selectedStock by remember(stockItems) { mutableStateOf(stockItems.firstOrNull()) }
    var qtyText by remember { mutableStateOf("10") }
    var unitPriceText by remember { mutableStateOf("") }
    var paymentMode by remember { mutableStateOf(PurchasePaymentMode.TUNAI) }
    var note by remember { mutableStateOf("") }
    val palette = LocalWarungColors.current

    val pembelianListState = androidx.compose.runtime.saveable.rememberSaveable(
        saver = androidx.compose.foundation.lazy.LazyListState.Saver
    ) { androidx.compose.foundation.lazy.LazyListState() }
    LazyColumn(
        state = pembelianListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ModernSectionHeroHeader(
                title = "Pembelian Bahan",
                subtitle = "Catat belanja supplier • stok bertambah & pengeluaran tercatat otomatis",
                icon = Icons.Outlined.ShoppingCart,
                accent = ModernAccent.BLUE,
                badgeText = "${purchases.size} Nota"
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModernIconBadge(Icons.Outlined.ShoppingCart, ModernAccent.BLUE, 34)
                        Text(
                            "Catat Pembelian Bahan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                    Text("Supplier:", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suppliers.forEach { sup ->
                            FilterChip(
                                selected = selectedSupplier?.id == sup.id,
                                onClick = { selectedSupplier = sup },
                                label = { Text(sup.name) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Text("Bahan di Stok Gudang:", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stockItems.forEach { st ->
                            FilterChip(
                                selected = selectedStock?.id == st.id,
                                onClick = {
                                    selectedStock = st
                                    if (unitPriceText.isBlank() && st.unitCost > 0L) {
                                        unitPriceText = st.unitCost.toString()
                                    }
                                },
                                label = { Text("${st.name} (${Formatters.formatQty(st.effectiveQty)} ${st.unit})") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("Jumlah") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("purchase_qty_input")
                        )
                        OutlinedTextField(
                            value = unitPriceText,
                            onValueChange = { unitPriceText = it.filter { c -> c.isDigit() } },
                            label = { Text("Harga/@ (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("purchase_price_input")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PurchasePaymentMode.entries.forEach { pm ->
                            FilterChip(
                                selected = paymentMode == pm,
                                onClick = { paymentMode = pm },
                                label = { Text(pm.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Catatan (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val estTotal = ((qtyText.toDoubleOrNull() ?: 0.0) * (unitPriceText.toLongOrNull() ?: 0L)).toLong()
                    Text(
                        "Total: ${Formatters.formatRupiah(estTotal)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Button(
                        onClick = {
                            val stock = selectedStock ?: return@Button
                            val qty = qtyText.toDoubleOrNull() ?: 0.0
                            val price = unitPriceText.toLongOrNull() ?: 0L
                            if (qty > 0.0 && price > 0L) {
                                onRecordPurchase(
                                    selectedSupplier?.id.orEmpty(),
                                    selectedSupplier?.name.orEmpty().ifBlank { "Supplier" },
                                    stock,
                                    qty,
                                    price,
                                    paymentMode,
                                    note
                                )
                                note = ""
                            }
                        },
                        enabled = selectedStock != null && (qtyText.toDoubleOrNull() ?: 0.0) > 0.0 && (unitPriceText.toLongOrNull() ?: 0L) > 0L,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("purchase_submit_button")
                    ) { Text("Simpan Pembelian & Tambah Stok") }
                }
            }
        }

        item {
            Text(
                "Riwayat Pembelian",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
        if (purchases.isEmpty()) {
            item {
                Text(
                    "Belum ada riwayat pembelian bahan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(purchases, key = { it.id }) { p ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${p.ingredientName} (+${Formatters.formatQty(p.qty)} ${p.unit})",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                "${p.supplierName} • ${p.dateKey}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                Formatters.formatRupiah(p.totalPrice),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Surface(
                                color = (if (p.paymentModeEnum == PurchasePaymentMode.UTANG) palette.gold else palette.income).copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    p.paymentModeEnum.label,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

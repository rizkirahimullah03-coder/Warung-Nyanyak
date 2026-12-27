package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.CustomerRecord
import com.example.model.DiscountMode
import com.example.model.DiscountPromo
import com.example.model.InvoiceRecord
import com.example.model.PaymentMethod
import com.example.model.ReturnRecord
import com.example.model.ScheduledOrderCalculations
import com.example.model.StockItem
import com.example.model.SupplierRecord
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.automirrored.outlined.Undo
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernBadgePill
import com.example.ui.components.ModernEmptyCard
import com.example.ui.components.ModernSectionHeroHeader
import com.example.ui.components.rememberModernAccentColors
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters

@Composable
fun PelangganSection(
    customers: List<CustomerRecord>,
    invoices: List<InvoiceRecord>,
    onSave: (CustomerRecord?, String, String, String, String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<CustomerRecord?>(null) }
    var showForm by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                ModernSectionHeroHeader(
                    title = "Pelanggan",
                    subtitle = "Simpan nama, kontak WhatsApp & riwayat belanja pelanggan",
                    icon = Icons.Outlined.People,
                    accent = ModernAccent.INDIGO,
                    badgeText = "${customers.size} Org"
                )
            }
            if (customers.isEmpty()) {
                item { EmptyOpsCard("Belum ada data pelanggan", "Tekan + untuk menyimpan nama, nomor HP, dan riwayat belanja.", ModernAccent.INDIGO) }
            }
            items(customers, key = { it.id }) { cust ->
                val history = remember(invoices, cust.name) {
                    invoices.filter { it.customerName.equals(cust.name, ignoreCase = true) }
                }
                val totalSpent = history.sumOf { it.totalAmount }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(cust.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            if (cust.phone.isNotBlank()) Text(cust.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (cust.address.isNotBlank()) Text(cust.address, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${history.size} bon • Total ${Formatters.formatRupiah(totalSpent)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (cust.phone.isNotBlank()) {
                            IconButton(onClick = {
                                val url = ScheduledOrderCalculations.buildWhatsAppUrl(cust.phone)
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }) {
                                Icon(Icons.Outlined.Chat, contentDescription = "WhatsApp ${cust.name}", tint = LocalWarungColors.current.incomeText)
                            }
                        }
                        IconButton(onClick = { editing = cust; showForm = true }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Ubah ${cust.name}")
                        }
                        IconButton(onClick = { onDelete(cust.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus ${cust.name}", tint = LocalWarungColors.current.expenseText)
                        }
                    }
                }
            }
        }
        val indigoFab = rememberModernAccentColors(ModernAccent.INDIGO)
        FloatingActionButton(
            onClick = { editing = null; showForm = true },
            containerColor = indigoFab.start,
            contentColor = PutihBersih,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_customer_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Tambah Pelanggan")
        }
    }

    if (showForm) {
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var phone by remember(editing) { mutableStateOf(editing?.phone.orEmpty()) }
        var address by remember(editing) { mutableStateOf(editing?.address.orEmpty()) }
        var note by remember(editing) { mutableStateOf(editing?.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) "Tambah Pelanggan" else "Ubah Pelanggan", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Nomor HP") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Alamat") })
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Catatan") })
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    onSave(editing, name, phone, address, note)
                    showForm = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Batal") } }
        )
    }
}

@Composable
fun SupplierSection(
    suppliers: List<SupplierRecord>,
    onSave: (SupplierRecord?, String, String, String, Long, String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    var editing by remember { mutableStateOf<SupplierRecord?>(null) }
    var showForm by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                ModernSectionHeroHeader(
                    title = "Supplier",
                    subtitle = "Daftar pemasok, kontak & pantauan utang supplier",
                    icon = Icons.Outlined.LocalShipping,
                    accent = ModernAccent.AMBER,
                    badgeText = "${suppliers.size} Supp."
                )
            }
            if (suppliers.isEmpty()) {
                item { EmptyOpsCard("Belum ada data supplier", "Catat nama pemasok, kontak, dan sisa utang di sini.", ModernAccent.AMBER) }
            }
            items(suppliers, key = { it.id }) { sup ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(sup.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            if (sup.contact.isNotBlank()) Text(sup.contact, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (sup.debtAmount > 0L) "Utang: ${Formatters.formatRupiah(sup.debtAmount)}" else "Lunas (tanpa utang)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (sup.debtAmount > 0L) palette.expenseText else palette.incomeText
                            )
                        }
                        IconButton(onClick = { editing = sup; showForm = true }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Ubah ${sup.name}")
                        }
                        IconButton(onClick = { onDelete(sup.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus ${sup.name}", tint = palette.expenseText)
                        }
                    }
                }
            }
        }
        val amberFab = rememberModernAccentColors(ModernAccent.AMBER)
        FloatingActionButton(
            onClick = { editing = null; showForm = true },
            containerColor = amberFab.start,
            contentColor = PutihBersih,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_supplier_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Tambah Supplier")
        }
    }

    if (showForm) {
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var contact by remember(editing) { mutableStateOf(editing?.contact.orEmpty()) }
        var address by remember(editing) { mutableStateOf(editing?.address.orEmpty()) }
        var debtDigits by remember(editing) { mutableStateOf(editing?.debtAmount?.takeIf { it > 0L }?.toString().orEmpty()) }
        var note by remember(editing) { mutableStateOf(editing?.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) "Tambah Supplier" else "Ubah Supplier", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Supplier") }, singleLine = true)
                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Kontak / HP") }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Alamat") })
                    OutlinedTextField(value = debtDigits, onValueChange = { debtDigits = it.filter(Char::isDigit) }, label = { Text("Utang (Rp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Catatan") })
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    onSave(editing, name, contact, address, debtDigits.toLongOrNull() ?: 0L, note)
                    showForm = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Batal") } }
        )
    }
}

@Composable
fun StokGudangSection(
    stockItems: List<StockItem>,
    onSave: (StockItem?, String, String, Int, Int, String) -> Unit,
    onAdjustQty: (StockItem, Int) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    var editing by remember { mutableStateOf<StockItem?>(null) }
    var showForm by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                val lowCount = remember(stockItems) { stockItems.count { it.isLow } }
                ModernSectionHeroHeader(
                    title = "Stok Bahan & Gudang",
                    subtitle = if (lowCount > 0) "$lowCount bahan menipis • segera lakukan pembelian" else "Pantau stok bahan baku & batas peringatan",
                    icon = Icons.Outlined.Inventory2,
                    accent = ModernAccent.TEAL,
                    badgeText = "${stockItems.size} Item"
                )
            }
            if (stockItems.isEmpty()) {
                item { EmptyOpsCard("Belum ada stok bahan", "Tambahkan stok bahan baku atau menu opsional agar mendapat peringatan saat menipis.", ModernAccent.TEAL) }
            }
            items(stockItems, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (item.isLow) palette.expense else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                if (item.isLow) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = palette.expenseContainer) {
                                        Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = palette.expenseText, modifier = Modifier.size(12.dp))
                                            Text("Menipis", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = palette.expenseText)
                                        }
                                    }
                                }
                            }
                            Text("Batas min: ${item.minQty} ${item.unit}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onAdjustQty(item, -1) }) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Kurangi stok ${item.name}")
                        }
                        Text("${item.qty} ${item.unit}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold))
                        IconButton(onClick = { onAdjustQty(item, 1) }) {
                            Icon(Icons.Outlined.Add, contentDescription = "Tambah stok ${item.name}")
                        }
                        IconButton(onClick = { editing = item; showForm = true }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Ubah ${item.name}")
                        }
                        IconButton(onClick = { onDelete(item.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus ${item.name}", tint = palette.expenseText)
                        }
                    }
                }
            }
        }
        val tealFab = rememberModernAccentColors(ModernAccent.TEAL)
        FloatingActionButton(
            onClick = { editing = null; showForm = true },
            containerColor = tealFab.start,
            contentColor = PutihBersih,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_stock_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Tambah Stok")
        }
    }

    if (showForm) {
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var unit by remember(editing) { mutableStateOf(editing?.unit ?: "pcs") }
        var qty by remember(editing) { mutableStateOf(editing?.qty?.toString() ?: "0") }
        var minQty by remember(editing) { mutableStateOf(editing?.minQty?.toString() ?: "5") }
        var note by remember(editing) { mutableStateOf(editing?.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) "Tambah Stok" else "Ubah Stok", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Bahan / Menu") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qty, onValueChange = { qty = it.filter(Char::isDigit) }, label = { Text("Jumlah") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Satuan") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = minQty, onValueChange = { minQty = it.filter(Char::isDigit) }, label = { Text("Batas Peringatan Menipis") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Catatan") })
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    onSave(editing, name, unit, qty.toIntOrNull() ?: 0, minQty.toIntOrNull() ?: 5, note)
                    showForm = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Batal") } }
        )
    }
}

@Composable
fun ReturBarangSection(
    returns: List<ReturnRecord>,
    onCreateReturn: (String, Int, Long, PaymentMethod, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    var showForm by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                ModernSectionHeroHeader(
                    title = "Retur Barang",
                    subtitle = "Catat pengembalian barang & refund otomatis ke dompet",
                    icon = Icons.AutoMirrored.Outlined.Undo,
                    accent = ModernAccent.ROSE,
                    badgeText = "${returns.size} Retur"
                )
            }
            if (returns.isEmpty()) {
                item { EmptyOpsCard("Belum ada catatan retur", "Catat barang kembali dan otomatis kembalikan uang ke dompet yang dipilih.", ModernAccent.ROSE) }
            }
            items(returns, key = { it.id }) { ret ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${ret.itemName} x${ret.qty}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(Formatters.formatRupiah(ret.refundAmount), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = palette.expenseText)
                        }
                        Text("${Formatters.formatDateShort(ret.dateKey)} • Dompet: ${ret.refundWallet}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (ret.reason.isNotBlank()) Text("Alasan: ${ret.reason}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        val roseFab = rememberModernAccentColors(ModernAccent.ROSE)
        FloatingActionButton(
            onClick = { showForm = true },
            containerColor = roseFab.start,
            contentColor = PutihBersih,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_return_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Catat Retur")
        }
    }

    if (showForm) {
        var itemName by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("1") }
        var refundDigits by remember { mutableStateOf("") }
        var wallet by remember { mutableStateOf(PaymentMethod.TUNAI) }
        var reason by remember { mutableStateOf("") }
        val walletOptions = listOf(PaymentMethod.TUNAI, PaymentMethod.QRIS, PaymentMethod.TRANSFER, PaymentMethod.SALDO_PLATFORM)
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text("Catat Retur Barang", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = itemName, onValueChange = { itemName = it }, label = { Text("Nama Barang") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qty, onValueChange = { qty = it.filter(Char::isDigit) }, label = { Text("Jumlah") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.7f))
                        OutlinedTextField(value = refundDigits, onValueChange = { refundDigits = it.filter(Char::isDigit) }, label = { Text("Refund (Rp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1.3f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        walletOptions.take(2).forEach { w ->
                            FilterChip(selected = wallet == w, onClick = { wallet = w }, label = { Text(w.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        walletOptions.drop(2).forEach { w ->
                            FilterChip(selected = wallet == w, onClick = { wallet = w }, label = { Text(w.label) })
                        }
                    }
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Alasan retur") })
                }
            },
            confirmButton = {
                Button(enabled = itemName.isNotBlank(), onClick = {
                    onCreateReturn(itemName, (qty.toIntOrNull() ?: 1).coerceAtLeast(1), refundDigits.toLongOrNull() ?: 0L, wallet, reason)
                    showForm = false
                }) { Text("Simpan Retur") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Batal") } }
        )
    }
}

@Composable
fun DiskonPromoSection(
    discounts: List<DiscountPromo>,
    onSave: (DiscountPromo?, String, DiscountMode, Long, String, String, String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    var editing by remember { mutableStateOf<DiscountPromo?>(null) }
    var showForm by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                val activePromo = remember(discounts) { discounts.count { it.active } }
                ModernSectionHeroHeader(
                    title = "Diskon & Promo",
                    subtitle = "$activePromo promo aktif siap digunakan langsung di Kasir",
                    icon = Icons.Outlined.LocalOffer,
                    accent = ModernAccent.EMERALD,
                    badgeText = "${discounts.size} Promo"
                )
            }
            if (discounts.isEmpty()) {
                item { EmptyOpsCard("Belum ada promo diskon", "Buat promo persen atau nominal agar bisa langsung dipilih di Kasir.", ModernAccent.EMERALD) }
            }
            items(discounts, key = { it.id }) { promo ->
                val valueLabel = if (promo.modeEnum == DiscountMode.PERSEN) "${promo.value}%" else Formatters.formatRupiah(promo.value)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(promo.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Surface(shape = RoundedCornerShape(6.dp), color = if (promo.active) palette.incomeContainer else MaterialTheme.colorScheme.surfaceVariant) {
                                    Text(
                                        if (promo.active) "Aktif" else "Nonaktif",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (promo.active) palette.incomeText else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text("Potongan: $valueLabel${if (promo.targetMenuName.isNotBlank()) " • Menu: ${promo.targetMenuName}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            if (promo.startDateKey.isNotBlank() || promo.endDateKey.isNotBlank()) {
                                Text("Periode: ${promo.startDateKey.ifBlank { "-" }} s/d ${promo.endDateKey.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { editing = promo; showForm = true }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Ubah ${promo.name}")
                        }
                        IconButton(onClick = { onDelete(promo.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus ${promo.name}", tint = palette.expenseText)
                        }
                    }
                }
            }
        }
        val emeraldFab = rememberModernAccentColors(ModernAccent.EMERALD)
        FloatingActionButton(
            onClick = { editing = null; showForm = true },
            containerColor = emeraldFab.start,
            contentColor = PutihBersih,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_discount_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Tambah Diskon")
        }
    }

    if (showForm) {
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var mode by remember(editing) { mutableStateOf(editing?.modeEnum ?: DiscountMode.PERSEN) }
        var valueDigits by remember(editing) { mutableStateOf(editing?.value?.takeIf { it > 0L }?.toString().orEmpty()) }
        var startDate by remember(editing) { mutableStateOf(editing?.startDateKey.orEmpty()) }
        var endDate by remember(editing) { mutableStateOf(editing?.endDateKey.orEmpty()) }
        var targetMenu by remember(editing) { mutableStateOf(editing?.targetMenuName.orEmpty()) }
        var active by remember(editing) { mutableStateOf(editing?.active ?: true) }
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editing == null) "Tambah Promo Diskon" else "Ubah Promo Diskon", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Promo") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = mode == DiscountMode.PERSEN, onClick = { mode = DiscountMode.PERSEN }, label = { Text("Persen (%)") })
                        FilterChip(selected = mode == DiscountMode.NOMINAL, onClick = { mode = DiscountMode.NOMINAL }, label = { Text("Nominal (Rp)") })
                    }
                    OutlinedTextField(
                        value = valueDigits,
                        onValueChange = { valueDigits = it.filter(Char::isDigit) },
                        label = { Text(if (mode == DiscountMode.PERSEN) "Nilai (%)" else "Nilai (Rp)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(value = targetMenu, onValueChange = { targetMenu = it }, label = { Text("Menu Tertentu (opsional)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Mulai (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = endDate, onValueChange = { endDate = it }, label = { Text("Selesai") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Promo Aktif")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank() && (valueDigits.toLongOrNull() ?: 0L) > 0L, onClick = {
                    onSave(editing, name, mode, valueDigits.toLongOrNull() ?: 0L, startDate, endDate, targetMenu, active)
                    showForm = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Batal") } }
        )
    }
}

@Composable
private fun EmptyOpsCard(
    title: String,
    subtitle: String,
    accent: ModernAccent = ModernAccent.SLATE
) {
    ModernEmptyCard(
        icon = Icons.Outlined.Inventory2,
        title = title,
        subtitle = subtitle,
        accent = accent
    )
}

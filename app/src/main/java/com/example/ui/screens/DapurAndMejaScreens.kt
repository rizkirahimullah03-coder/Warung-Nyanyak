package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TableRestaurant
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BillItemLine
import com.example.model.DiningTable
import com.example.model.KitchenStatus
import com.example.model.KitchenTicket
import com.example.model.MenuItem
import com.example.model.OpenBill
import com.example.model.OpenBillPlanner
import com.example.model.OrderItemLine
import com.example.model.PaymentMethod
import com.example.model.UserRole
import com.example.ui.components.LocalCompactLandscape
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernEmptyCard
import com.example.ui.components.ModernGradientButton
import com.example.ui.components.ModernMiniStatTile
import com.example.ui.components.ModernSectionHeroHeader
import com.example.ui.components.rememberModernAccentColors
import com.example.ui.theme.LocalWarungColors
import com.example.util.Formatters
import com.example.util.KitchenTicketPrinter

@Composable
fun DapurSection(
    tickets: List<KitchenTicket>,
    onAdvanceStatus: (KitchenTicket, KitchenStatus) -> Unit,
    onPrintTicket: (KitchenTicket) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val compact = LocalCompactLandscape.current
    val listState = rememberSaveable(saver = androidx.compose.foundation.lazy.LazyListState.Saver) {
        androidx.compose.foundation.lazy.LazyListState()
    }
    var selectedFilter by remember { mutableStateOf<KitchenStatus?>(null) }
    val filtered = remember(tickets, selectedFilter) {
        if (selectedFilter == null) tickets else tickets.filter { it.statusEnum == selectedFilter }
    }
    val now = remember(tickets) { System.currentTimeMillis() }
    val baruCount = remember(tickets) { tickets.count { it.statusEnum == KitchenStatus.BARU } }
    val dimasakCount = remember(tickets) { tickets.count { it.statusEnum == KitchenStatus.DIMASAK } }
    val siapCount = remember(tickets) { tickets.count { it.statusEnum == KitchenStatus.SIAP } }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("dapur_ticket_list"),
        contentPadding = PaddingValues(
            start = if (compact) 12.dp else 16.dp,
            end = if (compact) 12.dp else 16.dp,
            top = if (compact) 8.dp else 12.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        item(key = "dapur_hero_header") {
            ModernSectionHeroHeader(
                title = "Antrian Dapur",
                subtitle = "Pantau pesanan masuk, dimasak & siap diantar",
                icon = Icons.Outlined.Restaurant,
                accent = ModernAccent.ROSE,
                badgeText = "${tickets.size} Tiket"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModernMiniStatTile("Baru", "$baruCount", Icons.Outlined.Timer, ModernAccent.AMBER, modifier = Modifier.weight(1f))
                    ModernMiniStatTile("Dimasak", "$dimasakCount", Icons.Outlined.Restaurant, ModernAccent.BLUE, modifier = Modifier.weight(1f))
                    ModernMiniStatTile("Siap", "$siapCount", Icons.Outlined.Print, ModernAccent.EMERALD, modifier = Modifier.weight(1f))
                }
            }
        }
        item(key = "dapur_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { selectedFilter = null },
                    label = { Text("Semua (${tickets.size})") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("dapur_filter_all")
                )
                KitchenStatus.entries.forEach { st ->
                    val count = tickets.count { it.statusEnum == st }
                    FilterChip(
                        selected = selectedFilter == st,
                        onClick = { selectedFilter = st },
                        label = { Text("${st.label} ($count)") },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("dapur_filter_${st.value.lowercase()}")
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "dapur_empty") {
                ModernEmptyCard(
                    icon = Icons.Outlined.Restaurant,
                    title = "Belum ada tiket dapur aktif.",
                    subtitle = "Pesanan yang dikirim dari Kasir atau Bill Meja akan muncul di sini.",
                    accent = ModernAccent.ROSE
                )
            }
        } else {
            items(filtered, key = { it.id }) { ticket ->
                    val waitMin = ticket.waitingMinutes(now)
                    val isCritical = ticket.isWaitingCritical(now)
                    val isWarning = ticket.isWaitingWarning(now)
                    val borderColor = when {
                        isCritical -> MaterialTheme.colorScheme.error
                        isWarning -> palette.gold
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    val badgeColor = when (ticket.statusEnum) {
                        KitchenStatus.BARU -> MaterialTheme.colorScheme.primary
                        KitchenStatus.DIMASAK -> palette.gold
                        KitchenStatus.SIAP -> palette.income
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dapur_ticket_${ticket.queueNumber}"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(if (isCritical || isWarning) 2.dp else 1.dp, borderColor),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ticket.queueNumber,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = buildString {
                                            append(ticket.orderTypeEnum.label)
                                            if (ticket.tableNumber.isNotBlank()) append(" • Meja ${ticket.tableNumber}")
                                            if (ticket.isAddition) append(" • Tambahan")
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = ticket.statusEnum.label,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = badgeColor
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Outlined.Timer,
                                            contentDescription = "Lama menunggu",
                                            modifier = Modifier.size(14.dp),
                                            tint = if (isCritical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "$waitMin mnt",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCritical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                            ticket.parseItems().forEach { line ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${line.qty}x",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = line.menuName,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        if (line.variantsLabel.isNotBlank()) {
                                            Text(
                                                text = "Varian: ${line.variantsLabel}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (line.note.isNotBlank()) {
                                            Text(
                                                text = "Catatan: ${line.note}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.gold
                                            )
                                        }
                                    }
                                }
                            }
                            if (ticket.note.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Catatan pesanan: ${ticket.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onPrintTicket(ticket) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("dapur_print_${ticket.queueNumber}")
                                ) {
                                    Icon(Icons.Outlined.Print, contentDescription = "Cetak tiket dapur", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cetak")
                                }
                                val next = ticket.statusEnum.next
                                if (next != null) {
                                    Button(
                                        onClick = { onAdvanceStatus(ticket, next) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("dapur_next_${ticket.queueNumber}")
                                    ) {
                                        Text("Tandai ${next.label}")
                                    }
                                }
                            }
                    }
                }
            }
        }
    }
}

@Composable
fun MejaBillSection(
    userRole: UserRole,
    tables: List<DiningTable>,
    openBills: List<OpenBill>,
    menus: List<MenuItem>,
    onAddTable: (name: String, capacity: Int) -> Unit,
    onDeleteTable: (DiningTable) -> Unit,
    onOpenOrAddItems: (DiningTable, OpenBill?, List<OrderItemLine>, String, String, String, Boolean) -> Unit,
    onRequestRemoveItem: (OpenBill, BillItemLine) -> Unit,
    onMoveBill: (OpenBill, DiningTable, DiningTable) -> Unit,
    onMergeBills: (OpenBill, OpenBill) -> Unit,
    onPayBill: (OpenBill, PaymentMethod, Long, Map<String, Int>?) -> Unit,
    onRequestCancelBill: (OpenBill) -> Unit,
    onPrintKitchenTicketForBill: (OpenBill) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val context = LocalContext.current
    var showAddTableDialog by remember { mutableStateOf(false) }
    var selectedTable by remember { mutableStateOf<DiningTable?>(null) }
    var showAddMenuDialogFor by remember { mutableStateOf<Pair<DiningTable, OpenBill?>?>(null) }
    var showMoveDialogFor by remember { mutableStateOf<Pair<DiningTable, OpenBill>?>(null) }
    var showMergeDialogFor by remember { mutableStateOf<OpenBill?>(null) }
    var showPayDialogFor by remember { mutableStateOf<OpenBill?>(null) }

    val billsById = remember(openBills) { openBills.associateBy { it.id } }
    val compact = LocalCompactLandscape.current
    val gridState = rememberSaveable(saver = androidx.compose.foundation.lazy.grid.LazyGridState.Saver) {
        androidx.compose.foundation.lazy.grid.LazyGridState()
    }
    val occupiedCount = tables.count { it.isOccupied }
    val emptyCount = (tables.size - occupiedCount).coerceAtLeast(0)

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 152.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("meja_grid_list"),
        contentPadding = PaddingValues(
            start = if (compact) 12.dp else 16.dp,
            end = if (compact) 12.dp else 16.dp,
            top = if (compact) 8.dp else 12.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        item(key = "meja_hero_header", span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
                ModernSectionHeroHeader(
                    title = "Meja & Bill Terbuka",
                    subtitle = "${tables.size} meja • $occupiedCount terisi • tersinkron ke semua HP",
                    icon = Icons.Outlined.TableRestaurant,
                    accent = ModernAccent.AMBER,
                    badgeText = "${tables.size} Meja"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModernMiniStatTile("Kosong", "$emptyCount meja", Icons.Outlined.TableRestaurant, ModernAccent.EMERALD, modifier = Modifier.weight(1f))
                        ModernMiniStatTile("Terisi", "$occupiedCount meja", Icons.Outlined.Payments, ModernAccent.TERRACOTTA, modifier = Modifier.weight(1f))
                    }
                }
                if (userRole.canManageCategoriesAndPlatforms) {
                    ModernGradientButton(
                        label = "Tambah Meja",
                        icon = Icons.Outlined.Add,
                        accent = ModernAccent.AMBER,
                        testTag = "meja_add_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showAddTableDialog = true }
                    )
                }
            }
        }

        if (tables.isEmpty()) {
            item(key = "meja_empty", span = { GridItemSpan(maxLineSpan) }) {
                ModernEmptyCard(
                    icon = Icons.Outlined.TableRestaurant,
                    title = "Belum ada daftar meja.",
                    subtitle = if (userRole.canManageCategoriesAndPlatforms) "Tekan Tambah Meja untuk menambah nomor/nama meja bebas." else "Minta CEO/Owner menambahkan meja.",
                    accent = ModernAccent.AMBER
                )
            }
        } else {
            items(tables, key = { it.id }) { table ->
                    val bill = billsById[table.activeBillId]
                    val occupied = table.isOccupied && bill != null
                    val accent = if (occupied) MaterialTheme.colorScheme.primary else palette.income
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 124.dp)
                            .clickable { selectedTable = table }
                            .testTag("meja_card_${table.name.replace(" ", "_")}"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(if (occupied) 2.dp else 1.dp, accent.copy(alpha = 0.5f)),
                        colors = CardDefaults.cardColors(
                            containerColor = if (occupied) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    table.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = accent.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        if (occupied) "Terisi" else "Kosong",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = accent
                                    )
                                }
                            }
                            Text(
                                "Kapasitas ${table.capacity} orang",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (bill != null) {
                                Text(
                                    bill.queueNumber,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Sisa ${Formatters.formatRupiah(bill.remainingAmount)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            } else {
                                Text(
                                    "Ketuk untuk buka bill",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                    }
                }
            }
        }
    }

    if (showAddTableDialog) {
        var name by remember { mutableStateOf("Meja ${tables.size + 1}") }
        var capText by remember { mutableStateOf("4") }
        AlertDialog(
            onDismissRequest = { showAddTableDialog = false },
            title = { Text("Tambah Meja") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama / Nomor Meja") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("meja_name_input")
                    )
                    OutlinedTextField(
                        value = capText,
                        onValueChange = { capText = it.filter { c -> c.isDigit() } },
                        label = { Text("Kapasitas (kursi)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddTable(name, capText.toIntOrNull() ?: 4)
                        showAddTableDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("meja_save_button")
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showAddTableDialog = false }) { Text("Batal") }
            }
        )
    }

    selectedTable?.let { tbl ->
        val bill = billsById[tbl.activeBillId]
        AlertDialog(
            onDismissRequest = { selectedTable = null },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (bill != null) "${tbl.name} • ${bill.queueNumber}" else tbl.name)
                    if (userRole.canManageCategoriesAndPlatforms && bill == null) {
                        IconButton(onClick = {
                            onDeleteTable(tbl)
                            selectedTable = null
                        }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus meja", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (bill == null) {
                        Text("Meja ini sedang kosong. Buka bill baru dan pilih menu.")
                    } else {
                        Text(
                            "Total ${Formatters.formatRupiah(bill.grandTotal)} • Dibayar ${Formatters.formatRupiah(bill.paidAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Sisa ${Formatters.formatRupiah(bill.remainingAmount)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        HorizontalDivider()
                        bill.parseItems().forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${line.qty}x ${line.menuName}${if (line.paidQty > 0) " (lunas ${line.paidQty})" else ""}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        Formatters.formatRupiah(line.lineTotal),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    selectedTable = null
                                    onRequestRemoveItem(bill, line)
                                }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Hapus item", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    selectedTable = null
                                    showMoveDialogFor = tbl to bill
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pindah")
                            }
                            OutlinedButton(
                                onClick = {
                                    selectedTable = null
                                    showMergeDialogFor = bill
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Gabung")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onPrintKitchenTicketForBill(bill) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Dapur")
                            }
                            OutlinedButton(
                                onClick = {
                                    val msg = buildString {
                                        appendLine("Bill ${bill.tableName} (${bill.queueNumber})")
                                        bill.parseItems().forEach {
                                            appendLine("${it.qty}x ${it.menuName} - ${Formatters.formatRupiah(it.lineTotal)}")
                                        }
                                        appendLine("Sisa: ${Formatters.formatRupiah(bill.remainingAmount)}")
                                    }
                                    KitchenTicketPrinter.openWhatsAppDirectChat(context, bill.customerPhone, msg)
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("WA")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    selectedTable = null
                                    onRequestCancelBill(bill)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text("Batal Bill")
                            }
                            Button(
                                onClick = {
                                    selectedTable = null
                                    showPayDialogFor = bill
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("bill_pay_open")
                            ) {
                                Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Bayar")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAddMenuDialogFor = tbl to bill
                        selectedTable = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("bill_add_menu_button")
                ) {
                    Text(if (bill == null) "Buka Bill" else "+ Tambah Menu")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedTable = null }) { Text("Tutup") }
            }
        )
    }

    showAddMenuDialogFor?.let { (tbl, existingBill) ->
        AddMenuToBillDialog(
            tableName = tbl.name,
            menus = menus.filter { it.available },
            initialCustomerName = existingBill?.customerName.orEmpty(),
            initialPhone = existingBill?.customerPhone.orEmpty(),
            onDismiss = { showAddMenuDialogFor = null },
            onConfirm = { items, customer, phone, note, sendKitchen ->
                onOpenOrAddItems(tbl, existingBill, items, customer, phone, note, sendKitchen)
                showAddMenuDialogFor = null
            }
        )
    }

    showMoveDialogFor?.let { (fromTable, bill) ->
        val emptyTables = tables.filter { !it.isOccupied && it.id != fromTable.id }
        AlertDialog(
            onDismissRequest = { showMoveDialogFor = null },
            title = { Text("Pindah ${fromTable.name} ke...") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (emptyTables.isEmpty()) {
                        Text("Tidak ada meja kosong tersedia.")
                    } else {
                        emptyTables.forEach { target ->
                            OutlinedButton(
                                onClick = {
                                    onMoveBill(bill, fromTable, target)
                                    showMoveDialogFor = null
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(target.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showMoveDialogFor = null }) { Text("Batal") } }
        )
    }

    showMergeDialogFor?.let { primary ->
        val others = openBills.filter { it.id != primary.id }
        AlertDialog(
            onDismissRequest = { showMergeDialogFor = null },
            title = { Text("Gabung Bill ke ${primary.tableName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (others.isEmpty()) {
                        Text("Belum ada bill terbuka lain untuk digabung.")
                    } else {
                        others.forEach { sec ->
                            OutlinedButton(
                                onClick = {
                                    onMergeBills(primary, sec)
                                    showMergeDialogFor = null
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("${sec.tableName} (${sec.queueNumber}) • ${Formatters.formatRupiah(sec.remainingAmount)}")
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showMergeDialogFor = null }) { Text("Batal") } }
        )
    }

    showPayDialogFor?.let { bill ->
        PayOpenBillDialog(
            bill = bill,
            onDismiss = { showPayDialogFor = null },
            onPay = { method, amount, qtyMap ->
                onPayBill(bill, method, amount, qtyMap)
                showPayDialogFor = null
            }
        )
    }
}

@Composable
private fun AddMenuToBillDialog(
    tableName: String,
    menus: List<MenuItem>,
    initialCustomerName: String,
    initialPhone: String,
    onDismiss: () -> Unit,
    onConfirm: (List<OrderItemLine>, String, String, String, Boolean) -> Unit
) {
    val qtyMap = remember { mutableStateMapOf<String, Int>() }
    var customerName by remember { mutableStateOf(initialCustomerName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Menu • $tableName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Nama Pelanggan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("No. HP / WhatsApp (opsional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan Dapur (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier.heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(menus, key = { it.id }) { menu ->
                        val q = qtyMap[menu.id] ?: 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(menu.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text(Formatters.formatRupiah(menu.sellPrice), style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { if (q > 0) qtyMap[menu.id] = q - 1 }) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Kurang")
                            }
                            Text("$q", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            IconButton(onClick = { qtyMap[menu.id] = q + 1 }) {
                                Icon(Icons.Outlined.Add, contentDescription = "Tambah")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val selected = menus.mapNotNull { menu ->
                        val q = qtyMap[menu.id] ?: 0
                        if (q > 0) {
                            OrderItemLine(
                                cartKey = menu.id,
                                menuId = menu.id,
                                menuName = menu.name,
                                category = menu.category,
                                qty = q,
                                unitSellPrice = menu.sellPrice
                            )
                        } else null
                    }
                    if (selected.isNotEmpty()) {
                        onConfirm(selected, customerName, phone, note, true)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Simpan & Kirim Dapur") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun PayOpenBillDialog(
    bill: OpenBill,
    onDismiss: () -> Unit,
    onPay: (PaymentMethod, Long, Map<String, Int>?) -> Unit
) {
    var mode by remember { mutableStateOf("FULL") } // FULL, SPLIT_PERSON, BY_ITEM
    var method by remember { mutableStateOf(PaymentMethod.TUNAI) }
    var peopleCount by remember { mutableIntStateOf(2) }
    val itemQty = remember { mutableStateMapOf<String, Int>() }
    val items = remember(bill) { bill.parseItems().filter { it.remainingQty > 0 } }

    val splitShare = remember(bill.remainingAmount, peopleCount) {
        OpenBillPlanner.computeSplitPerPerson(bill.remainingAmount, peopleCount).firstOrNull() ?: bill.remainingAmount
    }
    val itemPayTotal = remember(items, itemQty.toMap()) {
        items.sumOf { line -> line.effectiveUnitPrice * (itemQty[line.lineId] ?: 0) }
    }
    val amountNow = when (mode) {
        "SPLIT_PERSON" -> splitShare
        "BY_ITEM" -> itemPayTotal
        else -> bill.remainingAmount
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bayar Bill ${bill.tableName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = mode == "FULL",
                        onClick = { mode = "FULL" },
                        label = { Text("Penuh") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = mode == "SPLIT_PERSON",
                        onClick = { mode = "SPLIT_PERSON" },
                        label = { Text("Per Orang") },
                        leadingIcon = { Icon(Icons.Outlined.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = mode == "BY_ITEM",
                        onClick = { mode = "BY_ITEM" },
                        label = { Text("Per Menu") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }

                if (mode == "SPLIT_PERSON") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Bagi orang:")
                        IconButton(onClick = { if (peopleCount > 2) peopleCount-- }) {
                            Icon(Icons.Outlined.Remove, contentDescription = "Kurangi orang")
                        }
                        Text("$peopleCount", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        IconButton(onClick = { if (peopleCount < 20) peopleCount++ }) {
                            Icon(Icons.Outlined.Add, contentDescription = "Tambah orang")
                        }
                    }
                    Text(
                        "Tagihan 1 orang: ${Formatters.formatRupiah(splitShare)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (mode == "BY_ITEM") {
                    items.forEach { line ->
                        val q = itemQty[line.lineId] ?: 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(line.menuName, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Sisa ${line.remainingQty} • ${Formatters.formatRupiah(line.effectiveUnitPrice)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = { if (q > 0) itemQty[line.lineId] = q - 1 }) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Kurang")
                            }
                            Text("$q")
                            IconButton(onClick = { if (q < line.remainingQty) itemQty[line.lineId] = q + 1 }) {
                                Icon(Icons.Outlined.Add, contentDescription = "Tambah")
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(PaymentMethod.TUNAI, PaymentMethod.QRIS, PaymentMethod.TRANSFER).forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Text(
                    "Bayar sekarang: ${Formatters.formatRupiah(amountNow)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val map = if (mode == "BY_ITEM") itemQty.filterValues { it > 0 }.toMap() else null
                    onPay(method, amountNow, map)
                },
                enabled = amountNow > 0L,
                modifier = Modifier.heightIn(min = 48.dp).testTag("bill_confirm_pay")
            ) { Text("Bayar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

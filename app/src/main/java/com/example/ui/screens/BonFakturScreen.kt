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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Cabang
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.InvoiceBankSettings
import com.example.model.InvoiceItem
import com.example.model.InvoiceRecord
import com.example.model.InvoiceStatus
import com.example.model.MenuItem
import com.example.model.PaymentMethod
import com.example.model.UserRole
import com.example.ui.components.BonBankSettingsDialog
import com.example.ui.components.BonFormEditor
import com.example.ui.components.BonPreviewDialog
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters

private enum class BonFilterStatus(val label: String) {
    SEMUA("Semua"),
    BELUM_LUNAS("Belum Lunas"),
    LUNAS("Lunas")
}

@Composable
fun BonFakturScreen(
    userRole: UserRole,
    isStaffModeActive: Boolean,
    branchLabel: String,
    cabang: Cabang?,
    invoices: List<InvoiceRecord>,
    debts: List<DebtRecord>,
    menus: List<MenuItem>,
    bankSettings: InvoiceBankSettings,
    suggestedInvoiceNumber: String,
    pendingPrefillDraft: InvoiceRecord?,
    onConsumePrefillDraft: () -> Unit,
    isSaving: Boolean,
    onSaveInvoice: (
        existing: InvoiceRecord?,
        invoiceNumber: String,
        dateKey: String,
        customerName: String,
        customerAddress: String,
        items: List<InvoiceItem>,
        discountAmount: Long,
        note: String,
        showBankBox: Boolean,
        status: InvoiceStatus,
        paymentMethod: PaymentMethod,
        dueDateKey: String,
        sourceOrderId: String,
        onSaved: (InvoiceRecord) -> Unit
    ) -> Unit,
    onMarkSettled: (InvoiceRecord, PaymentMethod) -> Unit,
    onDeleteInvoice: (InvoiceRecord) -> Unit,
    onSaveBankSettings: (
        bankName: String,
        accountNumber: String,
        accountOwner: String,
        ownerSignatureBase64: String,
        ownerSignatureLabel: String,
        ownerSignatureScale: Float,
        ownerSignatureOffsetX: Float,
        ownerSignatureOffsetY: Float,
        ownerSignatureRotation: Float,
        onSuccess: () -> Unit
    ) -> Unit,
    onRefreshNumber: () -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val canManageList = (userRole == UserRole.CEO || userRole == UserRole.OWNER) && !isStaffModeActive

    var showForm by remember(canManageList) { mutableStateOf(!canManageList) }
    var editingDraft by remember { mutableStateOf<InvoiceRecord?>(null) }
    var isEditingExisting by remember { mutableStateOf(false) }

    var previewTarget by remember { mutableStateOf<Pair<InvoiceRecord, Boolean>?>(null) }
    var showBankDialog by remember { mutableStateOf(false) }
    var settleTarget by remember { mutableStateOf<InvoiceRecord?>(null) }
    var settleMethod by remember { mutableStateOf(PaymentMethod.TRANSFER) }
    var deleteTarget by remember { mutableStateOf<InvoiceRecord?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(BonFilterStatus.SEMUA) }
    val visibleInvoiceLimit = remember(searchQuery, statusFilter) {
        androidx.compose.runtime.mutableIntStateOf(30)
    }

    LaunchedEffect(Unit) {
        onRefreshNumber()
    }

    LaunchedEffect(pendingPrefillDraft) {
        if (pendingPrefillDraft != null) {
            editingDraft = pendingPrefillDraft
            isEditingExisting = false
            showForm = true
            onConsumePrefillDraft()
        }
    }

    val savedCustomers = remember(invoices, debts) {
        buildSet {
            invoices.forEach { if (it.customerName.isNotBlank()) add(it.customerName.trim()) }
            debts.filter { it.debtKind == DebtKind.PIUTANG_PELANGGAN }.forEach {
                if (it.personName.isNotBlank()) add(it.personName.trim())
            }
        }.sorted()
    }

    val filteredInvoices = remember(invoices, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase()
        invoices.filter { inv ->
            val statusOk = when (statusFilter) {
                BonFilterStatus.SEMUA -> true
                BonFilterStatus.LUNAS -> inv.isSettled
                BonFilterStatus.BELUM_LUNAS -> !inv.isSettled
            }
            val queryOk = q.isBlank() ||
                inv.invoiceNumber.lowercase().contains(q) ||
                inv.customerName.lowercase().contains(q) ||
                inv.dateKey.contains(q)
            statusOk && queryOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header actions (Bon Kosong + Rekening)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        previewTarget = InvoiceRecord(
                            invoiceNumber = suggestedInvoiceNumber,
                            dateKey = Formatters.todayDateKey(),
                            showBankBox = true
                        ) to true
                    },
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("bon_kosong_button")
                ) {
                    Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bon Kosong", maxLines = 1)
                }
                if (canManageList) {
                    OutlinedButton(
                        onClick = { showBankDialog = true },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_bank_settings_button")
                    ) {
                        Icon(Icons.Outlined.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rekening & TTD", maxLines = 1)
                    }
                }
            }
        }

        // CEO/Owner mode switch: Daftar Bon / Buat Bon
        if (canManageList) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !showForm,
                        onClick = {
                            showForm = false
                            editingDraft = null
                            isEditingExisting = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("bon_tab_list")
                    ) {
                        Text("Daftar Bon (${invoices.size})")
                    }
                    SegmentedButton(
                        selected = showForm,
                        onClick = {
                            editingDraft = null
                            isEditingExisting = false
                            showForm = true
                            onRefreshNumber()
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("bon_tab_form")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Buat Bon")
                    }
                }
            }
        }

        if (showForm || !canManageList) {
            item {
                BonFormEditor(
                    userRole = userRole,
                    isStaffModeActive = isStaffModeActive,
                    initialDraft = editingDraft,
                    isEditingExisting = isEditingExisting,
                    defaultInvoiceNumber = suggestedInvoiceNumber,
                    savedCustomers = savedCustomers,
                    menus = menus,
                    isSaving = isSaving,
                    onPreviewOnly = { draft -> previewTarget = draft to false },
                    onSave = { existing, invNum, dKey, cust, addr, items, disc, note, showBank, st, pm, due, srcOrder ->
                        onSaveInvoice(
                            existing, invNum, dKey, cust, addr, items, disc, note, showBank, st, pm, due, srcOrder
                        ) { saved ->
                            previewTarget = saved to false
                            editingDraft = null
                            isEditingExisting = false
                            if (canManageList) showForm = false
                        }
                    },
                    onCancelEdit = if (canManageList) {
                        {
                            editingDraft = null
                            isEditingExisting = false
                            showForm = false
                        }
                    } else null
                )
            }
        } else {
            // Search & Filter bar
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari nomor bon, pelanggan, tanggal...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bon_search_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BonFilterStatus.entries.forEach { fs ->
                            FilterChip(
                                selected = statusFilter == fs,
                                onClick = { statusFilter = fs },
                                label = { Text(fs.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = PutihBersih
                                ),
                                modifier = Modifier.testTag("bon_filter_${fs.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredInvoices.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = if (invoices.isEmpty()) "Belum ada Bon tersimpan" else "Tidak ada Bon yang cocok",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Tekan \"Buat Bon\" untuk membuat nota atau faktur baru.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val pageInvoices = filteredInvoices.take(visibleInvoiceLimit.intValue)
                val remaining = (filteredInvoices.size - pageInvoices.size).coerceAtLeast(0)
                items(pageInvoices, key = { it.id }) { inv ->
                    InvoiceListCard(
                        invoice = inv,
                        onPreview = { previewTarget = inv to false },
                        onEdit = {
                            editingDraft = inv
                            isEditingExisting = true
                            showForm = true
                        },
                        onDuplicate = {
                            editingDraft = inv.copy(
                                id = "",
                                invoiceNumber = suggestedInvoiceNumber,
                                dateKey = Formatters.todayDateKey(),
                                status = InvoiceStatus.BELUM_LUNAS.value,
                                paymentMethod = "",
                                linkedDebtId = "",
                                linkedTransactionId = "",
                                sourceOrderId = "",
                                settledAtMillis = 0L
                            )
                            isEditingExisting = false
                            showForm = true
                        },
                        onMarkSettled = {
                            settleMethod = PaymentMethod.TRANSFER
                            settleTarget = inv
                        },
                        onDelete = { deleteTarget = inv }
                    )
                }
                if (remaining > 0) {
                    item(key = "load_more_invoices") {
                        OutlinedButton(
                            onClick = { visibleInvoiceLimit.intValue += 30 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("load_more_invoices_button")
                        ) {
                            Text("Muat Lebih Banyak ($remaining lagi)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    previewTarget?.let { (inv, blank) ->
        BonPreviewDialog(
            invoice = inv,
            bankSettings = bankSettings,
            cabang = cabang,
            menus = menus,
            initialBlankTemplate = blank,
            onSaveChanges = { updatedInv, updatedBank, saveBankDefaults ->
                val isExistingSaved = updatedInv.id.isNotBlank() && invoices.any { it.id == updatedInv.id }
                val validItems = updatedInv.parseItems().filter { it.name.isNotBlank() && it.safeQty > 0 }
                if (!blank && updatedInv.customerName.isNotBlank() && validItems.isNotEmpty()) {
                    onSaveInvoice(
                        updatedInv,
                        updatedInv.invoiceNumber,
                        updatedInv.dateKey,
                        updatedInv.customerName.trim(),
                        updatedInv.customerAddress,
                        validItems,
                        updatedInv.discountAmount,
                        "",
                        updatedInv.showBankBox,
                        updatedInv.statusEnum,
                        when (updatedInv.paymentMethod) {
                            PaymentMethod.QRIS.label -> PaymentMethod.QRIS
                            PaymentMethod.TRANSFER.label -> PaymentMethod.TRANSFER
                            else -> PaymentMethod.TUNAI
                        },
                        updatedInv.dueDateKey,
                        updatedInv.sourceOrderId
                    ) { saved ->
                        previewTarget = saved to false
                    }
                } else if (!blank && !isExistingSaved) {
                    editingDraft = updatedInv
                    previewTarget = updatedInv to false
                }
                if (saveBankDefaults) {
                    onSaveBankSettings(
                        updatedBank.bankName,
                        updatedBank.accountNumber,
                        updatedBank.accountOwner,
                        updatedBank.ownerSignatureBase64,
                        updatedBank.ownerSignatureLabel,
                        updatedBank.ownerSignatureScale,
                        updatedBank.ownerSignatureOffsetX,
                        updatedBank.ownerSignatureOffsetY,
                        updatedBank.ownerSignatureRotation
                    ) {}
                }
            },
            onFeedback = onFeedback,
            onDismiss = { previewTarget = null }
        )
    }

    if (showBankDialog) {
        BonBankSettingsDialog(
            branchLabel = branchLabel,
            current = bankSettings,
            isSaving = isSaving,
            onSave = { name, num, owner, sigBase64, sigLabel, sigScale, sigOx, sigOy, sigRot ->
                onSaveBankSettings(name, num, owner, sigBase64, sigLabel, sigScale, sigOx, sigOy, sigRot) { showBankDialog = false }
            },
            onDismiss = { showBankDialog = false }
        )
    }

    settleTarget?.let { inv ->
        AlertDialog(
            onDismissRequest = { settleTarget = null },
            title = { Text("Tandai Bon Lunas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${inv.invoiceNumber} • ${inv.customerName}\nTotal: ${Formatters.formatRupiah(inv.totalAmount)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = "Pilih dompet penerima. Pemasukan akan otomatis dicatat 1x ke kategori Pesanan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(PaymentMethod.TUNAI, PaymentMethod.QRIS, PaymentMethod.TRANSFER).forEach { pm ->
                            FilterChip(
                                selected = settleMethod == pm,
                                onClick = { settleMethod = pm },
                                label = { Text(pm.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMarkSettled(inv, settleMethod)
                        settleTarget = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Konfirmasi Lunas") }
            },
            dismissButton = {
                TextButton(onClick = { settleTarget = null }) { Text("Batal") }
            }
        )
    }

    deleteTarget?.let { inv ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Bon?") },
            text = {
                Text("Bon ${inv.invoiceNumber} (${inv.customerName}) akan dihapus permanen.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInvoice(inv)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.expense),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun InvoiceListCard(
    invoice: InvoiceRecord,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMarkSettled: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalWarungColors.current
    val badgeColor = if (invoice.isSettled) palette.incomeText else palette.expenseText
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bon_card_${invoice.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = invoice.invoiceNumber,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = invoice.customerName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = buildList {
                            add(Formatters.formatDateIndonesian(invoice.dateKey))
                            if (invoice.isSettled && invoice.paymentMethod.isNotBlank()) add(invoice.paymentMethod)
                            else if (invoice.dueDateKey.isNotBlank()) add("Tempo ${Formatters.formatDateIndonesian(invoice.dueDateKey)}")
                        }.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.formatRupiah(invoice.totalAmount),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        color = badgeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = invoice.statusEnum.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPreview,
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Unduh")
                }
                if (!invoice.isSettled) {
                    Button(
                        onClick = onMarkSettled,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Lunas")
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Ubah Bon", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDuplicate, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplikat Bon", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Hapus Bon",
                        tint = palette.expenseText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

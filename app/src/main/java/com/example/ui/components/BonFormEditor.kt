package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.InvoiceItem
import com.example.model.InvoiceItemsCodec
import com.example.model.InvoiceRecord
import com.example.model.InvoiceStatus
import com.example.model.MenuItem
import com.example.model.PaymentMethod
import com.example.model.UserRole
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters
import java.util.Calendar
import java.util.Locale

private class EditableBonRow(
    name: String = "",
    qtyText: String = "1",
    priceDigits: String = "",
    menuId: String = ""
) {
    var name by mutableStateOf(name)
    var qtyText by mutableStateOf(qtyText)
    var priceDigits by mutableStateOf(priceDigits)
    var menuId by mutableStateOf(menuId)

    fun toInvoiceItem(): InvoiceItem = InvoiceItem(
        name = name.trim(),
        qty = qtyText.filter { it.isDigit() }.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        unitPrice = priceDigits.filter { it.isDigit() }.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        menuId = menuId
    )
}

@Composable
fun BonFormEditor(
    userRole: UserRole,
    isStaffModeActive: Boolean,
    initialDraft: InvoiceRecord?,
    isEditingExisting: Boolean,
    defaultInvoiceNumber: String,
    savedCustomers: List<String>,
    menus: List<MenuItem>,
    isSaving: Boolean,
    onPreviewOnly: (InvoiceRecord) -> Unit,
    onSave: (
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
        sourceOrderId: String
    ) -> Unit,
    onCancelEdit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val formKey = initialDraft?.id ?: defaultInvoiceNumber

    var dateKey by remember(formKey) {
        mutableStateOf(initialDraft?.dateKey?.ifBlank { Formatters.todayDateKey() } ?: Formatters.todayDateKey())
    }
    var invoiceNumber by remember(formKey, defaultInvoiceNumber) {
        mutableStateOf(initialDraft?.invoiceNumber?.ifBlank { defaultInvoiceNumber } ?: defaultInvoiceNumber)
    }
    var customerName by remember(formKey) { mutableStateOf(initialDraft?.customerName.orEmpty()) }
    var customerAddress by remember(formKey) { mutableStateOf(initialDraft?.customerAddress.orEmpty()) }
    var discountDigits by remember(formKey) {
        mutableStateOf(initialDraft?.discountAmount?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var note by remember(formKey) { mutableStateOf(initialDraft?.note.orEmpty()) }
    var showBankBox by remember(formKey) { mutableStateOf(initialDraft?.showBankBox ?: true) }
    var status by remember(formKey) { mutableStateOf(initialDraft?.statusEnum ?: InvoiceStatus.BELUM_LUNAS) }
    var paymentMethod by remember(formKey) {
        mutableStateOf(
            when (initialDraft?.paymentMethod) {
                PaymentMethod.QRIS.label -> PaymentMethod.QRIS
                PaymentMethod.TRANSFER.label -> PaymentMethod.TRANSFER
                else -> PaymentMethod.TUNAI
            }
        )
    }
    var dueDateKey by remember(formKey) { mutableStateOf(initialDraft?.dueDateKey.orEmpty()) }
    var errorMsg by remember(formKey) { mutableStateOf<String?>(null) }

    val rows = remember(formKey) {
        val parsed = initialDraft?.parseItems().orEmpty()
        mutableStateListOf<EditableBonRow>().apply {
            if (parsed.isEmpty()) {
                add(EditableBonRow())
            } else {
                parsed.forEach {
                    add(
                        EditableBonRow(
                            name = it.name,
                            qtyText = it.safeQty.coerceAtLeast(1).toString(),
                            priceDigits = if (it.safeUnitPrice > 0L) it.safeUnitPrice.toString() else "",
                            menuId = it.menuId
                        )
                    )
                }
            }
        }
    }

    var showCustomerPicker by remember { mutableStateOf(false) }
    var menuPickerTargetIndex by remember { mutableStateOf<Int?>(null) }

    val computedItems = rows.map { it.toInvoiceItem() }
    val discountLong = discountDigits.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val (subtotal, total) = InvoiceRecord.calculateTotals(computedItems, discountLong)
    val isCeoOrOwner = (userRole == UserRole.CEO || userRole == UserRole.OWNER) && !isStaffModeActive

    fun buildPreviewRecord(): InvoiceRecord = InvoiceRecord(
        id = initialDraft?.id.orEmpty(),
        invoiceNumber = invoiceNumber.trim().ifBlank { defaultInvoiceNumber },
        dateKey = dateKey,
        customerName = customerName.trim().ifBlank { "Pelanggan" },
        customerAddress = customerAddress.trim(),
        itemsJson = InvoiceItemsCodec.encode(computedItems.filter { it.name.isNotBlank() }),
        subtotal = subtotal,
        discountAmount = discountLong.coerceIn(0L, subtotal),
        totalAmount = total,
        note = note.trim(),
        showBankBox = showBankBox,
        status = status.value,
        paymentMethod = if (status == InvoiceStatus.LUNAS) paymentMethod.label else "",
        dueDateKey = if (status == InvoiceStatus.BELUM_LUNAS) dueDateKey else "",
        sourceOrderId = initialDraft?.sourceOrderId.orEmpty()
    )

    fun openDatePicker(initialKey: String, onPicked: (String) -> Unit) {
        val cal = Calendar.getInstance()
        val parts = initialKey.split("-")
        if (parts.size == 3) {
            cal.set(
                parts[0].toIntOrNull() ?: cal.get(Calendar.YEAR),
                (parts[1].toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1,
                parts[2].toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
            )
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                onPicked(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Card: Info Pelanggan & Nomor Order
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isEditingExisting) "Ubah Bon / Faktur" else "Form Buat Bon",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { openDatePicker(dateKey) { dateKey = it } },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("bon_date_picker_button")
                    ) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(Formatters.formatDateIndonesian(dateKey), maxLines = 1)
                    }
                    OutlinedTextField(
                        value = invoiceNumber,
                        onValueChange = { if (it.length <= 50) invoiceNumber = it },
                        label = { Text("Faktur / No. Order") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("bon_number_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { if (it.length <= 80) customerName = it; errorMsg = null },
                        label = { Text("Kepada (Nama Pelanggan)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bon_customer_input")
                    )
                    if (savedCustomers.isNotEmpty()) {
                        IconButton(
                            onClick = { showCustomerPicker = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("bon_pick_customer_button")
                        ) {
                            Icon(Icons.Outlined.PersonSearch, contentDescription = "Pilih pelanggan tersimpan")
                        }
                    }
                }

                OutlinedTextField(
                    value = customerAddress,
                    onValueChange = { if (it.length <= 160) customerAddress = it },
                    label = { Text("Alamat / Keterangan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bon_address_input")
                )
            }
        }

        // Card: Daftar Barang
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daftar Barang (${rows.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedButton(
                        onClick = { rows.add(EditableBonRow()) },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("bon_add_row_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Baris")
                    }
                }

                rows.forEachIndexed { index, row ->
                    val lineItem = row.toInvoiceItem()
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${index + 1}.",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.width(22.dp)
                                )
                                OutlinedTextField(
                                    value = row.name,
                                    onValueChange = { row.name = it; errorMsg = null },
                                    label = { Text("Nama Barang") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("bon_item_name_$index")
                                )
                                if (menus.isNotEmpty()) {
                                    IconButton(
                                        onClick = { menuPickerTargetIndex = index },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.RestaurantMenu,
                                            contentDescription = "Pilih dari Menu Produk",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        if (rows.size > 1) rows.removeAt(index)
                                        else {
                                            row.name = ""
                                            row.qtyText = "1"
                                            row.priceDigits = ""
                                            row.menuId = ""
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus baris",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = row.qtyText,
                                    onValueChange = { input ->
                                        row.qtyText = input.filter { it.isDigit() }.take(5)
                                    },
                                    label = { Text("Jumlah") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.35f)
                                        .testTag("bon_item_qty_$index")
                                )
                                OutlinedTextField(
                                    value = row.priceDigits,
                                    onValueChange = { input ->
                                        row.priceDigits = input.filter { it.isDigit() }.take(11)
                                    },
                                    label = { Text("@ Harga") },
                                    prefix = { Text("Rp ") },
                                    visualTransformation = RupiahVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.65f)
                                        .testTag("bon_item_price_$index")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = "Harga: ${Formatters.formatRupiah(lineItem.lineTotal)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = discountDigits,
                        onValueChange = { discountDigits = it.filter { c -> c.isDigit() }.take(11) },
                        label = { Text("Diskon (Opsional)") },
                        prefix = { Text("Rp ") },
                        visualTransformation = RupiahVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bon_discount_input")
                    )
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.weight(1f).padding(top = 6.dp)
                    ) {
                        Text(
                            text = "Subtotal: ${Formatters.formatRupiah(subtotal)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Total: ${Formatters.formatRupiah(total)}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("bon_total_text")
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 300) note = it },
                    label = { Text("Catatan (Opsional)") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bon_note_input")
                )
            }
        }

        // Card: Status Pembayaran & Kotak Rekening
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Status Pembayaran", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InvoiceStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = PutihBersih
                            ),
                            modifier = Modifier.testTag("bon_status_${st.name.lowercase()}")
                        )
                    }
                }
                if (status == InvoiceStatus.LUNAS) {
                    Text(
                        text = if (isCeoOrOwner) "Pemasukan dicatat ke kategori Pesanan:" else "Metode pembayaran:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(PaymentMethod.TUNAI, PaymentMethod.QRIS, PaymentMethod.TRANSFER).forEach { pm ->
                            FilterChip(
                                selected = paymentMethod == pm,
                                onClick = { paymentMethod = pm },
                                label = { Text(pm.label) }
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (isCeoOrOwner) {
                            "Otomatis masuk ke Kasbon & Utang (Piutang Pelanggan). Pemasukan baru dicatat saat ditandai Lunas."
                        } else {
                            "Bon disimpan sebagai Belum Lunas."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            openDatePicker(dueDateKey.ifBlank { dateKey }) { dueDateKey = it }
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (dueDateKey.isBlank()) "Jatuh Tempo (Opsional)"
                            else "Tempo: ${Formatters.formatDateIndonesian(dueDateKey)}"
                        )
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tampilkan kotak rekening", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Menampilkan nama bank, nomor rekening & a/n pada hasil unduh/cetak",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = showBankBox,
                        onCheckedChange = { showBankBox = it },
                        modifier = Modifier.testTag("bon_show_bank_switch")
                    )
                }
            }
        }

        if (!errorMsg.isNullOrBlank()) {
            Text(
                text = errorMsg!!,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onPreviewOnly(buildPreviewRecord()) },
                colors = secondaryOutlinedColors(),
                border = secondaryOutlinedBorder(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(0.9f)
                    .heightIn(min = 50.dp)
                    .testTag("bon_preview_button")
            ) {
                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pratinjau")
            }
            Button(
                enabled = !isSaving,
                onClick = {
                    val validItems = computedItems.filter { it.name.isNotBlank() && it.safeQty > 0 }
                    when {
                        customerName.isBlank() -> errorMsg = "Nama pelanggan wajib diisi."
                        validItems.isEmpty() -> errorMsg = "Isi minimal 1 barang dengan jumlah minimal 1."
                        else -> {
                            errorMsg = null
                            onSave(
                                if (isEditingExisting) initialDraft else null,
                                invoiceNumber.trim().ifBlank { defaultInvoiceNumber },
                                dateKey,
                                customerName.trim(),
                                customerAddress.trim(),
                                validItems,
                                discountLong,
                                note.trim(),
                                showBankBox,
                                status,
                                paymentMethod,
                                dueDateKey,
                                initialDraft?.sourceOrderId.orEmpty()
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 50.dp)
                    .testTag("bon_save_button")
            ) {
                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    when {
                        isSaving -> "Menyimpan..."
                        isEditingExisting -> "Simpan Perubahan"
                        else -> "Simpan & Unduh Bon"
                    }
                )
            }
        }

        if (onCancelEdit != null) {
            TextButton(
                onClick = onCancelEdit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showCustomerPicker) {
        AlertDialog(
            onDismissRequest = { showCustomerPicker = false },
            title = { Text("Pilih Pelanggan Tersimpan") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(savedCustomers) { name ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    customerName = name
                                    errorMsg = null
                                    showCustomerPicker = false
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp)
                        ) {
                            Text(name, style = MaterialTheme.typography.bodyLarge)
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomerPicker = false }) { Text("Tutup") }
            }
        )
    }

    menuPickerTargetIndex?.let { rowIdx ->
        val activeMenus = remember(menus) { menus.filter { it.available }.sortedBy { it.name.lowercase() } }
        AlertDialog(
            onDismissRequest = { menuPickerTargetIndex = null },
            title = { Text("Pilih Menu Produk") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(activeMenus, key = { it.id }) { menu ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    rows.getOrNull(rowIdx)?.let { r ->
                                        r.name = menu.name
                                        r.priceDigits = menu.sellPrice.toString()
                                        r.menuId = menu.id
                                    }
                                    menuPickerTargetIndex = null
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(menu.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text(
                                Formatters.formatRupiah(menu.sellPrice),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { menuPickerTargetIndex = null }) { Text("Tutup") }
            }
        )
    }
}

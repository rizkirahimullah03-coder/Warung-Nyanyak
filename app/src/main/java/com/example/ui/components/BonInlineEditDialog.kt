package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.model.InvoiceBankSettings
import com.example.model.InvoiceItem
import com.example.model.InvoiceItemsCodec
import com.example.model.InvoiceRecord
import com.example.model.MenuItem
import com.example.util.BonEditableField
import com.example.util.Formatters
import java.util.Calendar

/**
 * Pure helper to apply an inline preview edit to an InvoiceRecord and immediately
 * recalculate subtotal and grand total.
 */
object BonPreviewEditHelper {
    fun updateItem(
        invoice: InvoiceRecord,
        rowIndex: Int,
        updater: (InvoiceItem) -> InvoiceItem
    ): InvoiceRecord {
        val list = invoice.parseItems().toMutableList()
        while (list.size <= rowIndex) {
            list.add(InvoiceItem(name = "", qty = 1, unitPrice = 0L))
        }
        val updated = updater(list[rowIndex])
        list[rowIndex] = updated
        val nonEmpty = list.filterIndexed { i, item -> i == rowIndex || item.name.isNotBlank() || item.safeUnitPrice > 0L }
        val calcList = list.filter { it.name.isNotBlank() && it.safeQty > 0 }
        val (subtotal, total) = InvoiceRecord.calculateTotals(calcList, invoice.discountAmount)
        return invoice.copy(
            itemsJson = InvoiceItemsCodec.encode(nonEmpty),
            subtotal = subtotal,
            discountAmount = invoice.discountAmount.coerceIn(0L, subtotal),
            totalAmount = total
        )
    }

    fun updateDiscount(invoice: InvoiceRecord, newDiscount: Long): InvoiceRecord {
        val calcList = invoice.parseItems().filter { it.name.isNotBlank() && it.safeQty > 0 }
        val (subtotal, total) = InvoiceRecord.calculateTotals(calcList, newDiscount)
        return invoice.copy(
            subtotal = subtotal,
            discountAmount = newDiscount.coerceIn(0L, subtotal),
            totalAmount = total
        )
    }
}

@Composable
fun BonInlineEditDialog(
    field: BonEditableField,
    invoice: InvoiceRecord,
    bank: InvoiceBankSettings,
    menus: List<MenuItem>,
    onInvoiceUpdated: (InvoiceRecord) -> Unit,
    onBankUpdated: (InvoiceBankSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    when (field) {
        BonEditableField.Date -> {
            val parts = invoice.dateKey.split("-")
            val initY = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
            val initM = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
            val initD = parts.getOrNull(2)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
            var shown by remember(field) { mutableStateOf(false) }
            if (!shown) {
                shown = true
                DatePickerDialog(
                    context,
                    { _, y, m, d ->
                        val newKey = String.format("%04d-%02d-%02d", y, m + 1, d)
                        onInvoiceUpdated(invoice.copy(dateKey = newKey))
                        onDismiss()
                    },
                    initY, initM, initD
                ).apply {
                    setOnCancelListener { onDismiss() }
                    setOnDismissListener { onDismiss() }
                    show()
                }
            }
        }

        BonEditableField.CustomerName -> {
            var value by remember(field) { mutableStateOf(invoice.customerName) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ubah Nama Pelanggan (Kepada)") },
                text = {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { if (it.length <= 80) value = it },
                        label = { Text("Kepada") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_edit_customer_input")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onInvoiceUpdated(invoice.copy(customerName = value.trim()))
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("preview_edit_confirm_button")
                    ) { Text("Terapkan") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
            )
        }

        BonEditableField.CustomerAddress -> {
            var value by remember(field) { mutableStateOf(invoice.customerAddress) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ubah Alamat / Keterangan") },
                text = {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { if (it.length <= 160) value = it },
                        label = { Text("Alamat / Baris ke-2") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_edit_address_input")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onInvoiceUpdated(invoice.copy(customerAddress = value.trim()))
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Terapkan") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
            )
        }

        BonEditableField.InvoiceNumber -> {
            var value by remember(field) { mutableStateOf(invoice.invoiceNumber) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ubah Nomor Faktur / Order") },
                text = {
                    OutlinedTextField(
                        value = value,
                        onValueChange = { if (it.length <= 50) value = it },
                        label = { Text("Faktur/Nomor Order") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_edit_invoice_num_input")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onInvoiceUpdated(invoice.copy(invoiceNumber = value.trim()))
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Terapkan") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
            )
        }

        is BonEditableField.ItemName -> {
            val currentItem = invoice.parseItems().getOrNull(field.rowIndex) ?: InvoiceItem("", 1, 0L)
            var name by remember(field) { mutableStateOf(currentItem.name) }
            var priceDigits by remember(field) { mutableStateOf(if (currentItem.safeUnitPrice > 0L) currentItem.safeUnitPrice.toString() else "") }
            var showMenuPicker by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ubah Barang Baris ${field.rowIndex + 1}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { if (it.length <= 80) name = it },
                            label = { Text("Nama Barang") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_edit_item_name_input")
                        )
                        OutlinedTextField(
                            value = priceDigits,
                            onValueChange = { priceDigits = it.filter { c -> c.isDigit() }.take(11) },
                            label = { Text("Harga Satuan (@)") },
                            prefix = { Text("Rp ") },
                            visualTransformation = RupiahVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (menus.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showMenuPicker = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Pilih dari Menu Produk")
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val newPrice = priceDigits.toLongOrNull() ?: currentItem.safeUnitPrice
                            val updated = BonPreviewEditHelper.updateItem(invoice, field.rowIndex) { item ->
                                item.copy(
                                    name = name.trim(),
                                    qty = item.safeQty.coerceAtLeast(1),
                                    unitPrice = newPrice.coerceAtLeast(0L)
                                )
                            }
                            onInvoiceUpdated(updated)
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("preview_edit_confirm_button")
                    ) { Text("Terapkan") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
            )

            if (showMenuPicker) {
                val activeMenus = remember(menus) { menus.filter { it.available }.sortedBy { it.name.lowercase() } }
                AlertDialog(
                    onDismissRequest = { showMenuPicker = false },
                    title = { Text("Pilih Menu") },
                    text = {
                        LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                            items(activeMenus, key = { it.id }) { m ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            name = m.name
                                            priceDigits = m.sellPrice.toString()
                                            showMenuPicker = false
                                        }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(m.name, modifier = Modifier.weight(1f))
                                    Text(
                                        Formatters.formatRupiah(m.sellPrice),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showMenuPicker = false }) { Text("Tutup") } }
                )
            }
        }

        is BonEditableField.ItemQty -> {
            val currentItem = invoice.parseItems().getOrNull(field.rowIndex) ?: InvoiceItem("", 1, 0L)
            var qtyDigits by remember(field) { mutableStateOf(currentItem.safeQty.toString()) }
            val previewQty = qtyDigits.toIntOrNull() ?: 0
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ubah Jumlah — ${currentItem.name.ifBlank { "Baris ${field.rowIndex + 1}" }}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = qtyDigits,
                            onValueChange = { qtyDigits = it.filter { c -> c.isDigit() }.take(6) },
                            label = { Text("Jumlah") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_edit_qty_input")
                        )
                        Text(
                            text = "Subtotal baris: ${Formatters.formatRupiah(previewQty.toLong() * currentItem.safeUnitPrice)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val newQty = (qtyDigits.toIntOrNull() ?: 0).coerceAtLeast(0)
                            val updated = BonPreviewEditHelper.updateItem(invoice, field.rowIndex) { item ->
                                item.copy(qty = newQty)
                            }
                            onInvoiceUpdated(updated)
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("preview_edit_confirm_button")
                    ) { Text("Terapkan") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
            )
        }

        is BonEditableField.ItemPrice -> {
            val currentItem = invoice.parseItems().getOrNull(field.rowIndex) ?: InvoiceItem("", 1, 0L)
            var priceDigits by remember(field) { mutableStateOf(if (currentItem.safeUnitPrice > 0L) currentItem.safeUnitPrice.toString() else "") }
            val previewPrice = priceDigits.toLongOrNull() ?: 0L
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ubah Harga Satuan (@) — ${currentItem.name.ifBlank { "Baris ${field.rowIndex + 1}" }}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = priceDigits,
                            onValueChange = { priceDigits = it.filter { c -> c.isDigit() }.take(11) },
                            label = { Text("Harga Satuan (@)") },
                            prefix = { Text("Rp ") },
                            visualTransformation = RupiahVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preview_edit_price_input")
                        )
                        Text(
                            text = "Subtotal baris: ${Formatters.formatRupiah(currentItem.safeQty.toLong() * previewPrice)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val newPrice = (priceDigits.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                            val updated = BonPreviewEditHelper.updateItem(invoice, field.rowIndex) { item ->
                                item.copy(unitPrice = newPrice)
                            }
                            onInvoiceUpdated(updated)
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("preview_edit_confirm_button")
                    ) { Text("Terapkan") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
            )
        }

        BonEditableField.Discount -> {
            var discDigits by remember(field) { mutableStateOf(if (invoice.discountAmount > 0L) invoice.discountAmount.toString() else "") }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ubah Diskon") },
                text = {
                    OutlinedTextField(
                        value = discDigits,
                        onValueChange = { discDigits = it.filter { c -> c.isDigit() }.take(11) },
                        label = { Text("Diskon") },
                        prefix = { Text("Rp ") },
                        visualTransformation = RupiahVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onInvoiceUpdated(BonPreviewEditHelper.updateDiscount(invoice, discDigits.toLongOrNull() ?: 0L))
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Terapkan") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
            )
        }

        BonEditableField.BankBox -> {
            var bName by remember(field) { mutableStateOf(bank.bankName.ifBlank { InvoiceBankSettings.DEFAULT_BANK_NAME }) }
            var bNum by remember(field) { mutableStateOf(bank.accountNumber.ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_NUMBER }) }
            var bOwner by remember(field) { mutableStateOf(bank.accountOwner.ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_OWNER }) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Ubah Info Rekening") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bName,
                            onValueChange = { if (it.length <= 80) bName = it },
                            label = { Text("Nama Bank") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bNum,
                            onValueChange = { if (it.length <= 50) bNum = it },
                            label = { Text("No. Rekening") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bOwner,
                            onValueChange = { if (it.length <= 100) bOwner = it },
                            label = { Text("Atas Nama (a/n)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onBankUpdated(
                                bank.copy(
                                    bankName = bName.trim().ifBlank { InvoiceBankSettings.DEFAULT_BANK_NAME },
                                    accountNumber = bNum.trim().ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_NUMBER },
                                    accountOwner = bOwner.trim().ifBlank { InvoiceBankSettings.DEFAULT_ACCOUNT_OWNER }
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Terapkan") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
            )
        }

        BonEditableField.SignatureArea -> onDismiss()
    }
}

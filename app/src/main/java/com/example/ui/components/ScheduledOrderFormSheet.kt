package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MenuItem
import com.example.model.PaymentMethod
import com.example.model.ScheduledOrder
import com.example.model.ScheduledOrderCalculations
import com.example.model.ScheduledOrderItemLine
import com.example.model.ScheduledOrderType
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduledOrderFormSheet(
    menus: List<MenuItem>,
    existingOrder: ScheduledOrder? = null,
    isSaving: Boolean,
    defaultDateKey: String = ScheduledOrderCalculations.offsetDateKey(Formatters.todayDateKey(), 1),
    onDismiss: () -> Unit,
    onSave: (
        customerName: String,
        customerPhone: String,
        dateKey: String,
        timeSlot: String,
        orderType: ScheduledOrderType,
        deliveryAddress: String,
        items: List<ScheduledOrderItemLine>,
        discountAmount: Long,
        dpAmount: Long,
        dpWallet: PaymentMethod,
        note: String,
        remindMorningH: Boolean,
        remindMorningTime: String,
        remindHMinusOne: Boolean,
        remindHMinusOneTime: String,
        remindBeforeHoursEnabled: Boolean,
        remindBeforeHours: Int
    ) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalWarungColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val key = existingOrder?.id ?: "new"

    var customerName by remember(key) { mutableStateOf(existingOrder?.customerName.orEmpty()) }
    var customerPhone by remember(key) { mutableStateOf(existingOrder?.customerPhone.orEmpty()) }
    var dateKey by remember(key) { mutableStateOf(existingOrder?.dateKey?.ifBlank { defaultDateKey } ?: defaultDateKey) }
    var timeSlot by remember(key) { mutableStateOf(existingOrder?.timeSlot?.ifBlank { "10:00" } ?: "10:00") }
    var orderType by remember(key) { mutableStateOf(existingOrder?.orderTypeEnum ?: ScheduledOrderType.AMBIL) }
    var deliveryAddress by remember(key) { mutableStateOf(existingOrder?.deliveryAddress.orEmpty()) }
    var note by remember(key) { mutableStateOf(existingOrder?.note.orEmpty()) }
    var discountDigits by remember(key) {
        mutableStateOf(existingOrder?.discountAmount?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var dpDigits by remember(key) {
        mutableStateOf(existingOrder?.dpAmount?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var dpWallet by remember(key) {
        mutableStateOf(
            PaymentMethod.fromRaw(existingOrder?.dpWallet ?: PaymentMethod.TUNAI.label).let {
                if (it == PaymentMethod.UANG_LACI) PaymentMethod.TUNAI else it
            }
        )
    }

    var remindMorningH by remember(key) { mutableStateOf(existingOrder?.remindMorningH ?: true) }
    var remindMorningTime by remember(key) { mutableStateOf(existingOrder?.remindMorningTime ?: "07:00") }
    var remindHMinusOne by remember(key) { mutableStateOf(existingOrder?.remindHMinusOne ?: true) }
    var remindHMinusOneTime by remember(key) { mutableStateOf(existingOrder?.remindHMinusOneTime ?: "17:00") }
    var remindBeforeHoursEnabled by remember(key) { mutableStateOf(existingOrder?.remindBeforeHoursEnabled ?: true) }
    var remindBeforeHours by remember(key) { mutableIntStateOf(existingOrder?.remindBeforeHours ?: 2) }

    val items = remember(key) {
        mutableStateListOf<ScheduledOrderItemLine>().apply {
            existingOrder?.items?.let { addAll(it) }
        }
    }
    var manualName by remember(key) { mutableStateOf("") }
    var manualPriceDigits by remember(key) { mutableStateOf("") }
    var formError by remember(key) { mutableStateOf<String?>(null) }

    val discountAmount = discountDigits.toLongOrNull() ?: 0L
    val (subtotal, totalAmount) = ScheduledOrderCalculations.calculateTotals(items, discountAmount)
    val dpAmount = (dpDigits.toLongOrNull() ?: 0L).coerceIn(0L, totalAmount.coerceAtLeast(dpDigits.toLongOrNull() ?: 0L))
    val remaining = ScheduledOrderCalculations.calculateRemaining(totalAmount, dpAmount)

    val walletChoices = remember {
        listOf(PaymentMethod.TUNAI, PaymentMethod.QRIS, PaymentMethod.TRANSFER, PaymentMethod.SALDO_PLATFORM)
    }

    fun pickDate(current: String, onPicked: (String) -> Unit) {
        val parts = current.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val d = parts.getOrNull(2)?.toIntOrNull() ?: 1
        DatePickerDialog(context, { _, year, month, dayOfMonth ->
            onPicked(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth))
        }, y, m, d).show()
    }

    fun pickTime(current: String, onPicked: (String) -> Unit) {
        val parts = ScheduledOrderCalculations.normalizeTimeSlot(current).split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 10
        val min = parts.getOrNull(1)?.toIntOrNull() ?: 0
        TimePickerDialog(context, { _, hourOfDay, minute ->
            onPicked(String.format(Locale.US, "%02d:%02d", hourOfDay, minute))
        }, h, min, true).show()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingOrder == null) "Pesanan Terjadwal Baru" else "Ubah Pesanan Terjadwal",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
            )

            OutlinedTextField(
                value = customerName,
                onValueChange = { customerName = it.take(80); formError = null },
                label = { Text("Nama Pelanggan *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scheduled_customer_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it.take(30) },
                    label = { Text("Nomor HP / WhatsApp") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("scheduled_phone_input")
                )
                OutlinedButton(
                    enabled = customerPhone.isNotBlank(),
                    onClick = {
                        val url = ScheduledOrderCalculations.buildWhatsAppUrl(customerPhone)
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (_: Exception) {
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Chat,
                        contentDescription = "Buka WhatsApp",
                        tint = Color(0xFF0E8A44),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WA", color = Color(0xFF0E8A44), fontWeight = FontWeight.Bold)
                }
            }

            // Tanggal & Jam
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { pickDate(dateKey) { dateKey = it } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("scheduled_date_button")
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(Formatters.formatDateShort(dateKey), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { pickTime(timeSlot) { timeSlot = it } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .heightIn(min = 50.dp)
                        .testTag("scheduled_time_button")
                ) {
                    Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(ScheduledOrderCalculations.normalizeTimeSlot(timeSlot), fontWeight = FontWeight.Bold)
                }
            }

            // Jenis: Ambil / Antar
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ScheduledOrderType.entries.forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = orderType == type,
                        onClick = { orderType = type },
                        shape = SegmentedButtonDefaults.itemShape(idx, ScheduledOrderType.entries.size),
                        modifier = Modifier.testTag("scheduled_type_${type.name.lowercase()}")
                    ) {
                        Text(type.label, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (orderType == ScheduledOrderType.ANTAR) {
                OutlinedTextField(
                    value = deliveryAddress,
                    onValueChange = { deliveryAddress = it.take(240) },
                    label = { Text("Alamat Pengantaran") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scheduled_address_input")
                )
            }

            HorizontalDivider()

            // Daftar Menu
            Text(
                text = "Daftar Menu Pesanan",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            if (menus.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    menus.take(20).forEach { menu ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val idx = items.indexOfFirst {
                                    (it.menuId.isNotBlank() && it.menuId == menu.id) ||
                                        it.name.equals(menu.name, ignoreCase = true)
                                }
                                if (idx >= 0) {
                                    val old = items[idx]
                                    items[idx] = old.copy(qty = old.qty + 1)
                                } else {
                                    items.add(
                                        ScheduledOrderItemLine(
                                            menuId = menu.id,
                                            name = menu.name,
                                            qty = 1,
                                            price = menu.sellPrice
                                        )
                                    )
                                }
                                formError = null
                            },
                            label = {
                                Text(
                                    text = "+ ${menu.name}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            // Tambah menu manual
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = manualName,
                    onValueChange = { manualName = it.take(60) },
                    label = { Text("Menu manual") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
                OutlinedTextField(
                    value = manualPriceDigits,
                    onValueChange = { manualPriceDigits = it.filter(Char::isDigit).take(9) },
                    label = { Text("Harga") },
                    singleLine = true,
                    visualTransformation = RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val clean = manualName.trim()
                        if (clean.isNotBlank()) {
                            items.add(
                                ScheduledOrderItemLine(
                                    name = clean,
                                    qty = 1,
                                    price = manualPriceDigits.toLongOrNull() ?: 0L
                                )
                            )
                            manualName = ""
                            manualPriceDigits = ""
                            formError = null
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah menu")
                }
            }

            items.forEachIndexed { idx, line ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(line.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                            Text(
                                text = "@ ${Formatters.formatRupiah(line.price)} = ${Formatters.formatRupiah(line.lineTotal)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (line.qty > 1) items[idx] = line.copy(qty = line.qty - 1)
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Remove,
                                    contentDescription = "Kurangi ${line.name}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            EditableQtyField(
                                qty = line.qty,
                                itemName = line.name,
                                onQtyChanged = { newQty -> items[idx] = line.copy(qty = newQty) },
                                testTag = "scheduled_item_qty_input_$idx",
                                itemKey = "sched_${idx}_${line.menuId}_${line.name}"
                            )
                            IconButton(
                                onClick = {
                                    items[idx] = line.copy(qty = (line.qty + 1).coerceAtMost(999))
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "Tambah ${line.name}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(onClick = { items.removeAt(idx) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Hapus menu",
                                tint = palette.expenseText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Diskon, DP, Dompet Penerima, dan Sisa otomatis
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = discountDigits,
                    onValueChange = { discountDigits = it.filter(Char::isDigit).take(10) },
                    label = { Text("Diskon (Rp)") },
                    singleLine = true,
                    visualTransformation = RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = dpDigits,
                    onValueChange = { dpDigits = it.filter(Char::isDigit).take(10) },
                    label = { Text("Uang Muka / DP") },
                    singleLine = true,
                    prefix = { Text("Rp ") },
                    visualTransformation = RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("scheduled_dp_input")
                )
            }

            if ((dpDigits.toLongOrNull() ?: 0L) > 0L) {
                Text(
                    text = "Dompet Penerima DP (otomatis masuk Pemasukan kategori Pesanan)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    walletChoices.forEach { method ->
                        FilterChip(
                            selected = dpWallet == method,
                            onClick = { dpWallet = method },
                            label = { Text(method.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("scheduled_dp_wallet_${method.name.lowercase()}")
                        )
                    }
                }
            }

            Surface(
                color = palette.goldContainer.copy(alpha = if (palette.isDark) 0.25f else 0.7f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.goldAccent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MaterialTheme.typography.bodySmall)
                        Text(Formatters.formatRupiah(subtotal), style = rupiahTextStyle(fontSize = 13.sp))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Pesanan", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        Text(Formatters.formatRupiah(totalAmount), style = rupiahTextStyle(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("DP (${dpWallet.label})", style = MaterialTheme.typography.bodySmall, color = palette.incomeText)
                        Text(Formatters.formatRupiah(dpAmount), style = rupiahTextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold), color = palette.incomeText)
                    }
                    HorizontalDivider(color = palette.goldAccent.copy(alpha = 0.35f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Sisa Bayar", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = Formatters.formatRupiah(remaining),
                            style = rupiahTextStyle(fontSize = 17.sp, fontWeight = FontWeight.ExtraBold),
                            color = if (remaining > 0L) palette.expenseText else palette.incomeText,
                            modifier = Modifier.testTag("scheduled_remaining_preview")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(400) },
                label = { Text("Catatan Pesanan (opsional)") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            // Pengingat Otomatis
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Pengingat Otomatis", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pagi hari H", style = MaterialTheme.typography.bodyMedium)
                            Text("Default pukul $remindMorningTime", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { pickTime(remindMorningTime) { remindMorningTime = it } }) {
                            Text(remindMorningTime)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(checked = remindMorningH, onCheckedChange = { remindMorningH = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("H-1 Sore", style = MaterialTheme.typography.bodyMedium)
                            Text("Default pukul $remindHMinusOneTime", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { pickTime(remindHMinusOneTime) { remindHMinusOneTime = it } }) {
                            Text(remindHMinusOneTime)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(checked = remindHMinusOne, onCheckedChange = { remindHMinusOne = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sebelum jam ambil/antar", style = MaterialTheme.typography.bodyMedium)
                            Text("$remindBeforeHours jam sebelumnya", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(1, 2, 3).forEach { hrs ->
                                FilterChip(
                                    selected = remindBeforeHours == hrs,
                                    onClick = { remindBeforeHours = hrs },
                                    label = { Text("${hrs}j") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Switch(checked = remindBeforeHoursEnabled, onCheckedChange = { remindBeforeHoursEnabled = it })
                    }
                }
            }

            formError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(
                enabled = !isSaving,
                onClick = {
                    if (customerName.trim().isBlank()) {
                        formError = "Nama pelanggan wajib diisi."
                        return@Button
                    }
                    val rawDp = dpDigits.toLongOrNull() ?: 0L
                    if (rawDp > totalAmount && totalAmount > 0L) {
                        formError = "DP tidak boleh melebihi total pesanan."
                        return@Button
                    }
                    onSave(
                        customerName.trim(),
                        customerPhone.trim(),
                        dateKey,
                        ScheduledOrderCalculations.normalizeTimeSlot(timeSlot),
                        orderType,
                        deliveryAddress.trim(),
                        items.toList(),
                        discountAmount,
                        rawDp.coerceAtMost(totalAmount),
                        dpWallet,
                        note.trim(),
                        remindMorningH,
                        remindMorningTime,
                        remindHMinusOne,
                        remindHMinusOneTime,
                        remindBeforeHoursEnabled,
                        remindBeforeHours
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("scheduled_save_button")
            ) {
                Text(
                    text = if (existingOrder == null) "Simpan Pesanan Terjadwal" else "Simpan Perubahan",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

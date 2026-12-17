package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.WarungCategories
import com.example.model.WarungTransaction
import com.example.ui.theme.HijauPemasukan
import com.example.ui.theme.HijauPemasukanLatar
import com.example.ui.theme.MerahLembut
import com.example.ui.theme.MerahUtama
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormSheet(
    initialType: TransactionType,
    editingTransaction: WarungTransaction?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        type: TransactionType,
        amount: Long,
        category: String,
        paymentMethod: PaymentMethod,
        note: String,
        dateKey: String
    ) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedType by remember(editingTransaction, initialType) {
        mutableStateOf(editingTransaction?.transactionType ?: initialType)
    }
    var rawDigits by remember(editingTransaction) {
        mutableStateOf(
            if (editingTransaction != null && editingTransaction.amount > 0L) {
                editingTransaction.amount.toString()
            } else {
                ""
            }
        )
    }
    var selectedCategory by remember(editingTransaction, selectedType) {
        val validList = WarungCategories.forType(selectedType)
        val initial = editingTransaction?.category?.takeIf { it in validList } ?: validList.first()
        mutableStateOf(initial)
    }
    var selectedPayment by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.paymentMethodEnum ?: PaymentMethod.TUNAI)
    }
    var note by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.note ?: "")
    }
    var dateKey by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.dateKey?.ifBlank { Formatters.todayDateKey() } ?: Formatters.todayDateKey())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(selectedType) { WarungCategories.forType(selectedType) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PutihBersih
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTransaction == null) "Catat Transaksi" else "Ubah Transaksi",
                    style = MaterialTheme.typography.headlineMedium
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pilihan Jenis Transaksi
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TransactionType.entries.forEach { type ->
                    val selected = selectedType == type
                    val bgColor = when {
                        selected && type == TransactionType.PEMASUKAN -> HijauPemasukan
                        selected && type == TransactionType.PENGELUARAN -> MerahUtama
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val contentColor = if (selected) PutihBersih else MaterialTheme.colorScheme.onSurface
                    Button(
                        onClick = {
                            selectedType = type
                            val list = WarungCategories.forType(type)
                            if (selectedCategory !in list) selectedCategory = list.first()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = bgColor,
                            contentColor = contentColor
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("type_button_${type.value.lowercase()}")
                    ) {
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Tanggal Transaksi (Otomatis Hari Ini)
            Text(
                text = "Tanggal",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("date_picker_button")
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = MerahUtama,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                val todayTag = if (dateKey == Formatters.todayDateKey()) " (Hari Ini)" else ""
                Text(
                    text = "${Formatters.formatDateFullIndonesian(dateKey)}$todayTag",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Nominal Rupiah Besar + Tombol Cepat
            Text(
                text = "Nominal (Rupiah)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = rawDigits,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() }.take(11)
                    rawDigits = filtered.trimStart('0')
                    validationError = null
                },
                prefix = {
                    Text(
                        text = "Rp ",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (selectedType == TransactionType.PEMASUKAN) HijauPemasukan else MerahUtama
                    )
                },
                placeholder = {
                    Text("0", style = MaterialTheme.typography.headlineMedium)
                },
                textStyle = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                visualTransformation = RupiahVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("amount_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Tombol Tambah Cepat untuk kondisi warung ramai
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickAmounts = listOf(
                    5_000L to "+5rb",
                    10_000L to "+10rb",
                    20_000L to "+20rb",
                    50_000L to "+50rb",
                    100_000L to "+100rb"
                )
                quickAmounts.forEach { (value, label) ->
                    Surface(
                        onClick = {
                            val current = rawDigits.toLongOrNull() ?: 0L
                            rawDigits = (current + value).coerceAtMost(100_000_000_000L).toString()
                            validationError = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MerahLembut,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MerahUtama,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
                if (rawDigits.isNotEmpty()) {
                    Surface(
                        onClick = { rawDigits = "" },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Hapus",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Kategori
            Text(
                text = "Kategori",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableCategories.forEach { category ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = category },
                        label = {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (selectedType == TransactionType.PEMASUKAN) HijauPemasukanLatar else MerahLembut,
                            selectedLabelColor = if (selectedType == TransactionType.PEMASUKAN) HijauPemasukan else MerahUtama,
                            selectedLeadingIconColor = if (selectedType == TransactionType.PEMASUKAN) HijauPemasukan else MerahUtama
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Metode Pembayaran
            Text(
                text = "Metode Bayar",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    val selected = selectedPayment == method
                    val icon = when (method) {
                        PaymentMethod.TUNAI -> Icons.Default.Payments
                        PaymentMethod.QRIS -> Icons.Default.QrCode2
                        PaymentMethod.TRANSFER -> Icons.Default.AccountBalance
                    }
                    OutlinedButton(
                        onClick = { selectedPayment = method },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MerahUtama else MaterialTheme.colorScheme.outline
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) MerahLembut else PutihBersih,
                            contentColor = if (selected) MerahUtama else MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 64.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = method.label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Catatan
            Text(
                text = "Catatan (Opsional)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                placeholder = {
                    Text(
                        if (selectedType == TransactionType.PEMASUKAN) {
                            "Contoh: 4 porsi ayam penyet + es teh"
                        } else {
                            "Contoh: Belanja cabai, minyak, dan beras"
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_input")
            )

            if (validationError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            val saveButtonColor = if (selectedType == TransactionType.PEMASUKAN) HijauPemasukan else MerahUtama
            Button(
                onClick = {
                    val amount = rawDigits.toLongOrNull() ?: 0L
                    if (amount <= 0L) {
                        validationError = "Masukkan nominal lebih dari Rp 0"
                        return@Button
                    }
                    onSave(
                        editingTransaction?.id,
                        selectedType,
                        amount,
                        selectedCategory,
                        selectedPayment,
                        note,
                        dateKey
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = saveButtonColor,
                    contentColor = PutihBersih
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .testTag("save_transaction_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = PutihBersih,
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 3.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Menyimpan...", style = MaterialTheme.typography.titleMedium)
                } else {
                    val label = if (editingTransaction == null) {
                        "SIMPAN ${selectedType.label.uppercase()}"
                    } else {
                        "SIMPAN PERUBAHAN"
                    }
                    Text(label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.millisFromDateKey(dateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateKey = Formatters.dateKeyFromMillis(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private class RupiahVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        if (original.isEmpty()) {
            return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        }
        val numeric = original.toLongOrNull() ?: return TransformedText(text, OffsetMapping.Identity)
        val formatted = Formatters.formatRupiah(numeric, withPrefix = false)
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = formatted.length
            override fun transformedToOriginal(offset: Int): Int = original.length
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CashClosingRecord
import com.example.model.DrawerMovement
import com.example.model.DrawerMovementKind
import com.example.ui.components.ModernAccent
import com.example.ui.components.ModernGradientButton
import com.example.ui.components.ModernMiniStatTile
import com.example.ui.components.ModernSectionHeroHeader
import com.example.ui.components.ViaStaffModeBadge
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutupKasSection(
    canViewFullHistory: Boolean,
    todayDateKey: String,
    cashInToday: Long,
    cashOutToday: Long,
    history: List<CashClosingRecord>,
    isSaving: Boolean,
    onSaveClosing: (
        dateKey: String,
        openingCash: Long,
        cashInToday: Long,
        cashOutToday: Long,
        actualCash: Long,
        note: String,
        drawerAdjustmentNet: Long
    ) -> Unit,
    onPrintClosing: (CashClosingRecord) -> Unit,
    drawerInitialAmount: Long = 0L,
    drawerAdjustmentNetToday: Long = 0L,
    drawerMovements: List<DrawerMovement> = emptyList(),
    canDeleteDrawerMovement: Boolean = false,
    onDeleteDrawerMovement: ((DrawerMovement) -> Unit)? = null,
    onEditDrawerInitial: (() -> Unit)? = null,
    onAddToDrawer: (() -> Unit)? = null,
    onTakeFromDrawer: (() -> Unit)? = null,
    branchName: String = "",
    selectedDateKey: String = todayDateKey,
    onSelectDateKey: ((String) -> Unit)? = null,
    isModalExplicitForDate: Boolean = false,
    modalSourceDateKey: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val activeDateKey = if (canViewFullHistory) selectedDateKey else todayDateKey
    val tomorrowDateKey = remember(todayDateKey) { Formatters.shiftDateKey(todayDateKey, 1) }
    val yesterdayDateKey = remember(todayDateKey) { Formatters.shiftDateKey(todayDateKey, -1) }
    var showDatePicker by remember { mutableStateOf(false) }

    val displayedHistory = remember(history, canViewFullHistory, activeDateKey) {
        if (canViewFullHistory) history else history.filter { it.dateKey == activeDateKey }
    }
    val todayMovements = remember(drawerMovements, activeDateKey) {
        drawerMovements.filter { it.dateKey == activeDateKey }
    }
    val suggestedOpening = remember(drawerInitialAmount, activeDateKey) {
        if (drawerInitialAmount > 0L) drawerInitialAmount.toString() else ""
    }
    var openingDigits by remember(suggestedOpening, activeDateKey) { mutableStateOf(suggestedOpening) }
    var actualDigits by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val isStaffLockedModal = !canViewFullHistory && isModalExplicitForDate
    val openingCash = if (isStaffLockedModal) {
        drawerInitialAmount
    } else {
        openingDigits.toLongOrNull() ?: 0L
    }
    val expectedCash = openingCash + cashInToday - cashOutToday + drawerAdjustmentNetToday
    val actualCash = actualDigits.toLongOrNull() ?: 0L
    val hasActualInput = actualDigits.isNotBlank()
    val difference = actualCash - expectedCash

    val listState = androidx.compose.runtime.saveable.rememberSaveable(
        saver = androidx.compose.foundation.lazy.LazyListState.Saver
    ) { androidx.compose.foundation.lazy.LazyListState() }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ModernSectionHeroHeader(
                title = "Tutup Kas Harian",
                subtitle = if (branchName.isNotBlank()) {
                    "$branchName • ${Formatters.formatDateFullIndonesian(activeDateKey)}"
                } else {
                    Formatters.formatDateFullIndonesian(activeDateKey)
                },
                icon = Icons.Outlined.CheckCircle,
                accent = ModernAccent.PURPLE,
                badgeText = "${displayedHistory.size} riwayat"
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModernMiniStatTile(
                    label = "Modal",
                    value = Formatters.formatCompactRupiah(openingCash),
                    icon = Icons.Outlined.Edit,
                    accent = ModernAccent.TEAL,
                    modifier = Modifier.weight(1f)
                )
                ModernMiniStatTile(
                    label = "Masuk",
                    value = "+${Formatters.formatCompactRupiah(cashInToday)}",
                    icon = Icons.Outlined.Add,
                    accent = ModernAccent.EMERALD,
                    modifier = Modifier.weight(1f)
                )
                ModernMiniStatTile(
                    label = "Keluar",
                    value = "-${Formatters.formatCompactRupiah(cashOutToday)}",
                    icon = Icons.Outlined.Remove,
                    accent = ModernAccent.TERRACOTTA,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Hitung Uang Fisik di Laci",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    if (canViewFullHistory && onSelectDateKey != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                yesterdayDateKey to "Kemarin",
                                todayDateKey to "Hari Ini",
                                tomorrowDateKey to "Besok"
                            ).forEach { (dKey, lbl) ->
                                FilterChip(
                                    selected = activeDateKey == dKey,
                                    onClick = { onSelectDateKey(dKey) },
                                    label = { Text(lbl, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("tutup_kas_date_$lbl")
                                )
                            }
                            IconButton(onClick = { showDatePicker = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = "Pilih tanggal tutup kas",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = if (isStaffLockedModal) drawerInitialAmount.toString() else openingDigits,
                        onValueChange = {
                            if (!isStaffLockedModal) {
                                openingDigits = it.filter { ch -> ch.isDigit() }.take(11)
                                errorMsg = null
                            }
                        },
                        readOnly = isStaffLockedModal,
                        label = {
                            Text(
                                when {
                                    isStaffLockedModal -> "Modal Laci Hari Ini (Sudah Diisi)"
                                    isModalExplicitForDate -> "Modal Laci ${Formatters.formatDateIndonesian(activeDateKey)} (Rp)"
                                    !modalSourceDateKey.isNullOrBlank() -> "Modal Laci (Dari ${Formatters.formatDateIndonesian(modalSourceDateKey)})"
                                    else -> "Modal Laci Awal (Rp)"
                                }
                            )
                        },
                        prefix = { Text("Rp ") },
                        placeholder = { Text("0") },
                        visualTransformation = com.example.ui.components.RupiahVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tutup_kas_modal_input")
                    )

                    if (onEditDrawerInitial != null && onAddToDrawer != null && onTakeFromDrawer != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = onEditDrawerInitial,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("tutup_kas_set_modal_button")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Modal", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onAddToDrawer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.income.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("tutup_kas_add_drawer_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.incomeText, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tambah", color = palette.incomeText, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = onTakeFromDrawer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.expense.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("tutup_kas_take_drawer_button")
                            ) {
                                Icon(Icons.Outlined.Remove, contentDescription = null, tint = palette.expenseText, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ambil", color = palette.expenseText, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ClosingInfoRow("Uang Laci Awal", Formatters.formatRupiah(openingCash), MaterialTheme.colorScheme.onSurface)
                            ClosingInfoRow("Tunai Masuk (Penjualan/Pindah)", "+ ${Formatters.formatRupiah(cashInToday)}", palette.incomeText)
                            ClosingInfoRow("Tunai Keluar (Pengeluaran/Pindah)", "- ${Formatters.formatRupiah(cashOutToday)}", palette.expenseText)
                            if (drawerAdjustmentNetToday != 0L) {
                                val adjPrefix = if (drawerAdjustmentNetToday > 0L) "+ " else "- "
                                ClosingInfoRow(
                                    "Mutasi Laci (Tambah/Ambil)",
                                    "$adjPrefix${Formatters.formatRupiah(abs(drawerAdjustmentNetToday))}",
                                    if (drawerAdjustmentNetToday >= 0L) palette.incomeText else palette.expenseText
                                )
                            }
                            ClosingInfoRow("Uang Seharusnya di Laci", Formatters.formatRupiah(expectedCash), MaterialTheme.colorScheme.onSurface, bold = true)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = actualDigits,
                        onValueChange = {
                            actualDigits = it.filter { ch -> ch.isDigit() }.take(11)
                            errorMsg = null
                        },
                        label = { Text("Total Uang Fisik di Laci (Rp)") },
                        prefix = { Text("Rp ") },
                        placeholder = { Text("Hitung seluruh uang di laci") },
                        visualTransformation = com.example.ui.components.RupiahVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tutup_kas_fisik_input")
                    )

                    if (hasActualInput) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val diffColor = if (difference >= 0L) palette.incomeText else palette.expenseText
                        val diffBg = if (difference >= 0L) palette.incomeContainer else palette.expenseContainer
                        val diffText = when {
                            difference == 0L -> "PAS / KLOP (Selisih Rp 0)"
                            difference > 0L -> "LEBIH ${Formatters.formatRupiah(difference)}"
                            else -> "KURANG ${Formatters.formatRupiah(abs(difference))}"
                        }
                        Surface(
                            color = diffBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, diffColor.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = diffColor)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Hasil Hitung Selisih", style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        text = diffText,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = diffColor
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(200) },
                        label = { Text("Catatan Tutup Kas (Opsional)") },
                        placeholder = { Text("Contoh: Uang receh pas, setor ke rekening besok") },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (errorMsg != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    ModernGradientButton(
                        label = "SIMPAN TUTUP KAS",
                        icon = Icons.Outlined.Save,
                        accent = ModernAccent.PURPLE,
                        enabled = !isSaving,
                        testTag = "save_tutup_kas_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (actualDigits.isBlank()) {
                                errorMsg = "Masukkan jumlah uang fisik di laci terlebih dahulu"
                                return@ModernGradientButton
                            }
                            onSaveClosing(
                                activeDateKey,
                                openingCash,
                                cashInToday,
                                cashOutToday,
                                actualCash,
                                note,
                                drawerAdjustmentNetToday
                            )
                            actualDigits = ""
                            note = ""
                        }
                    )
                }
            }
        }

        if (todayMovements.isNotEmpty()) {
            item {
                Text(
                    text = "Mutasi Uang Laci Hari Ini (${todayMovements.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            items(todayMovements, key = { "mov_${it.id}" }) { mov ->
                val isAdd = mov.kindEnum == DrawerMovementKind.TAMBAH
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${mov.kindEnum.label}: ${mov.reason}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${mov.actorName.ifBlank { mov.actorEmail }} (${mov.actorRole}) • ${Formatters.formatTimeFromMillis(mov.createdAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${if (isAdd) "+" else "-"}${Formatters.formatRupiah(mov.amount)}",
                            style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = if (isAdd) palette.incomeText else palette.expenseText
                        )
                        if (canDeleteDrawerMovement && onDeleteDrawerMovement != null) {
                            IconButton(onClick = { onDeleteDrawerMovement(mov) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus mutasi laci",
                                    tint = palette.expenseText
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (canViewFullHistory) {
                    "Riwayat Tutup Kas (${displayedHistory.size})"
                } else {
                    "Tutup Kas Hari Ini (${displayedHistory.size})"
                },
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (displayedHistory.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (canViewFullHistory) {
                            "Belum ada riwayat tutup kas tersimpan."
                        } else {
                            "Belum ada tutup kas hari ini."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(displayedHistory, key = { it.id }) { rec ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = Formatters.formatDateFullIndonesian(rec.dateKey),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${rec.createdByName} • ${Formatters.formatDateTimeFromMillis(rec.recordedAtMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (rec.viaStaffMode) {
                                        ViaStaffModeBadge()
                                    }
                                }
                            }
                            IconButton(onClick = { onPrintClosing(rec) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Print,
                                    contentDescription = "Cetak tutup kas",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        ClosingInfoRow("Modal Awal", Formatters.formatRupiah(rec.openingCash), MaterialTheme.colorScheme.onSurface)
                        ClosingInfoRow("Kas Seharusnya", Formatters.formatRupiah(rec.expectedCash), MaterialTheme.colorScheme.onSurface)
                        ClosingInfoRow("Uang Fisik", Formatters.formatRupiah(rec.actualCash), MaterialTheme.colorScheme.onSurface, bold = true)
                        val diffLabel = when {
                            rec.difference == 0L -> "Pas (Rp 0)"
                            rec.difference > 0L -> "Lebih ${Formatters.formatRupiah(rec.difference)}"
                            else -> "Kurang ${Formatters.formatRupiah(abs(rec.difference))}"
                        }
                        ClosingInfoRow(
                            "Selisih",
                            diffLabel,
                            if (rec.difference >= 0L) palette.incomeText else palette.expenseText,
                            bold = true
                        )
                        if (rec.note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Catatan: ${rec.note}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker && onSelectDateKey != null) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.dateKeyToUtcMidnightMillis(activeDateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        showDatePicker = false
                        if (picked != null) {
                            onSelectDateKey(Formatters.utcMidnightMillisToDateKey(picked))
                        }
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun ClosingInfoRow(
    label: String,
    value: String,
    valueColor: Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = rupiahTextStyle(
                fontSize = 14.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}

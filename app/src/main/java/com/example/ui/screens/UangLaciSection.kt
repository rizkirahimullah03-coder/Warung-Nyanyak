package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DailyDrawerModal
import com.example.model.DrawerMovement
import com.example.model.DrawerMovementKind
import com.example.model.ResolvedDailyDrawerModal
import com.example.ui.components.HiddenBalanceText
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UangLaciSection(
    uangLaciBalance: Long,
    drawerInitialAmount: Long,
    drawerMovements: List<DrawerMovement>,
    balancesVisible: Boolean,
    onToggleBalances: () -> Unit,
    canManageDrawer: Boolean,
    canDeleteDrawerMovement: Boolean,
    onEditDrawerInitial: (() -> Unit)?,
    onAddToDrawer: (() -> Unit)?,
    onTakeFromDrawer: (() -> Unit)?,
    onDeleteDrawerMovement: ((DrawerMovement) -> Unit)?,
    onOpenTutupKas: () -> Unit,
    onOpenPindahDana: (() -> Unit)? = null,
    branchName: String = "",
    todayDateKey: String = Formatters.todayDateKey(),
    dailyModals: List<DailyDrawerModal> = emptyList(),
    todayResolvedModal: ResolvedDailyDrawerModal? = null,
    canStaffFillTodayOnce: Boolean = false,
    onEditModalForDate: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val tomorrowDateKey = remember(todayDateKey) { Formatters.shiftDateKey(todayDateKey, 1) }
    var showDatePicker by remember { mutableStateOf(false) }

    val effectiveTodayModal = todayResolvedModal ?: ResolvedDailyDrawerModal(
        dateKey = todayDateKey,
        amount = drawerInitialAmount,
        isExplicitForDate = false
    )
    val canEditToday = canManageDrawer || (canStaffFillTodayOnce && !effectiveTodayModal.isExplicitForDate)
    val triggerEditToday: (() -> Unit)? = when {
        canEditToday && onEditModalForDate != null -> ({ onEditModalForDate(todayDateKey) })
        canEditToday && onEditDrawerInitial != null -> onEditDrawerInitial
        else -> null
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("uang_laci_section"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Kartu Utama Saldo Uang Laci
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = palette.goldContainer.copy(alpha = if (palette.isDark) 0.35f else 0.55f)
                ),
                border = BorderStroke(1.2.dp, palette.goldAccent),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("uang_laci_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = palette.goldAccent.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = palette.gold,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (branchName.isNotBlank()) "Uang Laci • $branchName" else "Uang Laci (Modal Kembalian)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Terpisah dari pemasukan, laba, dan Total Uang",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.gold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Saldo Uang Laci",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HiddenBalanceText(
                            amount = uangLaciBalance,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances,
                            style = rupiahTextStyle(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.End
                            ),
                            color = if (balancesVisible && uangLaciBalance < 0L) palette.expenseText else palette.gold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.testTag("uang_laci_balance_text")
                        )
                    }

                    if (canManageDrawer && onAddToDrawer != null && onTakeFromDrawer != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onAddToDrawer,
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = BorderStroke(1.dp, palette.income.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("uang_laci_add_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.incomeText, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tambah ke Laci", color = palette.incomeText, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onTakeFromDrawer,
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = BorderStroke(1.dp, palette.expense.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("uang_laci_take_button")
                            ) {
                                Icon(Icons.Outlined.Remove, contentDescription = null, tint = palette.expenseText, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ambil dari Laci", color = palette.expenseText, maxLines = 1)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenTutupKas,
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("uang_laci_open_tutup_kas_button")
                        ) {
                            Icon(Icons.Outlined.LockClock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buka Tutup Kas", maxLines = 1)
                        }
                        if (canManageDrawer && onOpenPindahDana != null) {
                            OutlinedButton(
                                onClick = onOpenPindahDana,
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("uang_laci_transfer_button")
                            ) {
                                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pindah Dana", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Kartu Modal Laci Hari Ini + Tombol Ubah / Atur Besok / Pilih Tanggal
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("modal_laci_today_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Modal Laci Hari Ini",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = Formatters.formatDateFullIndonesian(todayDateKey),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val statusText = when {
                            effectiveTodayModal.isExplicitForDate -> "Sudah diatur"
                            !effectiveTodayModal.sourceDateKey.isNullOrBlank() -> "Dari ${Formatters.formatDateIndonesian(effectiveTodayModal.sourceDateKey)}"
                            effectiveTodayModal.amount > 0L -> "Default lama"
                            else -> "Belum diisi"
                        }
                        Surface(
                            color = if (effectiveTodayModal.isExplicitForDate) palette.incomeContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (effectiveTodayModal.isExplicitForDate) palette.incomeText else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            HiddenBalanceText(
                                amount = effectiveTodayModal.amount,
                                isVisible = balancesVisible,
                                onToggleVisibility = onToggleBalances,
                                style = rupiahTextStyle(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("modal_laci_today_amount_text")
                            )
                            val metaNote = effectiveTodayModal.note.takeIf { effectiveTodayModal.isExplicitForDate && it.isNotBlank() }
                            if (metaNote != null) {
                                Text(
                                    text = metaNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            effectiveTodayModal.record?.takeIf { effectiveTodayModal.isExplicitForDate }?.let { rec ->
                                Text(
                                    text = "Diatur oleh ${rec.updatedByName.ifBlank { rec.updatedByEmail }} (${rec.updatedByRole}) • ${Formatters.formatDateTimeFromMillis(rec.updatedAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (triggerEditToday != null) {
                            Button(
                                onClick = triggerEditToday,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("uang_laci_set_modal_button")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (effectiveTodayModal.isExplicitForDate) "Ubah" else "Isi")
                            }
                        }
                    }

                    if (!canManageDrawer && effectiveTodayModal.isExplicitForDate) {
                        Text(
                            text = "Modal laci hari ini sudah diisi. Hanya CEO atau Owner yang dapat mengubahnya.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (canManageDrawer && onEditModalForDate != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onEditModalForDate(tomorrowDateKey) },
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("uang_laci_set_tomorrow_button")
                            ) {
                                Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Atur Besok", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("uang_laci_pick_date_button")
                            ) {
                                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pilih Tanggal", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Riwayat Modal Laci per Tanggal
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Riwayat Modal Laci per Tanggal (${dailyModals.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        if (dailyModals.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada modal laci harian tersimpan. Ketuk \"Isi\" atau \"Atur Besok\" untuk mulai.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(dailyModals, key = { "daily_modal_${it.id.ifBlank { "${it.cabangId}_${it.dateKey}" }}" }) { entry ->
                val tagLabel = when (entry.dateKey) {
                    todayDateKey -> "Hari Ini"
                    tomorrowDateKey -> "Besok"
                    else -> null
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (entry.dateKey == todayDateKey) palette.goldAccent else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_modal_row_${entry.dateKey}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = Formatters.formatDateIndonesian(entry.dateKey),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                if (tagLabel != null) {
                                    Surface(
                                        color = if (entry.dateKey == todayDateKey) palette.goldContainer else MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = tagLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (entry.dateKey == todayDateKey) palette.gold else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (entry.note.isNotBlank()) {
                                Text(
                                    text = entry.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${entry.updatedByName.ifBlank { entry.updatedByEmail }} (${entry.updatedByRole}) • ${Formatters.formatDateTimeFromMillis(entry.updatedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        HiddenBalanceText(
                            amount = entry.modalAwal,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances,
                            style = rupiahTextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (canManageDrawer && onEditModalForDate != null) {
                            IconButton(onClick = { onEditModalForDate(entry.dateKey) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Ubah modal tanggal ${entry.dateKey}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Riwayat Mutasi Tambah / Ambil Uang Laci
        item {
            Text(
                text = "Riwayat Mutasi Uang Laci (${drawerMovements.size})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (drawerMovements.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada mutasi tambah atau ambil uang laci.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(drawerMovements, key = { "drawer_hist_${it.id}" }) { mov ->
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
                                text = "${Formatters.formatDateIndonesian(mov.dateKey)} • ${mov.actorName.ifBlank { mov.actorEmail }} (${mov.actorRole})",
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
    }

    if (showDatePicker && onEditModalForDate != null) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.dateKeyToUtcMidnightMillis(tomorrowDateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedMillis = datePickerState.selectedDateMillis
                        showDatePicker = false
                        if (pickedMillis != null) {
                            onEditModalForDate(Formatters.utcMidnightMillisToDateKey(pickedMillis))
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

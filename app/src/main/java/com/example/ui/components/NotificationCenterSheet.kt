package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ALL_CABANG_ID
import com.example.model.Cabang
import com.example.model.NotificationKind
import com.example.model.NotificationPreferences
import com.example.model.UserRole
import com.example.model.WarungNotification
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterSheet(
    notifications: List<WarungNotification>,
    unreadCount: Int,
    currentUserEmail: String,
    balancesVisible: Boolean,
    balanceCountdownSeconds: Int,
    notificationPrefs: NotificationPreferences,
    hasPushPermission: Boolean,
    onToggleBalances: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onOpenNotification: (WarungNotification) -> Unit,
    onUpdatePrefs: (NotificationPreferences) -> Unit,
    onRequestPushPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit = {},
    onSendTestNotification: () -> Unit = {},
    cabangList: List<Cabang> = emptyList(),
    selectedBranchFilter: String = ALL_CABANG_ID,
    onSelectBranchFilter: ((String) -> Unit)? = null,
    userRole: UserRole = UserRole.CEO,
    onDismiss: () -> Unit
) {
    val isStaf = userRole == UserRole.STAF
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showSettings by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 340.dp, max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showSettings) {
                    IconButton(
                        onClick = { showSettings = false },
                        modifier = Modifier.testTag("notif_settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Kembali ke daftar notifikasi"
                        )
                    }
                    Text(
                        text = "Pengaturan Notifikasi",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pemberitahuan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (unreadCount > 0) "$unreadCount belum dibaca" else "Semua sudah dibaca",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isStaf) {
                        BalanceEyePill(
                            isVisible = balancesVisible,
                            countdownSeconds = balanceCountdownSeconds,
                            onToggle = onToggleBalances,
                            onLightBackground = true,
                            modifier = Modifier.testTag("notif_toggle_nominal_button")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    IconButton(
                        onClick = { showSettings = true },
                        modifier = Modifier.testTag("notif_settings_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Pengaturan notifikasi"
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("notif_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup pemberitahuan"
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            if (showSettings) {
                NotificationSettingsContent(
                    prefs = notificationPrefs,
                    hasPushPermission = hasPushPermission,
                    userRole = userRole,
                    onUpdatePrefs = onUpdatePrefs,
                    onRequestPushPermission = onRequestPushPermission,
                    onOpenSystemSettings = onOpenSystemSettings,
                    onSendTestNotification = onSendTestNotification
                )
            } else {
                if (!isStaf && notifications.isNotEmpty()) {
                    BalanceRevealHintText(
                        balancesVisible = balancesVisible,
                        countdownSeconds = balanceCountdownSeconds,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                if (onSelectBranchFilter != null && cabangList.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedBranchFilter == ALL_CABANG_ID,
                            onClick = { onSelectBranchFilter(ALL_CABANG_ID) },
                            label = { Text("Semua") },
                            modifier = Modifier.testTag("notif_filter_all")
                        )
                        cabangList.forEach { c ->
                            FilterChip(
                                selected = selectedBranchFilter == c.effectiveId,
                                onClick = { onSelectBranchFilter(c.effectiveId) },
                                label = { Text(c.displayName) },
                                modifier = Modifier.testTag("notif_filter_${c.effectiveId}")
                            )
                        }
                    }
                }
                if (unreadCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("mark_all_notifications_read_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tandai semua dibaca")
                        }
                    }
                }

                if (notifications.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(vertical = 36.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsNone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Belum ada pemberitahuan",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Setiap pemasukan, pengeluaran, perubahan transaksi, kasbon jatuh tempo, dan selisih tutup kas akan tampil di sini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            val isRead = notif.isReadBy(currentUserEmail)
                            NotificationCardItem(
                                notification = notif,
                                isRead = isRead,
                                nominalVisible = if (isStaf) false else balancesVisible,
                                hideNominalChip = isStaf || (notif.kindEnum == NotificationKind.SCHEDULED_ORDER_REMINDER && notif.amount <= 0L),
                                onToggleNominal = onToggleBalances,
                                onMarkRead = { onMarkRead(notif.id) },
                                onOpen = { onOpenNotification(notif) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCardItem(
    notification: WarungNotification,
    isRead: Boolean,
    nominalVisible: Boolean,
    hideNominalChip: Boolean = false,
    onToggleNominal: () -> Unit,
    onMarkRead: () -> Unit,
    onOpen: () -> Unit
) {
    val palette = LocalWarungColors.current
    val kind = notification.kindEnum
    val isIncomeLike = notification.prefixText.startsWith("Pemasukan", ignoreCase = true) ||
        kind == NotificationKind.RESTORE_TX

    val (icon, tint, iconBg) = when (kind) {
        NotificationKind.NEW_TX -> if (isIncomeLike) {
            Triple(Icons.Outlined.AddCircleOutline, palette.incomeText, palette.incomeContainer)
        } else {
            Triple(Icons.Outlined.AddCircleOutline, palette.expenseText, palette.expenseContainer)
        }
        NotificationKind.EDIT_TX -> Triple(Icons.Outlined.Edit, palette.gold, palette.goldContainer)
        NotificationKind.DELETE_TX -> Triple(Icons.Outlined.DeleteOutline, palette.expenseText, palette.expenseContainer)
        NotificationKind.RESTORE_TX -> Triple(Icons.Outlined.Restore, palette.incomeText, palette.incomeContainer)
        NotificationKind.DEBT_DUE -> Triple(Icons.Outlined.EventBusy, palette.gold, palette.goldContainer)
        NotificationKind.CASH_CLOSING_DIFF -> Triple(Icons.Outlined.Calculate, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        NotificationKind.SCHEDULED_ORDER_REMINDER -> Triple(Icons.Outlined.EventNote, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        NotificationKind.LOW_STOCK -> Triple(Icons.Outlined.Calculate, palette.gold, palette.goldContainer)
        NotificationKind.DAILY_DIGEST -> Triple(Icons.Outlined.Calculate, palette.incomeText, palette.incomeContainer)
    }

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = if (isRead) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        },
        border = BorderStroke(
            width = if (isRead) 1.dp else 1.2.dp,
            color = if (isRead) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notification_card_${notification.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = iconBg,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = notification.title,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = notification.title.ifBlank { kind.label },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (notification.cabangName.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = notification.cabangName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (!isRead) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = notification.formattedBody(showNominal = nominalVisible),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isRead) FontWeight.Normal else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (!hideNominalChip) {
                        // Chip ketuk nominal agar user bisa buka/sembunyikan Rp langsung dari notifikasi (tanpa ikon mata)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onToggleNominal)
                                .semantics { contentDescription = "Tampilkan atau sembunyikan saldo" }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (nominalVisible) Formatters.formatRupiahNoSpace(notification.amount) else MASKED_RUPIAH,
                                    style = rupiahTextStyle(fontSize = 11.sp, textAlign = TextAlign.Start),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    if (!isRead) {
                        TextButton(
                            onClick = onMarkRead,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("mark_notif_read_${notification.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Tandai dibaca",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tandai dibaca", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        Text(
                            text = Formatters.formatDateTimeFromMillis(notification.createdAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationSettingsContent(
    prefs: NotificationPreferences,
    hasPushPermission: Boolean,
    userRole: UserRole = UserRole.CEO,
    onUpdatePrefs: (NotificationPreferences) -> Unit,
    onRequestPushPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onSendTestNotification: () -> Unit
) {
    val isStaf = userRole == UserRole.STAF
    val context = androidx.compose.ui.platform.LocalContext.current
    val scrollState = rememberScrollState()

    fun pickTime(current: String, onPicked: (String) -> Unit) {
        val parts = current.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 22
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        android.app.TimePickerDialog(context, { _, hour, minute ->
            onPicked(String.format(java.util.Locale.US, "%02d:%02d", hour, minute))
        }, h, m, true).show()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Jenis Pemberitahuan",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )

        if (!isStaf) {
            SettingSwitchRow(
                title = "Pemasukan & Pengeluaran Baru",
                subtitle = "Notifikasi real-time setiap ada transaksi kas masuk/keluar.",
                checked = prefs.enableNewTx,
                testTag = "switch_notif_new_tx",
                onCheckedChange = { onUpdatePrefs(prefs.copy(enableNewTx = it)) }
            )

            SettingSwitchRow(
                title = "Transaksi Diubah / Dihapus",
                subtitle = "Beritahu saat transaksi diedit, dipindahkan ke sampah, atau dipulihkan.",
                checked = prefs.enableEditDeleteTx,
                testTag = "switch_notif_edit_delete",
                onCheckedChange = { onUpdatePrefs(prefs.copy(enableEditDeleteTx = it)) }
            )
        }

        SettingSwitchRow(
            title = "Pesanan Terjadwal & Pengingat",
            subtitle = "Pengingat H-1 sore, pagi hari H, dan sebelum jam ambil/antar (aktif untuk Staf juga).",
            checked = prefs.enableScheduledOrder,
            testTag = "switch_notif_scheduled_order",
            onCheckedChange = { onUpdatePrefs(prefs.copy(enableScheduledOrder = it)) }
        )

        if (!isStaf) {
            SettingSwitchRow(
                title = "Kasbon & Utang Jatuh Tempo",
                subtitle = "Pengingat harian untuk piutang, utang, dan kasbon yang jatuh tempo.",
                checked = prefs.enableDebtDue,
                testTag = "switch_notif_debt_due",
                onCheckedChange = { onUpdatePrefs(prefs.copy(enableDebtDue = it)) }
            )

            SettingSwitchRow(
                title = "Selisih Tutup Kas",
                subtitle = "Peringatan jika uang fisik laci tidak sama dengan catatan sistem.",
                checked = prefs.enableCashClosingDiff,
                testTag = "switch_notif_cash_diff",
                onCheckedChange = { onUpdatePrefs(prefs.copy(enableCashClosingDiff = it)) }
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Text(
            text = "Privasi, Suara & Jangan Ganggu",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )

        if (!isStaf) {
            SettingSwitchRow(
                title = "Tampilkan nominal di notifikasi",
                subtitle = if (prefs.showNominalInNotification) {
                    "Nominal rupiah akan tampil pada isi notifikasi."
                } else {
                    "Secara bawaan disembunyikan (Rp •••••) demi privasi layar kunci."
                },
                checked = prefs.showNominalInNotification,
                testTag = "switch_notif_show_nominal",
                onCheckedChange = { onUpdatePrefs(prefs.copy(showNominalInNotification = it)) }
            )
        }

        SettingSwitchRow(
            title = "Bunyi Notifikasi",
            subtitle = if (prefs.soundEnabled) "Banner pop-up tampil dengan suara & getar." else "Notifikasi masuk secara senyap.",
            checked = prefs.soundEnabled,
            testTag = "switch_notif_sound",
            onCheckedChange = { onUpdatePrefs(prefs.copy(soundEnabled = it)) }
        )

        SettingSwitchRow(
            title = "Jadwal Jangan Ganggu (DND)",
            subtitle = if (prefs.dndEnabled) "Senyap pukul ${prefs.dndStart} – ${prefs.dndEnd} WIB." else "Terima notifikasi kapan saja.",
            checked = prefs.dndEnabled,
            testTag = "switch_notif_dnd",
            onCheckedChange = { onUpdatePrefs(prefs.copy(dndEnabled = it)) }
        )

        if (prefs.dndEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { pickTime(prefs.dndStart) { onUpdatePrefs(prefs.copy(dndStart = it)) } },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Mulai: ${prefs.dndStart}")
                }
                OutlinedButton(
                    onClick = { pickTime(prefs.dndEnd) { onUpdatePrefs(prefs.copy(dndEnd = it)) } },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Selesai: ${prefs.dndEnd}")
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (hasPushPermission) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                        contentDescription = null,
                        tint = if (hasPushPermission) LocalWarungColors.current.incomeText else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasPushPermission) "Notifikasi Layar HP Aktif" else "Izin Notifikasi Belum Aktif",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pengingat Pesanan Terjadwal aktif otomatis di HP meski aplikasi tertutup. Push lintas perangkat saat aplikasi ditutup penuh memakai Firebase Cloud Messaging (token tersimpan per akun & cabang) dan memerlukan deploy backend functions/.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (!hasPushPermission) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Button(
                            onClick = onRequestPushPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("request_push_permission_button")
                        ) {
                            Text("Aktifkan Notifikasi")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    OutlinedButton(
                        onClick = onOpenSystemSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_system_notif_settings_button")
                    ) {
                        Text("Buka Pengaturan Notifikasi HP")
                    }
                } else {
                    OutlinedButton(
                        onClick = onSendTestNotification,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_system_notification_button")
                    ) {
                        Text("Kirim Notifikasi Tes")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.components.BalanceEyePill
import com.example.ui.components.HiddenBalanceText
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.EmasAksen
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters
import com.example.viewmodel.DashboardSummary

@Composable
fun BerandaScreen(
    userRole: UserRole,
    summary: DashboardSummary,
    balancesVisible: Boolean,
    balanceCountdownSeconds: Int,
    onToggleBalances: () -> Unit,
    onAddPemasukan: () -> Unit,
    onAddPengeluaran: () -> Unit,
    onEditTransaction: (WarungTransaction) -> Unit,
    onSoftDeleteTransaction: (WarungTransaction) -> Unit,
    onPrintTransaction: (WarungTransaction) -> Unit,
    onViewPhoto: (WarungTransaction) -> Unit,
    onSeeAllHistory: () -> Unit,
    onOpenKasir: () -> Unit,
    onOpenKelolaTab: (KelolaSubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val isStaf = userRole == UserRole.STAF
    val displayedWallets = if (isStaf) summary.todayWallets else summary.wallets
    val todayFormatted = Formatters.formatDateIndonesian(Formatters.todayDateKey())

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Fintech Card: Total Saldo Tersembunyi + Laba Hari Ini (khusus CEO & Owner)
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, EmasAksen.copy(alpha = 0.45f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(palette.heroStart, palette.heroEnd)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isStaf) "Saldo Hari Ini" else "Total Saldo Warung",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PutihBersih.copy(alpha = 0.92f)
                                )
                                if (isStaf) {
                                    Text(
                                        text = todayFormatted,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PutihBersih.copy(alpha = 0.78f)
                                    )
                                }
                            }
                            BalanceEyePill(
                                isVisible = balancesVisible,
                                countdownSeconds = balanceCountdownSeconds,
                                onToggle = onToggleBalances,
                                onLightBackground = false,
                                modifier = Modifier.testTag("toggle_balance_visibility_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        HiddenBalanceText(
                            amount = displayedWallets.total,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = PutihBersih,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hero_total_balance_text")
                        )

                        if (userRole.canViewReportsAndHistory) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                color = palette.cardElevated,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Laba Hari Ini ($todayFormatted)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${summary.transaksiHariIniCount} transaksi operasional",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = Formatters.formatRupiah(summary.labaHariIni),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (summary.labaHariIni >= 0) palette.income else palette.expense,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saldo Dompet Terpisah: Tunai, QRIS, Rekening, Saldo Platform (semua tersembunyi)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                                text = if (isStaf) "Saldo Dompet Hari Ini" else "Saldo Dompet Terpisah",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ketuk angka atau ikon mata untuk buka 10 detik",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WalletBalanceRow(
                            title = "Tunai (Laci Kas)",
                            amount = displayedWallets.tunai,
                            icon = Icons.Default.Payments,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances
                        )
                        WalletBalanceRow(
                            title = "QRIS",
                            amount = displayedWallets.qris,
                            icon = Icons.Default.QrCode2,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances
                        )
                        WalletBalanceRow(
                            title = "Rekening (Transfer)",
                            amount = displayedWallets.rekening,
                            icon = Icons.Default.AccountBalance,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances
                        )
                        WalletBalanceRow(
                            title = "Saldo Platform (Makol)",
                            amount = displayedWallets.saldoPlatform,
                            icon = Icons.Default.DeliveryDining,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances,
                            highlightGold = true
                        )
                    }
                }
            }
        }

        // Pemasukan & Pengeluaran Hari Ini (khusus CEO dan Owner)
        if (userRole.canViewReportsAndHistory) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TodayStatCard(
                        title = "Pemasukan Hari Ini",
                        amount = summary.pemasukanHariIni,
                        isIncome = true,
                        modifier = Modifier.weight(1f)
                    )
                    TodayStatCard(
                        title = "Pengeluaran Hari Ini",
                        amount = summary.pengeluaranHariIni,
                        isIncome = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Dua Tombol Besar + Pemasukan & + Pengeluaran
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onAddPemasukan,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.income,
                        contentColor = PutihBersih
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 62.dp)
                        .testTag("add_income_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pemasukan",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onAddPengeluaran,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = PutihBersih
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 62.dp)
                        .testTag("add_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pengeluaran",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Pintasan Cepat Warung sesuai Peran
        item {
            if (isStaf) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickShortcutButton(
                        label = "Buka Kasir",
                        icon = Icons.Default.PointOfSale,
                        onClick = onOpenKasir,
                        modifier = Modifier.weight(1f)
                    )
                    QuickShortcutButton(
                        label = "Tutup Kas",
                        icon = Icons.Default.LockClock,
                        onClick = { onOpenKelolaTab(KelolaSubTab.TUTUP_KAS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickShortcutButton(
                            label = "Kasir",
                            icon = Icons.Default.PointOfSale,
                            onClick = onOpenKasir,
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutButton(
                            label = "Menu Produk",
                            icon = Icons.Default.RestaurantMenu,
                            onClick = { onOpenKelolaTab(KelolaSubTab.MENU_PRODUK) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickShortcutButton(
                            label = "Tutup Kas",
                            icon = Icons.Default.LockClock,
                            onClick = { onOpenKelolaTab(KelolaSubTab.TUTUP_KAS) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutButton(
                            label = "Kasbon",
                            icon = Icons.Default.CreditScore,
                            onClick = { onOpenKelolaTab(KelolaSubTab.KASBON) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutButton(
                            label = "Pindah Dana",
                            icon = Icons.Default.SwapHoriz,
                            onClick = { onOpenKelolaTab(KelolaSubTab.PINDAH_PRIBADI) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Transaksi Terbaru (CEO/Owner) atau Catatan Hari Ini (Staf)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isStaf) "Catatan Hari Ini" else "Transaksi Terbaru",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(onClick = onSeeAllHistory) {
                    Text(
                        text = if (isStaf) "Lihat Hari Ini" else "Lihat Semua",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (summary.transaksiTerbaru.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isStaf) "Belum ada catatan hari ini" else "Belum ada catatan transaksi",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tekan tombol + Pemasukan atau - Pengeluaran di atas untuk mulai mencatat.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(summary.transaksiTerbaru, key = { it.id }) { tx ->
                TransactionRowCard(
                    transaction = tx,
                    canEditOrDelete = userRole.canEditOrSoftDelete,
                    canDeletePermanently = userRole.canDeletePermanently,
                    showPrintAction = true,
                    onEdit = { onEditTransaction(tx) },
                    onDelete = { onSoftDeleteTransaction(tx) },
                    onPrint = { onPrintTransaction(tx) },
                    onViewPhoto = if (tx.receiptPhotoBase64.isNotBlank()) {
                        { onViewPhoto(tx) }
                    } else null
                )
            }
        }
    }
}

@Composable
private fun WalletBalanceRow(
    title: String,
    amount: Long,
    icon: ImageVector,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    highlightGold: Boolean = false
) {
    val palette = LocalWarungColors.current
    val badgeBg = if (highlightGold) palette.goldContainer else MaterialTheme.colorScheme.primaryContainer
    val badgeTint = if (highlightGold) palette.gold else MaterialTheme.colorScheme.primary

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = badgeTint, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            HiddenBalanceText(
                amount = amount,
                isVisible = isVisible,
                onToggleVisibility = onToggleVisibility,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (!isVisible || amount >= 0) MaterialTheme.colorScheme.onSurface else palette.expense,
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun QuickShortcutButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TodayStatCard(
    title: String,
    amount: Long,
    isIncome: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val bgColor = if (isIncome) palette.incomeContainer else palette.expenseContainer
    val textColor = if (isIncome) palette.income else palette.expense
    val icon = if (isIncome) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = bgColor,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = Formatters.formatRupiah(amount),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

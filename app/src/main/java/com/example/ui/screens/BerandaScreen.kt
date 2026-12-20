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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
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
    uangLaciBalance: Long = 0L,
    drawerInitialAmount: Long = 0L,
    onEditDrawerInitial: (() -> Unit)? = null,
    onAddToDrawer: (() -> Unit)? = null,
    onTakeFromDrawer: (() -> Unit)? = null,
    hideRecentHistory: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val isStaf = userRole == UserRole.STAF
    val displayedWallets = if (isStaf) summary.todayWallets else summary.wallets
    val todayFormatted = Formatters.formatDateIndonesian(Formatters.todayDateKey())

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Kartu Total Saldo Putih Bersih dengan aksen emas lembut & angka utama merah bata gelap
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, palette.goldAccent.copy(alpha = 0.65f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    // Garis aksen merah bata tipis di atas kartu
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isStaf) "Saldo Hari Ini" else "Total Saldo Warung",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isStaf) todayFormatted else "Ringkasan semua dompet kas",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        BalanceEyePill(
                            isVisible = balancesVisible,
                            countdownSeconds = balanceCountdownSeconds,
                            onToggle = onToggleBalances,
                            onLightBackground = true,
                            modifier = Modifier.testTag("toggle_balance_visibility_button")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    HiddenBalanceText(
                        amount = displayedWallets.total,
                        isVisible = balancesVisible,
                        onToggleVisibility = onToggleBalances,
                        style = rupiahTextStyle(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.End
                        ),
                        color = if (palette.isDark) MaterialTheme.colorScheme.onSurface else palette.primaryDark,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hero_total_balance_text")
                    )

                    if (userRole.canViewReportsAndHistory) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${summary.transaksiHariIniCount} transaksi operasional",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = Formatters.formatRupiah(summary.labaHariIni),
                                    style = rupiahTextStyle(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.End
                                    ),
                                    color = if (summary.labaHariIni >= 0) palette.incomeText else palette.expenseText,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                }
            }
        }

        // Saldo Dompet Terpisah: Tunai, QRIS, Rekening, Saldo Platform
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (isStaf) "Saldo Dompet Hari Ini" else "Saldo Dompet Terpisah",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ketuk angka atau ikon mata untuk buka 10 detik",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        WalletBalanceRow(
                            title = "Tunai (Laci Kas)",
                            amount = displayedWallets.tunai,
                            icon = Icons.Outlined.Payments,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances
                        )
                        WalletBalanceRow(
                            title = "QRIS",
                            amount = displayedWallets.qris,
                            icon = Icons.Outlined.QrCode2,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances
                        )
                        WalletBalanceRow(
                            title = "Rekening (Transfer)",
                            amount = displayedWallets.rekening,
                            icon = Icons.Outlined.AccountBalance,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances
                        )
                        WalletBalanceRow(
                            title = "Saldo Platform (Makol)",
                            amount = displayedWallets.saldoPlatform,
                            icon = Icons.Outlined.DeliveryDining,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances,
                            highlightGold = true
                        )
                    }
                }
            }
        }

        // Kartu Uang Laci (Dompet Terpisah — BUKAN pemasukan / laba)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = palette.goldContainer.copy(alpha = if (palette.isDark) 0.35f else 0.55f)
                ),
                border = BorderStroke(1.2.dp, palette.goldAccent),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("uang_laci_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = palette.goldAccent.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = palette.gold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Uang Laci (Modal Kembalian)",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "Dompet terpisah • Tidak masuk pemasukan / laba",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.gold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isStaf) "Uang Laci Hari Ini" else "Saldo Uang Laci",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HiddenBalanceText(
                            amount = uangLaciBalance,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances,
                            style = rupiahTextStyle(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.End
                            ),
                            color = if (!isVisibleColorCheck(balancesVisible, uangLaciBalance)) palette.expenseText else palette.gold,
                            textAlign = TextAlign.End,
                            modifier = Modifier.testTag("uang_laci_balance_text")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Modal awal laci",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HiddenBalanceText(
                            amount = drawerInitialAmount,
                            isVisible = balancesVisible,
                            onToggleVisibility = onToggleBalances,
                            style = rupiahTextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.End
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End
                        )
                    }

                    if (!isStaf && onEditDrawerInitial != null && onAddToDrawer != null && onTakeFromDrawer != null) {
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
                                Text("Tambah", color = palette.incomeText, maxLines = 1)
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
                                Text("Ambil", color = palette.expenseText, maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onEditDrawerInitial,
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("uang_laci_set_modal_button")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Atur Modal", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenKelolaTab(KelolaSubTab.PINDAH_PRIBADI) },
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("uang_laci_transfer_button")
                            ) {
                                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pindah Dana", maxLines = 1)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onOpenKelolaTab(KelolaSubTab.TUTUP_KAS) },
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("uang_laci_staff_tutup_kas_button")
                        ) {
                            Icon(Icons.Outlined.LockClock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buka Tutup Kas Hari Ini")
                        }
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

        // Dua Tombol Besar + Pemasukan (Hijau Daun) & - Pengeluaran (Merah Bata)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onAddPemasukan,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.income,
                        contentColor = PutihBersih
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 58.dp)
                        .testTag("add_income_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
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
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = PutihBersih
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 58.dp)
                        .testTag("add_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Remove,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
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

        // Pintasan Cepat Warung sesuai Peran (kartu putih dengan garis tepi rapi)
        item {
            if (isStaf) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickShortcutButton(
                        label = "Buka Kasir",
                        icon = Icons.Outlined.PointOfSale,
                        onClick = onOpenKasir,
                        modifier = Modifier.weight(1f)
                    )
                    QuickShortcutButton(
                        label = "Tutup Kas",
                        icon = Icons.Outlined.LockClock,
                        onClick = { onOpenKelolaTab(KelolaSubTab.TUTUP_KAS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickShortcutButton(
                            label = "Kasir",
                            icon = Icons.Outlined.PointOfSale,
                            onClick = onOpenKasir,
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutButton(
                            label = "Menu Produk",
                            icon = Icons.Outlined.RestaurantMenu,
                            onClick = { onOpenKelolaTab(KelolaSubTab.MENU_PRODUK) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickShortcutButton(
                            label = "Tutup Kas",
                            icon = Icons.Outlined.LockClock,
                            onClick = { onOpenKelolaTab(KelolaSubTab.TUTUP_KAS) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutButton(
                            label = "Kasbon",
                            icon = Icons.Outlined.CreditScore,
                            onClick = { onOpenKelolaTab(KelolaSubTab.KASBON) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickShortcutButton(
                            label = "Pindah Dana",
                            icon = Icons.Outlined.SwapHoriz,
                            onClick = { onOpenKelolaTab(KelolaSubTab.PINDAH_PRIBADI) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (!hideRecentHistory) {
            // Transaksi Terbaru (CEO/Owner) atau Catatan Hari Ini (Staf)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isStaf) "Catatan Hari Ini" else "Transaksi Terbaru",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onSeeAllHistory) {
                        Text(
                            text = if (isStaf) "Lihat Hari Ini" else "Lihat Semua",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (summary.transaksiTerbaru.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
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
                        onViewPhoto = if (userRole != UserRole.STAF && tx.hasAttachments) {
                            { onViewPhoto(tx) }
                        } else null
                    )
                }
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
                    shape = RoundedCornerShape(10.dp),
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
                style = rupiahTextStyle(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                ),
                color = if (!isVisible || amount >= 0) MaterialTheme.colorScheme.onSurface else palette.expenseText,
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
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 1.dp,
        modifier = modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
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
    val textColor = if (isIncome) palette.incomeText else palette.expenseText
    val iconTint = if (isIncome) palette.income else palette.expense
    val icon = if (isIncome) Icons.AutoMirrored.Outlined.TrendingUp else Icons.AutoMirrored.Outlined.TrendingDown

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                            tint = iconTint,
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
                style = rupiahTextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End
                ),
                color = textColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun isVisibleColorCheck(isVisible: Boolean, amount: Long): Boolean = !isVisible || amount >= 0L

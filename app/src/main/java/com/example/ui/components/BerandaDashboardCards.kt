package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CreditScore
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TableRestaurant
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeColorMath
import com.example.model.UserRole
import com.example.ui.screens.KelolaSubTab
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters

/**
 * Palet harmonis untuk kartu ringkasan berwarna ala dashboard POS modern,
 * tetap menghormati mode terang/gelap serta keterbacaan kontras tinggi.
 */
private object SummaryTileColors {
    // Uang di Kasir Sekarang (Deep Teal)
    val TealStartLight = Color(0xFF0E6E80)
    val TealEndLight = Color(0xFF0B5261)
    val TealStartDark = Color(0xFF0C5B6A)
    val TealEndDark = Color(0xFF083F4A)

    // Penjualan (Emerald Green)
    val GreenStartLight = Color(0xFF1E9B6E)
    val GreenEndLight = Color(0xFF147754)
    val GreenStartDark = Color(0xFF1A7F5B)
    val GreenEndDark = Color(0xFF115E42)

    // Transaksi (Ocean Blue)
    val BlueStartLight = Color(0xFF2186EB)
    val BlueEndLight = Color(0xFF1661B3)
    val BlueStartDark = Color(0xFF1C6DC2)
    val BlueEndDark = Color(0xFF114C8C)

    // Stok Menipis (Warm Amber Gold)
    val AmberStartLight = Color(0xFFD99416)
    val AmberEndLight = Color(0xFFB37409)
    val AmberStartDark = Color(0xFFB57A12)
    val AmberEndDark = Color(0xFF8C5B08)

    // Pengeluaran (Terracotta / Coral Red)
    val RedStartLight = Color(0xFFD44E3B)
    val RedEndLight = Color(0xFFAB3526)
    val RedStartDark = Color(0xFFB54131)
    val RedEndDark = Color(0xFF8C2A1E)
}

/**
 * Kartu banner utama "Buka Kasir" yang menonjol seperti referensi dashboard tablet,
 * dengan gradasi mengikuti warna tema aplikasi yang dapat disesuaikan pengguna.
 */
@Composable
fun BukaKasirBannerCard(
    readyMenuCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryDark = palette.primaryDark
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val accent = palette.goldAccent

    val startColor = remember(primaryDark, primary) {
        ThemeColorMath.blend(primaryDark, Color(0xFF512DA8), 0.28f)
    }
    val endColor = remember(primary, accent) {
        ThemeColorMath.blend(primary, accent, 0.16f)
    }

    val subtitle = if (readyMenuCount > 0) {
        "$readyMenuCount menu siap dijual • Buka Kasir"
    } else {
        "Buka Kasir untuk mulai mencatat penjualan"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = startColor,
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        border = BorderStroke(1.dp, onPrimary.copy(alpha = 0.14f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("buka_kasir_banner_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(startColor, endColor)
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = onPrimary.copy(alpha = 0.18f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.PointOfSale,
                            contentDescription = null,
                            tint = onPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Tap untuk mulai kasir",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.2).sp
                        ),
                        color = onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = onPrimary.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = onPrimary.copy(alpha = 0.20f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Buka Kasir",
                            tint = onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Seksi "Ringkasan Hari Ini" bergaya kartu warna penuh seperti referensi dashboard:
 * - Kartu lebar "Uang di Kasir Sekarang" (Uang Laci modal kembalian)
 * - Grid 2×2: Penjualan (Hijau), Transaksi (Biru), Stok Menipis (Amber), Pengeluaran (Merah/Terakota)
 */
@Composable
fun RingkasanHariIniGrid(
    uangLaciBalance: Long,
    pemasukanHariIni: Long,
    pengeluaranHariIni: Long,
    transaksiHariIniCount: Int,
    lowStockCount: Int,
    balancesVisible: Boolean,
    isStaf: Boolean,
    onToggleBalances: () -> Unit,
    onOpenUangLaci: () -> Unit,
    onOpenPenjualan: () -> Unit,
    onOpenTransaksi: () -> Unit,
    onOpenStok: () -> Unit,
    onOpenPengeluaran: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalWarungColors.current.isDark
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ringkasan_hari_ini_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ringkasan Hari Ini",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = ink
            )
            Text(
                text = "Ketuk kartu untuk aksi cepat",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Kartu lebar: Uang di Kasir Sekarang (Uang Laci)
        ColoredSummaryWideCard(
            title = "Uang di Kasir Sekarang",
            value = if (balancesVisible) Formatters.formatRupiah(uangLaciBalance) else MASKED_RUPIAH,
            subtitle = "Modal kembalian laci",
            icon = Icons.Outlined.AccountBalanceWallet,
            gradientStart = if (isDark) SummaryTileColors.TealStartDark else SummaryTileColors.TealStartLight,
            gradientEnd = if (isDark) SummaryTileColors.TealEndDark else SummaryTileColors.TealEndLight,
            onClick = if (isStaf) onToggleBalances else onOpenUangLaci,
            testTag = "ringkasan_uang_kasir_card"
        )

        // Baris 1: Penjualan & Transaksi
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ColoredSummaryTile(
                title = "Penjualan",
                value = if (balancesVisible) Formatters.formatRupiah(pemasukanHariIni) else MASKED_RUPIAH,
                icon = Icons.AutoMirrored.Outlined.TrendingUp,
                gradientStart = if (isDark) SummaryTileColors.GreenStartDark else SummaryTileColors.GreenStartLight,
                gradientEnd = if (isDark) SummaryTileColors.GreenEndDark else SummaryTileColors.GreenEndLight,
                onClick = if (balancesVisible) onOpenPenjualan else onToggleBalances,
                testTag = "ringkasan_penjualan_card",
                modifier = Modifier.weight(1f)
            )
            ColoredSummaryTile(
                title = "Transaksi",
                value = "$transaksiHariIniCount transaksi",
                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                gradientStart = if (isDark) SummaryTileColors.BlueStartDark else SummaryTileColors.BlueStartLight,
                gradientEnd = if (isDark) SummaryTileColors.BlueEndDark else SummaryTileColors.BlueEndLight,
                onClick = onOpenTransaksi,
                testTag = "ringkasan_transaksi_card",
                modifier = Modifier.weight(1f)
            )
        }

        // Baris 2: Stok Menipis & Pengeluaran
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ColoredSummaryTile(
                title = "Stok Menipis",
                value = if (lowStockCount > 0) "$lowStockCount produk" else "Aman",
                icon = Icons.Outlined.WarningAmber,
                gradientStart = if (isDark) SummaryTileColors.AmberStartDark else SummaryTileColors.AmberStartLight,
                gradientEnd = if (isDark) SummaryTileColors.AmberEndDark else SummaryTileColors.AmberEndLight,
                onClick = onOpenStok,
                testTag = "ringkasan_stok_card",
                modifier = Modifier.weight(1f)
            )
            ColoredSummaryTile(
                title = "Pengeluaran",
                value = if (balancesVisible) Formatters.formatRupiah(pengeluaranHariIni) else MASKED_RUPIAH,
                icon = Icons.AutoMirrored.Outlined.TrendingDown,
                gradientStart = if (isDark) SummaryTileColors.RedStartDark else SummaryTileColors.RedStartLight,
                gradientEnd = if (isDark) SummaryTileColors.RedEndDark else SummaryTileColors.RedEndLight,
                onClick = if (balancesVisible) onOpenPengeluaran else onToggleBalances,
                testTag = "ringkasan_pengeluaran_card",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ColoredSummaryWideCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    gradientStart: Color,
    gradientEnd: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val lowPower = LocalLowPowerMode.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = gradientStart,
        shadowElevation = if (lowPower) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(gradientStart, gradientEnd)))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = PutihBersih.copy(alpha = 0.22f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = PutihBersih,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PutihBersih.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedContent(
                        targetState = value,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                        label = "wide_summary_val"
                    ) { textVal ->
                        Text(
                            text = textVal,
                            style = rupiahTextStyle(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Start
                            ).copy(
                                fontFamily = InterFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = PutihBersih,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = PutihBersih.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ColoredSummaryTile(
    title: String,
    value: String,
    icon: ImageVector,
    gradientStart: Color,
    gradientEnd: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val lowPower = LocalLowPowerMode.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = gradientStart,
        shadowElevation = if (lowPower) 0.dp else 2.dp,
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(gradientStart, gradientEnd)))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = PutihBersih.copy(alpha = 0.22f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = PutihBersih,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = PutihBersih.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AnimatedContent(
                    targetState = value,
                    transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                    label = "tile_summary_val"
                ) { textVal ->
                    Text(
                        text = textVal,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = PutihBersih,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Spesifikasi item menu grid ikon kotak berwarna ala dashboard kasir tablet.
 */
data class BerandaMenuTileSpec(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val lightBg: Color,
    val lightTint: Color,
    val darkBg: Color,
    val darkTint: Color,
    val onClick: () -> Unit
)

@Composable
fun rememberBerandaMenuTiles(
    userRole: UserRole,
    onOpenKasir: () -> Unit,
    onOpenMakol: (() -> Unit)?,
    onSeeAllHistory: () -> Unit,
    onOpenLaporan: (() -> Unit)?,
    onOpenKelolaTab: (KelolaSubTab) -> Unit
): List<BerandaMenuTileSpec> {
    val isStaf = userRole == UserRole.STAF
    return remember(userRole, onOpenKasir, onOpenMakol, onSeeAllHistory, onOpenLaporan, onOpenKelolaTab) {
        buildList {
            // Baris utama yang tersedia untuk semua peran
            add(
                BerandaMenuTileSpec(
                    id = "kasir",
                    label = "Kasir",
                    icon = Icons.Outlined.PointOfSale,
                    lightBg = Color(0xFFE3F2FD),
                    lightTint = Color(0xFF1565C0),
                    darkBg = Color(0xFF172D46),
                    darkTint = Color(0xFF64B5F6),
                    onClick = onOpenKasir
                )
            )
            if (!isStaf) {
                add(
                    BerandaMenuTileSpec(
                        id = "produk",
                        label = "Produk",
                        icon = Icons.Outlined.RestaurantMenu,
                        lightBg = Color(0xFFE8F5E9),
                        lightTint = Color(0xFF2E7D32),
                        darkBg = Color(0xFF163520),
                        darkTint = Color(0xFF81C784),
                        onClick = { onOpenKelolaTab(KelolaSubTab.MENU_PRODUK) }
                    )
                )
                add(
                    BerandaMenuTileSpec(
                        id = "stok",
                        label = "Stok",
                        icon = Icons.Outlined.Inventory2,
                        lightBg = Color(0xFFE0F7FA),
                        lightTint = Color(0xFF00838F),
                        darkBg = Color(0xFF10343A),
                        darkTint = Color(0xFF4DD0E1),
                        onClick = { onOpenKelolaTab(KelolaSubTab.STOK) }
                    )
                )
                add(
                    BerandaMenuTileSpec(
                        id = "pelanggan",
                        label = "Pelanggan",
                        icon = Icons.Outlined.People,
                        lightBg = Color(0xFFE8EAF6),
                        lightTint = Color(0xFF3949AB),
                        darkBg = Color(0xFF1D2242),
                        darkTint = Color(0xFF9FA8DA),
                        onClick = { onOpenKelolaTab(KelolaSubTab.PELANGGAN) }
                    )
                )
                add(
                    BerandaMenuTileSpec(
                        id = "supplier",
                        label = "Supplier",
                        icon = Icons.Outlined.LocalShipping,
                        lightBg = Color(0xFFECEFF1),
                        lightTint = Color(0xFF455A64),
                        darkBg = Color(0xFF263036),
                        darkTint = Color(0xFFB0BEC5),
                        onClick = { onOpenKelolaTab(KelolaSubTab.SUPPLIER) }
                    )
                )
                add(
                    BerandaMenuTileSpec(
                        id = "pembelian",
                        label = "Belanja",
                        icon = Icons.Outlined.ShoppingBag,
                        lightBg = Color(0xFFFFF3E0),
                        lightTint = Color(0xFFEF6C00),
                        darkBg = Color(0xFF3E2712),
                        darkTint = Color(0xFFFFB74D),
                        onClick = { onOpenKelolaTab(KelolaSubTab.PEMBELIAN) }
                    )
                )
                add(
                    BerandaMenuTileSpec(
                        id = "resep",
                        label = "Resep",
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        lightBg = Color(0xFFF3E5F5),
                        lightTint = Color(0xFF7B1FA2),
                        darkBg = Color(0xFF341A3D),
                        darkTint = Color(0xFFCE93D8),
                        onClick = { onOpenKelolaTab(KelolaSubTab.RESEP) }
                    )
                )
            }
            add(
                BerandaMenuTileSpec(
                    id = "terjadwal",
                    label = "Terjadwal",
                    icon = Icons.AutoMirrored.Outlined.EventNote,
                    lightBg = Color(0xFFE0F2F1),
                    lightTint = Color(0xFF00695C),
                    darkBg = Color(0xFF10332F),
                    darkTint = Color(0xFF4DB6AC),
                    onClick = { onOpenKelolaTab(KelolaSubTab.PESANAN_TERJADWAL) }
                )
            )
            add(
                BerandaMenuTileSpec(
                    id = "dapur",
                    label = "Dapur",
                    icon = Icons.Outlined.Kitchen,
                    lightBg = Color(0xFFFCE4EC),
                    lightTint = Color(0xFFC2185B),
                    darkBg = Color(0xFF3E1828),
                    darkTint = Color(0xFFF48FB1),
                    onClick = { onOpenKelolaTab(KelolaSubTab.DAPUR) }
                )
            )
            add(
                BerandaMenuTileSpec(
                    id = "meja",
                    label = "Meja",
                    icon = Icons.Outlined.TableRestaurant,
                    lightBg = Color(0xFFFFF8E1),
                    lightTint = Color(0xFFF57F17),
                    darkBg = Color(0xFF3D3010),
                    darkTint = Color(0xFFFFD54F),
                    onClick = { onOpenKelolaTab(KelolaSubTab.MEJA) }
                )
            )
            add(
                BerandaMenuTileSpec(
                    id = "bon",
                    label = "Buat Bon",
                    icon = Icons.Outlined.Description,
                    lightBg = Color(0xFFFBE9E7),
                    lightTint = Color(0xFFD84315),
                    darkBg = Color(0xFF3F1D14),
                    darkTint = Color(0xFFFF8A65),
                    onClick = { onOpenKelolaTab(KelolaSubTab.BON_FAKTUR) }
                )
            )
            if (onOpenMakol != null) {
                add(
                    BerandaMenuTileSpec(
                        id = "makol",
                        label = "Makol",
                        icon = Icons.Outlined.DeliveryDining,
                        lightBg = Color(0xFFFFEBEE),
                        lightTint = Color(0xFFB3342F),
                        darkBg = Color(0xFF421A19),
                        darkTint = Color(0xFFEF9A9A),
                        onClick = onOpenMakol
                    )
                )
            }
            add(
                BerandaMenuTileSpec(
                    id = "riwayat",
                    label = "Riwayat",
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    lightBg = Color(0xFFE1F5FE),
                    lightTint = Color(0xFF0277BD),
                    darkBg = Color(0xFF103044),
                    darkTint = Color(0xFF4FC3F7),
                    onClick = onSeeAllHistory
                )
            )
            if (!isStaf && onOpenLaporan != null) {
                add(
                    BerandaMenuTileSpec(
                        id = "laporan",
                        label = "Laporan",
                        icon = Icons.Outlined.Assessment,
                        lightBg = Color(0xFFEDE7F6),
                        lightTint = Color(0xFF5E35B1),
                        darkBg = Color(0xFF281D42),
                        darkTint = Color(0xFFB39DDB),
                        onClick = onOpenLaporan
                    )
                )
            }
            if (!isStaf) {
                add(
                    BerandaMenuTileSpec(
                        id = "kasbon",
                        label = "Kasbon",
                        icon = Icons.Outlined.CreditScore,
                        lightBg = Color(0xFFFFF3E0),
                        lightTint = Color(0xFFE65100),
                        darkBg = Color(0xFF3E2412),
                        darkTint = Color(0xFFFFAB91),
                        onClick = { onOpenKelolaTab(KelolaSubTab.KASBON) }
                    )
                )
                add(
                    BerandaMenuTileSpec(
                        id = "diskon",
                        label = "Diskon",
                        icon = Icons.Outlined.Percent,
                        lightBg = Color(0xFFE8F5E9),
                        lightTint = Color(0xFF00796B),
                        darkBg = Color(0xFF12332F),
                        darkTint = Color(0xFF80CBC4),
                        onClick = { onOpenKelolaTab(KelolaSubTab.DISKON) }
                    )
                )
                add(
                    BerandaMenuTileSpec(
                        id = "pindah_dana",
                        label = "Pindah",
                        icon = Icons.Outlined.SwapHoriz,
                        lightBg = Color(0xFFE3F2FD),
                        lightTint = Color(0xFF0288D1),
                        darkBg = Color(0xFF112D40),
                        darkTint = Color(0xFF81D4FA),
                        onClick = { onOpenKelolaTab(KelolaSubTab.PINDAH_PRIBADI) }
                    )
                )
            }
            add(
                BerandaMenuTileSpec(
                    id = "tutup_kas",
                    label = "Tutup Kas",
                    icon = Icons.Outlined.LockClock,
                    lightBg = Color(0xFFF3E5F5),
                    lightTint = Color(0xFF6A1B9A),
                    darkBg = Color(0xFF2E183D),
                    darkTint = Color(0xFFBA68C8),
                    onClick = { onOpenKelolaTab(KelolaSubTab.TUTUP_KAS) }
                )
            )
            if (!isStaf) {
                add(
                    BerandaMenuTileSpec(
                        id = "pengaturan",
                        label = "Pengaturan",
                        icon = Icons.Outlined.Settings,
                        lightBg = Color(0xFFECEFF1),
                        lightTint = Color(0xFF37474F),
                        darkBg = Color(0xFF242E33),
                        darkTint = Color(0xFFCFD8DC),
                        onClick = { onOpenKelolaTab(KelolaSubTab.PENGATURAN) }
                    )
                )
            }
        }
    }
}

/**
 * Grid ikon aplikasi berwarna dengan judul "Menu Cepat Warung".
 * Digunakan di kolom kanan pada tablet (3 kolom) dan sebagai kartu rapi di HP (4 kolom).
 */
@Composable
fun BerandaMenuGridCard(
    items: List<BerandaMenuTileSpec>,
    columns: Int,
    title: String = "Menu Warung",
    subtitle: String? = null,
    tileSize: Dp = if (columns <= 3) 56.dp else 48.dp,
    modifier: Modifier = Modifier
) {
    val isDark = LocalWarungColors.current.isDark
    val lowPower = LocalLowPowerMode.current
    val rows = remember(items, columns) { items.chunked(columns.coerceAtLeast(1)) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)),
        shadowElevation = if (lowPower) 0.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("beranda_menu_grid_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = "${items.size} menu",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { spec ->
                            val bg = if (isDark) spec.darkBg else spec.lightBg
                            val tint = if (isDark) spec.darkTint else spec.lightTint
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = spec.onClick)
                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                                    .testTag("menu_grid_${spec.id}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = bg,
                                    border = BorderStroke(0.8.dp, tint.copy(alpha = if (isDark) 0.28f else 0.16f)),
                                    modifier = Modifier.size(tileSize)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = spec.label,
                                            tint = tint,
                                            modifier = Modifier.size(tileSize * 0.46f)
                                        )
                                    }
                                }
                                Text(
                                    text = spec.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat((columns - rowItems.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

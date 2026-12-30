package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AssignmentReturn
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.UserRole
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih

data class DrawerMenuItemSpec(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val sectionHeader: String? = null
)

object WarungDrawerMenu {
    fun itemsForRole(role: UserRole, makolActiveCount: Int = 0): List<DrawerMenuItemSpec> {
        val base = listOf(
            DrawerMenuItemSpec("dasbor", "Dasbor", Icons.Outlined.Home),
            DrawerMenuItemSpec("kasir", "Kasir (Penjualan)", Icons.Outlined.PointOfSale),
            DrawerMenuItemSpec("makol", "Makol", Icons.Outlined.DeliveryDining, makolActiveCount),
            DrawerMenuItemSpec("transaksi", "Transaksi", Icons.AutoMirrored.Outlined.ReceiptLong),
            DrawerMenuItemSpec("terjadwal", "Pesanan Terjadwal", Icons.Outlined.EventNote),
            DrawerMenuItemSpec("closing", "Closing Kasir", Icons.Outlined.LockClock)
        )
        if (role == UserRole.STAF) {
            return base
        }
        return base + listOf(
            DrawerMenuItemSpec("menu_produk", "Menu Produk", Icons.Outlined.RestaurantMenu),
            DrawerMenuItemSpec("pelanggan", "Pelanggan", Icons.Outlined.People),
            DrawerMenuItemSpec("supplier", "Supplier", Icons.Outlined.LocalShipping),
            DrawerMenuItemSpec("stok", "Stok (Gudang)", Icons.Outlined.Inventory2),
            DrawerMenuItemSpec("retur", "Retur", Icons.AutoMirrored.Outlined.AssignmentReturn),
            DrawerMenuItemSpec("diskon", "Diskon", Icons.Outlined.Percent),
            DrawerMenuItemSpec("bon", "Bon / Faktur", Icons.Outlined.Description),
            DrawerMenuItemSpec("laporan", "Laporan", Icons.Outlined.Assessment, sectionHeader = "LAPORAN"),
            DrawerMenuItemSpec("hari_paling_ramai", "Hari Paling Ramai", Icons.Outlined.CalendarMonth),
            DrawerMenuItemSpec("pengguna", "Pengguna", Icons.Outlined.Group),
            DrawerMenuItemSpec("pengaturan", "Pengaturan", Icons.Outlined.Settings)
        )
    }
}

@Composable
fun WarungSideDrawerContent(
    userRole: UserRole,
    branchLabel: String,
    activeMenuId: String,
    makolActiveCount: Int = 0,
    onSelectItem: (String) -> Unit,
    onLogout: () -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryDark = LocalWarungColors.current.primaryDark
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val accent = LocalWarungColors.current.goldAccent
    val items = WarungDrawerMenu.itemsForRole(userRole, makolActiveCount)

    Column(
        modifier = modifier
            .width(268.dp)
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(
                    colors = listOf(primaryDark, primary)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .testTag("warung_side_drawer")
    ) {
        // Header logo WN & nama cabang
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PutihBersih,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.8f)),
                modifier = Modifier.size(44.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_warung_logo_nyanyak),
                    contentDescription = "Logo Warung Nyanyak",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Warung Nyanyak",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    ),
                    color = onPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${userRole.label} • ${branchLabel.ifBlank { "Cabang 1" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = onPrimary.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onClose != null) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("drawer_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup menu samping",
                        tint = onPrimary.copy(alpha = 0.9f)
                    )
                }
            }
        }

        HorizontalDivider(
            color = onPrimary.copy(alpha = 0.2f),
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEach { item ->
                if (item.sectionHeader != null) {
                    HorizontalDivider(
                        color = onPrimary.copy(alpha = 0.16f),
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp)
                    )
                    Text(
                        text = item.sectionHeader,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = onPrimary.copy(alpha = 0.65f),
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 2.dp)
                            .testTag("drawer_section_${item.sectionHeader.lowercase()}")
                    )
                }
                val isActive = item.id == activeMenuId
                val pillBg = if (isActive) onPrimary.copy(alpha = 0.24f) else androidx.compose.ui.graphics.Color.Transparent
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .background(pillBg)
                        .clickable { onSelectItem(item.id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("drawer_item_${item.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (isActive) onPrimary else onPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium
                        ),
                        color = if (isActive) onPrimary else onPrimary.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.badgeCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent
                        ) {
                            Text(
                                text = item.badgeCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = com.example.model.ThemeColorMath.pickOnColor(accent),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            color = onPrimary.copy(alpha = 0.2f),
            modifier = Modifier.padding(vertical = 8.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onLogout)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("drawer_item_keluar"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Logout,
                contentDescription = "Keluar",
                tint = onPrimary.copy(alpha = 0.9f),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Keluar",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = onPrimary
            )
        }
    }
}

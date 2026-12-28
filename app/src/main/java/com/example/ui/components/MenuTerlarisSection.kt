package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeColorMath
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.util.MenuPhotoCache
import com.example.viewmodel.BestSellerPeriod
import com.example.viewmodel.MenuRankingRow
import com.example.viewmodel.MenuStockStatus

/**
 * Header bagian "Menu Terlaris" di Beranda.
 * Tanpa nominal uang agar aman ditampilkan untuk semua peran (CEO, Owner, Staf).
 * Staf hanya melihat periode Hari Ini.
 */
@Composable
fun MenuTerlarisHeader(
    selectedPeriod: BestSellerPeriod,
    isStaf: Boolean,
    branchLabel: String,
    totalMenuCount: Int,
    onSelectPeriod: (BestSellerPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .testTag("menu_terlaris_section_header"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Menu Terlaris",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleText = buildString {
                        if (isStaf) append("Peringkat hari ini") else append("Kasir & Makol")
                        if (branchLabel.isNotBlank()) append(" • $branchLabel")
                        if (totalMenuCount > 0) append(" • $totalMenuCount menu")
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isStaf) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "Hari Ini",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (!isStaf) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BestSellerPeriod.entries.forEach { period ->
                    val selected = selectedPeriod == period
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPeriod(period) },
                        label = {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("menu_terlaris_period_${period.name.lowercase()}")
                    )
                }
            }
        }
    }
}

/**
 * Satu baris menu pada daftar "Menu Terlaris".
 * Menampilkan: nomor urut, foto kecil/inisial, nama menu (+ label "Paling Laris" untuk #1 > 0),
 * jumlah terjual, batang perbandingan, dan status stok (Tersedia / Menipis / Habis).
 * Tidak pernah menampilkan harga atau nominal uang.
 */
@Composable
fun MenuTerlarisRowCard(
    row: MenuRankingRow,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    val context = LocalContext.current
    val thumbSource = row.menu.listThumbBase64
    val decodedPhoto = remember(row.menu.id, row.menu.updatedAtMillis, thumbSource) {
        val cacheKey = "${row.menu.id}_thumb_${row.menu.updatedAtMillis}"
        MenuPhotoCache.loadBitmapFromKey(context, cacheKey, thumbSource)
    }
    val initials = remember(row.menu.name) {
        val words = row.menu.name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            words.isEmpty() -> "M"
            words.size == 1 -> words[0].take(1).uppercase()
            else -> (words[0].take(1) + words[1].take(1)).uppercase()
        }
    }

    val rankBg: Color
    val rankFg: Color
    when {
        row.qtySold > 0 && row.rank == 1 -> {
            rankBg = palette.goldAccent
            rankFg = ThemeColorMath.pickOnColor(palette.goldAccent)
        }
        row.qtySold > 0 && row.rank == 2 -> {
            rankBg = MaterialTheme.colorScheme.primary
            rankFg = MaterialTheme.colorScheme.onPrimary
        }
        row.qtySold > 0 && row.rank == 3 -> {
            rankBg = MaterialTheme.colorScheme.primaryContainer
            rankFg = MaterialTheme.colorScheme.primary
        }
        else -> {
            rankBg = MaterialTheme.colorScheme.surfaceVariant
            rankFg = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    val stockBg: Color
    val stockFg: Color
    when (row.stockStatus) {
        MenuStockStatus.TERSEDIA -> {
            stockBg = palette.incomeContainer
            stockFg = palette.incomeText
        }
        MenuStockStatus.MENIPIS -> {
            stockBg = palette.goldContainer
            stockFg = palette.gold
        }
        MenuStockStatus.HABIS -> {
            stockBg = palette.expenseContainer
            stockFg = palette.expenseText
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (row.isMostPopular) 1.2.dp else 0.8.dp,
            color = if (row.isMostPopular) palette.goldAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        ),
        shadowElevation = if (lowPower) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .testTag("menu_terlaris_row_${row.menu.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Nomor urut
            Surface(
                shape = CircleShape,
                color = rankBg,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = row.rank.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = rankFg
                    )
                }
            }

            // Foto kecil menu atau inisial
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (decodedPhoto != null) {
                    Image(
                        bitmap = decodedPhoto,
                        contentDescription = row.menu.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Nama, label Paling Laris, batang perbandingan, & status stok
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = row.menu.name.ifBlank { "Menu Tanpa Nama" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (row.isMostPopular) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.goldAccent,
                            modifier = Modifier.testTag("menu_terlaris_badge_paling_laris")
                        ) {
                            Text(
                                text = "Paling Laris",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = ThemeColorMath.pickOnColor(palette.goldAccent),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Batang perbandingan relatif terhadap peringkat #1
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (row.shareFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(row.shareFraction.coerceIn(0.04f, 1f))
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (row.isMostPopular) palette.goldAccent
                                    else MaterialTheme.colorScheme.primary
                                )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${row.qtySold} terjual",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (row.qtySold > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("menu_terlaris_qty_${row.menu.id}")
                    )

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = stockBg
                    ) {
                        Text(
                            text = row.stockStatus.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = stockFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MenuTerlarisEmptyCard(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Belum ada menu terdaftar",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Tambahkan menu di Kelola Produk untuk melihat peringkat menu terlaris.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

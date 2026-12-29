package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ThemeColorMath
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle

/**
 * Palet aksen modern terpadu agar seluruh menu di dalam Warung Nyanyak
 * tampil serasi dengan gaya kartu berwarna ala Beranda & Transaksi baru.
 */
enum class ModernAccent {
    BRAND,
    TEAL,
    EMERALD,
    BLUE,
    INDIGO,
    PURPLE,
    AMBER,
    TERRACOTTA,
    ROSE,
    SLATE
}

data class ModernAccentColors(
    val start: Color,
    val end: Color,
    val tintBg: Color,
    val tintContent: Color
)

@Composable
fun rememberModernAccentColors(accent: ModernAccent): ModernAccentColors {
    val palette = LocalWarungColors.current
    val isDark = palette.isDark
    val primary = MaterialTheme.colorScheme.primary
    val primaryDark = palette.primaryDark
    val goldAccent = palette.goldAccent

    return remember(accent, isDark, primary, primaryDark, goldAccent) {
        when (accent) {
            ModernAccent.BRAND -> ModernAccentColors(
                start = primaryDark,
                end = ThemeColorMath.blend(primary, goldAccent, 0.22f),
                tintBg = if (isDark) Color(0xFF421A19) else Color(0xFFFFEBEE),
                tintContent = if (isDark) Color(0xFFEF9A9A) else primary
            )
            ModernAccent.TEAL -> ModernAccentColors(
                start = if (isDark) Color(0xFF0C5B6A) else Color(0xFF0E6E80),
                end = if (isDark) Color(0xFF083F4A) else Color(0xFF0B5261),
                tintBg = if (isDark) Color(0xFF103338) else Color(0xFFE0F2F1),
                tintContent = if (isDark) Color(0xFF4DB6AC) else Color(0xFF00695C)
            )
            ModernAccent.EMERALD -> ModernAccentColors(
                start = if (isDark) Color(0xFF1A7F5B) else Color(0xFF1E9B6E),
                end = if (isDark) Color(0xFF115E42) else Color(0xFF147754),
                tintBg = if (isDark) Color(0xFF123326) else Color(0xFFE6F6EE),
                tintContent = if (isDark) Color(0xFF6EE7B7) else Color(0xFF146C43)
            )
            ModernAccent.BLUE -> ModernAccentColors(
                start = if (isDark) Color(0xFF1C6DC2) else Color(0xFF2186EB),
                end = if (isDark) Color(0xFF114C8C) else Color(0xFF1661B3),
                tintBg = if (isDark) Color(0xFF102B42) else Color(0xFFE3F2FD),
                tintContent = if (isDark) Color(0xFF7DD3FC) else Color(0xFF0D5FA3)
            )
            ModernAccent.INDIGO -> ModernAccentColors(
                start = if (isDark) Color(0xFF3949AB) else Color(0xFF3F51B5),
                end = if (isDark) Color(0xFF26327A) else Color(0xFF283593),
                tintBg = if (isDark) Color(0xFF1E2247) else Color(0xFFE8EAF6),
                tintContent = if (isDark) Color(0xFF9FA8DA) else Color(0xFF283593)
            )
            ModernAccent.PURPLE -> ModernAccentColors(
                start = if (isDark) Color(0xFF6A1B9A) else Color(0xFF7B1FA2),
                end = if (isDark) Color(0xFF451166) else Color(0xFF5E35B1),
                tintBg = if (isDark) Color(0xFF2C183E) else Color(0xFFF3E5F5),
                tintContent = if (isDark) Color(0xFFCE93D8) else Color(0xFF6A1B9A)
            )
            ModernAccent.AMBER -> ModernAccentColors(
                start = if (isDark) Color(0xFFB57A12) else Color(0xFFD99416),
                end = if (isDark) Color(0xFF8C5B08) else Color(0xFFB37409),
                tintBg = if (isDark) Color(0xFF3B2B0E) else Color(0xFFFFF4D6),
                tintContent = if (isDark) Color(0xFFFCD34D) else Color(0xFF9A5D00)
            )
            ModernAccent.TERRACOTTA -> ModernAccentColors(
                start = if (isDark) Color(0xFFB54131) else Color(0xFFD44E3B),
                end = if (isDark) Color(0xFF8C2A1E) else Color(0xFFAB3526),
                tintBg = if (isDark) Color(0xFF3F1D14) else Color(0xFFFBE9E7),
                tintContent = if (isDark) Color(0xFFFF8A65) else Color(0xFFC63B27)
            )
            ModernAccent.ROSE -> ModernAccentColors(
                start = if (isDark) Color(0xFFAD1457) else Color(0xFFC2185B),
                end = if (isDark) Color(0xFF780E3D) else Color(0xFF880E4F),
                tintBg = if (isDark) Color(0xFF3E1828) else Color(0xFFFCE4EC),
                tintContent = if (isDark) Color(0xFFF48FB1) else Color(0xFFC2185B)
            )
            ModernAccent.SLATE -> ModernAccentColors(
                start = if (isDark) Color(0xFF2E3C4E) else Color(0xFF37474F),
                end = if (isDark) Color(0xFF1B2430) else Color(0xFF263238),
                tintBg = if (isDark) Color(0xFF242C37) else Color(0xFFECEFF1),
                tintContent = if (isDark) Color(0xFFB0BEC5) else Color(0xFF37474F)
            )
        }
    }
}

/**
 * Header hero gradasi yang seragam untuk setiap menu/sub-halaman aplikasi.
 */
@Composable
fun ModernSectionHeroHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: ModernAccent = ModernAccent.BRAND,
    badgeText: String? = null,
    modifier: Modifier = Modifier,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val colors = rememberModernAccentColors(accent)
    val lowPower = LocalLowPowerMode.current
    val compact = LocalCompactLandscape.current
    val onHeader = if (accent == ModernAccent.BRAND) MaterialTheme.colorScheme.onPrimary else PutihBersih

    Surface(
        shape = RoundedCornerShape(if (compact) 16.dp else 20.dp),
        color = colors.start,
        shadowElevation = if (lowPower) 0.dp else if (compact) 2.dp else 4.dp,
        border = BorderStroke(1.dp, onHeader.copy(alpha = 0.14f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(colors.start, colors.end)))
                .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 9.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(if (compact) 10.dp else 12.dp),
                    color = onHeader.copy(alpha = 0.18f),
                    modifier = Modifier.size(if (compact) 32.dp else 40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = onHeader,
                            modifier = Modifier.size(if (compact) 18.dp else 21.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = if (compact) 14.5.sp else 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = onHeader,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = if (compact) 10.5.sp else 11.2.sp),
                        color = onHeader.copy(alpha = 0.88f),
                        maxLines = if (compact) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = onHeader.copy(alpha = 0.20f)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (compact) 10.sp else 10.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = onHeader,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 9.dp, vertical = if (compact) 3.dp else 4.dp)
                        )
                    }
                }
            }
            if (content != null) {
                content()
            }
        }
    }
}

/**
 * Kartu KPI gradasi kecil untuk menampilkan angka ringkasan di bagian atas menu.
 */
@Composable
fun ModernMiniStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: ModernAccent,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = rememberModernAccentColors(accent)
    val lowPower = LocalLowPowerMode.current
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = colors.start,
        shadowElevation = if (lowPower) 0.dp else 2.5.dp,
        border = BorderStroke(1.dp, PutihBersih.copy(alpha = 0.14f)),
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(colors.start, colors.end)))
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = PutihBersih.copy(alpha = 0.22f),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = PutihBersih,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = PutihBersih.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = rupiahTextStyle(
                    fontSize = 14.sp,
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
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = PutihBersih.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Kartu item daftar modern dengan strip aksen warna di sisi kiri.
 */
@Composable
fun ModernListCard(
    accent: ModernAccent = ModernAccent.BRAND,
    showStrip: Boolean = true,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = rememberModernAccentColors(accent)
    val lowPower = LocalLowPowerMode.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, colors.tintContent.copy(alpha = 0.16f)),
        shadowElevation = if (lowPower) 0.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        if (showStrip) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Box(
                    modifier = Modifier
                        .width(5.dp)
                        .fillMaxHeight()
                        .background(Brush.verticalGradient(listOf(colors.start, colors.end)))
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    content = content
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

/**
 * Tombol pil gradasi modern dengan target sentuh minimal 48.dp.
 */
@Composable
fun ModernGradientButton(
    label: String,
    icon: ImageVector? = null,
    accent: ModernAccent = ModernAccent.BRAND,
    enabled: Boolean = true,
    testTag: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = rememberModernAccentColors(accent)
    val lowPower = LocalLowPowerMode.current
    val onBtn = if (accent == ModernAccent.BRAND) MaterialTheme.colorScheme.onPrimary else PutihBersih
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.start,
        shadowElevation = if (lowPower || !enabled) 0.dp else 2.dp,
        border = BorderStroke(1.dp, onBtn.copy(alpha = 0.20f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        if (enabled) listOf(colors.start, colors.end)
                        else listOf(colors.start.copy(alpha = 0.5f), colors.end.copy(alpha = 0.5f))
                    )
                )
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = onBtn,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = onBtn,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tombol pil lembut untuk aksi sekunder (Edit, Hapus, Cetak, Filter, dll).
 */
@Composable
fun ModernSoftPillButton(
    label: String,
    icon: ImageVector? = null,
    accent: ModernAccent = ModernAccent.SLATE,
    enabled: Boolean = true,
    testTag: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = rememberModernAccentColors(accent)
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = colors.tintBg,
        border = BorderStroke(1.dp, colors.tintContent.copy(alpha = 0.20f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.tintContent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.tintContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Badge status / label kecil berwarna lembut.
 */
@Composable
fun ModernBadgePill(
    label: String,
    accent: ModernAccent,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val colors = rememberModernAccentColors(accent)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = colors.tintBg,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.tintContent,
                    modifier = Modifier.size(12.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.tintContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Ikon squircle berwarna lembut untuk baris menu / kartu daftar.
 */
@Composable
fun ModernIconBadge(
    icon: ImageVector,
    accent: ModernAccent,
    sizeDp: Int = 42,
    modifier: Modifier = Modifier
) {
    val colors = rememberModernAccentColors(accent)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.31f).dp))
            .background(
                Brush.linearGradient(listOf(colors.tintBg, colors.tintBg.copy(alpha = 0.72f)))
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.tintContent,
            modifier = Modifier.size((sizeDp * 0.50f).dp)
        )
    }
}

/**
 * Banner informasi / peringatan modern berwarna lembut.
 */
@Composable
fun ModernInfoBanner(
    text: String,
    icon: ImageVector,
    accent: ModernAccent = ModernAccent.BLUE,
    modifier: Modifier = Modifier
) {
    val colors = rememberModernAccentColors(accent)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.tintBg,
        border = BorderStroke(1.dp, colors.tintContent.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.tintContent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = colors.tintContent
            )
        }
    }
}

/**
 * Tampilan kosong (empty state) modern dengan ikon squircle berwarna.
 */
@Composable
fun ModernEmptyCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: ModernAccent = ModernAccent.AMBER,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModernIconBadge(icon = icon, accent = accent, sizeDp = 58)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                ModernGradientButton(
                    label = actionLabel,
                    accent = accent,
                    onClick = onAction
                )
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.model.EntryKind
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters

internal data class WalletBadgeStyle(
    val bg: Color,
    val content: Color,
    val icon: ImageVector
)

@Composable
internal fun rememberWalletBadgeStyle(methodName: String): WalletBadgeStyle {
    val isDark = LocalWarungColors.current.isDark
    val normalized = methodName.trim().lowercase()
    return when {
        normalized.contains("tunai") -> WalletBadgeStyle(
            bg = if (isDark) Color(0xFF123326) else Color(0xFFE6F6EE),
            content = if (isDark) Color(0xFF6EE7B7) else Color(0xFF146C43),
            icon = Icons.Outlined.Payments
        )
        normalized.contains("qris") -> WalletBadgeStyle(
            bg = if (isDark) Color(0xFF102B42) else Color(0xFFE3F2FD),
            content = if (isDark) Color(0xFF7DD3FC) else Color(0xFF0D5FA3),
            icon = Icons.Outlined.QrCode2
        )
        normalized.contains("transfer") -> WalletBadgeStyle(
            bg = if (isDark) Color(0xFF231C42) else Color(0xFFEDE7F6),
            content = if (isDark) Color(0xFFC4B5FD) else Color(0xFF4A34A3),
            icon = Icons.Outlined.AccountBalance
        )
        normalized.contains("platform") || normalized.contains("saldo") -> WalletBadgeStyle(
            bg = if (isDark) Color(0xFF3B1A18) else Color(0xFFFCEAE8),
            content = if (isDark) Color(0xFFFCA5A5) else Color(0xFFA12A24),
            icon = Icons.Outlined.DeliveryDining
        )
        normalized.contains("laci") -> WalletBadgeStyle(
            bg = if (isDark) Color(0xFF3B2B0E) else Color(0xFFFFF4D6),
            content = if (isDark) Color(0xFFFCD34D) else Color(0xFF9A5D00),
            icon = Icons.Outlined.PointOfSale
        )
        else -> WalletBadgeStyle(
            bg = MaterialTheme.colorScheme.surfaceVariant,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Outlined.AccountBalanceWallet
        )
    }
}

@Composable
fun TransactionRowCard(
    transaction: WarungTransaction,
    canEditOrDelete: Boolean,
    canDeletePermanently: Boolean = false,
    showPrintAction: Boolean = true,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
    onPrint: (() -> Unit)? = null,
    onViewPhoto: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    onDeletePermanent: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val isDark = palette.isDark
    val lowPower = LocalLowPowerMode.current

    val isTransfer = transaction.entryKindEnum == EntryKind.PINDAH_DANA
    val isNonLaba = transaction.entryKindEnum != EntryKind.OPERASIONAL
    val isIncome = transaction.transactionType == TransactionType.PEMASUKAN

    val stripStart = when {
        transaction.softDeleted -> MaterialTheme.colorScheme.outline
        isTransfer -> if (isDark) Color(0xFFD99A2B) else Color(0xFFE3A630)
        isIncome -> if (isDark) Color(0xFF1F9E70) else Color(0xFF1E9B6E)
        else -> if (isDark) Color(0xFFC84B39) else Color(0xFFD44E3B)
    }
    val stripEnd = when {
        transaction.softDeleted -> MaterialTheme.colorScheme.outlineVariant
        isTransfer -> if (isDark) Color(0xFFA66E0E) else Color(0xFFB37409)
        isIncome -> if (isDark) Color(0xFF116144) else Color(0xFF147754)
        else -> if (isDark) Color(0xFF8C2D20) else Color(0xFFAB3526)
    }
    val accentColor = when {
        transaction.softDeleted -> MaterialTheme.colorScheme.onSurfaceVariant
        isTransfer -> palette.gold
        isIncome -> palette.incomeText
        else -> palette.expenseText
    }
    val accentBg = when {
        transaction.softDeleted -> MaterialTheme.colorScheme.surfaceVariant
        isTransfer -> palette.goldContainer
        isIncome -> palette.incomeContainer
        else -> palette.expenseContainer
    }
    val cardBorderColor = when {
        transaction.softDeleted -> MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        isTransfer -> palette.gold.copy(alpha = if (isDark) 0.28f else 0.22f)
        isIncome -> palette.income.copy(alpha = if (isDark) 0.26f else 0.20f)
        else -> palette.expense.copy(alpha = if (isDark) 0.26f else 0.18f)
    }
    val walletStyle = rememberWalletBadgeStyle(transaction.paymentMethod)
    val canTapCardToEdit = canEditOrDelete && !transaction.softDeleted && transaction.entryKindEnum == EntryKind.OPERASIONAL

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cardBorderColor),
        shadowElevation = if (lowPower) 0.dp else 2.5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (canTapCardToEdit) Modifier.clickable(onClick = onEdit) else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Strip warna kiri tipis untuk pemindaian cepat (hijau masuk, terakota keluar, emas pindah)
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(Brush.verticalGradient(listOf(stripStart, stripEnd)))
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Baris utama: ikon squircle + kategori/dompet/waktu + nominal tabular
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(accentBg, accentBg.copy(alpha = 0.72f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIcon(transaction.category, transaction.entryKindEnum),
                            contentDescription = transaction.category,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(11.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (transaction.isMakol && transaction.platformName.isNotBlank()) {
                                    "${transaction.category} • ${transaction.platformName}"
                                } else {
                                    transaction.category
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isNonLaba) {
                                Surface(
                                    color = palette.goldContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (isTransfer) "Pindah Dana" else "Non-Laba",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.gold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = walletStyle.bg,
                                shape = RoundedCornerShape(7.dp)
                            ) {
                                val methodText = if (isTransfer && transaction.targetPaymentMethod.isNotBlank()) {
                                    "${transaction.paymentMethod} → ${transaction.targetPaymentMethod}"
                                } else {
                                    transaction.paymentMethod
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = walletStyle.icon,
                                        contentDescription = null,
                                        tint = walletStyle.content,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = methodText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = walletStyle.content,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            val timePart = Formatters.formatTimeFromMillis(transaction.transactionAtMillis)
                            val dateText = Formatters.formatDateIndonesian(transaction.dateKey)
                            Text(
                                text = if (timePart.isNotEmpty()) "$dateText • $timePart" else dateText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(horizontalAlignment = Alignment.End) {
                        val prefix = when {
                            isTransfer -> ""
                            isIncome -> "+"
                            else -> "-"
                        }
                        Surface(
                            color = accentBg.copy(alpha = if (transaction.softDeleted) 0.55f else 0.72f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = prefix + Formatters.formatRupiah(transaction.amount),
                                style = rupiahTextStyle(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ).copy(
                                    fontFamily = InterFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = accentColor,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (transaction.isMakol && transaction.platformFee > 0L) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Kotor ${Formatters.formatCompactRupiah(transaction.effectiveGrossAmount)} • Pot -${Formatters.formatCompactRupiah(transaction.platformFee)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                // Catatan di dalam kotak lembut
                if (transaction.note.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = transaction.note,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                // Info pencatat + tombol lampiran bukti
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val createdStamp = Formatters.formatDateTimeFromMillis(transaction.transactionAtMillis)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Dicatat: ${transaction.recorderDisplayName}${if (createdStamp.isNotBlank()) " ($createdStamp)" else ""}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (transaction.viaStaffMode) {
                                ViaStaffModeBadge()
                            }
                        }
                        if (transaction.updatedAtMillis > transaction.transactionAtMillis + 2000L &&
                            transaction.editorDisplayName.isNotBlank()
                        ) {
                            val updatedStamp = Formatters.formatDateTimeFromMillis(transaction.updatedAtMillis)
                            Text(
                                text = "Diubah: ${transaction.editorDisplayName}${if (updatedStamp.isNotBlank()) " ($updatedStamp)" else ""}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (transaction.softDeleted && transaction.deletedAtMillis > 0L) {
                            Text(
                                text = "Dihapus oleh ${transaction.deletedByName.ifBlank { transaction.deletedByEmail }} (${Formatters.formatDateTimeFromMillis(transaction.deletedAtMillis)})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (transaction.hasAttachments && onViewPhoto != null) {
                        val count = transaction.attachmentCount
                        TxActionPill(
                            label = if (count > 1) "Bukti ($count)" else "Bukti",
                            icon = Icons.Outlined.AttachFile,
                            bgColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                            contentDescription = "Lihat $count bukti lampiran",
                            onClick = onViewPhoto,
                            modifier = Modifier.testTag("tx_lampiran_clip_${transaction.id}")
                        )
                    }
                }

                // Baris aksi bawah (Pulihkan / Hapus Permanen atau Cetak / Ubah / Hapus)
                if (transaction.softDeleted && canEditOrDelete) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onRestore != null) {
                            TxActionPill(
                                label = "Pulihkan",
                                icon = Icons.Outlined.Restore,
                                bgColor = palette.incomeContainer,
                                contentColor = palette.incomeText,
                                contentDescription = "Pulihkan transaksi",
                                onClick = onRestore,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (canDeletePermanently && onDeletePermanent != null) {
                            TxActionPill(
                                label = "Hapus Permanen",
                                icon = Icons.Outlined.DeleteForever,
                                bgColor = palette.expenseContainer,
                                contentColor = palette.expenseText,
                                contentDescription = "Hapus transaksi permanen",
                                onClick = onDeletePermanent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else if (!transaction.softDeleted && (showPrintAction || canEditOrDelete)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.40f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showPrintAction && onPrint != null) {
                            TxActionPill(
                                label = "Cetak",
                                icon = Icons.Outlined.Print,
                                bgColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                contentDescription = "Cetak struk transaksi",
                                onClick = onPrint
                            )
                        }
                        if (canEditOrDelete && transaction.entryKindEnum == EntryKind.OPERASIONAL) {
                            TxActionPill(
                                label = "Ubah",
                                icon = Icons.Outlined.Edit,
                                bgColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                contentDescription = "Ubah transaksi",
                                onClick = onEdit
                            )
                        }
                        if (canEditOrDelete) {
                            TxActionPill(
                                label = "Hapus",
                                icon = Icons.Outlined.DeleteOutline,
                                bgColor = palette.expenseContainer.copy(alpha = 0.85f),
                                contentColor = palette.expenseText,
                                contentDescription = "Hapus transaksi",
                                onClick = onDelete
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TxActionPill(
    label: String,
    icon: ImageVector,
    bgColor: Color,
    contentColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun categoryIcon(category: String, entryKind: EntryKind): ImageVector {
    if (entryKind == EntryKind.PINDAH_DANA) return Icons.Outlined.SwapHoriz
    if (entryKind == EntryKind.PRIBADI) return Icons.Outlined.AccountBalanceWallet
    return when {
        category.equals("Makol", ignoreCase = true) -> Icons.Outlined.DeliveryDining
        category == "Makanan" -> Icons.Outlined.Fastfood
        category == "Minuman" -> Icons.Outlined.LocalCafe
        category == "Pesanan" -> Icons.Outlined.ShoppingBag
        category == "Bahan Baku" -> Icons.Outlined.ShoppingBasket
        category == "Gas" -> Icons.Outlined.LocalFireDepartment
        category == "Gaji" -> Icons.Outlined.Groups
        category == "Listrik & Air" -> Icons.Outlined.Bolt
        category == "Sewa" -> Icons.Outlined.Home
        category == "Kemasan" -> Icons.Outlined.Inventory2
        else -> Icons.AutoMirrored.Outlined.ReceiptLong
    }
}

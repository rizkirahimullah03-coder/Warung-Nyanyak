package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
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
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.model.EntryKind
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters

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
    val isTransfer = transaction.entryKindEnum == EntryKind.PINDAH_DANA
    val isIncome = transaction.transactionType == TransactionType.PEMASUKAN
    val accentColor = when {
        isTransfer -> palette.gold
        isIncome -> palette.incomeText
        else -> palette.expenseText
    }
    val accentBg = when {
        isTransfer -> palette.goldContainer
        isIncome -> palette.incomeContainer
        else -> palette.expenseContainer
    }

    Card(
        onClick = {
            if (canEditOrDelete && !transaction.softDeleted && transaction.entryKindEnum == EntryKind.OPERASIONAL) {
                onEdit()
            }
        },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(transaction.category, transaction.entryKindEnum),
                        contentDescription = transaction.category,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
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
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (transaction.entryKindEnum != EntryKind.OPERASIONAL) {
                            Surface(
                                color = palette.goldContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Non-Laba",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.gold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            val methodText = if (isTransfer && transaction.targetPaymentMethod.isNotBlank()) {
                                "${transaction.paymentMethod} → ${transaction.targetPaymentMethod}"
                            } else {
                                transaction.paymentMethod
                            }
                            Text(
                                text = methodText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        val timePart = Formatters.formatTimeFromMillis(transaction.transactionAtMillis)
                        val dateText = Formatters.formatDateIndonesian(transaction.dateKey)
                        Text(
                            text = if (timePart.isNotEmpty()) "$dateText • $timePart" else dateText,
                            style = MaterialTheme.typography.labelSmall,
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
                    Text(
                        text = prefix + Formatters.formatRupiah(transaction.amount),
                        style = rupiahTextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                    if (transaction.isMakol && transaction.platformFee > 0L) {
                        Text(
                            text = "Kotor ${Formatters.formatCompactRupiah(transaction.effectiveGrossAmount)} • Pot -${Formatters.formatCompactRupiah(transaction.platformFee)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End
                        )
                    }
                }
            }

            if (transaction.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = transaction.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val createdStamp = Formatters.formatDateTimeFromMillis(transaction.transactionAtMillis)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Dicatat: ${transaction.recorderDisplayName}${if (createdStamp.isNotBlank()) " ($createdStamp)" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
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
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        )
                    }
                    if (transaction.softDeleted && transaction.deletedAtMillis > 0L) {
                        Text(
                            text = "Dihapus oleh ${transaction.deletedByName.ifBlank { transaction.deletedByEmail }} (${Formatters.formatDateTimeFromMillis(transaction.deletedAtMillis)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (transaction.hasAttachments && onViewPhoto != null) {
                    val count = transaction.attachmentCount
                    OutlinedButton(
                        onClick = onViewPhoto,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        modifier = Modifier.testTag("tx_lampiran_clip_${transaction.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Lihat $count bukti lampiran",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (count > 1) "Bukti ($count)" else "Bukti",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (transaction.softDeleted && canEditOrDelete) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onRestore != null) {
                        OutlinedButton(
                            onClick = onRestore,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = palette.incomeText
                            ),
                            border = BorderStroke(1.dp, palette.income),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pulihkan")
                        }
                    }
                    if (canDeletePermanently && onDeletePermanent != null) {
                        OutlinedButton(
                            onClick = onDeletePermanent,
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hapus Permanen")
                        }
                    }
                }
            } else if (!transaction.softDeleted && (showPrintAction || canEditOrDelete)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showPrintAction && onPrint != null) {
                        IconButton(onClick = onPrint) {
                            Icon(
                                imageVector = Icons.Outlined.Print,
                                contentDescription = "Cetak struk transaksi",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (canEditOrDelete && transaction.entryKindEnum == EntryKind.OPERASIONAL) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Ubah transaksi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (canEditOrDelete) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Hapus transaksi",
                                tint = palette.expense
                            )
                        }
                    }
                }
            }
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

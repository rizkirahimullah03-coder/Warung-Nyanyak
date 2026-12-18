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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.EntryKind
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.ui.theme.LocalWarungColors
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
        isIncome -> palette.income
        else -> palette.expense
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
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = accentColor,
                        textAlign = TextAlign.End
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
                    Text(
                        text = "Dicatat: ${transaction.recorderDisplayName}${if (createdStamp.isNotBlank()) " ($createdStamp)" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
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

                if (transaction.receiptPhotoBase64.isNotBlank() && onViewPhoto != null) {
                    OutlinedButton(
                        onClick = onViewPhoto,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = "Lihat Foto Nota",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nota", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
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
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.income),
                            border = BorderStroke(1.dp, palette.income),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pulihkan")
                        }
                    }
                    if (canDeletePermanently && onDeletePermanent != null) {
                        OutlinedButton(
                            onClick = onDeletePermanent,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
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
                                imageVector = Icons.Default.Print,
                                contentDescription = "Cetak struk transaksi",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (canEditOrDelete && transaction.entryKindEnum == EntryKind.OPERASIONAL) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Ubah transaksi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (canEditOrDelete) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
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
    if (entryKind == EntryKind.PINDAH_DANA) return Icons.Default.SwapHoriz
    if (entryKind == EntryKind.PRIBADI) return Icons.Default.AccountBalanceWallet
    return when {
        category.equals("Makol", ignoreCase = true) -> Icons.Default.DeliveryDining
        category == "Makanan" -> Icons.Default.Fastfood
        category == "Minuman" -> Icons.Default.LocalCafe
        category == "Pesanan" -> Icons.Default.ShoppingBag
        category == "Bahan Baku" -> Icons.Default.ShoppingBasket
        category == "Gas" -> Icons.Default.LocalFireDepartment
        category == "Gaji" -> Icons.Default.Groups
        category == "Listrik & Air" -> Icons.Default.Bolt
        category == "Sewa" -> Icons.Default.Home
        category == "Kemasan" -> Icons.Default.Inventory2
        else -> Icons.AutoMirrored.Filled.ReceiptLong
    }
}

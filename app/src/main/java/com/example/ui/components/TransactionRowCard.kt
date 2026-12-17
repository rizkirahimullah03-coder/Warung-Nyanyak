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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.EntryKind
import com.example.model.TransactionType
import com.example.model.WarungTransaction
import com.example.ui.theme.HijauPemasukan
import com.example.ui.theme.HijauPemasukanLatar
import com.example.ui.theme.MerahLembut
import com.example.ui.theme.MerahPengeluaran
import com.example.ui.theme.MerahPengeluaranLatar
import com.example.ui.theme.MerahUtama
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters

@Composable
fun TransactionRowCard(
    transaction: WarungTransaction,
    showActions: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPrint: (() -> Unit)? = null,
    onViewPhoto: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    onDeletePermanent: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isTransfer = transaction.entryKindEnum == EntryKind.PINDAH_DANA
    val isIncome = transaction.transactionType == TransactionType.PEMASUKAN
    val accentColor = when {
        isTransfer -> MaterialTheme.colorScheme.tertiary
        isIncome -> HijauPemasukan
        else -> MerahPengeluaran
    }
    val accentBg = when {
        isTransfer -> MaterialTheme.colorScheme.tertiaryContainer
        isIncome -> HijauPemasukanLatar
        else -> MerahPengeluaranLatar
    }

    Card(
        onClick = { if (!transaction.softDeleted && transaction.entryKindEnum == EntryKind.OPERASIONAL) onEdit() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PutihBersih),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(transaction.category, transaction.entryKindEnum),
                        contentDescription = transaction.category,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = transaction.category,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (transaction.entryKindEnum != EntryKind.OPERASIONAL) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Non-Laba",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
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

                val prefix = when {
                    isTransfer -> ""
                    isIncome -> "+"
                    else -> "-"
                }
                Text(
                    text = prefix + Formatters.formatRupiah(transaction.amount),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = accentColor
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (transaction.note.isNotBlank()) {
                Text(
                    text = transaction.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
            }

            // Audit pencatat & pengubah + foto nota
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
                            color = MerahUtama
                        )
                    }
                }

                if (transaction.receiptPhotoBase64.isNotBlank() && onViewPhoto != null) {
                    OutlinedButton(
                        onClick = onViewPhoto,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        border = BorderStroke(1.dp, MerahUtama.copy(alpha = 0.4f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = "Lihat Foto Nota",
                            tint = MerahUtama,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nota", style = MaterialTheme.typography.labelSmall, color = MerahUtama)
                    }
                }
            }

            if (showActions) {
                Spacer(modifier = Modifier.height(6.dp))
                if (transaction.softDeleted) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onRestore != null) {
                            OutlinedButton(
                                onClick = onRestore,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = HijauPemasukan),
                                border = BorderStroke(1.dp, HijauPemasukan),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pulihkan")
                            }
                        }
                        if (onDeletePermanent != null) {
                            OutlinedButton(
                                onClick = onDeletePermanent,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MerahUtama),
                                border = BorderStroke(1.dp, MerahUtama),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hapus Permanen")
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onPrint != null) {
                            IconButton(onClick = onPrint) {
                                Icon(
                                    imageVector = Icons.Default.Print,
                                    contentDescription = "Cetak struk transaksi",
                                    tint = MerahUtama
                                )
                            }
                        }
                        if (transaction.entryKindEnum == EntryKind.OPERASIONAL) {
                            IconButton(onClick = onEdit) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Ubah transaksi",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Hapus transaksi",
                                tint = MerahPengeluaran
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
    return when (category) {
        "Makanan" -> Icons.Default.Fastfood
        "Minuman" -> Icons.Default.LocalCafe
        "Pesanan" -> Icons.Default.ShoppingBag
        "Bahan Baku" -> Icons.Default.ShoppingBasket
        "Gas" -> Icons.Default.LocalFireDepartment
        "Gaji" -> Icons.Default.Groups
        "Listrik & Air" -> Icons.Default.Bolt
        "Sewa" -> Icons.Default.Home
        "Kemasan" -> Icons.Default.Inventory2
        else -> Icons.Default.ReceiptLong
    }
}

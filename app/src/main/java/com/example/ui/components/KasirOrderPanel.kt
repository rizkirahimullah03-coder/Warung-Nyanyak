package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OrderItemLine
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters

@Composable
fun KasirOrderPanel(
    cartItems: List<OrderItemLine>,
    totalCartCount: Int,
    cartSubtotal: Long,
    onUpdateQty: (cartKey: String, delta: Int) -> Unit,
    onSetQty: (cartKey: String, newQty: Int) -> Unit = { _, _ -> },
    onUpdateItemNote: (cartKey: String, note: String) -> Unit,
    onClearCart: () -> Unit,
    onHoldOrDraft: () -> Unit,
    onCheckout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val waveColors = rememberWaveCardColors(palette.isDark)
    var editingNoteItem by remember { mutableStateOf<OrderItemLine?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var pendingRemoveItem by remember { mutableStateOf<OrderItemLine?>(null) }

    Surface(
        color = waveColors.cardBg,
        modifier = modifier
            .fillMaxHeight()
            .testTag("kasir_split_order_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header Daftar Pesan
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Daftar Pesan",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = waveColors.ink,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = waveColors.iconBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "$totalCartCount Item",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = NyanyakPalette.BrickRed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = onClearCart,
                    enabled = cartItems.isNotEmpty(),
                    modifier = Modifier.testTag("kasir_split_clear_cart")
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Kosongkan keranjang",
                        tint = if (cartItems.isNotEmpty()) palette.expense else waveColors.muted.copy(alpha = 0.45f)
                    )
                }
            }
            HorizontalDivider(color = waveColors.divider)

            // Daftar Item Pesanan
            if (cartItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.ShoppingCart,
                            contentDescription = null,
                            tint = palette.goldAccent,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Belum ada pesanan",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Ketuk menu di sebelah kiri untuk menambahkan ke daftar pesan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = cartItems,
                        key = { it.cartKey },
                        contentType = { "order_line" }
                    ) { item ->
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.menuName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val metaParts = buildList {
                                        add("${Formatters.formatRupiah(item.effectiveUnitPrice)} x ${item.qty}")
                                        if (item.variantsLabel.isNotBlank()) add(item.variantsLabel)
                                    }.joinToString(" • ")
                                    Text(
                                        text = metaParts,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.note.isNotBlank()) {
                                        Text(
                                            text = "Catatan: ${item.note}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.gold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onUpdateQty(item.cartKey, -item.qty) },
                                    modifier = Modifier.testTag("kasir_split_remove_${item.menuId}")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus ${item.menuName}",
                                        tint = palette.expense,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Pill tombol catatan
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    onClick = {
                                        editingNoteItem = item
                                        noteDraft = item.note
                                    },
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Outlined.NoteAdd,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (item.note.isBlank()) "Catatan" else "Ubah Catatan",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            // Stepper - [qty] + dan subtotal kanan
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        onClick = { onUpdateQty(item.cartKey, -1) },
                                        color = palette.expense,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Box(
                                            modifier = Modifier.size(34.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.Remove,
                                                contentDescription = "Kurangi ${item.menuName}",
                                                tint = PutihBersih,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    EditableQtyField(
                                        qty = item.qty,
                                        itemName = item.menuName,
                                        onQtyChanged = { newQty -> onSetQty(item.cartKey, newQty) },
                                        onRequestRemove = { pendingRemoveItem = item },
                                        testTag = "kasir_split_qty_input_${item.menuId}",
                                        itemKey = item.cartKey
                                    )
                                    Surface(
                                        onClick = { onUpdateQty(item.cartKey, 1) },
                                        color = palette.income,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Box(
                                            modifier = Modifier.size(34.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.Add,
                                                contentDescription = "Tambah ${item.menuName}",
                                                tint = PutihBersih,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = Formatters.formatRupiah(item.lineTotal),
                                    style = rupiahTextStyle(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))
                            HorizontalDivider(color = waveColors.divider)
                        }
                    }
                }
            }

            // Footer Subtotal + Hold / Simpan & Bayar / Checkout
            Surface(
                color = waveColors.cardBg,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, waveColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Subtotal",
                            style = MaterialTheme.typography.titleSmall,
                            color = waveColors.muted
                        )
                        Text(
                            text = Formatters.formatRupiah(cartSubtotal),
                            style = rupiahTextStyle(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = waveColors.accentBrick
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onHoldOrDraft,
                            enabled = cartItems.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = secondaryOutlinedColors(),
                            border = BorderStroke(1.dp, waveColors.border),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("kasir_split_save_draft_button")
                        ) {
                            Text(
                                text = "Simpan / Draft",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = onCheckout,
                            enabled = cartItems.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NyanyakPalette.BrickRed,
                                contentColor = PutihBersih
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("kasir_split_checkout_button")
                        ) {
                            Text(
                                text = "Bayar / Checkout",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    editingNoteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { editingNoteItem = null },
            title = { Text("Catatan Menu") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { if (it.length <= 100) noteDraft = it },
                    label = { Text(item.menuName) },
                    placeholder = { Text("Misal: tidak pedas / tanpa bawang") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateItemNote(item.cartKey, noteDraft.trim())
                        editingNoteItem = null
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingNoteItem = null }) { Text("Batal") }
            }
        )
    }

    pendingRemoveItem?.let { item ->
        ConfirmRemoveCartItemDialog(
            menuName = item.menuName,
            onConfirmRemove = {
                onUpdateQty(item.cartKey, -item.qty)
                pendingRemoveItem = null
            },
            onCancel = { pendingRemoveItem = null }
        )
    }
}


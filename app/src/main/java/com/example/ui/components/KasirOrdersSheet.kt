package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasirOrdersSheet(
    userRole: UserRole,
    orders: List<SalesOrder>,
    onResumeDraft: (SalesOrder) -> Unit,
    onPrintOrder: (SalesOrder) -> Unit,
    onCancelOrReturnOrder: (order: SalesOrder, status: OrderStatus, reason: String) -> Unit,
    onViewOrderLampiran: ((SalesOrder) -> Unit)? = null,
    onCreateBonFromOrder: ((SalesOrder) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val canCancelOrReturn = userRole == UserRole.CEO || userRole == UserRole.OWNER

    var selectedStatus by remember { mutableStateOf(OrderStatus.DRAFT) }
    var actionTarget by remember { mutableStateOf<Pair<SalesOrder, OrderStatus>?>(null) }
    var reasonInput by remember { mutableStateOf("") }

    val filtered = remember(orders, selectedStatus) {
        when (selectedStatus) {
            OrderStatus.DRAFT -> orders.filter { it.orderStatusEnum == OrderStatus.DRAFT }
            OrderStatus.PAID -> orders.filter { it.orderStatusEnum == OrderStatus.PAID }
            else -> orders.filter {
                it.orderStatusEnum == OrderStatus.CANCELLED || it.orderStatusEnum == OrderStatus.RETURNED
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (userRole == UserRole.STAF) "Pesanan Kasir Hari Ini" else "Daftar Pesanan & Draft",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Lanjutkan pesanan sementara atau cetak ulang struk",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val draftCount = orders.count { it.orderStatusEnum == OrderStatus.DRAFT }
                val paidCount = orders.count { it.orderStatusEnum == OrderStatus.PAID }
                FilterChip(
                    selected = selectedStatus == OrderStatus.DRAFT,
                    onClick = { selectedStatus = OrderStatus.DRAFT },
                    label = { Text("Draft ($draftCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = PutihBersih
                    )
                )
                FilterChip(
                    selected = selectedStatus == OrderStatus.PAID,
                    onClick = { selectedStatus = OrderStatus.PAID },
                    label = { Text("Lunas ($paidCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = PutihBersih
                    )
                )
                if (canCancelOrReturn) {
                    val retCount = orders.count {
                        it.orderStatusEnum == OrderStatus.CANCELLED || it.orderStatusEnum == OrderStatus.RETURNED
                    }
                    FilterChip(
                        selected = selectedStatus == OrderStatus.CANCELLED,
                        onClick = { selectedStatus = OrderStatus.CANCELLED },
                        label = { Text("Batal/Retur ($retCount)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = PutihBersih
                        )
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum ada pesanan pada kategori ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { order ->
                        val items = remember(order.itemsJson) { order.parseItems() }
                        val typeSummary = when (order.orderTypeEnum) {
                            OrderType.MAKAN_DI_TEMPAT -> if (order.tableNumber.isNotBlank()) "Meja ${order.tableNumber}" else order.orderTypeEnum.label
                            OrderType.MAKOL -> "Makol (${order.platformName})"
                            OrderType.PRE_ORDER -> "PO • Ambil ${Formatters.formatDateIndonesian(order.pickupDateKey)}"
                            OrderType.BAWA_PULANG -> order.orderTypeEnum.label
                        }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${order.receiptNumber} • $typeSummary",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = Formatters.formatTimeFromMillis(order.orderAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = items.joinToString(", ") { "${it.qty}x ${it.menuName}" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "Kasir: ${order.cashierName} • ${order.paymentMethod}",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (order.viaStaffMode) {
                                            ViaStaffModeBadge()
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = Formatters.formatRupiah(order.finalTotal),
                                        style = rupiahTextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                val orderLampiranIds = remember(order.lampiranIdsJson) { order.parseLampiranIds() }
                                if (canCancelOrReturn && orderLampiranIds.isNotEmpty() && onViewOrderLampiran != null) {
                                    OutlinedButton(
                                        onClick = { onViewOrderLampiran(order) },
                                        colors = secondaryOutlinedColors(),
                                        border = secondaryOutlinedBorder(),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Outlined.AttachFile, contentDescription = "Lihat bukti pesanan", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (orderLampiranIds.size > 1) "Bukti Pesanan (${orderLampiranIds.size})" else "Bukti Pesanan")
                                    }
                                }

                                if (order.cancelReason.isNotBlank()) {
                                    Text(
                                        text = "${order.orderStatusEnum.label} oleh ${order.cancelledByName}: ${order.cancelReason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.expenseText
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    when (order.orderStatusEnum) {
                                        OrderStatus.DRAFT -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Button(
                                                    onClick = { onResumeDraft(order) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Lanjutkan")
                                                }
                                                if (onCreateBonFromOrder != null) {
                                                    OutlinedButton(
                                                        onClick = { onCreateBonFromOrder(order) },
                                                        colors = secondaryOutlinedColors(),
                                                        border = secondaryOutlinedBorder(),
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("jadikan_bon_draft_${order.id}")
                                                    ) {
                                                        Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Jadikan Bon")
                                                    }
                                                }
                                            }
                                        }
                                        OrderStatus.PAID -> {
                                            OutlinedButton(
                                                onClick = { onPrintOrder(order) },
                                                colors = secondaryOutlinedColors(),
                                                border = secondaryOutlinedBorder(),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("reprint_order_${order.id}")
                                            ) {
                                                Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Cetak Ulang")
                                            }
                                            if (canCancelOrReturn) {
                                                OutlinedButton(
                                                    onClick = {
                                                        reasonInput = ""
                                                        actionTarget = order to OrderStatus.CANCELLED
                                                    },
                                                    colors = secondaryOutlinedColors(),
                                                    border = secondaryOutlinedBorder(),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Cancel, contentDescription = "Batalkan pesanan", tint = palette.expenseText, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Batal", color = palette.expenseText)
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        reasonInput = ""
                                                        actionTarget = order to OrderStatus.RETURNED
                                                    },
                                                    colors = secondaryOutlinedColors(),
                                                    border = BorderStroke(1.dp, palette.goldAccent),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Retur pesanan", tint = palette.gold, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Retur", color = palette.gold)
                                                }
                                            }
                                        }
                                        else -> Unit
                                    }
                                }
                                if (onCreateBonFromOrder != null && order.orderStatusEnum == OrderStatus.PAID) {
                                    OutlinedButton(
                                        onClick = { onCreateBonFromOrder(order) },
                                        colors = secondaryOutlinedColors(),
                                        border = secondaryOutlinedBorder(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("jadikan_bon_paid_${order.id}")
                                    ) {
                                        Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Jadikan Bon / Faktur")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    actionTarget?.let { (order, targetStatus) ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text("${targetStatus.label} ${order.receiptNumber}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Catatan kas terkait akan dipindahkan ke Terhapus dan stok menu yang dilacak akan dikembalikan.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { if (it.length <= 120) reasonInput = it },
                        label = { Text("Alasan") },
                        placeholder = { Text("Contoh: Salah input / pesanan batal") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelOrReturnOrder(order, targetStatus, reasonInput)
                        actionTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.expense)
                ) { Text("Konfirmasi ${targetStatus.label}") }
            },
            dismissButton = {
                TextButton(onClick = { actionTarget = null }) { Text("Tutup") }
            }
        )
    }
}

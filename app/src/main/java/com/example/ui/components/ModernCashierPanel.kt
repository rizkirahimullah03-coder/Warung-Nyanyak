package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CashierPanelCalculations
import com.example.model.OrderItemLine
import com.example.model.OrderPaymentSplit
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.SalesOrder
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters

enum class QuickPanelPaymentMethod(val label: String) {
    TUNAI("Tunai"),
    QRIS("QRIS"),
    TRANSFER("Transfer"),
    GABUNGAN("Gabungan")
}

data class ModernQuickCheckoutPayload(
    val finalTotal: Long,
    val cashTenderedOrPaid: Long,
    val changeAmount: Long,
    val paymentSummaryLabel: String,
    val walletSplits: List<OrderPaymentSplit>
)

/**
 * Pinned right-hand `Panel Kasir` used on wide screens (>= 840dp) and inside the
 * expandable sheet on medium screens (600-839dp).
 */
@Composable
fun ModernCashierPanel(
    cartItems: List<OrderItemLine>,
    todayOrders: List<SalesOrder>,
    activeMenuCount: Int,
    branchName: String,
    isOnline: Boolean,
    isPrinterConnected: Boolean,
    balancesVisible: Boolean,
    isSaving: Boolean,
    onUpdateQty: (cartKey: String, delta: Int) -> Unit,
    onSetQty: (cartKey: String, newQty: Int) -> Unit,
    onUpdateItemNote: (cartKey: String, note: String) -> Unit,
    onClearCart: () -> Unit,
    onPayAndPrint: (ModernQuickCheckoutPayload) -> Unit,
    onReprintOrder: (SalesOrder) -> Unit,
    onShareOrder: (SalesOrder) -> Unit,
    onOpenPrinterSettings: () -> Unit,
    onCloseSheet: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val lowPower = LocalLowPowerMode.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Keranjang, 1 = Riwayat Struk
    var selectedMethod by remember { mutableStateOf(QuickPanelPaymentMethod.TUNAI) }
    var receivedDigits by remember { mutableStateOf("") }
    var splitTunaiDigits by remember { mutableStateOf("") }
    var splitQrisDigits by remember { mutableStateOf("") }
    var splitTransferDigits by remember { mutableStateOf("") }
    var editingNoteItem by remember { mutableStateOf<OrderItemLine?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }

    val totalItems = remember(cartItems) { cartItems.sumOf { it.qty.coerceAtLeast(0) } }
    val totalBill = remember(cartItems) { cartItems.sumOf { it.lineTotal } }

    val receivedAmount = remember(receivedDigits) { CashierPanelCalculations.parseRupiahInput(receivedDigits) }
    val splitTunai = remember(splitTunaiDigits) { CashierPanelCalculations.parseRupiahInput(splitTunaiDigits) }
    val splitQris = remember(splitQrisDigits) { CashierPanelCalculations.parseRupiahInput(splitQrisDigits) }
    val splitTransfer = remember(splitTransferDigits) { CashierPanelCalculations.parseRupiahInput(splitTransferDigits) }
    val splitSum = splitTunai + splitQris + splitTransfer

    // Clear received cash when cart becomes empty
    LaunchedEffect(totalBill) {
        if (totalBill <= 0L) {
            receivedDigits = ""
            splitTunaiDigits = ""
            splitQrisDigits = ""
            splitTransferDigits = ""
        }
    }

    val effectivePaid = when (selectedMethod) {
        QuickPanelPaymentMethod.TUNAI -> receivedAmount
        QuickPanelPaymentMethod.QRIS, QuickPanelPaymentMethod.TRANSFER -> totalBill
        QuickPanelPaymentMethod.GABUNGAN -> splitSum
    }
    val changeAmount = remember(effectivePaid, totalBill) {
        CashierPanelCalculations.computeChange(effectivePaid, totalBill)
    }
    val canPay = when {
        cartItems.isEmpty() || totalBill <= 0L || isSaving -> false
        selectedMethod == QuickPanelPaymentMethod.TUNAI -> receivedAmount >= totalBill
        selectedMethod == QuickPanelPaymentMethod.GABUNGAN -> splitSum >= totalBill && (splitTunai > 0L || splitQris > 0L || splitTransfer > 0L)
        else -> true
    }

    val moneyText: (Long) -> String = { amount ->
        if (balancesVisible) Formatters.formatRupiah(amount) else MASKED_RUPIAH
    }

    val cardShape = RoundedCornerShape(24.dp)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = cardShape,
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxHeight()
            .testTag("modern_cashier_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Panel Kasir",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = palette.goldContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "$totalItems item",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = readableContentColor(palette.goldContainer),
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("panel_kasir_item_badge")
                    )
                }
                if (onCloseSheet != null) {
                    IconButton(
                        onClick = onCloseSheet,
                        modifier = Modifier.testTag("panel_kasir_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Tutup panel kasir"
                        )
                    }
                }
            }

            // Tabs: Keranjang | Riwayat Struk
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = MaterialTheme.colorScheme.primary,
                            height = 3.dp
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "Keranjang",
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("panel_kasir_tab_keranjang")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "Riwayat Struk",
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("panel_kasir_tab_riwayat")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            if (selectedTab == 0) {
                // Keranjang items list
                if (cartItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = palette.goldContainer.copy(alpha = 0.7f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.ShoppingBag,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Keranjang masih kosong",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Pilih menu dari halaman Kasir atau kolom pencarian untuk mulai mencatat pesanan.",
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(cartItems, key = { it.cartKey }) { item ->
                            PanelCartItemRow(
                                item = item,
                                balancesVisible = balancesVisible,
                                onDecrement = { onUpdateQty(item.cartKey, -1) },
                                onIncrement = { onUpdateQty(item.cartKey, 1) },
                                onSetQty = { qty -> onSetQty(item.cartKey, qty) },
                                onEditNote = {
                                    editingNoteItem = item
                                    noteDraft = item.note
                                }
                            )
                        }
                    }
                }

                // Bottom payment controls (compact, always pinned)
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Item",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$totalItems item",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Tagihan",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = moneyText(totalBill),
                                style = rupiahTextStyle(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("panel_kasir_total_tagihan")
                            )
                        }

                        // Payment method chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickPanelPaymentMethod.entries.forEach { method ->
                                val selected = method == selectedMethod
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedMethod = method },
                                    label = {
                                        Text(
                                            text = method.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("panel_kasir_method_${method.name.lowercase()}")
                                )
                            }
                        }

                        // Received cash input or split payment inputs
                        when (selectedMethod) {
                            QuickPanelPaymentMethod.TUNAI -> {
                                OutlinedTextField(
                                    value = receivedDigits,
                                    onValueChange = { raw ->
                                        receivedDigits = raw.filter { it.isDigit() }.take(12)
                                    },
                                    label = { Text("Uang Diterima (Rp)", maxLines = 1) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    visualTransformation = RupiahVisualTransformation(),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("panel_kasir_received_input")
                                )
                                // Quick cash chips
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    QuickCashChip(
                                        label = "Uang Pas",
                                        testTag = "panel_kasir_chip_uang_pas",
                                        onClick = { receivedDigits = if (totalBill > 0L) totalBill.toString() else "" }
                                    )
                                    QuickCashChip(
                                        label = "20rb",
                                        testTag = "panel_kasir_chip_20rb",
                                        onClick = { receivedDigits = "20000" }
                                    )
                                    QuickCashChip(
                                        label = "50rb",
                                        testTag = "panel_kasir_chip_50rb",
                                        onClick = { receivedDigits = "50000" }
                                    )
                                    QuickCashChip(
                                        label = "100rb",
                                        testTag = "panel_kasir_chip_100rb",
                                        onClick = { receivedDigits = "100000" }
                                    )
                                }
                            }

                            QuickPanelPaymentMethod.GABUNGAN -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = splitTunaiDigits,
                                        onValueChange = { splitTunaiDigits = it.filter { c -> c.isDigit() }.take(11) },
                                        label = { Text("Tunai", maxLines = 1, fontSize = 11.sp) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        visualTransformation = RupiahVisualTransformation(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = splitQrisDigits,
                                        onValueChange = { splitQrisDigits = it.filter { c -> c.isDigit() }.take(11) },
                                        label = { Text("QRIS", maxLines = 1, fontSize = 11.sp) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        visualTransformation = RupiahVisualTransformation(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = splitTransferDigits,
                                        onValueChange = { splitTransferDigits = it.filter { c -> c.isDigit() }.take(11) },
                                        label = { Text("Transfer", maxLines = 1, fontSize = 11.sp) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        visualTransformation = RupiahVisualTransformation(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            QuickPanelPaymentMethod.QRIS, QuickPanelPaymentMethod.TRANSFER -> {
                                Surface(
                                    color = palette.incomeContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.incomeText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Pembayaran ${selectedMethod.label} pas ${moneyText(totalBill)}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.incomeText
                                        )
                                    }
                                }
                            }
                        }

                        // Live Kembalian display
                        if (selectedMethod == QuickPanelPaymentMethod.TUNAI || selectedMethod == QuickPanelPaymentMethod.GABUNGAN) {
                            val isShort = effectivePaid > 0L && changeAmount < 0L
                            val isExactOrOver = totalBill > 0L && effectivePaid >= totalBill
                            Surface(
                                color = when {
                                    isShort -> palette.expenseContainer
                                    isExactOrOver -> palette.incomeContainer
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isShort) "Kurang Bayar" else "Kembalian",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isShort) palette.expenseText else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (!balancesVisible) {
                                            MASKED_RUPIAH
                                        } else if (isShort) {
                                            Formatters.formatRupiah(kotlin.math.abs(changeAmount))
                                        } else {
                                            Formatters.formatRupiah(changeAmount.coerceAtLeast(0L))
                                        },
                                        style = rupiahTextStyle(
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = when {
                                            isShort -> palette.expenseText
                                            isExactOrOver -> palette.incomeText
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.testTag("panel_kasir_kembalian_text")
                                    )
                                }
                            }
                        }

                        // Action buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { confirmClear = true },
                                enabled = cartItems.isNotEmpty() && !isSaving,
                                shape = RoundedCornerShape(14.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(cartItems.isNotEmpty()),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("panel_kasir_clear_button")
                            ) {
                                Text("Kosongkan", maxLines = 1, fontSize = 12.sp)
                            }
                            Button(
                                onClick = {
                                    val splits = buildSplits(
                                        method = selectedMethod,
                                        totalBill = totalBill,
                                        splitTunai = splitTunai,
                                        splitQris = splitQris,
                                        splitTransfer = splitTransfer
                                    )
                                    val summaryLabel = when (selectedMethod) {
                                        QuickPanelPaymentMethod.TUNAI -> PaymentMethod.TUNAI.label
                                        QuickPanelPaymentMethod.QRIS -> PaymentMethod.QRIS.label
                                        QuickPanelPaymentMethod.TRANSFER -> PaymentMethod.TRANSFER.label
                                        QuickPanelPaymentMethod.GABUNGAN -> "Gabungan"
                                    }
                                    onPayAndPrint(
                                        ModernQuickCheckoutPayload(
                                            finalTotal = totalBill,
                                            cashTenderedOrPaid = effectivePaid.coerceAtLeast(totalBill),
                                            changeAmount = (effectivePaid - totalBill).coerceAtLeast(0L),
                                            paymentSummaryLabel = summaryLabel,
                                            walletSplits = splits
                                        )
                                    )
                                },
                                enabled = canPay,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("panel_kasir_pay_print_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Print,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSaving) "Memproses..." else "Bayar & Cetak Struk",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                // Tab 1: Riwayat Struk hari ini
                if (todayOrders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Belum ada struk hari ini",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Struk pesanan lunas hari ini akan tampil di sini.",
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
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(todayOrders, key = { it.id.ifBlank { it.receiptNumber } }) { order ->
                            Surface(
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(16.dp),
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
                                            text = order.receiptNumber.ifBlank { "Struk" },
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = moneyText(order.finalTotal),
                                            style = rupiahTextStyle(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (order.orderStatusEnum == OrderStatus.CANCELLED) {
                                                palette.expenseText
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                    val timeLabel = if (order.orderAtMillis > 0L) {
                                        Formatters.formatTimeFromMillis(order.orderAtMillis)
                                    } else ""
                                    Text(
                                        text = "${order.paymentMethod} • $timeLabel${if (order.queueNumber.isNotBlank()) " • ${order.queueNumber}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onReprintOrder(order) },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = secondaryOutlinedColors(),
                                            border = secondaryOutlinedBorder(),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("panel_riwayat_reprint_${order.receiptNumber}")
                                        ) {
                                            Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Cetak", fontSize = 12.sp, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { onShareOrder(order) },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = secondaryOutlinedColors(),
                                            border = secondaryOutlinedBorder(),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("panel_riwayat_share_${order.receiptNumber}")
                                        ) {
                                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Bagikan", fontSize = 12.sp, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Status Toko footer
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (isOnline) palette.incomeContainer else palette.warningContainer,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = if (isOnline) palette.incomeText else palette.warningText,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isOnline) "Online" else "Offline Siap",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = if (isOnline) palette.incomeText else palette.warningText,
                            maxLines = 1
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Katalog Aktif: $activeMenuCount Menu",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = branchName,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onOpenPrinterSettings,
                    modifier = Modifier
                        .semantics {
                            contentDescription = if (isPrinterConnected) {
                                "Printer terhubung, ketuk untuk pengaturan"
                            } else {
                                "Printer belum terhubung, ketuk untuk menghubungkan"
                            }
                        }
                        .testTag("panel_kasir_printer_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = null,
                        tint = if (isPrinterConnected) palette.income else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    if (editingNoteItem != null) {
        val target = editingNoteItem!!
        AlertDialog(
            onDismissRequest = { editingNoteItem = null },
            title = { Text("Catatan Menu") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it.take(120) },
                    label = { Text(target.menuName) },
                    placeholder = { Text("Contoh: Tanpa pedas, sambal dipisah") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateItemNote(target.cartKey, noteDraft.trim())
                    editingNoteItem = null
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingNoteItem = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Kosongkan Keranjang?") },
            text = { Text("Semua item di keranjang saat ini akan dihapus.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearCart()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Kosongkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun QuickCashChip(
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun PanelCartItemRow(
    item: OrderItemLine,
    balancesVisible: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onSetQty: (Int) -> Unit,
    onEditNote: () -> Unit
) {
    var qtyText by remember(item.cartKey, item.qty) { mutableStateOf(item.qty.toString()) }

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.menuName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.variantsLabel.isNotBlank()) {
                        Text(
                            text = item.variantsLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (balancesVisible) Formatters.formatRupiah(item.lineTotal) else MASKED_RUPIAH,
                        style = rupiahTextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Start
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onEditNote,
                    modifier = Modifier.testTag("panel_item_note_${item.cartKey}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = "Catatan untuk ${item.menuName}",
                        tint = if (item.note.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (item.note.isNotBlank()) {
                Text(
                    text = "Catatan: ${item.note}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier.testTag("panel_item_minus_${item.cartKey}")
                ) {
                    Icon(
                        imageVector = if (item.qty <= 1) Icons.Outlined.DeleteOutline else Icons.Outlined.Remove,
                        contentDescription = "Kurangi ${item.menuName}",
                        modifier = Modifier.size(18.dp)
                    )
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(4)
                        qtyText = digits
                        val parsed = digits.toIntOrNull()
                        if (parsed != null && parsed >= 1) {
                            onSetQty(parsed)
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .width(64.dp)
                        .testTag("panel_item_qty_${item.cartKey}")
                )
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier.testTag("panel_item_plus_${item.cartKey}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Tambah ${item.menuName}",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun buildSplits(
    method: QuickPanelPaymentMethod,
    totalBill: Long,
    splitTunai: Long,
    splitQris: Long,
    splitTransfer: Long
): List<OrderPaymentSplit> {
    return when (method) {
        QuickPanelPaymentMethod.TUNAI -> listOf(OrderPaymentSplit(PaymentMethod.TUNAI.label, totalBill))
        QuickPanelPaymentMethod.QRIS -> listOf(OrderPaymentSplit(PaymentMethod.QRIS.label, totalBill))
        QuickPanelPaymentMethod.TRANSFER -> listOf(OrderPaymentSplit(PaymentMethod.TRANSFER.label, totalBill))
        QuickPanelPaymentMethod.GABUNGAN -> buildList {
            if (splitTunai > 0L) add(OrderPaymentSplit(PaymentMethod.TUNAI.label, splitTunai))
            if (splitQris > 0L) add(OrderPaymentSplit(PaymentMethod.QRIS.label, splitQris))
            if (splitTransfer > 0L) add(OrderPaymentSplit(PaymentMethod.TRANSFER.label, splitTransfer))
        }
    }
}

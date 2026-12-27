package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DiscountMode
import com.example.model.DiscountPromo
import com.example.model.FeeInputMode
import com.example.model.OrderItemLine
import com.example.model.OrderPaymentSplit
import com.example.model.OrderType
import com.example.model.PaymentMethod
import com.example.model.SalesOrder
import com.example.model.UserRole
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import android.net.Uri
import com.example.util.CompressedImageResult
import com.example.util.Formatters
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasirCartSheet(
    userRole: UserRole,
    cartItems: List<OrderItemLine>,
    editingDraft: SalesOrder?,
    visiblePlatforms: List<String>,
    isSaving: Boolean,
    initialOrderType: OrderType? = null,
    activeDiscounts: List<DiscountPromo> = emptyList(),
    onUpdateQty: (cartKey: String, delta: Int) -> Unit,
    onSetQty: (cartKey: String, newQty: Int) -> Unit = { _, _ -> },
    onUpdateItemNote: (cartKey: String, note: String) -> Unit,
    onAddPlatform: (String, (String) -> Unit) -> Unit,
    onUploadLampiran: suspend (image: CompressedImageResult, category: String, dateKey: String) -> Result<String> = { _, _, _ ->
        Result.failure(IllegalStateException("Layanan unggah lampiran belum tersedia."))
    },
    onProcessLampiranUri: (suspend (Uri) -> CompressedImageResult)? = null,
    qrisImageBase64: String? = null,
    qrisPayload: String? = null,
    onSaveQrisImage: ((CompressedImageResult) -> Unit)? = null,
    onSaveQrisSetting: ((CompressedImageResult?, String) -> Unit)? = null,
    onSaveDraft: (
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        subtotal: Long,
        finalTotal: Long,
        note: String,
        lampiranIds: List<String>
    ) -> Unit,
    onCompletePayment: (
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        subtotal: Long,
        finalTotal: Long,
        cashTenderedOrPaid: Long,
        changeAmount: Long,
        paymentSummaryLabel: String,
        walletSplits: List<OrderPaymentSplit>,
        note: String,
        lampiranIds: List<String>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalWarungColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val tomorrowKey = remember {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta")).apply {
            add(Calendar.DAY_OF_MONTH, 1)
        }
        Formatters.dateKeyFromMillis(cal.timeInMillis)
    }

    var orderType by remember(editingDraft, initialOrderType) {
        mutableStateOf(editingDraft?.orderTypeEnum ?: initialOrderType ?: OrderType.MAKAN_DI_TEMPAT)
    }
    var tableNumber by remember(editingDraft) { mutableStateOf(editingDraft?.tableNumber.orEmpty()) }
    var platformName by remember(editingDraft, visiblePlatforms) {
        mutableStateOf(
            editingDraft?.platformName?.takeIf { it.isNotBlank() }
                ?: visiblePlatforms.firstOrNull()
                ?: "GoFood"
        )
    }
    var feeMode by remember(editingDraft) { mutableStateOf(editingDraft?.feeModeEnum ?: FeeInputMode.PERSEN) }
    var feeInput by remember(editingDraft) {
        mutableStateOf(editingDraft?.feeInputValue?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var pickupDateKey by remember(editingDraft) {
        mutableStateOf(editingDraft?.pickupDateKey?.takeIf { it.isNotBlank() } ?: tomorrowKey)
    }
    var payPreOrderDpOnly by remember(editingDraft) {
        mutableStateOf((editingDraft?.downPayment ?: 0L) > 0L)
    }
    var downPaymentInput by remember(editingDraft) {
        mutableStateOf(editingDraft?.downPayment?.takeIf { it > 0L }?.toString().orEmpty())
    }

    var discountMode by remember(editingDraft) { mutableStateOf(editingDraft?.discountModeEnum ?: DiscountMode.NONE) }
    var discountInput by remember(editingDraft) {
        mutableStateOf(editingDraft?.discountValue?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var orderNote by remember(editingDraft) { mutableStateOf(editingDraft?.note.orEmpty()) }
    var makolLampiranItems by remember(editingDraft) {
        mutableStateOf(
            editingDraft?.parseLampiranIds().orEmpty().map { existingId ->
                PendingLampiranItem(
                    localId = existingId,
                    status = LampiranItemStatus.UPLOADED,
                    uploadedId = existingId
                )
            }
        )
    }

    var splitPaymentMode by remember { mutableStateOf(false) }
    var singleMethod by remember(orderType) {
        mutableStateOf(if (orderType == OrderType.MAKOL) PaymentMethod.SALDO_PLATFORM else PaymentMethod.TUNAI)
    }
    var cashReceivedInput by remember { mutableStateOf("") }

    var splitTunaiInput by remember { mutableStateOf("") }
    var splitQrisInput by remember { mutableStateOf("") }
    var splitTransferInput by remember { mutableStateOf("") }
    var splitPlatformInput by remember { mutableStateOf("") }

    var editingNoteLine by remember { mutableStateOf<OrderItemLine?>(null) }
    var editingNoteDraft by remember { mutableStateOf("") }
    var pendingRemoveLine by remember { mutableStateOf<OrderItemLine?>(null) }
    var showPickupDatePicker by remember { mutableStateOf(false) }
    var showNewPlatformDialog by remember { mutableStateOf(false) }
    var newPlatformInput by remember { mutableStateOf("") }
    var showQrisDialog by remember { mutableStateOf(false) }
    var pendingQrisConfirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val subtotal = remember(cartItems) { cartItems.sumOf { it.lineTotal } }
    val discountVal = discountInput.toLongOrNull() ?: 0L
    val discountAmount = when (discountMode) {
        DiscountMode.NONE -> 0L
        DiscountMode.NOMINAL -> discountVal.coerceIn(0L, subtotal)
        DiscountMode.PERSEN -> ((subtotal * discountVal.coerceIn(0L, 100L)) / 100L).coerceIn(0L, subtotal)
    }
    val finalTotal = (subtotal - discountAmount).coerceAtLeast(0L)

    val feeVal = feeInput.toLongOrNull() ?: 0L
    val platformFee = if (orderType == OrderType.MAKOL) {
        when (feeMode) {
            FeeInputMode.NONE -> 0L
            FeeInputMode.NOMINAL -> feeVal.coerceIn(0L, finalTotal)
            FeeInputMode.PERSEN -> ((finalTotal * feeVal.coerceIn(0L, 100L)) / 100L).coerceIn(0L, finalTotal)
        }
    } else 0L

    val targetCollectNow = when (orderType) {
        OrderType.MAKOL -> (finalTotal - platformFee).coerceAtLeast(0L)
        OrderType.PRE_ORDER -> if (payPreOrderDpOnly) {
            (downPaymentInput.toLongOrNull() ?: 0L).coerceIn(0L, finalTotal)
        } else {
            finalTotal
        }
        else -> finalTotal
    }

    val cashReceived = cashReceivedInput.toLongOrNull() ?: targetCollectNow
    val singleChange = if (!splitPaymentMode && singleMethod == PaymentMethod.TUNAI) {
        (cashReceived - targetCollectNow).coerceAtLeast(0L)
    } else 0L

    val sTunai = splitTunaiInput.toLongOrNull() ?: 0L
    val sQris = splitQrisInput.toLongOrNull() ?: 0L
    val sTransfer = splitTransferInput.toLongOrNull() ?: 0L
    val sPlat = splitPlatformInput.toLongOrNull() ?: 0L
    val splitTotalEntered = sTunai + sQris + sTransfer + sPlat
    val splitChange = (splitTotalEntered - targetCollectNow).coerceAtLeast(0L)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingDraft != null) "Keranjang (${editingDraft.receiptNumber})" else "Keranjang & Pembayaran",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                }
            }

            // Daftar Item di Keranjang
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    cartItems.forEachIndexed { idx, item ->
                        if (idx > 0) HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.menuName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                if (item.variantsLabel.isNotBlank()) {
                                    Text(
                                        text = item.variantsLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = "Catatan: ${item.note}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "${Formatters.formatRupiah(item.effectiveUnitPrice)} • Subtotal ${Formatters.formatRupiah(item.lineTotal)}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        editingNoteLine = item
                                        editingNoteDraft = item.note
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.NoteAdd,
                                        contentDescription = "Tambah catatan ${item.menuName}"
                                    )
                                }
                                IconButton(
                                    onClick = { onUpdateQty(item.cartKey, -1) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.expense,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Outlined.Remove,
                                                contentDescription = "Kurangi ${item.menuName}",
                                                tint = PutihBersih,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                EditableQtyField(
                                    qty = item.qty,
                                    itemName = item.menuName,
                                    onQtyChanged = { newQty -> onSetQty(item.cartKey, newQty) },
                                    onRequestRemove = { pendingRemoveLine = item },
                                    testTag = "kasir_cart_qty_input_${item.menuId}",
                                    itemKey = item.cartKey
                                )
                                IconButton(
                                    onClick = { onUpdateQty(item.cartKey, 1) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = palette.income,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Outlined.Add,
                                                contentDescription = "Tambah ${item.menuName}",
                                                tint = PutihBersih,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Jenis Pesanan
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Jenis Pesanan", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OrderType.entries.forEach { ot ->
                        FilterChip(
                            selected = orderType == ot,
                            onClick = {
                                orderType = ot
                                if (ot == OrderType.MAKOL) singleMethod = PaymentMethod.SALDO_PLATFORM
                                else if (singleMethod == PaymentMethod.SALDO_PLATFORM) singleMethod = PaymentMethod.TUNAI
                            },
                            label = { Text(ot.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = PutihBersih
                            )
                        )
                    }
                }

                when (orderType) {
                    OrderType.MAKAN_DI_TEMPAT -> {
                        OutlinedTextField(
                            value = tableNumber,
                            onValueChange = { if (it.length <= 20) tableNumber = it },
                            label = { Text("Nomor Meja (Opsional)") },
                            placeholder = { Text("Contoh: Meja 4") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OrderType.MAKOL -> {
                        Text("Platform Makol", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visiblePlatforms.forEach { plat ->
                                FilterChip(
                                    selected = platformName == plat,
                                    onClick = { platformName = plat },
                                    label = { Text(plat) }
                                )
                            }
                            if (userRole.canManageCategoriesAndPlatforms) {
                                FilterChip(
                                    selected = false,
                                    onClick = { showNewPlatformDialog = true },
                                    label = { Text("+ Platform") }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FeeInputMode.entries.forEach { m ->
                                FilterChip(
                                    selected = feeMode == m,
                                    onClick = { feeMode = m },
                                    label = { Text(m.label) }
                                )
                            }
                        }
                        if (feeMode != FeeInputMode.NONE) {
                            OutlinedTextField(
                                value = feeInput,
                                onValueChange = { raw -> feeInput = raw.filter { it.isDigit() }.take(9) },
                                label = {
                                    Text(if (feeMode == FeeInputMode.PERSEN) "Potongan Platform (%)" else "Potongan Platform (Rp)")
                                },
                                prefix = if (feeMode == FeeInputMode.NOMINAL) { { Text("Rp ") } } else null,
                                visualTransformation = if (feeMode == FeeInputMode.NOMINAL) {
                                    RupiahVisualTransformation()
                                } else {
                                    androidx.compose.ui.text.input.VisualTransformation.None
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LampiranAttachmentSection(
                            title = "Bukti Pesanan Online (Opsional)",
                            helperText = "Unggah screenshot GrabFood, GoFood, ShopeeFood, dll. Maks. 3 gambar (asli ≤ 15 MB, dikecilkan < 400 KB).",
                            items = makolLampiranItems,
                            category = "Makol",
                            dateKey = Formatters.todayDateKey(),
                            maxCount = 3,
                            onItemsChange = { makolLampiranItems = it },
                            onUploadImage = onUploadLampiran,
                            onProcessUri = onProcessLampiranUri
                        )
                    }
                    OrderType.PRE_ORDER -> {
                        OutlinedButton(
                            onClick = { showPickupDatePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tanggal Ambil: ${Formatters.formatDateFullIndonesian(pickupDateKey)}")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Bayar Uang Muka (DP) saja dulu", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = payPreOrderDpOnly, onCheckedChange = { payPreOrderDpOnly = it })
                        }
                        if (payPreOrderDpOnly) {
                            OutlinedTextField(
                                value = downPaymentInput,
                                onValueChange = { raw -> downPaymentInput = raw.filter { it.isDigit() }.take(9) },
                                label = { Text("Nominal Uang Muka / DP (Rp)") },
                                prefix = { Text("Rp ") },
                                visualTransformation = RupiahVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    OrderType.BAWA_PULANG -> Unit
                }
            }

            // Diskon
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Diskon", style = MaterialTheme.typography.titleSmall)
                if (activeDiscounts.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activeDiscounts.forEach { promo ->
                            val isPercent = promo.modeEnum == DiscountMode.PERSEN
                            val isSelected = discountMode == promo.modeEnum && discountInput == promo.value.toString()
                            val valueLabel = if (isPercent) "${promo.value}%" else Formatters.formatRupiah(promo.value)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    discountMode = promo.modeEnum
                                    discountInput = promo.value.toString()
                                },
                                label = { Text("${promo.name} ($valueLabel)") },
                                modifier = Modifier.testTag("kasir_promo_chip_${promo.id}")
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiscountMode.entries.forEach { dm ->
                        FilterChip(
                            selected = discountMode == dm,
                            onClick = { discountMode = dm },
                            label = { Text(dm.label) }
                        )
                    }
                }
                if (discountMode != DiscountMode.NONE) {
                    OutlinedTextField(
                        value = discountInput,
                        onValueChange = { raw -> discountInput = raw.filter { it.isDigit() }.take(9) },
                        label = {
                            Text(if (discountMode == DiscountMode.PERSEN) "Persentase Diskon (%)" else "Nominal Diskon (Rp)")
                        },
                        prefix = if (discountMode == DiscountMode.NOMINAL) { { Text("Rp ") } } else null,
                        visualTransformation = if (discountMode == DiscountMode.NOMINAL) {
                            RupiahVisualTransformation()
                        } else {
                            androidx.compose.ui.text.input.VisualTransformation.None
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kasir_discount_input")
                    )
                }
            }

            OutlinedTextField(
                value = orderNote,
                onValueChange = { if (it.length <= 200) orderNote = it },
                label = { Text("Catatan Pesanan (Opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Ringkasan Nominal
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SummaryPairRow("Subtotal Menu", Formatters.formatRupiah(subtotal))
                    if (discountAmount > 0L) {
                        SummaryPairRow("Diskon", "-${Formatters.formatRupiah(discountAmount)}")
                    }
                    if (orderType == OrderType.MAKOL && platformFee > 0L) {
                        SummaryPairRow("Potongan $platformName", "-${Formatters.formatRupiah(platformFee)}")
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SummaryPairRow(
                        label = if (orderType == OrderType.PRE_ORDER && payPreOrderDpOnly) "Bayar DP Sekarang" else "Total Masuk Kas",
                        value = Formatters.formatRupiah(targetCollectNow),
                        bold = true
                    )
                }
            }

            // Pembayaran (Tunggal atau Gabungan)
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Metode Pembayaran", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Gabungan", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(checked = splitPaymentMode, onCheckedChange = { splitPaymentMode = it })
                }
            }

            if (!splitPaymentMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.operationalMethods.forEach { method ->
                        FilterChip(
                            selected = singleMethod == method,
                            onClick = { singleMethod = method },
                            label = { Text(method.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = PutihBersih
                            )
                        )
                    }
                }

                if (singleMethod == PaymentMethod.TUNAI) {
                    OutlinedTextField(
                        value = cashReceivedInput,
                        onValueChange = { raw -> cashReceivedInput = raw.filter { it.isDigit() }.take(9) },
                        label = { Text("Uang Tunai Diterima (Kosong = Pas)") },
                        prefix = { Text("Rp ") },
                        visualTransformation = RupiahVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kasir_cash_received_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Pas" to targetCollectNow,
                            "20rb" to 20_000L,
                            "50rb" to 50_000L,
                            "100rb" to 100_000L
                        ).forEach { (lbl, amt) ->
                            FilterChip(
                                selected = false,
                                onClick = { cashReceivedInput = amt.toString() },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Surface(
                        color = if (cashReceived >= targetCollectNow) palette.incomeContainer else palette.expenseContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(if (cashReceived >= targetCollectNow) "Kembalian" else "Tunai Masih Kurang")
                            Text(
                                text = Formatters.formatRupiah(
                                    if (cashReceived >= targetCollectNow) singleChange else (targetCollectNow - cashReceived)
                                ),
                                style = rupiahTextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = if (cashReceived >= targetCollectNow) palette.incomeText else palette.expenseText
                            )
                        }
                    }
                } else if (singleMethod == PaymentMethod.QRIS) {
                    Button(
                        onClick = { showQrisDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.income,
                            contentColor = PutihBersih
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("kasir_show_qris_button")
                    ) {
                        Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tampilkan QRIS (${Formatters.formatRupiah(targetCollectNow)})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = splitTunaiInput,
                        onValueChange = { raw -> splitTunaiInput = raw.filter { it.isDigit() }.take(9) },
                        label = { Text("Nominal Tunai (Rp)") },
                        prefix = { Text("Rp ") },
                        visualTransformation = RupiahVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = splitQrisInput,
                        onValueChange = { raw -> splitQrisInput = raw.filter { it.isDigit() }.take(9) },
                        label = { Text("Nominal QRIS (Rp)") },
                        prefix = { Text("Rp ") },
                        visualTransformation = RupiahVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (sQris > 0L) {
                        OutlinedButton(
                            onClick = { showQrisDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("kasir_split_show_qris_button")
                        ) {
                            Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tampilkan QRIS (${Formatters.formatRupiah(sQris)})")
                        }
                    }
                    OutlinedTextField(
                        value = splitTransferInput,
                        onValueChange = { raw -> splitTransferInput = raw.filter { it.isDigit() }.take(9) },
                        label = { Text("Nominal Transfer / Rekening (Rp)") },
                        prefix = { Text("Rp ") },
                        visualTransformation = RupiahVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (orderType == OrderType.MAKOL) {
                        OutlinedTextField(
                            value = splitPlatformInput,
                            onValueChange = { raw -> splitPlatformInput = raw.filter { it.isDigit() }.take(9) },
                            label = { Text("Nominal Saldo Platform (Rp)") },
                            prefix = { Text("Rp ") },
                            visualTransformation = RupiahVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Surface(
                        color = if (splitTotalEntered >= targetCollectNow) palette.incomeContainer else palette.expenseContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(if (splitTotalEntered >= targetCollectNow) "Kembalian (Tunai)" else "Kurang Bayar")
                            Text(
                                text = Formatters.formatRupiah(
                                    if (splitTotalEntered >= targetCollectNow) splitChange else (targetCollectNow - splitTotalEntered)
                                ),
                                style = rupiahTextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = if (splitTotalEntered >= targetCollectNow) palette.incomeText else palette.expenseText
                            )
                        }
                    }
                }
            }

            // Tombol Simpan Sementara & Bayar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val uploadedIds = if (orderType == OrderType.MAKOL) {
                            makolLampiranItems
                                .filter { it.status == LampiranItemStatus.UPLOADED }
                                .mapNotNull { it.uploadedId }
                                .distinct()
                                .take(3)
                        } else emptyList()
                        onSaveDraft(
                            orderType,
                            tableNumber,
                            if (orderType == OrderType.MAKOL) platformName else "",
                            platformFee,
                            if (orderType == OrderType.MAKOL) feeMode else FeeInputMode.NONE,
                            if (orderType == OrderType.MAKOL) feeVal else 0L,
                            if (orderType == OrderType.PRE_ORDER) pickupDateKey else "",
                            if (orderType == OrderType.PRE_ORDER) (downPaymentInput.toLongOrNull() ?: 0L) else 0L,
                            discountMode,
                            discountVal,
                            discountAmount,
                            subtotal,
                            finalTotal,
                            orderNote,
                            uploadedIds
                        )
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder(enabled = !isSaving),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("kasir_save_draft_button")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan Sementara")
                }

                Button(
                    onClick = {
                        if (targetCollectNow <= 0L) {
                            Toast.makeText(
                                context,
                                "Nominal bayar Rp 0. Gunakan 'Simpan Sementara' jika belum dibayar.",
                                Toast.LENGTH_LONG
                            ).show()
                            return@Button
                        }
                        val uploadedIds = if (orderType == OrderType.MAKOL) {
                            makolLampiranItems
                                .filter { it.status == LampiranItemStatus.UPLOADED }
                                .mapNotNull { it.uploadedId }
                                .distinct()
                                .take(3)
                        } else emptyList()

                        if (!splitPaymentMode) {
                            if (singleMethod == PaymentMethod.TUNAI && cashReceived < targetCollectNow) {
                                Toast.makeText(context, "Uang tunai diterima masih kurang.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val finalizeSingle = {
                                onCompletePayment(
                                    orderType,
                                    tableNumber,
                                    if (orderType == OrderType.MAKOL) platformName else "",
                                    platformFee,
                                    if (orderType == OrderType.MAKOL) feeMode else FeeInputMode.NONE,
                                    if (orderType == OrderType.MAKOL) feeVal else 0L,
                                    if (orderType == OrderType.PRE_ORDER) pickupDateKey else "",
                                    if (orderType == OrderType.PRE_ORDER && payPreOrderDpOnly) targetCollectNow else 0L,
                                    discountMode,
                                    discountVal,
                                    discountAmount,
                                    subtotal,
                                    finalTotal,
                                    if (singleMethod == PaymentMethod.TUNAI) cashReceived else targetCollectNow,
                                    singleChange,
                                    singleMethod.label,
                                    listOf(OrderPaymentSplit(method = singleMethod.label, amount = targetCollectNow)),
                                    orderNote,
                                    uploadedIds
                                )
                            }
                            if (singleMethod == PaymentMethod.QRIS) {
                                pendingQrisConfirmAction = finalizeSingle
                                showQrisDialog = true
                            } else {
                                finalizeSingle()
                            }
                        } else {
                            if (splitTotalEntered < targetCollectNow) {
                                Toast.makeText(context, "Total pembayaran gabungan masih kurang.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (splitChange > sTunai) {
                                Toast.makeText(context, "Kelebihan pembayaran melebihi nominal Tunai.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val netTunai = (sTunai - splitChange).coerceAtLeast(0L)
                            val splits = buildList {
                                if (netTunai > 0L) add(OrderPaymentSplit(PaymentMethod.TUNAI.label, netTunai))
                                if (sQris > 0L) add(OrderPaymentSplit(PaymentMethod.QRIS.label, sQris))
                                if (sTransfer > 0L) add(OrderPaymentSplit(PaymentMethod.TRANSFER.label, sTransfer))
                                if (sPlat > 0L) add(OrderPaymentSplit(PaymentMethod.SALDO_PLATFORM.label, sPlat))
                            }
                            val label = if (splits.size == 1) {
                                splits.first().method
                            } else {
                                "Gabungan (${splits.joinToString("+") { it.method }})"
                            }
                            val finalizeSplit = {
                                onCompletePayment(
                                    orderType,
                                    tableNumber,
                                    if (orderType == OrderType.MAKOL) platformName else "",
                                    platformFee,
                                    if (orderType == OrderType.MAKOL) feeMode else FeeInputMode.NONE,
                                    if (orderType == OrderType.MAKOL) feeVal else 0L,
                                    if (orderType == OrderType.PRE_ORDER) pickupDateKey else "",
                                    if (orderType == OrderType.PRE_ORDER && payPreOrderDpOnly) targetCollectNow else 0L,
                                    discountMode,
                                    discountVal,
                                    discountAmount,
                                    subtotal,
                                    finalTotal,
                                    splitTotalEntered,
                                    splitChange,
                                    label,
                                    splits,
                                    orderNote,
                                    uploadedIds
                                )
                            }
                            if (sQris > 0L) {
                                pendingQrisConfirmAction = finalizeSplit
                                showQrisDialog = true
                            } else {
                                finalizeSplit()
                            }
                        }
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = PutihBersih
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("kasir_pay_button")
                ) {
                    Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isSaving) "Menyimpan..." else "Bayar & Simpan")
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    editingNoteLine?.let { line ->
        AlertDialog(
            onDismissRequest = { editingNoteLine = null },
            title = { Text("Catatan untuk ${line.menuName}") },
            text = {
                OutlinedTextField(
                    value = editingNoteDraft,
                    onValueChange = { if (it.length <= 100) editingNoteDraft = it },
                    label = { Text("Catatan") },
                    placeholder = { Text("Contoh: tidak pedas, pisah kuah") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateItemNote(line.cartKey, editingNoteDraft)
                        editingNoteLine = null
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingNoteLine = null }) { Text("Batal") }
            }
        )
    }

    pendingRemoveLine?.let { line ->
        ConfirmRemoveCartItemDialog(
            menuName = line.menuName,
            onConfirmRemove = {
                onUpdateQty(line.cartKey, -line.qty)
                pendingRemoveLine = null
            },
            onCancel = { pendingRemoveLine = null }
        )
    }

    if (showPickupDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.millisFromDateKey(pickupDateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showPickupDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            pickupDateKey = Formatters.dateKeyFromMillis(millis)
                        }
                        showPickupDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showPickupDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showNewPlatformDialog) {
        AlertDialog(
            onDismissRequest = { showNewPlatformDialog = false },
            title = { Text("Tambah Platform Makol") },
            text = {
                OutlinedTextField(
                    value = newPlatformInput,
                    onValueChange = { if (it.length <= 40) newPlatformInput = it },
                    label = { Text("Nama Platform") },
                    placeholder = { Text("Contoh: Maxim Food / GrabMart") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = newPlatformInput.trim()
                        if (cleaned.isNotBlank()) {
                            onAddPlatform(cleaned) { added -> platformName = added }
                            newPlatformInput = ""
                            showNewPlatformDialog = false
                        }
                    }
                ) { Text("Tambah") }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlatformDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showQrisDialog) {
        val displayAmount = if (splitPaymentMode) sQris.coerceAtLeast(0L) else targetCollectNow
        val confirmAction = pendingQrisConfirmAction
        QrisPaymentDialog(
            amountToPay = displayAmount,
            qrisImageBase64 = qrisImageBase64,
            qrisPayload = qrisPayload,
            canManageQris = userRole == UserRole.CEO || userRole == UserRole.OWNER,
            onUploadQrisImage = onSaveQrisImage,
            onUploadQrisSetting = onSaveQrisSetting,
            onPaymentReceived = if (confirmAction != null) {
                {
                    showQrisDialog = false
                    pendingQrisConfirmAction = null
                    confirmAction()
                }
            } else {
                {
                    // Bahkan jika dibuka dari tombol "Tampilkan QRIS", pastikan tombol Pembayaran Diterima siap dipakai saat nominal > 0
                    if (displayAmount > 0L) {
                        val uploadedIds = if (orderType == OrderType.MAKOL) {
                            makolLampiranItems
                                .filter { it.status == LampiranItemStatus.UPLOADED }
                                .mapNotNull { it.uploadedId }
                                .distinct()
                                .take(3)
                        } else emptyList()
                        showQrisDialog = false
                        if (!splitPaymentMode) {
                            onCompletePayment(
                                orderType,
                                tableNumber,
                                if (orderType == OrderType.MAKOL) platformName else "",
                                platformFee,
                                if (orderType == OrderType.MAKOL) feeMode else FeeInputMode.NONE,
                                if (orderType == OrderType.MAKOL) feeVal else 0L,
                                if (orderType == OrderType.PRE_ORDER) pickupDateKey else "",
                                if (orderType == OrderType.PRE_ORDER && payPreOrderDpOnly) targetCollectNow else 0L,
                                discountMode,
                                discountVal,
                                discountAmount,
                                subtotal,
                                finalTotal,
                                targetCollectNow,
                                0L,
                                PaymentMethod.QRIS.label,
                                listOf(OrderPaymentSplit(method = PaymentMethod.QRIS.label, amount = targetCollectNow)),
                                orderNote,
                                uploadedIds
                            )
                        }
                    } else {
                        showQrisDialog = false
                    }
                }
            },
            onCancelPayment = {
                showQrisDialog = false
                pendingQrisConfirmAction = null
            },
            onDismiss = {
                showQrisDialog = false
                pendingQrisConfirmAction = null
            }
        )
    }
}

@Composable
private fun SummaryPairRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodyMedium
        )
        Text(
            text = value,
            style = rupiahTextStyle(
                fontSize = if (bold) 16.sp else 14.sp,
                fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold
            )
        )
    }
}

package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FeeInputMode
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungCategories
import com.example.model.WarungCategory
import com.example.model.WarungTransaction
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.CompressedImageResult
import com.example.util.Formatters
import com.example.util.ReceiptImageHelper
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormSheet(
    userRole: UserRole,
    initialType: TransactionType,
    editingTransaction: WarungTransaction?,
    visibleIncomeCategories: List<String>,
    visibleExpenseCategories: List<String>,
    visiblePlatforms: List<String>,
    allCategories: List<WarungCategory>,
    isSaving: Boolean,
    onAddCategory: (String, TransactionType, onAdded: (String) -> Unit) -> Unit,
    onUpdateCategory: (categoryId: String, newName: String, hidden: Boolean) -> Unit,
    onAddPlatform: (String, onAdded: (String) -> Unit) -> Unit,
    onUploadLampiran: suspend (image: CompressedImageResult, category: String, dateKey: String) -> Result<String> = { _, _, _ ->
        Result.failure(IllegalStateException("Layanan unggah lampiran belum tersedia."))
    },
    onProcessLampiranUri: (suspend (Uri) -> CompressedImageResult)? = null,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        type: TransactionType,
        netAmount: Long,
        grossAmount: Long,
        platformFee: Long,
        platformName: String,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        category: String,
        paymentMethod: PaymentMethod,
        note: String,
        receiptPhotoBase64: String,
        lampiranIds: List<String>,
        dateKey: String
    ) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalWarungColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedType by remember(editingTransaction, initialType) {
        mutableStateOf(editingTransaction?.transactionType ?: initialType)
    }

    var rawDigits by remember(editingTransaction) {
        val initialGross = editingTransaction?.let {
            if (it.isMakol) it.effectiveGrossAmount else it.amount
        } ?: 0L
        mutableStateOf(if (initialGross > 0L) initialGross.toString() else "")
    }

    val currentCategories = remember(selectedType, visibleIncomeCategories, visibleExpenseCategories) {
        val base = if (selectedType == TransactionType.PEMASUKAN) {
            visibleIncomeCategories
        } else {
            visibleExpenseCategories
        }
        val list = base.ifEmpty { WarungCategories.forType(selectedType) }
        val existingCat = editingTransaction?.category
        if (!existingCat.isNullOrBlank() && editingTransaction?.transactionType == selectedType && existingCat !in list) {
            list + existingCat
        } else {
            list
        }
    }

    var selectedCategory by remember(editingTransaction, selectedType) {
        val initial = editingTransaction?.category?.takeIf { it.isNotBlank() }
            ?: currentCategories.first()
        mutableStateOf(initial)
    }

    val isMakolSelected = selectedType == TransactionType.PEMASUKAN &&
        selectedCategory.equals("Makol", ignoreCase = true)

    val availablePlatforms = remember(visiblePlatforms, editingTransaction) {
        val base = visiblePlatforms.ifEmpty { WarungCategories.defaultPlatforms }
        val existingPlat = editingTransaction?.platformName
        if (!existingPlat.isNullOrBlank() && existingPlat !in base) base + existingPlat else base
    }

    var selectedPlatform by remember(editingTransaction) {
        mutableStateOf(
            editingTransaction?.platformName?.ifBlank { availablePlatforms.firstOrNull() ?: "GoFood" }
                ?: availablePlatforms.firstOrNull()
                ?: "GoFood"
        )
    }
    var feeInputMode by remember(editingTransaction) {
        mutableStateOf(
            editingTransaction?.feeModeEnum?.takeIf { it != FeeInputMode.NONE }
                ?: FeeInputMode.PERSEN
        )
    }
    var feeDigits by remember(editingTransaction) {
        mutableStateOf(
            if (editingTransaction != null && editingTransaction.feeInputValue > 0L) {
                editingTransaction.feeInputValue.toString()
            } else {
                ""
            }
        )
    }

    var selectedPayment by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.paymentMethodEnum ?: PaymentMethod.TUNAI)
    }
    var note by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.note ?: "")
    }
    var receiptPhotoBase64 by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.receiptPhotoBase64 ?: "")
    }
    var lampiranItems by remember(editingTransaction) {
        mutableStateOf(
            editingTransaction?.lampiranIds.orEmpty().map { existingId ->
                PendingLampiranItem(
                    localId = existingId,
                    status = LampiranItemStatus.UPLOADED,
                    uploadedId = existingId
                )
            }
        )
    }
    var dateKey by remember(editingTransaction) {
        mutableStateOf(
            if (userRole == UserRole.STAF) Formatters.todayDateKey()
            else editingTransaction?.dateKey?.ifBlank { Formatters.todayDateKey() } ?: Formatters.todayDateKey()
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showQuickAddCategory by remember { mutableStateOf(false) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showQuickAddPlatform by remember { mutableStateOf(false) }
    var showPhotoPreview by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val grossAmount = rawDigits.toLongOrNull() ?: 0L
    val feeValue = feeDigits.toLongOrNull() ?: 0L
    val computedPlatformFee = if (!isMakolSelected) {
        0L
    } else when (feeInputMode) {
        FeeInputMode.NONE -> 0L
        FeeInputMode.NOMINAL -> feeValue.coerceIn(0L, grossAmount)
        FeeInputMode.PERSEN -> {
            val pct = feeValue.coerceIn(0L, 100L)
            ((grossAmount * pct) / 100.0).roundToLong().coerceIn(0L, grossAmount)
        }
    }
    val computedNetAmount = (grossAmount - computedPlatformFee).coerceAtLeast(0L)

    val decodedPreview = remember(receiptPhotoBase64) {
        ReceiptImageHelper.decodeBase64ToImageBitmap(receiptPhotoBase64)
    }

    val isDark = palette.isDark
    val lowPower = LocalLowPowerMode.current
    val isIncomeSelected = selectedType == TransactionType.PEMASUKAN
    val headerStart = if (isIncomeSelected) {
        if (isDark) Color(0xFF1A7F5B) else Color(0xFF1E9B6E)
    } else {
        if (isDark) Color(0xFFB54131) else Color(0xFFD44E3B)
    }
    val headerEnd = if (isIncomeSelected) {
        if (isDark) Color(0xFF115E42) else Color(0xFF147754)
    } else {
        if (isDark) Color(0xFF8C2A1E) else Color(0xFFAB3526)
    }
    val activeAccent = if (isIncomeSelected) palette.incomeText else palette.expenseText
    val activeContainer = if (isIncomeSelected) palette.incomeContainer else palette.expenseContainer

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header gradasi mengikuti jenis transaksi (Hijau Pemasukan / Terakota Pengeluaran)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = headerStart,
                shadowElevation = if (lowPower) 0.dp else 3.dp,
                border = BorderStroke(1.dp, PutihBersih.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(headerStart, headerEnd)))
                        .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PutihBersih.copy(alpha = 0.20f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isIncomeSelected) {
                                    Icons.AutoMirrored.Outlined.TrendingUp
                                } else {
                                    Icons.AutoMirrored.Outlined.TrendingDown
                                },
                                contentDescription = null,
                                tint = PutihBersih,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingTransaction == null) "Catat Transaksi" else "Ubah Transaksi",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = PutihBersih
                        )
                        Text(
                            text = if (isIncomeSelected) {
                                "Masukkan rincian uang masuk warung"
                            } else {
                                "Masukkan rincian belanja atau pengeluaran"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = PutihBersih.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Surface(
                            shape = CircleShape,
                            color = PutihBersih.copy(alpha = 0.18f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Tutup",
                                    tint = PutihBersih,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (editingTransaction != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Dicatat: ${editingTransaction.recorderDisplayName} • ${Formatters.formatDateTimeFromMillis(editingTransaction.transactionAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (editingTransaction.updatedAtMillis > editingTransaction.transactionAtMillis + 2000L &&
                            editingTransaction.editorDisplayName.isNotBlank()
                        ) {
                            Text(
                                text = "Diubah: ${editingTransaction.editorDisplayName} • ${Formatters.formatDateTimeFromMillis(editingTransaction.updatedAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Pilihan Pemasukan / Pengeluaran bergaya kartu modern
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TransactionType.entries.forEach { type ->
                    val selected = selectedType == type
                    val isInc = type == TransactionType.PEMASUKAN
                    val selStart = if (isInc) {
                        if (isDark) Color(0xFF1A7F5B) else Color(0xFF1E9B6E)
                    } else {
                        if (isDark) Color(0xFFB54131) else Color(0xFFD44E3B)
                    }
                    val selEnd = if (isInc) {
                        if (isDark) Color(0xFF115E42) else Color(0xFF147754)
                    } else {
                        if (isDark) Color(0xFF8C2A1E) else Color(0xFFAB3526)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) selStart else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (selected) 1.dp else 1.dp,
                            color = if (selected) PutihBersih.copy(alpha = 0.22f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        ),
                        shadowElevation = if (selected && !lowPower) 3.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                selectedType = type
                                val nextList = if (type == TransactionType.PEMASUKAN) {
                                    visibleIncomeCategories.ifEmpty { WarungCategories.pemasukan }
                                } else {
                                    visibleExpenseCategories.ifEmpty { WarungCategories.pengeluaran }
                                }
                                if (selectedCategory !in nextList) selectedCategory = nextList.first()
                                if (type == TransactionType.PENGELUARAN && selectedPayment == PaymentMethod.SALDO_PLATFORM) {
                                    selectedPayment = PaymentMethod.TUNAI
                                }
                            }
                            .testTag("type_button_${type.value.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .then(
                                    if (selected) Modifier.background(Brush.horizontalGradient(listOf(selStart, selEnd)))
                                    else Modifier
                                )
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isInc) Icons.AutoMirrored.Outlined.TrendingUp else Icons.AutoMirrored.Outlined.TrendingDown,
                                contentDescription = null,
                                tint = if (selected) PutihBersih else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) PutihBersih else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Grup 1: Nominal & Tanggal
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isMakolSelected) "Pemasukan Kotor (Rupiah)" else "Nominal (Rupiah)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = rawDigits,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() }.take(11)
                            rawDigits = filtered.trimStart('0')
                            validationError = null
                        },
                        prefix = {
                            Text(
                                text = "Rp ",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = activeAccent
                            )
                        },
                        placeholder = { Text("0", style = MaterialTheme.typography.headlineMedium) },
                        textStyle = rupiahTextStyle(
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Start
                        ).copy(
                            fontFamily = InterFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        visualTransformation = RupiahVisualTransformation(),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = activeContainer.copy(alpha = 0.25f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            focusedBorderColor = headerStart,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("amount_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        val quickAmounts = listOf(
                            5_000L to "+5rb",
                            10_000L to "+10rb",
                            20_000L to "+20rb",
                            50_000L to "+50rb",
                            100_000L to "+100rb"
                        )
                        quickAmounts.forEach { (value, label) ->
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = activeContainer,
                                border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable {
                                        val current = rawDigits.toLongOrNull() ?: 0L
                                        rawDigits = (current + value).coerceAtMost(100_000_000_000L).toString()
                                        validationError = null
                                    }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = activeAccent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                        if (rawDigits.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable { rawDigits = "" }
                            ) {
                                Text(
                                    text = "Hapus",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    Text(
                        text = if (userRole == UserRole.STAF) "Tanggal (Otomatis Hari Ini)" else "Tanggal",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { if (userRole != UserRole.STAF) showDatePicker = true },
                        enabled = userRole != UserRole.STAF,
                        shape = RoundedCornerShape(14.dp),
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(enabled = userRole != UserRole.STAF),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("date_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val todayTag = if (dateKey == Formatters.todayDateKey()) " (Hari Ini)" else ""
                        Text(
                            text = "${Formatters.formatDateFullIndonesian(dateKey)}$todayTag",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Grup 2: Kategori
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Label,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Kategori",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (userRole.canManageCategoriesAndPlatforms) {
                            TextButton(
                                onClick = { showCategoryManager = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kelola", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        currentCategories.forEach { category ->
                            val isSelected = selectedCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedCategory = category
                                    if (category.equals("Makol", ignoreCase = true) &&
                                        selectedType == TransactionType.PEMASUKAN &&
                                        editingTransaction == null
                                    ) {
                                        selectedPayment = PaymentMethod.SALDO_PLATFORM
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                label = {
                                    Text(
                                        text = category,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = activeContainer,
                                    selectedLabelColor = activeAccent,
                                    selectedLeadingIconColor = activeAccent
                                )
                            )
                        }
                        if (userRole.canManageCategoriesAndPlatforms) {
                            AssistChip(
                                onClick = { showQuickAddCategory = true },
                                shape = RoundedCornerShape(12.dp),
                                label = {
                                    Text(
                                        text = "Kategori Baru",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier.testTag("add_new_category_chip")
                            )
                        }
                    }
                }
            }

            // Bagian Khusus MAKOL (Makan Online)
            AnimatedVisibility(visible = isMakolSelected) {
                Surface(
                    color = palette.goldContainer,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.DeliveryDining,
                                contentDescription = null,
                                tint = palette.gold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Detail Makol (Makan Online)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = "Platform",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availablePlatforms.forEach { plat ->
                                val selected = selectedPlatform.equals(plat, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedPlatform = plat },
                                    shape = RoundedCornerShape(12.dp),
                                    label = { Text(plat) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = PutihBersih
                                    )
                                )
                            }
                            if (userRole.canManageCategoriesAndPlatforms) {
                                AssistChip(
                                    onClick = { showQuickAddPlatform = true },
                                    shape = RoundedCornerShape(12.dp),
                                    label = { Text("+ Platform", color = MaterialTheme.colorScheme.primary) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }

                        Text(
                            text = "Potongan Platform",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val modes = listOf(FeeInputMode.PERSEN, FeeInputMode.NOMINAL)
                            modes.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = feeInputMode == mode,
                                    onClick = {
                                        feeInputMode = mode
                                        feeDigits = ""
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = MaterialTheme.colorScheme.primary,
                                        activeContentColor = PutihBersih
                                    )
                                ) {
                                    Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = feeDigits,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }
                                feeDigits = if (feeInputMode == FeeInputMode.PERSEN) {
                                    digits.take(3)
                                } else {
                                    digits.take(11)
                                }
                            },
                            label = {
                                Text(if (feeInputMode == FeeInputMode.PERSEN) "Persentase Potongan (%)" else "Nominal Potongan (Rp)")
                            },
                            prefix = if (feeInputMode == FeeInputMode.NOMINAL) {
                                { Text("Rp ") }
                            } else null,
                            suffix = if (feeInputMode == FeeInputMode.PERSEN) {
                                { Text("%") }
                            } else null,
                            placeholder = { Text("0") },
                            visualTransformation = if (feeInputMode == FeeInputMode.NOMINAL) {
                                RupiahVisualTransformation()
                            } else {
                                androidx.compose.ui.text.input.VisualTransformation.None
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("makol_fee_input")
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                MakolPreviewRow("Pemasukan Kotor", Formatters.formatRupiah(grossAmount), MaterialTheme.colorScheme.onSurface)
                                MakolPreviewRow("Potongan ($selectedPlatform)", "-${Formatters.formatRupiah(computedPlatformFee)}", palette.expenseText)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                MakolPreviewRow("Pemasukan Bersih", Formatters.formatRupiah(computedNetAmount), palette.incomeText, bold = true)
                            }
                        }
                    }
                }
            }

            // Grup 3: Metode Pembayaran / Dibayar dari (2x2 kartu warna serasi Saldo Dompet)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (selectedType == TransactionType.PENGELUARAN) "Dibayar dari" else "Metode Bayar",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("tx_payment_section_label")
                    )
                    val methodRows = PaymentMethod.operationalMethods.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        methodRows.forEach { rowMethods ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowMethods.forEach { method ->
                                    val selected = selectedPayment == method
                                    val walletStyle = rememberWalletBadgeStyle(method.label)
                                    val icon = when (method) {
                                        PaymentMethod.TUNAI -> Icons.Outlined.Payments
                                        PaymentMethod.QRIS -> Icons.Outlined.QrCode2
                                        PaymentMethod.TRANSFER -> Icons.Outlined.AccountBalance
                                        PaymentMethod.SALDO_PLATFORM -> Icons.Outlined.DeliveryDining
                                        PaymentMethod.UANG_LACI -> Icons.Outlined.Payments
                                    }
                                    val displayLabel = when (method) {
                                        PaymentMethod.TRANSFER -> "Transfer"
                                        else -> method.label
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) walletStyle.bg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        border = BorderStroke(
                                            width = if (selected) 1.8.dp else 1.dp,
                                            color = if (selected) walletStyle.content else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { selectedPayment = method }
                                            .testTag("tx_wallet_${method.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (selected) walletStyle.content.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = null,
                                                        tint = if (selected) walletStyle.content else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = displayLabel,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                                ),
                                                color = if (selected) walletStyle.content else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Grup 4: Catatan & Lampiran Bukti
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Catatan (Opsional)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(200) },
                        placeholder = {
                            Text(
                                if (selectedType == TransactionType.PEMASUKAN) {
                                    "Contoh: 4 porsi ayam penyet + es teh"
                                } else {
                                    "Contoh: Belanja cabai, minyak, dan beras"
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_input")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    val attachmentTitle = if (isMakolSelected) {
                        "Bukti Pesanan Online (Opsional)"
                    } else {
                        "Foto Nota / Bukti (Opsional)"
                    }
                    val attachmentHelper = if (isMakolSelected) {
                        "Unggah screenshot GrabFood, GoFood, ShopeeFood, dll. Maks. 3 gambar (asli ≤ 15 MB, dikecilkan maks. 1280 px & < 400 KB)."
                    } else {
                        "Unggah foto nota atau screenshot bukti (PNG/JPG hingga 15 MB). Otomatis dikecilkan maks. 1280 px & < 400 KB."
                    }
                    LampiranAttachmentSection(
                        title = attachmentTitle,
                        helperText = attachmentHelper,
                        items = lampiranItems,
                        category = selectedCategory,
                        dateKey = dateKey,
                        maxCount = 3,
                        onItemsChange = { lampiranItems = it },
                        onUploadImage = onUploadLampiran,
                        onProcessUri = onProcessLampiranUri
                    )

                    if (decodedPreview != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    bitmap = decodedPreview,
                                    contentDescription = "Foto nota lama",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showPhotoPreview = true }
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Foto Nota Lama", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Tersimpan dari pencatatan sebelumnya",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { receiptPhotoBase64 = "" }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus foto nota lama", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            if (validationError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.expenseContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.expenseText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Tombol Simpan gradasi menonjol
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = headerStart,
                shadowElevation = if (lowPower || isSaving) 0.dp else 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !isSaving) {
                        val netToSave = if (isMakolSelected) computedNetAmount else grossAmount
                        if (grossAmount <= 0L || netToSave <= 0L) {
                            validationError = "Nominal bersih harus lebih dari Rp 0"
                            return@clickable
                        }
                        val uploadedLampiranIds = lampiranItems
                            .filter { it.status == LampiranItemStatus.UPLOADED }
                            .mapNotNull { it.uploadedId }
                            .distinct()
                            .take(3)
                        onSave(
                            editingTransaction?.id,
                            selectedType,
                            netToSave,
                            grossAmount,
                            computedPlatformFee,
                            if (isMakolSelected) selectedPlatform else "",
                            if (isMakolSelected) feeInputMode else FeeInputMode.NONE,
                            if (isMakolSelected) feeValue else 0L,
                            selectedCategory,
                            selectedPayment,
                            note,
                            receiptPhotoBase64,
                            uploadedLampiranIds,
                            dateKey
                        )
                    }
                    .testTag("save_transaction_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                if (isSaving) listOf(headerStart.copy(alpha = 0.7f), headerEnd.copy(alpha = 0.7f))
                                else listOf(headerStart, headerEnd)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = PutihBersih, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Menyimpan...",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PutihBersih
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = PutihBersih,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val label = if (editingTransaction == null) {
                            "SIMPAN ${selectedType.label.uppercase()}"
                        } else {
                            "SIMPAN PERUBAHAN"
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = PutihBersih
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = Formatters.millisFromDateKey(dateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateKey = Formatters.dateKeyFromMillis(millis)
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showQuickAddCategory) {
        QuickAddCategoryDialog(
            type = selectedType,
            isSaving = isSaving,
            onConfirm = { newCatName ->
                onAddCategory(newCatName, selectedType) { createdName ->
                    selectedCategory = createdName
                }
                showQuickAddCategory = false
            },
            onDismiss = { showQuickAddCategory = false }
        )
    }

    if (showQuickAddPlatform) {
        var newPlat by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickAddPlatform = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Tambah Platform Makol") },
            text = {
                OutlinedTextField(
                    value = newPlat,
                    onValueChange = { newPlat = it.take(40) },
                    placeholder = { Text("Contoh: MaximFood, GrabMart, ShopeeFood") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPlat.isNotBlank()) {
                            onAddPlatform(newPlat.trim()) { created ->
                                selectedPlatform = created
                            }
                            showQuickAddPlatform = false
                        }
                    },
                    enabled = newPlat.isNotBlank() && !isSaving
                ) { Text("Tambah") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickAddPlatform = false }) { Text("Batal") }
            }
        )
    }

    if (showCategoryManager) {
        CategoryManagerDialog(
            initialType = selectedType,
            categories = allCategories,
            isSaving = isSaving,
            onAddCategory = { name, t -> onAddCategory(name, t) { } },
            onUpdateCategory = onUpdateCategory,
            onDismiss = { showCategoryManager = false }
        )
    }

    if (showPhotoPreview && decodedPreview != null) {
        ReceiptPhotoDialog(
            imageBitmap = decodedPreview,
            title = "Foto Nota ($selectedCategory)",
            onDismiss = { showPhotoPreview = false }
        )
    }
}

@Composable
private fun MakolPreviewRow(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = rupiahTextStyle(
                fontSize = 14.sp,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = color
        )
    }
}

@Composable
fun ReceiptPhotoDialog(
    imageBitmap: androidx.compose.ui.graphics.ImageBitmap,
    title: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Tutup") }
        }
    )
}


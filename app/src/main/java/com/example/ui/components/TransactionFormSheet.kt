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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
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
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.Formatters
import com.example.util.ReceiptImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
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

    fun handlePickedUri(uri: Uri) {
        isProcessingPhoto = true
        scope.launch {
            try {
                val encoded = withContext(Dispatchers.IO) {
                    ReceiptImageHelper.compressUriToBase64(context, uri)
                }
                receiptPhotoBase64 = encoded
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Gagal memproses foto nota", Toast.LENGTH_LONG).show()
            } finally {
                isProcessingPhoto = false
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handlePickedUri(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) handlePickedUri(uri)
    }

    val decodedPreview = remember(receiptPhotoBase64) {
        ReceiptImageHelper.decodeBase64ToImageBitmap(receiptPhotoBase64)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTransaction == null) "Catat Transaksi" else "Ubah Transaksi",
                    style = MaterialTheme.typography.headlineMedium
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                }
            }

            if (editingTransaction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Dicatat: ${editingTransaction.recorderDisplayName} • ${Formatters.formatDateTimeFromMillis(editingTransaction.transactionAtMillis)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (editingTransaction.updatedAtMillis > editingTransaction.transactionAtMillis + 2000L &&
                            editingTransaction.editorDisplayName.isNotBlank()
                        ) {
                            Text(
                                text = "Diubah: ${editingTransaction.editorDisplayName} • ${Formatters.formatDateTimeFromMillis(editingTransaction.updatedAtMillis)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pilihan Pemasukan / Pengeluaran
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TransactionType.entries.forEach { type ->
                    val selected = selectedType == type
                    val bgColor = when {
                        selected && type == TransactionType.PEMASUKAN -> palette.income
                        selected && type == TransactionType.PENGELUARAN -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val contentColor = if (selected) PutihBersih else MaterialTheme.colorScheme.onSurface
                    Button(
                        onClick = {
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
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = bgColor,
                            contentColor = contentColor
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("type_button_${type.value.lowercase()}")
                    ) {
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Tanggal (Staf dikunci Hari Ini)
            Text(
                text = if (userRole == UserRole.STAF) "Tanggal (Otomatis Hari Ini)" else "Tanggal",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = { if (userRole != UserRole.STAF) showDatePicker = true },
                enabled = userRole != UserRole.STAF,
                shape = RoundedCornerShape(14.dp),
                colors = secondaryOutlinedColors(),
                border = secondaryOutlinedBorder(enabled = userRole != UserRole.STAF),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("date_picker_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                val todayTag = if (dateKey == Formatters.todayDateKey()) " (Hari Ini)" else ""
                Text(
                    text = "${Formatters.formatDateFullIndonesian(dateKey)}$todayTag",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Nominal Rupiah
            Text(
                text = if (isMakolSelected) "Pemasukan Kotor (Rupiah)" else "Nominal (Rupiah)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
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
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (selectedType == TransactionType.PEMASUKAN) palette.incomeText else MaterialTheme.colorScheme.primary
                    )
                },
                placeholder = { Text("0", style = MaterialTheme.typography.headlineMedium) },
                textStyle = rupiahTextStyle(
                    fontSize = 26.sp,
                    textAlign = TextAlign.Start
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                visualTransformation = RupiahVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("amount_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        onClick = {
                            val current = rawDigits.toLongOrNull() ?: 0L
                            rawDigits = (current + value).coerceAtMost(100_000_000_000L).toString()
                            validationError = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
                if (rawDigits.isNotEmpty()) {
                    Surface(
                        onClick = { rawDigits = "" },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Hapus",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Kategori
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kategori",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (userRole.canManageCategoriesAndPlatforms) {
                    TextButton(
                        onClick = { showCategoryManager = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kelola Kategori", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        label = {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (selectedType == TransactionType.PEMASUKAN) palette.incomeContainer else MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = if (selectedType == TransactionType.PEMASUKAN) palette.incomeText else MaterialTheme.colorScheme.primary,
                            selectedLeadingIconColor = if (selectedType == TransactionType.PEMASUKAN) palette.incomeText else MaterialTheme.colorScheme.primary
                        )
                    )
                }
                if (userRole.canManageCategoriesAndPlatforms) {
                    AssistChip(
                        onClick = { showQuickAddCategory = true },
                        label = {
                            Text(
                                text = "+ Kategori Baru",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("add_new_category_chip")
                    )
                }
            }

            // Bagian Khusus MAKOL (Makan Online)
            AnimatedVisibility(visible = isMakolSelected) {
                Surface(
                    color = palette.goldContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.gold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availablePlatforms.forEach { plat ->
                                val selected = selectedPlatform.equals(plat, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedPlatform = plat },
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
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                MakolPreviewRow("Pemasukan Kotor", Formatters.formatRupiah(grossAmount), MaterialTheme.colorScheme.onSurface)
                                MakolPreviewRow("Potongan ($selectedPlatform)", "-${Formatters.formatRupiah(computedPlatformFee)}", palette.expenseText)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                MakolPreviewRow("Pemasukan Bersih", Formatters.formatRupiah(computedNetAmount), palette.incomeText, bold = true)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Metode Pembayaran (Grid 2x2 agar tidak pernah terpotong!)
            Text(
                text = "Metode Bayar",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            val methodRows = PaymentMethod.entries.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                methodRows.forEach { rowMethods ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMethods.forEach { method ->
                            val selected = selectedPayment == method
                            val icon = when (method) {
                                PaymentMethod.TUNAI -> Icons.Outlined.Payments
                                PaymentMethod.QRIS -> Icons.Outlined.QrCode2
                                PaymentMethod.TRANSFER -> Icons.Outlined.AccountBalance
                                PaymentMethod.SALDO_PLATFORM -> Icons.Outlined.DeliveryDining
                            }
                            OutlinedButton(
                                onClick = { selectedPayment = method },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 54.dp)
                            ) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = method.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Catatan
            Text(
                text = "Catatan (Opsional)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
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
                textStyle = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Foto Nota
            Text(
                text = "Foto Nota (Opsional)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isProcessingPhoto,
                    shape = RoundedCornerShape(14.dp),
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder(enabled = !isProcessingPhoto),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("pick_receipt_photo_button")
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Galeri Foto", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = {
                        try {
                            val (uri, _) = ReceiptImageHelper.createTempCameraUri(context)
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Kamera tidak tersedia: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    },
                    enabled = !isProcessingPhoto,
                    shape = RoundedCornerShape(14.dp),
                    colors = secondaryOutlinedColors(),
                    border = secondaryOutlinedBorder(enabled = !isProcessingPhoto),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("take_receipt_photo_button")
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kamera", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (isProcessingPhoto) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mengompres foto nota...", style = MaterialTheme.typography.bodyMedium)
                }
            } else if (decodedPreview != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = decodedPreview,
                            contentDescription = "Foto nota transaksi",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showPhotoPreview = true }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Foto Nota Terlampir", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Ketuk gambar untuk memperbesar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { receiptPhotoBase64 = "" }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus foto nota", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (validationError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            val saveButtonColor = if (selectedType == TransactionType.PEMASUKAN) palette.income else MaterialTheme.colorScheme.primary
            Button(
                onClick = {
                    val netToSave = if (isMakolSelected) computedNetAmount else grossAmount
                    if (grossAmount <= 0L || netToSave <= 0L) {
                        validationError = "Nominal bersih harus lebih dari Rp 0"
                        return@Button
                    }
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
                        dateKey
                    )
                },
                enabled = !isSaving && !isProcessingPhoto,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = saveButtonColor,
                    contentColor = PutihBersih
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .testTag("save_transaction_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = PutihBersih, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Menyimpan...", style = MaterialTheme.typography.titleMedium)
                } else {
                    val label = if (editingTransaction == null) {
                        "SIMPAN ${selectedType.label.uppercase()}"
                    } else {
                        "SIMPAN PERUBAHAN"
                    }
                    Text(label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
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

private class RupiahVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        if (original.isEmpty()) {
            return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
        }
        val numeric = original.toLongOrNull() ?: return TransformedText(text, OffsetMapping.Identity)
        val formatted = Formatters.formatRupiah(numeric, withPrefix = false)
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = formatted.length
            override fun transformedToOriginal(offset: Int): Int = original.length
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}

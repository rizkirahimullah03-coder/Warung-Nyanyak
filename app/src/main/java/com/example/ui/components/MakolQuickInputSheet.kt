package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.FeeInputMode
import com.example.model.MakolCalculations
import com.example.model.MakolFeeSettings
import com.example.model.MakolOrderItemLine
import com.example.model.MakolPlatformKey
import com.example.model.MakolQueueOrder
import com.example.model.MakolScreenshotDraft
import com.example.model.MenuItem
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MakolQuickInputSheet(
    feeSettings: MakolFeeSettings,
    menus: List<MenuItem>,
    isSaving: Boolean,
    initialDraft: MakolScreenshotDraft? = null,
    draftPositionLabel: String = "",
    onCheckDuplicate: (String) -> MakolQueueOrder?,
    onPickScreenshot: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        platform: String,
        orderNumber: String,
        grossAmount: Long,
        feeMode: FeeInputMode,
        feeValue: Long,
        items: List<MakolOrderItemLine>,
        note: String,
        source: String,
        needsReview: Boolean,
        uncertainFields: List<String>,
        markReadyImmediately: Boolean
    ) -> Unit
) {
    val palette = LocalWarungColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val draftKey = initialDraft?.id ?: "manual"
    var selectedPlatform by remember(draftKey) {
        mutableStateOf(
            initialDraft?.platform?.ifBlank { MakolPlatformKey.GRAB.canonicalName }
                ?: MakolPlatformKey.GRAB.canonicalName
        )
    }
    var orderNumber by remember(draftKey) {
        mutableStateOf(initialDraft?.orderNumber.orEmpty())
    }
    var grossDigits by remember(draftKey) {
        mutableStateOf(
            initialDraft?.grossAmount?.takeIf { it > 0L }?.toString().orEmpty()
        )
    }
    var note by remember(draftKey) { mutableStateOf("") }
    var showItemsSection by remember(draftKey) {
        mutableStateOf(initialDraft?.items?.isNotEmpty() == true)
    }
    var customItemName by remember(draftKey) { mutableStateOf("") }
    val itemLines = remember(draftKey) {
        mutableStateListOf<MakolOrderItemLine>().apply {
            initialDraft?.items?.let { addAll(it) }
        }
    }
    var formError by remember(draftKey) { mutableStateOf<String?>(null) }

    val uncertain = initialDraft?.uncertainFields.orEmpty()
    val feeRule = remember(feeSettings, selectedPlatform) { feeSettings.ruleFor(selectedPlatform) }
    val grossAmount = grossDigits.toLongOrNull() ?: 0L
    val computedFee = MakolCalculations.calculateFee(grossAmount, feeRule.feeMode, feeRule.feeValue)
    val computedNet = (grossAmount - computedFee).coerceAtLeast(0L)
    val duplicateOrder = remember(orderNumber) {
        if (orderNumber.trim().length >= 2) onCheckDuplicate(orderNumber) else null
    }
    val warnBg = if (palette.isDark) Color(0xFF3E2D12) else Color(0xFFFFF4E0)
    val warnBorder = Color(0xFFD98A1F)
    val warnText = if (palette.isDark) Color(0xFFFFD080) else Color(0xFF7A4B00)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (initialDraft != null) "Konfirmasi Hasil Screenshot" else "Pesanan Makol Cepat",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    if (draftPositionLabel.isNotBlank()) {
                        Text(
                            text = draftPositionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = "Cukup pilih platform, isi nominal, lalu Simpan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (initialDraft == null) {
                    OutlinedButton(
                        onClick = onPickScreenshot,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("makol_sheet_screenshot_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Screenshot", maxLines = 1)
                    }
                }
            }

            if (initialDraft != null && initialDraft.sourceUriString.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = initialDraft.sourceUriString,
                        contentDescription = "Preview screenshot pesanan",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Terbaca otomatis dari screenshot",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Periksa kembali sebelum disimpan ke Antrian Makol.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (initialDraft != null && (initialDraft.warningNote.isNotBlank() || uncertain.isNotEmpty())) {
                Surface(
                    color = warnBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, warnBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("makol_ocr_warning_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = warnBorder,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = initialDraft.warningNote.ifBlank {
                                "Beberapa kolom kurang jelas, mohon periksa yang ditandai kuning."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = warnText
                        )
                    }
                }
            }

            // LANGKAH 1: Pilihan Platform (2 Tombol Besar: Grab & GoFood)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "1. Pilih Platform",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if ("platform" in uncertain) warnBorder else MaterialTheme.colorScheme.onSurface
                )
                if ("platform" in uncertain) {
                    Text(
                        text = "Perlu dicek",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = warnBorder
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MakolPlatformKey.primaryChoices.forEach { key ->
                    val isSelected = selectedPlatform.equals(key.canonicalName, ignoreCase = true)
                    val brandColor = Color(key.brandColorHex)
                    val softBg = Color(key.softBgHex)
                    Surface(
                        onClick = { selectedPlatform = key.canonicalName },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) brandColor else if (palette.isDark) MaterialTheme.colorScheme.surfaceVariant else softBg,
                        border = BorderStroke(
                            width = if (isSelected || "platform" in uncertain) 2.dp else 1.dp,
                            color = when {
                                isSelected -> brandColor
                                "platform" in uncertain -> warnBorder
                                else -> brandColor.copy(alpha = 0.45f)
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp)
                            .testTag("makol_platform_btn_${key.shortLabel.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeliveryDining,
                                contentDescription = null,
                                tint = if (isSelected) PutihBersih else brandColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = key.shortLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (isSelected) PutihBersih else brandColor
                            )
                        }
                    }
                }
            }

            // Opsi tambahan ShopeeFood ringan
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val shopeeSelected = selectedPlatform.equals(MakolPlatformKey.SHOPEEFOOD.canonicalName, ignoreCase = true)
                FilterChip(
                    selected = shopeeSelected,
                    onClick = { selectedPlatform = MakolPlatformKey.SHOPEEFOOD.canonicalName },
                    label = { Text("ShopeeFood") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }

            // LANGKAH 2: Nomor Pesanan (Opsional) + cek duplikat
            OutlinedTextField(
                value = orderNumber,
                onValueChange = { orderNumber = it.take(40) },
                label = {
                    Text(
                        if ("nomor_pesanan" in uncertain) "2. Nomor Pesanan (Perlu Dicek)"
                        else "2. Nomor Pesanan (Opsional)"
                    )
                },
                placeholder = { Text("Contoh: GF-1234 / F-8812") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                colors = if ("nomor_pesanan" in uncertain) {
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = warnBorder,
                        unfocusedBorderColor = warnBorder,
                        focusedContainerColor = warnBg.copy(alpha = 0.35f),
                        unfocusedContainerColor = warnBg.copy(alpha = 0.35f)
                    )
                } else {
                    OutlinedTextFieldDefaults.colors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("makol_order_number_input")
            )
            if (duplicateOrder != null) {
                Surface(
                    color = warnBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, warnBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("makol_duplicate_warning")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = warnBorder,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Nomor pesanan ini sudah ada (${duplicateOrder.platform} • ${duplicateOrder.statusEnum.label}). Pastikan tidak tercatat ganda.",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = warnText
                        )
                    }
                }
            }

            // LANGKAH 3: Nominal Kotor (Keypad Angka + Titik Ribuan Otomatis)
            OutlinedTextField(
                value = grossDigits,
                onValueChange = { raw ->
                    grossDigits = raw.filter(Char::isDigit).take(10)
                    formError = null
                },
                label = {
                    Text(
                        if ("nominal" in uncertain) "3. Nominal Kotor (Perlu Dicek!)"
                        else "3. Nominal Pesanan Kotor (Rp)"
                    )
                },
                placeholder = { Text("50.000") },
                prefix = { Text("Rp ") },
                singleLine = true,
                textStyle = rupiahTextStyle(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                visualTransformation = RupiahVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = if ("nominal" in uncertain) {
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = warnBorder,
                        unfocusedBorderColor = warnBorder,
                        focusedContainerColor = warnBg.copy(alpha = 0.4f),
                        unfocusedContainerColor = warnBg.copy(alpha = 0.4f)
                    )
                } else {
                    OutlinedTextFieldDefaults.colors()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("makol_gross_amount_input")
            )

            // Ringkasan Potongan Otomatis & Nominal Bersih
            Surface(
                color = palette.goldContainer.copy(alpha = if (palette.isDark) 0.3f else 0.7f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.goldAccent.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Potongan $selectedPlatform (${feeRule.feeLabel()})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "-${Formatters.formatRupiah(computedFee)}",
                            style = rupiahTextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.expenseText
                        )
                    }
                    HorizontalDivider(color = palette.goldAccent.copy(alpha = 0.35f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Nominal Bersih Masuk Saldo",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = Formatters.formatRupiah(computedNet),
                            style = rupiahTextStyle(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                            color = palette.incomeText,
                            modifier = Modifier.testTag("makol_net_preview_text")
                        )
                    }
                }
            }

            // Daftar Menu (Opsional)
            Surface(
                onClick = { showItemsSection = !showItemsSection },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (itemLines.isEmpty()) "Daftar menu (opsional)"
                        else "Daftar menu (${itemLines.sumOf { it.qty }} item)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Icon(
                        imageVector = if (showItemsSection) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            AnimatedVisibility(visible = showItemsSection) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (menus.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            menus.take(12).forEach { menu ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        val idx = itemLines.indexOfFirst { it.name.equals(menu.name, ignoreCase = true) }
                                        if (idx >= 0) {
                                            val old = itemLines[idx]
                                            itemLines[idx] = old.copy(qty = old.qty + 1)
                                        } else {
                                            itemLines.add(MakolOrderItemLine(name = menu.name, qty = 1, price = menu.sellPrice))
                                        }
                                    },
                                    label = { Text("+ ${menu.name}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customItemName,
                            onValueChange = { customItemName = it.take(60) },
                            label = { Text("Ketik nama menu") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val name = customItemName.trim()
                                if (name.isNotBlank()) {
                                    itemLines.add(MakolOrderItemLine(name = name, qty = 1, price = 0L))
                                    customItemName = ""
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = "Tambah menu")
                        }
                    }

                    itemLines.forEachIndexed { index, line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = line.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (line.qty > 1) itemLines[index] = line.copy(qty = line.qty - 1)
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Remove,
                                    contentDescription = "Kurangi ${line.name}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            EditableQtyField(
                                qty = line.qty,
                                itemName = line.name,
                                onQtyChanged = { newQty -> itemLines[index] = line.copy(qty = newQty) },
                                testTag = "makol_item_qty_input_$index",
                                itemKey = "makol_${index}_${line.name}"
                            )
                            IconButton(
                                onClick = {
                                    itemLines[index] = line.copy(qty = (line.qty + 1).coerceAtMost(999))
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = "Tambah ${line.name}",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { itemLines.removeAt(index) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus menu",
                                    tint = palette.expenseText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            formError?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Tombol Aksi: Simpan (BARU) & Langsung Siap (catat pemasukan langsung!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    enabled = !isSaving,
                    onClick = {
                        if (grossAmount <= 0L) {
                            formError = "Masukkan nominal pesanan lebih dari Rp0."
                            return@OutlinedButton
                        }
                        onSave(
                            selectedPlatform,
                            orderNumber,
                            grossAmount,
                            feeRule.feeMode,
                            feeRule.feeValue,
                            itemLines.toList(),
                            note,
                            if (initialDraft != null) "SCREENSHOT" else "QUICK",
                            initialDraft?.needsReview == true,
                            uncertain,
                            false
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("makol_save_button")
                ) {
                    Text("Simpan", fontWeight = FontWeight.Bold)
                }

                Button(
                    enabled = !isSaving,
                    onClick = {
                        if (grossAmount <= 0L) {
                            formError = "Masukkan nominal pesanan lebih dari Rp0."
                            return@Button
                        }
                        onSave(
                            selectedPlatform,
                            orderNumber,
                            grossAmount,
                            feeRule.feeMode,
                            feeRule.feeValue,
                            itemLines.toList(),
                            note,
                            if (initialDraft != null) "SCREENSHOT" else "QUICK",
                            initialDraft?.needsReview == true,
                            uncertain,
                            true
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0E8A44),
                        contentColor = PutihBersih
                    ),
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 52.dp)
                        .testTag("makol_save_ready_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Langsung Siap", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (initialDraft != null) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Lewati Screenshot Ini")
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BonBiasaSize
import com.example.model.Cabang
import com.example.model.InvoiceBankSettings
import com.example.model.InvoiceModelType
import com.example.model.InvoiceRecord
import com.example.model.MenuItem
import com.example.model.NotaPageLayout
import com.example.model.SignatureTransform
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.BluetoothPrinterHelper
import com.example.util.BonEditableField
import com.example.util.InvoiceRenderer
import com.example.util.SignatureImageProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun BonPreviewDialog(
    invoice: InvoiceRecord,
    bankSettings: InvoiceBankSettings,
    cabang: Cabang?,
    menus: List<MenuItem> = emptyList(),
    initialBlankTemplate: Boolean = false,
    onSaveChanges: ((updatedInvoice: InvoiceRecord, updatedBank: InvoiceBankSettings, saveBankDefaults: Boolean) -> Unit)? = null,
    onFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val initialInvoiceSnapshot = remember(invoice.id, invoice.invoiceNumber) { invoice }
    val initialBankSnapshot = remember(bankSettings.id) { bankSettings }

    var savedInvoiceSnapshot by remember(invoice.id, invoice.invoiceNumber) { mutableStateOf(invoice) }
    var savedBankSnapshot by remember(bankSettings.id) { mutableStateOf(bankSettings) }

    var draftInvoice by remember(invoice.id, invoice.invoiceNumber) { mutableStateOf(invoice) }
    var draftBank by remember(bankSettings.id) { mutableStateOf(bankSettings) }

    var selectedModel by remember { mutableStateOf(InvoiceModelType.NOTA_WARUNG_NYANYAK) }
    var notaLayout by remember { mutableStateOf(NotaPageLayout.A4_TWO_UP) }
    var biasaSize by remember { mutableStateOf(BonBiasaSize.A5) }
    var blankMode by remember { mutableStateOf(initialBlankTemplate) }

    var editMode by remember { mutableStateOf(!initialBlankTemplate) }
    var activeEditField by remember { mutableStateOf<BonEditableField?>(null) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showSignatureControls by remember { mutableStateOf(false) }

    // Preview-only zoom & pan state (never changes exported PDF/PNG or print size!)
    var previewZoom by remember { mutableFloatStateOf(1f) }
    var previewPanX by remember { mutableFloatStateOf(0f) }
    var previewPanY by remember { mutableFloatStateOf(0f) }

    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var previewAspect by remember { mutableFloatStateOf(1.41f) }
    var isRendering by remember { mutableStateOf(false) }
    var isBusyAction by remember { mutableStateOf(false) }

    val isBlankNow = blankMode && selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK
    val resolvedSignature = remember(draftInvoice, draftBank) { draftInvoice.resolveSignature(draftBank) }
    val sigImageBitmap = remember(resolvedSignature.base64) {
        if (resolvedSignature.base64.isBlank()) null
        else SignatureImageProcessor.decodeSignatureBitmap(resolvedSignature.base64)?.asImageBitmap()
    }

    val isDirty = draftInvoice != savedInvoiceSnapshot || draftBank != savedBankSnapshot
    val isDiffFromInitial = draftInvoice != initialInvoiceSnapshot || draftBank != initialBankSnapshot
    val canOverlaySignature = !(selectedModel == InvoiceModelType.BON_BIASA && biasaSize == BonBiasaSize.THERMAL_80MM)

    val geometry = remember(draftInvoice, selectedModel, notaLayout, biasaSize, isBlankNow) {
        InvoiceRenderer.computeGeometry(draftInvoice, selectedModel, notaLayout, biasaSize, isBlankNow)
    }

    // Keep background sheet crisp without double-rendering signature (signature is interactive overlay)
    LaunchedEffect(
        draftInvoice.invoiceNumber,
        draftInvoice.dateKey,
        draftInvoice.customerName,
        draftInvoice.customerAddress,
        draftInvoice.itemsJson,
        draftInvoice.discountAmount,
        draftInvoice.totalAmount,
        draftInvoice.showBankBox,
        draftInvoice.status,
        draftInvoice.signatureOverrideSet,
        draftInvoice.signatureBase64,
        draftInvoice.signatureLabel,
        draftBank.bankName,
        draftBank.accountNumber,
        draftBank.accountOwner,
        draftBank.ownerSignatureBase64,
        draftBank.ownerSignatureLabel,
        selectedModel,
        notaLayout,
        biasaSize,
        isBlankNow
    ) {
        isRendering = true
        val renderScale = when {
            selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK && notaLayout == NotaPageLayout.A4_TWO_UP -> 1.9f
            selectedModel == InvoiceModelType.BON_BIASA && biasaSize == BonBiasaSize.A4 -> 1.9f
            else -> 2.3f
        }
        val bmp = withContext(Dispatchers.Default) {
            InvoiceRenderer.renderBitmap(
                context = context,
                invoice = draftInvoice,
                bank = draftBank,
                model = selectedModel,
                notaLayout = notaLayout,
                biasaSize = biasaSize,
                cabang = cabang,
                isBlankTemplate = isBlankNow,
                scale = renderScale,
                includeSignature = !canOverlaySignature
            )
        }
        previewAspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.32f, 1.8f)
        previewBitmap = bmp.asImageBitmap()
        isRendering = false
    }

    val latestDraftInvoice by rememberUpdatedState(draftInvoice)
    val latestDraftBank by rememberUpdatedState(draftBank)
    val latestZoom by rememberUpdatedState(previewZoom)

    fun applySignatureTransform(newTransform: SignatureTransform) {
        val t = newTransform.clamped()
        val cur = latestDraftInvoice
        val baseSig = cur.resolveSignature(latestDraftBank)
        draftInvoice = cur.copy(
            signatureOverrideSet = true,
            signatureBase64 = baseSig.base64,
            signatureLabel = baseSig.label,
            signatureScale = t.scale,
            signatureOffsetX = t.offsetX,
            signatureOffsetY = t.offsetY,
            signatureRotation = t.rotationDeg
        )
    }

    fun applyNewSignature(base64: String, label: String) {
        val curTransform = latestDraftInvoice.resolveSignature(latestDraftBank).transform
        draftInvoice = latestDraftInvoice.copy(
            signatureOverrideSet = true,
            signatureBase64 = base64,
            signatureLabel = label.ifBlank { latestDraftBank.ownerSignatureLabel.ifBlank { latestDraftBank.accountOwner } },
            signatureScale = curTransform.scale,
            signatureOffsetX = curTransform.offsetX,
            signatureOffsetY = curTransform.offsetY,
            signatureRotation = curTransform.rotationDeg
        )
        showSignatureControls = true
    }

    fun clearSignatureOnBon() {
        draftInvoice = latestDraftInvoice.copy(
            signatureOverrideSet = true,
            signatureBase64 = "",
            signatureOffsetX = 0f,
            signatureOffsetY = 0f,
            signatureRotation = 0f
        )
        showSignatureControls = false
    }

    fun saveChangesNow(saveBankDefaults: Boolean = false) {
        val updatedInv = latestDraftInvoice
        val updatedBank = if (saveBankDefaults) {
            val res = updatedInv.resolveSignature(latestDraftBank)
            latestDraftBank.copy(
                ownerSignatureBase64 = res.base64,
                ownerSignatureLabel = res.label,
                ownerSignatureScale = res.transform.scale,
                ownerSignatureOffsetX = res.transform.offsetX,
                ownerSignatureOffsetY = res.transform.offsetY,
                ownerSignatureRotation = res.transform.rotationDeg
            )
        } else {
            latestDraftBank
        }
        draftBank = updatedBank
        savedInvoiceSnapshot = updatedInv
        savedBankSnapshot = updatedBank
        onSaveChanges?.invoke(updatedInv, updatedBank, saveBankDefaults || updatedBank != initialBankSnapshot)
        onFeedback(
            if (saveBankDefaults) "TTD & ukuran disimpan sebagai bawaan Bon!"
            else "Perubahan pratinjau Bon berhasil disimpan."
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBlankNow) "Pratinjau Bon Kosong" else "Pratinjau Bon ${draftInvoice.invoiceNumber}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (isDirty) "Ada perubahan belum disimpan" else draftInvoice.fileBaseName(isBlankNow),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDirty) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup pratinjau")
                    }
                }

                // Pilih Model Bon
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InvoiceModelType.entries.forEach { m ->
                        FilterChip(
                            selected = selectedModel == m,
                            onClick = {
                                selectedModel = m
                                if (m != InvoiceModelType.NOTA_WARUNG_NYANYAK) blankMode = false
                            },
                            label = { Text(m.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = PutihBersih
                            ),
                            modifier = Modifier.testTag("bon_model_${m.name.lowercase()}")
                        )
                    }
                }

                // Layout & Mode Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK) {
                        NotaPageLayout.entries.forEach { layout ->
                            FilterChip(
                                selected = notaLayout == layout,
                                onClick = { notaLayout = layout },
                                label = { Text(layout.label) },
                                modifier = Modifier.testTag("bon_layout_${layout.name.lowercase()}")
                            )
                        }
                        FilterChip(
                            selected = blankMode,
                            onClick = { blankMode = !blankMode },
                            label = { Text("Bon Kosong") },
                            modifier = Modifier.testTag("bon_blank_toggle")
                        )
                    } else {
                        BonBiasaSize.entries.forEach { sz ->
                            FilterChip(
                                selected = biasaSize == sz,
                                onClick = { biasaSize = sz },
                                label = { Text(sz.label) },
                                modifier = Modifier.testTag("bon_size_${sz.name.lowercase()}")
                            )
                        }
                    }
                }

                // Toolbar: Edit Langsung, TTD, & Zoom (- 100% +)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isBlankNow) {
                        FilterChip(
                            selected = editMode,
                            onClick = { editMode = !editMode },
                            label = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("bon_preview_edit_toggle")
                        )
                    }
                    if (canOverlaySignature) {
                        FilterChip(
                            selected = showSignatureControls,
                            onClick = {
                                if (!resolvedSignature.hasSignature) {
                                    showSignatureDialog = true
                                } else {
                                    showSignatureControls = !showSignatureControls
                                }
                            },
                            label = { Text("TTD") },
                            leadingIcon = { Icon(Icons.Outlined.Draw, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("bon_preview_ttd_toggle")
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    // Zoom Controls (strictly preview-only!)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val nz = (previewZoom - 0.25f).coerceIn(0.8f, 4.0f)
                                    previewZoom = nz
                                    if (nz <= 1.01f) { previewPanX = 0f; previewPanY = 0f }
                                },
                                modifier = Modifier.size(40.dp).testTag("bon_zoom_out_button")
                            ) {
                                Icon(Icons.Outlined.Remove, contentDescription = "Perkecil pratinjau", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "${(previewZoom * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier
                                    .clickable {
                                        previewZoom = 1f
                                        previewPanX = 0f
                                        previewPanY = 0f
                                    }
                                    .padding(horizontal = 4.dp)
                                    .testTag("bon_zoom_reset_text")
                            )
                            IconButton(
                                onClick = {
                                    previewZoom = (previewZoom + 0.25f).coerceIn(0.8f, 4.0f)
                                },
                                modifier = Modifier.size(40.dp).testTag("bon_zoom_in_button")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = "Perbesar pratinjau", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                if (editMode && !isBlankNow) {
                    Text(
                        text = "Ketuk langsung isian di atas bon untuk mengubah. Geser/cubit TTD untuk memindah & mengatur ukuran.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Interactive Sharp Preview Viewport with Pinch Zoom + Pan
                Surface(
                    color = Color(0xFFEAE4DE),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newZoom = (previewZoom * zoom).coerceIn(0.8f, 4.0f)
                                    previewZoom = newZoom
                                    if (newZoom > 1.02f) {
                                        val maxPan = (newZoom - 1f) * 420f
                                        previewPanX = (previewPanX + pan.x).coerceIn(-maxPan, maxPan)
                                        previewPanY = (previewPanY + pan.y).coerceIn(-maxPan, maxPan)
                                    } else {
                                        previewPanX = 0f
                                        previewPanY = 0f
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewBitmap == null) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(220.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        } else {
                            Surface(
                                color = Color.White,
                                shadowElevation = 3.dp,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth(if (previewAspect < 0.7f) 0.76f else 1f)
                                    .aspectRatio(previewAspect)
                                    .graphicsLayer {
                                        scaleX = previewZoom
                                        scaleY = previewZoom
                                        translationX = previewPanX
                                        translationY = previewPanY
                                    }
                            ) {
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.White)
                                ) {
                                    val density = LocalDensity.current
                                    val sheetWPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                                    val sheetHPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                                    Image(
                                        bitmap = previewBitmap!!,
                                        contentDescription = "Pratinjau dokumen Bon",
                                        contentScale = ContentScale.FillBounds,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    // Inline editable tappable zones
                                    if (editMode && !isBlankNow) {
                                        geometry.editableZones.forEach { zone ->
                                            val isSigZone = zone.field is BonEditableField.SignatureArea
                                            // Skip empty tap border if signature image itself handles interaction
                                            if (isSigZone && resolvedSignature.hasSignature) return@forEach
                                            val xPx = (zone.rect.left * sheetWPx).roundToInt()
                                            val yPx = (zone.rect.top * sheetHPx).roundToInt()
                                            val wDp = with(density) { (zone.rect.width * sheetWPx).toDp() }
                                            val hDp = with(density) { (zone.rect.height * sheetHPx).toDp() }
                                            Box(
                                                modifier = Modifier
                                                    .offset { IntOffset(xPx, yPx) }
                                                    .size(width = wDp, height = hDp)
                                                    .border(
                                                        width = 0.75.dp,
                                                        color = if (isSigZone) {
                                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                                        } else {
                                                            Color(0x552E6CE6)
                                                        },
                                                        shape = RoundedCornerShape(2.dp)
                                                    )
                                                    .background(
                                                        if (isSigZone) MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
                                                        else Color(0x0A2E6CE6)
                                                    )
                                                    .clickable {
                                                        if (isSigZone) {
                                                            showSignatureDialog = true
                                                        } else {
                                                            activeEditField = zone.field
                                                        }
                                                    }
                                                    .testTag("bon_zone_${zone.field.key}")
                                            )
                                        }
                                    }

                                    // Live Interactive Signature Overlays (1:1 parity with InvoiceRenderer math!)
                                    if (canOverlaySignature && sigImageBitmap != null) {
                                        geometry.signatureAnchors.forEachIndexed { anchorIdx, anchor ->
                                            val normRect = anchor.resolvedNormalizedRect(resolvedSignature.transform)
                                            val leftPx = (normRect.left * sheetWPx).roundToInt()
                                            val topPx = (normRect.top * sheetHPx).roundToInt()
                                            val wPx = (normRect.width * sheetWPx).coerceAtLeast(16f)
                                            val hPx = (normRect.height * sheetHPx).coerceAtLeast(12f)
                                            val wDp = with(density) { wPx.toDp() }
                                            val hDp = with(density) { hPx.toDp() }
                                            val copyWPx = (anchor.copyW / anchor.pageW) * sheetWPx
                                            val copyHPx = (anchor.copyH / anchor.pageH) * sheetHPx

                                            Box(
                                                modifier = Modifier
                                                    .offset { IntOffset(leftPx, topPx) }
                                                    .size(width = wDp, height = hDp)
                                                    .graphicsLayer {
                                                        rotationZ = resolvedSignature.transform.rotationDeg
                                                    }
                                                    .then(
                                                        if (showSignatureControls || editMode) {
                                                            Modifier.border(
                                                                width = 1.dp,
                                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                                shape = RoundedCornerShape(3.dp)
                                                            )
                                                        } else Modifier
                                                    )
                                                    .pointerInput(anchorIdx, copyWPx, copyHPx) {
                                                        detectTransformGestures { _, pan, zoom, rotation ->
                                                            val curT = latestDraftInvoice.resolveSignature(latestDraftBank).transform
                                                            val z = latestZoom.coerceAtLeast(0.8f)
                                                            val dOx = (pan.x / z) / copyWPx.coerceAtLeast(1f)
                                                            val dOy = (pan.y / z) / copyHPx.coerceAtLeast(1f)
                                                            applySignatureTransform(
                                                                curT.copy(
                                                                    scale = curT.scale * zoom,
                                                                    offsetX = curT.offsetX + dOx,
                                                                    offsetY = curT.offsetY + dOy,
                                                                    rotationDeg = curT.rotationDeg + rotation
                                                                )
                                                            )
                                                        }
                                                    }
                                                    .clickable { showSignatureControls = true }
                                                    .testTag("bon_sig_overlay_$anchorIdx")
                                            ) {
                                                Image(
                                                    bitmap = sigImageBitmap,
                                                    contentDescription = "Tanda tangan pada bon (geser untuk pindah)",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }

                                    if (isRendering) {
                                        CircularProgressIndicator(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Signature Controls Drawer (Ukuran 20%–200%, Rotasi opsional, Ganti/Hapus/Default)
                if (canOverlaySignature && showSignatureControls) {
                    val t = resolvedSignature.transform
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Atur Tanda Tangan (TTD)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    "Geser di pratinjau",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (resolvedSignature.hasSignature) {
                                // Size Slider (20% - 200%)
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Ukuran TTD", style = MaterialTheme.typography.labelMedium)
                                        Text(
                                            "${(t.scale * 100f).roundToInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Slider(
                                        value = t.scale,
                                        onValueChange = { applySignatureTransform(t.copy(scale = it)) },
                                        valueRange = SignatureTransform.MIN_SCALE..SignatureTransform.MAX_SCALE,
                                        modifier = Modifier.testTag("bon_preview_sig_scale_slider")
                                    )
                                }

                                // Optional Rotation Slider (-25°..+25°)
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Outlined.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Text("Putar (Opsional)", style = MaterialTheme.typography.labelMedium)
                                        }
                                        Text(
                                            "${t.rotationDeg.roundToInt()}°",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    Slider(
                                        value = t.rotationDeg.coerceIn(-25f, 25f),
                                        onValueChange = { applySignatureTransform(t.copy(rotationDeg = it)) },
                                        valueRange = -25f..25f,
                                        modifier = Modifier.testTag("bon_preview_sig_rotate_slider")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showSignatureDialog = true },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("bon_preview_sig_replace_button")
                                ) {
                                    Text(if (resolvedSignature.hasSignature) "Ganti TTD" else "Isi TTD", maxLines = 1)
                                }
                                if (resolvedSignature.hasSignature) {
                                    OutlinedButton(
                                        onClick = {
                                            applySignatureTransform(SignatureTransform(scale = 1f, offsetX = 0f, offsetY = 0f, rotationDeg = 0f))
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Outlined.RestartAlt, contentDescription = "Reset posisi TTD", modifier = Modifier.size(18.dp))
                                    }
                                    OutlinedButton(
                                        onClick = { clearSignatureOnBon() },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("bon_preview_sig_delete_button")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus TTD", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            if (resolvedSignature.hasSignature && onSaveChanges != null) {
                                TextButton(
                                    onClick = { saveChangesNow(saveBankDefaults = true) },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("bon_preview_sig_save_default_button")
                                ) {
                                    Text("Simpan TTD & Ukuran sebagai Bawaan Bon")
                                }
                            }
                        }
                    }
                }

                // Save / Cancel / Reset Changes Bar
                if (!isBlankNow && (isDirty || isDiffFromInitial)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            enabled = isDirty && !isBusyAction,
                            onClick = { saveChangesNow(saveBankDefaults = false) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("bon_preview_save_changes_button")
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Simpan Perubahan", maxLines = 1)
                        }
                        OutlinedButton(
                            enabled = isDirty && !isBusyAction,
                            onClick = {
                                draftInvoice = savedInvoiceSnapshot
                                draftBank = savedBankSnapshot
                                onFeedback("Perubahan pratinjau dibatalkan.")
                            },
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("bon_preview_cancel_changes_button")
                        ) {
                            Text("Batalkan", maxLines = 1)
                        }
                    }
                    TextButton(
                        enabled = isDiffFromInitial && !isBusyAction,
                        onClick = {
                            draftInvoice = initialInvoiceSnapshot
                            draftBank = initialBankSnapshot
                            onFeedback("Dikembalikan ke data awal.")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .testTag("bon_preview_reset_initial_button")
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kembalikan Awal")
                    }
                }

                HorizontalDivider()

                // Export Buttons: PDF & PNG (always exports draftInvoice + draftBank with includeSignature = true)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !isBusyAction,
                        onClick = {
                            if (isDirty && onSaveChanges != null) saveChangesNow(saveBankDefaults = false)
                            scope.launch {
                                isBusyAction = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val pdf = InvoiceRenderer.generatePdf(
                                            context, draftInvoice, draftBank, selectedModel, notaLayout, biasaSize, cabang, isBlankNow
                                        )
                                        InvoiceRenderer.saveToDownloads(context, pdf, "application/pdf")
                                    }
                                }
                                isBusyAction = false
                                res.onSuccess { saved ->
                                    onFeedback(
                                        if (saved.savedToDownloads) "PDF tersimpan di ${saved.displayLocation}"
                                        else "PDF siap: ${saved.displayLocation}"
                                    )
                                }.onFailure { onFeedback("Gagal membuat PDF: ${it.message}") }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_download_pdf_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unduh PDF")
                    }
                    OutlinedButton(
                        enabled = !isBusyAction,
                        onClick = {
                            if (isDirty && onSaveChanges != null) saveChangesNow(saveBankDefaults = false)
                            scope.launch {
                                isBusyAction = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val png = InvoiceRenderer.generatePng(
                                            context, draftInvoice, draftBank, selectedModel, notaLayout, biasaSize, cabang, isBlankNow
                                        )
                                        InvoiceRenderer.saveToDownloads(context, png, "image/png")
                                    }
                                }
                                isBusyAction = false
                                res.onSuccess { saved ->
                                    onFeedback(
                                        if (saved.savedToDownloads) "PNG tersimpan di ${saved.displayLocation}"
                                        else "PNG siap: ${saved.displayLocation}"
                                    )
                                }.onFailure { onFeedback("Gagal membuat PNG: ${it.message}") }
                            }
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_download_png_button")
                    ) {
                        Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unduh PNG")
                    }
                }

                // Bagikan & Cetak
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = !isBusyAction,
                        onClick = {
                            if (isDirty && onSaveChanges != null) saveChangesNow(saveBankDefaults = false)
                            scope.launch {
                                isBusyAction = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        InvoiceRenderer.generatePng(
                                            context, draftInvoice, draftBank, selectedModel, notaLayout, biasaSize, cabang, isBlankNow
                                        )
                                    }
                                }
                                isBusyAction = false
                                res.onSuccess { file ->
                                    try {
                                        InvoiceRenderer.shareFile(context, file, "image/png", draftInvoice.fileBaseName(isBlankNow))
                                    } catch (e: Exception) {
                                        onFeedback("Gagal membuka menu bagikan: ${e.message}")
                                    }
                                }.onFailure { onFeedback("Gagal menyiapkan file: ${it.message}") }
                            }
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_share_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan")
                    }
                    OutlinedButton(
                        enabled = !isBusyAction,
                        onClick = {
                            if (isDirty && onSaveChanges != null) saveChangesNow(saveBankDefaults = false)
                            scope.launch {
                                isBusyAction = true
                                if (selectedModel == InvoiceModelType.BON_BIASA && biasaSize == BonBiasaSize.THERMAL_80MM && !isBlankNow) {
                                    val btRes = withContext(Dispatchers.IO) {
                                        BluetoothPrinterHelper.printBonDirect(context, draftInvoice, draftBank, cabang)
                                    }
                                    isBusyAction = false
                                    if (btRes.isSuccess) {
                                        onFeedback("Bon dikirim ke printer Bluetooth 80 mm.")
                                        return@launch
                                    }
                                    onFeedback("Printer Bluetooth belum siap, membuka cetak PDF...")
                                }
                                val pdfRes = withContext(Dispatchers.IO) {
                                    runCatching {
                                        InvoiceRenderer.generatePdf(
                                            context, draftInvoice, draftBank, selectedModel, notaLayout, biasaSize, cabang, isBlankNow
                                        )
                                    }
                                }
                                isBusyAction = false
                                pdfRes.onSuccess { pdf ->
                                    InvoiceRenderer.printInvoicePdf(
                                        context, pdf, draftInvoice.fileBaseName(isBlankNow), selectedModel, notaLayout, biasaSize
                                    )
                                }.onFailure { onFeedback("Gagal mencetak: ${it.message}") }
                            }
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("bon_print_button")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cetak")
                    }
                }

                if (selectedModel == InvoiceModelType.NOTA_WARUNG_NYANYAK && !isBlankNow) {
                    OutlinedButton(
                        enabled = !isBusyAction,
                        onClick = {
                            scope.launch {
                                isBusyAction = true
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val pdf = InvoiceRenderer.generatePdf(
                                            context, draftInvoice, draftBank, InvoiceModelType.NOTA_WARUNG_NYANYAK, notaLayout, biasaSize, cabang, isBlankTemplate = true
                                        )
                                        InvoiceRenderer.saveToDownloads(context, pdf, "application/pdf")
                                    }
                                }
                                isBusyAction = false
                                res.onSuccess { saved ->
                                    onFeedback("Template Bon Kosong tersimpan (${saved.displayLocation})")
                                }.onFailure { onFeedback("Gagal mengunduh Bon Kosong: ${it.message}") }
                            }
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("bon_download_blank_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unduh Bon Kosong (PDF)")
                    }
                }
            }
        }
    }

    activeEditField?.let { f ->
        BonInlineEditDialog(
            field = f,
            invoice = draftInvoice,
            bank = draftBank,
            menus = menus,
            onInvoiceUpdated = { draftInvoice = it },
            onBankUpdated = { draftBank = it },
            onDismiss = { activeEditField = null }
        )
    }

    if (showSignatureDialog) {
        BonSignatureDialog(
            title = "Atur Tanda Tangan Bon",
            defaultLabel = resolvedSignature.label,
            defaultOwnerSignatureBase64 = draftBank.ownerSignatureBase64,
            defaultOwnerSignatureLabel = draftBank.ownerSignatureLabel,
            onSelect = { b64, label ->
                applyNewSignature(b64, label)
                showSignatureDialog = false
            },
            onDismiss = { showSignatureDialog = false }
        )
    }
}

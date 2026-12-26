package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.SavedSignatureItem
import com.example.util.SavedSignatureStore
import com.example.util.SignatureImageProcessor
import com.example.util.SignatureStroke
import com.example.util.SignatureStrokePoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Renders a subtle checkerboard transparency box behind a signature bitmap so the user can
 * clearly verify that white paper backgrounds have been removed.
 */
@Composable
fun CheckeredSignaturePreviewBox(
    base64: String,
    emptyText: String = "Belum ada tanda tangan",
    modifier: Modifier = Modifier
) {
    val bmp = remember(base64) {
        if (base64.isBlank()) null else SignatureImageProcessor.decodeSignatureBitmap(base64)?.asImageBitmap()
    }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cell = 10.dp.toPx()
                val cols = (size.width / cell).toInt() + 1
                val rows = (size.height / cell).toInt() + 1
                val light = Color(0xFFF6F5F3)
                val dark = Color(0xFFE7E3DD)
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        drawRect(
                            color = if ((r + c) % 2 == 0) light else dark,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Pratinjau tanda tangan transparan",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                )
            } else {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF7D706B)
                )
            }
        }
    }
}

private enum class SignatureTab(val label: String) {
    DRAW("Gambar"),
    UPLOAD("Unggah Foto"),
    SAVED("Tersimpan")
}

@Composable
fun BonSignatureDialog(
    title: String = "Atur Tanda Tangan",
    defaultLabel: String = "",
    defaultOwnerSignatureBase64: String = "",
    defaultOwnerSignatureLabel: String = "",
    onSelect: (base64Png: String, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(SignatureTab.DRAW) }
    var signatureLabel by remember { mutableStateOf(defaultLabel) }
    var saveToLibrary by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    // Draw tab state
    val drawnStrokes = remember { mutableStateListOf<SignatureStroke>() }
    val activePoints = remember { mutableStateListOf<SignatureStrokePoint>() }
    var strokeRatio by remember { mutableFloatStateOf(0.014f) }
    var drawCounter by remember { mutableIntStateOf(0) }

    // Upload tab state
    var uploadedBase64 by remember { mutableStateOf("") }
    var isProcessingUpload by remember { mutableStateOf(false) }

    // Saved tab state
    var savedList by remember { mutableStateOf(SavedSignatureStore.loadAll(context)) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        errorText = null
        isProcessingUpload = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val processed = SignatureImageProcessor.decodeUriAndProcess(context, uri)
                    val b64 = SignatureImageProcessor.encodeToPngBase64(processed)
                    if (!processed.isRecycled) processed.recycle()
                    b64
                }
            }
            isProcessingUpload = false
            result.onSuccess { b64 ->
                uploadedBase64 = b64
            }.onFailure { err ->
                errorText = err.message ?: "Gagal memproses foto tanda tangan. Coba gambar lain."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SignatureTab.entries.forEachIndexed { idx, tab ->
                        SegmentedButton(
                            selected = selectedTab == tab,
                            onClick = {
                                selectedTab = tab
                                errorText = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, SignatureTab.entries.size),
                            icon = {},
                            modifier = Modifier.testTag("sig_tab_${tab.name.lowercase()}")
                        ) {
                            Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                when (selectedTab) {
                    SignatureTab.DRAW -> {
                        Text(
                            text = "Goreskan tanda tangan dengan jari di kotak putih di bawah. Latar otomatis transparan & tinta hitam pekat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .testTag("sig_draw_pad")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(strokeRatio) {
                                            detectDragGestures(
                                                onDragStart = { offset ->
                                                    val w = size.width.coerceAtLeast(1).toFloat()
                                                    val h = size.height.coerceAtLeast(1).toFloat()
                                                    activePoints.clear()
                                                    activePoints.add(
                                                        SignatureStrokePoint(
                                                            (offset.x / w).coerceIn(0f, 1f),
                                                            (offset.y / h).coerceIn(0f, 1f)
                                                        )
                                                    )
                                                    drawCounter++
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val w = size.width.coerceAtLeast(1).toFloat()
                                                    val h = size.height.coerceAtLeast(1).toFloat()
                                                    activePoints.add(
                                                        SignatureStrokePoint(
                                                            (change.position.x / w).coerceIn(0f, 1f),
                                                            (change.position.y / h).coerceIn(0f, 1f)
                                                        )
                                                    )
                                                    drawCounter++
                                                },
                                                onDragEnd = {
                                                    if (activePoints.isNotEmpty()) {
                                                        drawnStrokes.add(
                                                            SignatureStroke(
                                                                points = activePoints.toList(),
                                                                strokeWidthRatio = strokeRatio
                                                            )
                                                        )
                                                        activePoints.clear()
                                                        drawCounter++
                                                    }
                                                },
                                                onDragCancel = {
                                                    activePoints.clear()
                                                    drawCounter++
                                                }
                                            )
                                        }
                                ) {
                                    // Read counter so Compose redraws on every touch point
                                    @Suppress("UNUSED_EXPRESSION")
                                    drawCounter
                                    // Baseline hint
                                    drawLine(
                                        color = Color(0xFFDCD6D0),
                                        start = Offset(24.dp.toPx(), size.height * 0.78f),
                                        end = Offset(size.width - 24.dp.toPx(), size.height * 0.78f),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    val minDim = minOf(size.width, size.height)
                                    fun drawOne(points: List<SignatureStrokePoint>, ratio: Float) {
                                        if (points.isEmpty()) return
                                        val sw = (ratio * minDim).coerceIn(2f, 16f)
                                        if (points.size == 1) {
                                            drawCircle(
                                                color = Color.Black,
                                                radius = sw * 0.55f,
                                                center = Offset(points[0].x * size.width, points[0].y * size.height)
                                            )
                                        } else {
                                            val path = Path().apply {
                                                moveTo(points[0].x * size.width, points[0].y * size.height)
                                                for (i in 1 until points.size) {
                                                    val prev = points[i - 1]
                                                    val curr = points[i]
                                                    val mx = (prev.x + curr.x) * 0.5f * size.width
                                                    val my = (prev.y + curr.y) * 0.5f * size.height
                                                    quadraticTo(prev.x * size.width, prev.y * size.height, mx, my)
                                                }
                                                val last = points.last()
                                                lineTo(last.x * size.width, last.y * size.height)
                                            }
                                            drawPath(
                                                path = path,
                                                color = Color.Black,
                                                style = Stroke(
                                                    width = sw,
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            )
                                        }
                                    }
                                    drawnStrokes.forEach { drawOne(it.points, it.strokeWidthRatio) }
                                    drawOne(activePoints, strokeRatio)
                                }
                                if (drawnStrokes.isEmpty() && activePoints.isEmpty()) {
                                    Text(
                                        text = "Tanda tangan di sini",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFA09892),
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Tipis" to 0.009f, "Sedang" to 0.014f, "Tebal" to 0.022f).forEach { (lbl, r) ->
                                    FilterChip(
                                        selected = strokeRatio == r,
                                        onClick = { strokeRatio = r },
                                        label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    drawnStrokes.clear()
                                    activePoints.clear()
                                    drawCounter++
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("sig_draw_clear_button")
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Bersihkan")
                            }
                        }
                    }

                    SignatureTab.UPLOAD -> {
                        Text(
                            text = "Pilih foto tanda tangan di kertas putih. Latar putih otomatis dihapus menjadi transparan dan goresan tinta dibuat hitam pekat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isProcessingUpload) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                        Text("Menghapus latar putih & memekatkan tinta...")
                                    }
                                }
                            }
                        } else {
                            CheckeredSignaturePreviewBox(
                                base64 = uploadedBase64,
                                emptyText = "Belum ada foto dipilih",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                            )
                        }
                        OutlinedButton(
                            enabled = !isProcessingUpload,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = secondaryOutlinedColors(),
                            border = secondaryOutlinedBorder(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sig_pick_photo_button")
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uploadedBase64.isBlank()) "Pilih Foto / Gambar TTD" else "Ganti Foto TTD")
                        }
                    }

                    SignatureTab.SAVED -> {
                        val combined = remember(savedList, defaultOwnerSignatureBase64, defaultOwnerSignatureLabel) {
                            buildList<SavedSignatureItem> {
                                if (defaultOwnerSignatureBase64.isNotBlank()) {
                                    add(
                                        SavedSignatureItem(
                                            id = "__default_owner__",
                                            label = defaultOwnerSignatureLabel.ifBlank { "TTD Bawaan Pemilik" },
                                            base64 = defaultOwnerSignatureBase64
                                        )
                                    )
                                }
                                savedList.filterNot { it.base64 == defaultOwnerSignatureBase64 }.forEach { add(it) }
                            }
                        }
                        if (combined.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.CollectionsBookmark,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Belum ada tanda tangan tersimpan.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Gambar atau unggah TTD lalu centang \"Simpan ke Koleksi\".",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(combined, key = { it.id }) { item ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onSelect(item.base64, item.label)
                                            }
                                            .testTag("sig_saved_item_${item.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CheckeredSignaturePreviewBox(
                                                base64 = item.base64,
                                                modifier = Modifier
                                                    .width(96.dp)
                                                    .height(50.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.label,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = if (item.id == "__default_owner__") "Bawaan Pengaturan Bon" else "Ketuk untuk memakai",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (item.id != "__default_owner__") {
                                                IconButton(
                                                    onClick = {
                                                        SavedSignatureStore.delete(context, item.id)
                                                        savedList = SavedSignatureStore.loadAll(context)
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.DeleteOutline,
                                                        contentDescription = "Hapus tanda tangan tersimpan",
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedTab != SignatureTab.SAVED) {
                    OutlinedTextField(
                        value = signatureLabel,
                        onValueChange = { if (it.length <= 60) signatureLabel = it },
                        label = { Text("Nama di Bawah TTD (opsional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sig_label_input")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { saveToLibrary = !saveToLibrary }
                    ) {
                        Checkbox(
                            checked = saveToLibrary,
                            onCheckedChange = { saveToLibrary = it }
                        )
                        Text(
                            text = "Simpan ke daftar TTD tersimpan",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            if (selectedTab != SignatureTab.SAVED) {
                Button(
                    enabled = !isProcessingUpload,
                    onClick = {
                        when (selectedTab) {
                            SignatureTab.DRAW -> {
                                if (drawnStrokes.isEmpty()) {
                                    errorText = "Silakan goreskan tanda tangan terlebih dahulu."
                                    return@Button
                                }
                                val rendered = SignatureImageProcessor.renderDrawnSignature(drawnStrokes)
                                if (rendered == null) {
                                    errorText = "Tanda tangan kosong. Coba gambar ulang."
                                    return@Button
                                }
                                val b64 = SignatureImageProcessor.encodeToPngBase64(rendered)
                                if (!rendered.isRecycled) rendered.recycle()
                                val cleanLabel = signatureLabel.trim()
                                if (saveToLibrary) {
                                    SavedSignatureStore.save(context, cleanLabel, b64)
                                    savedList = SavedSignatureStore.loadAll(context)
                                }
                                onSelect(b64, cleanLabel)
                            }
                            SignatureTab.UPLOAD -> {
                                if (uploadedBase64.isBlank()) {
                                    errorText = "Pilih foto tanda tangan terlebih dahulu."
                                    return@Button
                                }
                                val cleanLabel = signatureLabel.trim()
                                if (saveToLibrary) {
                                    SavedSignatureStore.save(context, cleanLabel, uploadedBase64)
                                    savedList = SavedSignatureStore.loadAll(context)
                                }
                                onSelect(uploadedBase64, cleanLabel)
                            }
                            SignatureTab.SAVED -> Unit
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("sig_use_button")
                ) {
                    Icon(Icons.Outlined.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gunakan TTD")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

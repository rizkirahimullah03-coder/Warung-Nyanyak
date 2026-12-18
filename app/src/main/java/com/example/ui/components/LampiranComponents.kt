package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.CompressedImageResult
import com.example.util.ImageCompressionProfile
import com.example.util.ReceiptImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class LampiranItemStatus {
    PROCESSING,
    UPLOADING,
    UPLOADED,
    FAILED
}

data class PendingLampiranItem(
    val localId: String = UUID.randomUUID().toString(),
    val status: LampiranItemStatus = LampiranItemStatus.PROCESSING,
    val previewBitmap: ImageBitmap? = null,
    val compressedImage: CompressedImageResult? = null,
    val uploadedId: String? = null,
    val errorMessage: String? = null,
    val sourceUri: Uri? = null
)

data class ViewerAttachmentItem(
    val key: String,
    val lampiranId: String?,
    val isLegacyReceipt: Boolean = false,
    val imageBitmap: ImageBitmap,
    val subtitle: String = ""
)

@Composable
fun LampiranAttachmentSection(
    title: String,
    helperText: String,
    items: List<PendingLampiranItem>,
    category: String,
    dateKey: String,
    maxCount: Int = 3,
    onItemsChange: (List<PendingLampiranItem>) -> Unit,
    onUploadImage: suspend (image: CompressedImageResult, category: String, dateKey: String) -> Result<String>,
    onProcessUri: (suspend (Uri) -> CompressedImageResult)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalWarungColors.current

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewingItem by remember { mutableStateOf<PendingLampiranItem?>(null) }
    var latestItems by remember { mutableStateOf(items) }
    latestItems = items

    fun updateItem(localId: String, transform: (PendingLampiranItem) -> PendingLampiranItem) {
        val next = latestItems.map { if (it.localId == localId) transform(it) else it }
        latestItems = next
        onItemsChange(next)
    }

    fun uploadCompressed(localId: String, compressed: CompressedImageResult) {
        updateItem(localId) {
            it.copy(
                status = LampiranItemStatus.UPLOADING,
                compressedImage = compressed,
                errorMessage = null
            )
        }
        scope.launch {
            val res = onUploadImage(compressed, category, dateKey)
            res.onSuccess { docId ->
                updateItem(localId) {
                    it.copy(
                        status = LampiranItemStatus.UPLOADED,
                        uploadedId = docId,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                updateItem(localId) {
                    it.copy(
                        status = LampiranItemStatus.FAILED,
                        errorMessage = err.message?.takeIf { m -> m.isNotBlank() }
                            ?: "Gagal mengunggah bukti. Periksa koneksi lalu coba lagi."
                    )
                }
            }
        }
    }

    fun processAndUploadUris(uris: List<Uri>) {
        val availableSlots = (maxCount - latestItems.size).coerceAtLeast(0)
        if (availableSlots <= 0) return
        val accepted = uris.take(availableSlots)
        val newEntries = accepted.map { uri ->
            PendingLampiranItem(
                localId = UUID.randomUUID().toString(),
                status = LampiranItemStatus.PROCESSING,
                sourceUri = uri
            )
        }
        val combined = latestItems + newEntries
        latestItems = combined
        onItemsChange(combined)

        newEntries.forEach { entry ->
            val uri = entry.sourceUri ?: return@forEach
            scope.launch {
                try {
                    val compressed = if (onProcessUri != null) {
                        onProcessUri(uri)
                    } else {
                        withContext(Dispatchers.IO) {
                            ReceiptImageHelper.compressUriToProfile(
                                context = context,
                                uri = uri,
                                profile = ImageCompressionProfile.ATTACHMENT
                            )
                        }
                    }
                    val previewBmp = withContext(Dispatchers.Default) {
                        ReceiptImageHelper.decodeBase64ToImageBitmap(compressed.base64)
                    }
                    updateItem(entry.localId) {
                        it.copy(
                            previewBitmap = previewBmp,
                            compressedImage = compressed,
                            status = LampiranItemStatus.UPLOADING,
                            errorMessage = null
                        )
                    }
                    uploadCompressed(entry.localId, compressed)
                } catch (e: Exception) {
                    updateItem(entry.localId) {
                        it.copy(
                            status = LampiranItemStatus.FAILED,
                            errorMessage = e.message?.takeIf { m -> m.isNotBlank() }
                                ?: ReceiptImageHelper.ERROR_GENERIC
                        )
                    }
                }
            }
        }
    }

    val multiPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = maxCount.coerceAtLeast(2))
    ) { uris ->
        if (uris.isNotEmpty()) {
            processAndUploadUris(uris)
        }
    }

    val singlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processAndUploadUris(listOf(uri))
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            processAndUploadUris(listOf(uri))
        }
    }

    val canAddMore = items.size < maxCount
    val hasBusyItem = items.any {
        it.status == LampiranItemStatus.PROCESSING || it.status == LampiranItemStatus.UPLOADING
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${items.size}/$maxCount",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        Text(
            text = helperText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val remaining = maxCount - items.size
                    if (remaining >= 2) {
                        multiPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    } else if (remaining == 1) {
                        singlePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                },
                enabled = canAddMore,
                shape = RoundedCornerShape(14.dp),
                colors = secondaryOutlinedColors(),
                border = secondaryOutlinedBorder(enabled = canAddMore),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("pick_lampiran_gallery_button")
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih dari Galeri", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
                onClick = {
                    try {
                        val (uri, _) = ReceiptImageHelper.createTempCameraUri(context)
                        pendingCameraUri = uri
                        cameraLauncher.launch(uri)
                    } catch (_: Exception) {
                        val failedId = UUID.randomUUID().toString()
                        val next = latestItems + PendingLampiranItem(
                            localId = failedId,
                            status = LampiranItemStatus.FAILED,
                            errorMessage = ReceiptImageHelper.ERROR_GENERIC
                        )
                        latestItems = next
                        onItemsChange(next)
                    }
                },
                enabled = canAddMore,
                shape = RoundedCornerShape(14.dp),
                colors = secondaryOutlinedColors(),
                border = secondaryOutlinedBorder(enabled = canAddMore),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("take_lampiran_camera_button")
            ) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ambil Foto", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (items.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEachIndexed { idx, item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (item.status == LampiranItemStatus.FAILED) palette.expense
                            else MaterialTheme.colorScheme.outline
                        ),
                        color = if (item.status == LampiranItemStatus.FAILED) {
                            palette.expenseContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lampiran_item_$idx")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = item.previewBitmap != null) {
                                            previewingItem = item
                                        }
                                ) {
                                    if (item.previewBitmap != null) {
                                        Image(
                                            bitmap = item.previewBitmap,
                                            contentDescription = "Pratinjau lampiran ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            if (item.status == LampiranItemStatus.PROCESSING || item.status == LampiranItemStatus.UPLOADING) {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Outlined.ErrorOutline,
                                                    contentDescription = "Gagal memuat pratinjau",
                                                    tint = palette.expenseText
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Lampiran ${idx + 1}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    when (item.status) {
                                        LampiranItemStatus.PROCESSING -> {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Memproses foto...",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        LampiranItemStatus.UPLOADING -> {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Mengunggah bukti...",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        LampiranItemStatus.UPLOADED -> {
                                            val kb = ((item.compressedImage?.jpegByteSize ?: 0) / 1024).coerceAtLeast(1)
                                            val dim = item.compressedImage?.let { "${it.width}×${it.height} px • ${kb} KB" }.orEmpty()
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Outlined.CheckCircle,
                                                    contentDescription = null,
                                                    tint = palette.incomeText,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (dim.isNotBlank()) "Siap • $dim" else "Siap disimpan",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.incomeText
                                                )
                                            }
                                        }
                                        LampiranItemStatus.FAILED -> {
                                            Text(
                                                text = item.errorMessage ?: "Gagal mengunggah bukti.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.expenseText
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        val next = latestItems.filterNot { it.localId == item.localId }
                                        latestItems = next
                                        onItemsChange(next)
                                    },
                                    modifier = Modifier.testTag("remove_lampiran_button_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Hapus lampiran ${idx + 1}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (item.status == LampiranItemStatus.FAILED) {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = {
                                        val compressed = item.compressedImage
                                        val uri = item.sourceUri
                                        if (compressed != null) {
                                            uploadCompressed(item.localId, compressed)
                                        } else if (uri != null) {
                                            updateItem(item.localId) {
                                                it.copy(status = LampiranItemStatus.PROCESSING, errorMessage = null)
                                            }
                                            scope.launch {
                                                try {
                                                    val nextComp = if (onProcessUri != null) {
                                                        onProcessUri(uri)
                                                    } else {
                                                        withContext(Dispatchers.IO) {
                                                            ReceiptImageHelper.compressUriToProfile(
                                                                context = context,
                                                                uri = uri,
                                                                profile = ImageCompressionProfile.ATTACHMENT
                                                            )
                                                        }
                                                    }
                                                    val previewBmp = withContext(Dispatchers.Default) {
                                                        ReceiptImageHelper.decodeBase64ToImageBitmap(nextComp.base64)
                                                    }
                                                    updateItem(item.localId) {
                                                        it.copy(previewBitmap = previewBmp, compressedImage = nextComp)
                                                    }
                                                    uploadCompressed(item.localId, nextComp)
                                                } catch (e: Exception) {
                                                    updateItem(item.localId) {
                                                        it.copy(
                                                            status = LampiranItemStatus.FAILED,
                                                            errorMessage = e.message ?: ReceiptImageHelper.ERROR_GENERIC
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    enabled = item.compressedImage != null || item.sourceUri != null,
                                    colors = secondaryOutlinedColors(),
                                    border = secondaryOutlinedBorder(),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("retry_lampiran_button_$idx")
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Coba Lagi")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (hasBusyItem) {
            Text(
                text = "Anda dapat menunggu unggahan selesai atau langsung menyimpan transaksi tanpa bukti yang belum siap.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (items.any { it.status == LampiranItemStatus.FAILED }) {
            Text(
                text = "Transaksi tetap bisa disimpan tanpa bukti yang gagal, atau ketuk \"Coba Lagi\".",
                style = MaterialTheme.typography.labelSmall,
                color = palette.expenseText
            )
        }
    }

    previewingItem?.let { pItem ->
        val bmp = pItem.previewBitmap
        if (bmp != null) {
            LampiranViewerDialog(
                title = "Pratinjau Lampiran",
                canDelete = false,
                onLoadItems = {
                    Result.success(
                        listOf(
                            ViewerAttachmentItem(
                                key = pItem.localId,
                                lampiranId = pItem.uploadedId,
                                imageBitmap = bmp,
                                subtitle = pItem.compressedImage?.let {
                                    "${it.width}×${it.height} px • ${(it.jpegByteSize / 1024).coerceAtLeast(1)} KB"
                                }.orEmpty()
                            )
                        )
                    )
                },
                onDeleteItem = { Result.success(Unit) },
                onDismiss = { previewingItem = null }
            )
        } else {
            previewingItem = null
        }
    }
}

@Composable
fun LampiranViewerDialog(
    title: String,
    canDelete: Boolean,
    onLoadItems: suspend () -> Result<List<ViewerAttachmentItem>>,
    onDeleteItem: suspend (ViewerAttachmentItem) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    val palette = LocalWarungColors.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<ViewerAttachmentItem>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var retryCounter by remember { mutableIntStateOf(0) }

    var scale by remember(currentIndex) { mutableFloatStateOf(1f) }
    var offset by remember(currentIndex) { mutableStateOf(Offset.Zero) }
    var confirmDeleteItem by remember { mutableStateOf<ViewerAttachmentItem?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(retryCounter) {
        isLoading = true
        loadError = null
        val res = onLoadItems()
        res.onSuccess { list ->
            items = list
            currentIndex = currentIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
            isLoading = false
        }.onFailure { err ->
            loadError = err.message?.takeIf { it.isNotBlank() } ?: "Gagal memuat bukti lampiran."
            isLoading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF0151110))
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("lampiran_viewer_fullscreen")
        ) {
            // Area Gambar Zoomable
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 64.dp, bottom = 78.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = PutihBersih)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Memuat bukti lampiran...", color = PutihBersih)
                        }
                    }
                    loadError != null -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = palette.expense, modifier = Modifier.size(40.dp))
                            Text(
                                text = loadError ?: "Gagal memuat bukti.",
                                color = PutihBersih,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Button(
                                onClick = { retryCounter += 1 },
                                modifier = Modifier.testTag("viewer_retry_button")
                            ) {
                                Text("Coba Lagi")
                            }
                        }
                    }
                    items.isEmpty() -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Tidak ada bukti lampiran tersisa.", color = PutihBersih)
                            OutlinedButton(onClick = onDismiss) {
                                Text("Tutup", color = PutihBersih)
                            }
                        }
                    }
                    else -> {
                        val activeItem = items[currentIndex.coerceIn(items.indices)]
                        Image(
                            bitmap = activeItem.imageBitmap,
                            contentDescription = "$title (${currentIndex + 1}/${items.size})",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(activeItem.key) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (scale > 1.2f) {
                                                scale = 1f
                                                offset = Offset.Zero
                                            } else {
                                                scale = 2.5f
                                            }
                                        }
                                    )
                                }
                                .pointerInput(activeItem.key) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                        val nextOffset = if (nextScale > 1f) {
                                            Offset(offset.x + pan.x, offset.y + pan.y)
                                        } else {
                                            Offset.Zero
                                        }
                                        scale = nextScale
                                        offset = nextOffset
                                    }
                                }
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                                .testTag("lampiran_viewer_image")
                        )

                        if (items.size > 1) {
                            IconButton(
                                onClick = {
                                    if (currentIndex > 0) currentIndex -= 1
                                },
                                enabled = currentIndex > 0,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(horizontal = 8.dp)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                    .testTag("viewer_prev_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                    contentDescription = "Lampiran sebelumnya",
                                    tint = if (currentIndex > 0) PutihBersih else PutihBersih.copy(alpha = 0.35f)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (currentIndex < items.lastIndex) currentIndex += 1
                                },
                                enabled = currentIndex < items.lastIndex,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(horizontal = 8.dp)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                    .testTag("viewer_next_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Lampiran berikutnya",
                                    tint = if (currentIndex < items.lastIndex) PutihBersih else PutihBersih.copy(alpha = 0.35f)
                                )
                            }
                        }
                    }
                }
            }

            // Header Atas
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("viewer_close_button")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup pratinjau", tint = PutihBersih)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PutihBersih,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (items.isNotEmpty()) {
                            val active = items[currentIndex.coerceIn(items.indices)]
                            val counterText = buildString {
                                append("${currentIndex + 1} / ${items.size}")
                                if (active.subtitle.isNotBlank()) {
                                    append(" • ")
                                    append(active.subtitle)
                                }
                            }
                            Text(
                                text = counterText,
                                style = MaterialTheme.typography.labelSmall,
                                color = PutihBersih.copy(alpha = 0.85f),
                                modifier = Modifier.testTag("viewer_counter_text")
                            )
                        }
                    }
                }

                if (canDelete && items.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            deleteError = null
                            confirmDeleteItem = items[currentIndex.coerceIn(items.indices)]
                        },
                        enabled = !isDeleting,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("viewer_delete_button")
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Hapus lampiran",
                            tint = Color(0xFFFFB4AB),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus", color = Color(0xFFFFB4AB), fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Hint Zoom Bawah
            if (items.isNotEmpty() && !isLoading && loadError == null) {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.ZoomIn, contentDescription = null, tint = PutihBersih, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (scale > 1.05f) {
                                "Zoom ${(scale * 100).toInt()}% • Ketuk 2x untuk reset"
                            } else {
                                "Cubit atau ketuk 2x untuk memperbesar"
                            },
                            color = PutihBersih,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            deleteError?.let { msg ->
                Surface(
                    color = palette.expenseContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 62.dp)
                ) {
                    Text(
                        text = msg,
                        color = palette.expenseText,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }

    confirmDeleteItem?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!isDeleting) confirmDeleteItem = null },
            title = { Text("Hapus Bukti Lampiran?") },
            text = { Text("Bukti ini akan dihapus dari transaksi dan dari Firestore.") },
            confirmButton = {
                Button(
                    onClick = {
                        isDeleting = true
                        scope.launch {
                            val res = onDeleteItem(target)
                            isDeleting = false
                            res.onSuccess {
                                confirmDeleteItem = null
                                val nextList = items.filterNot { it.key == target.key }
                                items = nextList
                                if (nextList.isEmpty()) {
                                    onDismiss()
                                } else {
                                    currentIndex = currentIndex.coerceIn(0, nextList.lastIndex)
                                }
                            }.onFailure { err ->
                                confirmDeleteItem = null
                                deleteError = err.message ?: "Gagal menghapus lampiran."
                            }
                        }
                    },
                    enabled = !isDeleting,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.expense),
                    modifier = Modifier.testTag("confirm_delete_lampiran_button")
                ) {
                    Text(if (isDeleting) "Menghapus..." else "Hapus")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeleteItem = null },
                    enabled = !isDeleting
                ) { Text("Batal") }
            }
        )
    }
}

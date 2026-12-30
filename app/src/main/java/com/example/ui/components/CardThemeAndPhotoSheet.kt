package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CardAppearanceSetting
import com.example.model.CardAppearanceTarget
import com.example.model.CardThemePreset
import com.example.model.ThemeColorMath
import com.example.ui.theme.LocalLowPowerMode
import com.example.util.ImageCompressionProfile
import com.example.util.PhotoProcessingException
import com.example.util.ReceiptImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardThemeAndPhotoSheet(
    target: CardAppearanceTarget,
    initialSetting: CardAppearanceSetting,
    branchLabel: String,
    isAllCabangSelected: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (CardAppearanceSetting) -> Unit,
    onResetToDefault: (applyToAllBranches: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lowPower = LocalLowPowerMode.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var presetId by remember(initialSetting) { mutableStateOf(initialSetting.presetId) }
    var customHex by remember(initialSetting) { mutableStateOf(initialSetting.safeCustomHex) }
    var hexInput by remember(initialSetting) { mutableStateOf(initialSetting.safeCustomHex) }
    var showCustomPicker by remember(initialSetting) {
        mutableStateOf(initialSetting.presetId == CardThemePreset.CUSTOM_ID)
    }

    val initialHsv = remember(customHex) {
        ThemeColorMath.colorToHsv(ThemeColorMath.parseColor(customHex, Color(0xFF3A664F)))
    }
    var hue by remember(initialSetting) { mutableFloatStateOf(initialHsv.first) }
    var sat by remember(initialSetting) { mutableFloatStateOf(initialHsv.second) }
    var valueV by remember(initialSetting) { mutableFloatStateOf(initialHsv.third) }

    var photoBase64 by remember(initialSetting) { mutableStateOf(initialSetting.photoBase64) }
    var photoMimeType by remember(initialSetting) { mutableStateOf(initialSetting.photoMimeType) }
    var photoByteSize by remember(initialSetting) { mutableIntStateOf(initialSetting.photoByteSize) }
    var cropOffsetX by remember(initialSetting) { mutableFloatStateOf(initialSetting.safeOffsetX) }
    var cropOffsetY by remember(initialSetting) { mutableFloatStateOf(initialSetting.safeOffsetY) }
    var cropZoom by remember(initialSetting) { mutableFloatStateOf(initialSetting.safeZoom) }
    var dimPercent by remember(initialSetting) { mutableIntStateOf(initialSetting.safeDimPercent) }
    var applyToAllBranches by remember(initialSetting, isAllCabangSelected) {
        mutableStateOf(if (isAllCabangSelected) true else initialSetting.applyToAllBranches)
    }

    var isCompressingPhoto by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }

    val draftSetting = remember(
        initialSetting.cabangId,
        presetId,
        customHex,
        photoBase64,
        photoMimeType,
        photoByteSize,
        cropOffsetX,
        cropOffsetY,
        cropZoom,
        dimPercent,
        applyToAllBranches
    ) {
        CardAppearanceSetting(
            cabangId = initialSetting.cabangId,
            presetId = presetId,
            customHex = customHex,
            photoBase64 = photoBase64,
            photoMimeType = photoMimeType,
            photoByteSize = photoByteSize,
            photoCropOffsetX = cropOffsetX.toDouble(),
            photoCropOffsetY = cropOffsetY.toDouble(),
            photoZoom = cropZoom.toDouble(),
            dimPercent = dimPercent,
            applyToAllBranches = applyToAllBranches
        )
    }

    val previewBitmap = rememberDecodedCardPhoto(photoBase64)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        photoError = null
        isCompressingPhoto = true
        scope.launch {
            try {
                val compressed = withContext(Dispatchers.IO) {
                    ReceiptImageHelper.compressUriToProfile(
                        context = context,
                        uri = uri,
                        profile = ImageCompressionProfile.ATTACHMENT
                    )
                }
                photoBase64 = compressed.base64
                photoMimeType = compressed.mimeType
                photoByteSize = compressed.jpegByteSize
                cropOffsetX = 0f
                cropOffsetY = 0f
                cropZoom = 1f
            } catch (e: PhotoProcessingException) {
                photoError = e.userMessage
            } catch (_: Throwable) {
                photoError = "Foto gagal diproses. Coba pilih foto lain."
            } finally {
                isCompressingPhoto = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("card_theme_photo_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = target.sheetTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Pratinjau langsung (seret foto untuk mengatur posisi)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = draftSetting.resolvedStartColor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .pointerInput(photoBase64) {
                        if (photoBase64.isBlank()) return@pointerInput
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val sens = 1f / (size.width.coerceAtLeast(1) * 0.45f)
                            cropOffsetX = (cropOffsetX + dragAmount.x * sens).coerceIn(-1f, 1f)
                            cropOffsetY = (cropOffsetY + dragAmount.y * sens).coerceIn(-1f, 1f)
                        }
                    }
                    .testTag("card_theme_preview")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CardBackgroundLayer(
                        setting = draftSetting,
                        photoBitmap = previewBitmap,
                        lowPower = lowPower,
                        showDecorativeArcs = true,
                        bottomHeavyScrim = target == CardAppearanceTarget.WARUNG_PHOTO,
                        modifier = Modifier.fillMaxSize()
                    )
                    val previewTextColor = if (previewBitmap != null) Color.White else draftSetting.primaryTextColor
                    val previewSubColor = if (previewBitmap != null) Color.White.copy(alpha = 0.78f) else draftSetting.subtleTextColor
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (target == CardAppearanceTarget.WARUNG_PHOTO) "Warung Nyanyak" else "TOTAL UANG",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.1.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = previewSubColor
                        )
                        Text(
                            text = if (target == CardAppearanceTarget.WARUNG_PHOTO) branchLabel.ifBlank { "Cabang 1" } else "Rp 12.450.000",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = previewTextColor
                        )
                    }
                    if (photoBase64.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.50f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Seret foto untuk atur posisi",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Tombol pilih foto dari galeri (Android Photo Picker — tanpa izin penyimpanan luas)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isCompressingPhoto && !isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("card_pick_photo_button")
                ) {
                    if (isCompressingPhoto) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (photoBase64.isBlank()) "Pakai foto sebagai latar kartu" else "Ganti foto latar",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (photoBase64.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            photoBase64 = ""
                            photoByteSize = 0
                            cropOffsetX = 0f
                            cropOffsetY = 0f
                            cropZoom = 1f
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("card_remove_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Hapus foto",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus")
                    }
                }
            }

            if (photoError != null) {
                Text(
                    text = photoError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Kontrol foto: Zoom & Gelapkan foto (30% - 80%)
            if (photoBase64.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Gelapkan foto",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$dimPercent%",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = dimPercent.toFloat(),
                        onValueChange = { dimPercent = it.roundToInt().coerceIn(30, 80) },
                        valueRange = 30f..80f,
                        modifier = Modifier.testTag("card_dim_slider")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Perbesar / sesuaikan foto",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format("%.1fx", cropZoom),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = cropZoom,
                        onValueChange = { cropZoom = it.coerceIn(1f, 3f) },
                        valueRange = 1f..3f,
                        modifier = Modifier.testTag("card_zoom_slider")
                    )
                }

                if (photoByteSize > 0) {
                    Text(
                        text = "Foto terkompres otomatis: ${photoByteSize / 1024} KB (maks 1280 px)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            // Pilihan tema warna preset
            Text(
                text = "Pilihan Warna Tema",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CardThemePreset.entries.forEach { preset ->
                    val selected = presetId == preset.id && !showCustomPicker
                    val swatchColor = ThemeColorMath.parseColor(preset.startHex)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                presetId = preset.id
                                customHex = preset.startHex
                                hexInput = preset.startHex
                                showCustomPicker = false
                            }
                            .testTag("card_preset_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Opsi Warna Kustom
                val customSelected = showCustomPicker || presetId == CardThemePreset.CUSTOM_ID
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (customSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (customSelected) 2.dp else 1.dp,
                        color = if (customSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showCustomPicker = true
                            presetId = CardThemePreset.CUSTOM_ID
                        }
                        .testTag("card_preset_custom")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(ThemeColorMath.parseColor(customHex))
                                .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                        )
                        Text(
                            text = "Kustom",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (showCustomPicker) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            hexInput = raw.take(7)
                            val normalized = ThemeColorMath.normalizeHex(raw)
                            if (normalized != null) {
                                customHex = normalized
                                presetId = CardThemePreset.CUSTOM_ID
                                val hsv = ThemeColorMath.colorToHsv(ThemeColorMath.parseColor(normalized))
                                hue = hsv.first
                                sat = hsv.second
                                valueV = hsv.third
                            }
                        },
                        label = { Text("Kode Warna Hex") },
                        placeholder = { Text("#3A664F") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_custom_hex_input")
                    )

                    Text("Warna (Hue)", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = hue,
                        onValueChange = {
                            hue = it
                            val c = ThemeColorMath.hsvToColor(hue, sat, valueV)
                            val hex = ThemeColorMath.toHex(c)
                            customHex = hex
                            hexInput = hex
                            presetId = CardThemePreset.CUSTOM_ID
                        },
                        valueRange = 0f..360f
                    )
                    Text("Kepekatan (Saturation)", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = sat,
                        onValueChange = {
                            sat = it
                            val c = ThemeColorMath.hsvToColor(hue, sat, valueV)
                            val hex = ThemeColorMath.toHex(c)
                            customHex = hex
                            hexInput = hex
                            presetId = CardThemePreset.CUSTOM_ID
                        },
                        valueRange = 0f..1f
                    )
                    Text("Kecerahan (Brightness)", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = valueV,
                        onValueChange = {
                            valueV = it
                            val c = ThemeColorMath.hsvToColor(hue, sat, valueV)
                            val hex = ThemeColorMath.toHex(c)
                            customHex = hex
                            hexInput = hex
                            presetId = CardThemePreset.CUSTOM_ID
                        },
                        valueRange = 0.08f..0.92f
                    )
                }
            }

            // Pilihan cakupan: semua cabang / hanya cabang terpilih
            if (!isAllCabangSelected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Terapkan ke semua cabang",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (applyToAllBranches) "Berlaku di seluruh cabang" else "Hanya untuk ${branchLabel.ifBlank { "cabang ini" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = applyToAllBranches,
                        onCheckedChange = { applyToAllBranches = it },
                        modifier = Modifier.testTag("card_apply_all_switch")
                    )
                }
            }

            // Tombol kembalikan ke tema awal
            OutlinedButton(
                onClick = { onResetToDefault(applyToAllBranches) },
                enabled = !isSaving && !isCompressingPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("card_reset_theme_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Kembalikan ke tema awal")
            }

            // Tombol Simpan / Batal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Batal")
                }
                Button(
                    onClick = { onSave(draftSetting) },
                    enabled = !isSaving && !isCompressingPhoto,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("card_save_theme_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Simpan")
                }
            }
        }
    }
}

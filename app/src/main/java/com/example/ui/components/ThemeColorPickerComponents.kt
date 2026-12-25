package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PresetColorOption
import com.example.model.ThemeColorMath

@Composable
fun ColorSwatchRow(
    title: String,
    selectedHex: String,
    presets: List<PresetColorOption>,
    testTagPrefix: String,
    onSelectHex: (String) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    val normSelected = ThemeColorMath.normalizeHex(selectedHex) ?: selectedHex.uppercase()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(ThemeColorMath.parseColor(normSelected))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Text(
                    text = normSelected,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Tombol "+" warna kustom
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenCustomPicker)
                    .testTag("${testTagPrefix}_custom_add")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Pilih warna kustom $title",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Tombol pipet (eyedropper/pemilih presisi)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenCustomPicker)
                    .testTag("${testTagPrefix}_pipet")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Colorize,
                        contentDescription = "Pipet warna $title",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            presets.forEach { preset ->
                val color = ThemeColorMath.parseColor(preset.hex)
                val isSelected = normSelected.equals(preset.hex, ignoreCase = true)
                val checkTint = ThemeColorMath.pickOnColor(color)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 3.dp else 1.2.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { onSelectHex(preset.hex) }
                            .testTag("${testTagPrefix}_preset_${preset.id}")
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "${preset.label} dipilih",
                                tint = checkTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ThemeLivePreviewCard(
    primaryHex: String,
    accentHex: String,
    isDark: Boolean,
    showLowContrastWarning: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = ThemeColorMath.parseColor(primaryHex)
    val primaryDark = ThemeColorMath.darken(primary, 0.28f)
    val accent = ThemeColorMath.parseColor(accentHex)
    val onPrimary = ThemeColorMath.pickOnColor(primary)
    val cardBg = if (isDark) Color(0xFF261F1D) else Color.White
    val ink = if (isDark) Color(0xFFF4ECE6) else Color(0xFF2B2220)
    val muted = if (isDark) Color(0xFFB5A69E) else Color(0xFF756864)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Pratinjau Langsung",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isDark) Color(0xFF1B1615) else Color(0xFFFAF6F0),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_live_preview_card")
        ) {
            Column {
                // Header gradasi mini
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(primaryDark, primary, accent)
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Warung Nyanyak",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = onPrimary
                            )
                            Text(
                                text = "Header & Menu Samping",
                                style = MaterialTheme.typography.labelSmall,
                                color = onPrimary.copy(alpha = 0.85f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = onPrimary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "Aktif",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Kartu saldo & tombol mini
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total Saldo", style = MaterialTheme.typography.labelSmall, color = muted)
                                Text(
                                    "Rp 1.250.000",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = ink
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = primary
                            ) {
                                Text(
                                    "Tombol",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = onPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "• Pemasukan tetap hijau",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF216A4E),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "• Pengeluaran tetap terakota",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA83921),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (showLowContrastWarning) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_contrast_warning")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Warna ini sulit dibaca",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
fun CustomColorPickerDialog(
    title: String,
    initialHex: String,
    onConfirmHex: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val startColor = remember(initialHex) { ThemeColorMath.parseColor(initialHex) }
    val (initH, initS, initV) = remember(startColor) { ThemeColorMath.colorToHsv(startColor) }
    var hue by remember(initialHex) { mutableFloatStateOf(initH) }
    var saturation by remember(initialHex) { mutableFloatStateOf(initS) }
    var brightness by remember(initialHex) { mutableFloatStateOf(initV) }
    var hexInput by remember(initialHex) { mutableStateOf(ThemeColorMath.toHex(startColor)) }

    val activeColor = remember(hue, saturation, brightness) {
        ThemeColorMath.hsvToColor(hue, saturation, brightness)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Kotak gradasi warna 2D (Saturation x Value)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .pointerInput(hue) {
                            detectTapGestures { offset ->
                                saturation = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                brightness = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                hexInput = ThemeColorMath.toHex(ThemeColorMath.hsvToColor(hue, saturation, brightness))
                            }
                        }
                        .pointerInput(hue) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                saturation = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                brightness = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                                hexInput = ThemeColorMath.toHex(ThemeColorMath.hsvToColor(hue, saturation, brightness))
                            }
                        }
                ) {
                    val pureHue = ThemeColorMath.hsvToColor(hue, 1f, 1f)
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(
                            brush = Brush.horizontalGradient(listOf(Color.White, pureHue))
                        )
                        drawRect(
                            brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black))
                        )
                        val cx = saturation * size.width
                        val cy = (1f - brightness) * size.height
                        drawCircle(
                            color = Color.White,
                            radius = 10.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.6f),
                            radius = 12.dp.toPx(),
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }

                // Penggeser warna pelangi (Hue slider)
                val rainbowColors = remember {
                    listOf(
                        Color.Red, Color.Yellow, Color.Green, Color.Cyan,
                        Color.Blue, Color.Magenta, Color.Red
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                hue = ((offset.x / size.width.toFloat()) * 360f).coerceIn(0f, 360f)
                                hexInput = ThemeColorMath.toHex(ThemeColorMath.hsvToColor(hue, saturation, brightness))
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                hue = ((change.position.x / size.width.toFloat()) * 360f).coerceIn(0f, 360f)
                                hexInput = ThemeColorMath.toHex(ThemeColorMath.hsvToColor(hue, saturation, brightness))
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(brush = Brush.horizontalGradient(rainbowColors))
                        val tx = (hue / 360f).coerceIn(0f, 1f) * size.width
                        drawCircle(
                            color = Color.White,
                            radius = size.height / 2f - 2.dp.toPx(),
                            center = Offset(tx, size.height / 2f),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }

                // Kolom kode hex + kotak contoh warna kecil
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(activeColor)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    )
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { raw ->
                            val clean = raw.take(7)
                            hexInput = clean
                            ThemeColorMath.normalizeHex(clean)?.let { valid ->
                                val (nh, ns, nv) = ThemeColorMath.colorToHsv(ThemeColorMath.parseColor(valid))
                                hue = nh; saturation = ns; brightness = nv
                            }
                        },
                        label = { Text("Kode Hex (contoh #FF0000)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_color_hex_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = ThemeColorMath.normalizeHex(hexInput) ?: ThemeColorMath.toHex(activeColor)
                    onConfirmHex(chosen)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = activeColor,
                    contentColor = ThemeColorMath.pickOnColor(activeColor)
                ),
                modifier = Modifier.testTag("custom_color_confirm_button")
            ) {
                Text("Pilih Warna")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

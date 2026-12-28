package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MenuItem
import com.example.ui.theme.LocalWarungColors
import com.example.util.Formatters

/**
 * Editable numeric quantity box for Kasir, Makol, Pesanan Terjadwal, and Bon lines.
 * - Selects all text automatically on focus/tap so typing "20" immediately replaces the old value.
 * - Keeps text in local [TextFieldValue] without updating parent state on every keystroke.
 * - Allows temporary empty input while typing (never deletes or resets to 1 mid-edit).
 * - Commits on keyboard Done or focus loss; restores previous [qty] if empty or 0.
 * - Digits only, max 3 digits (1..999).
 */
@Composable
fun EditableQtyField(
    qty: Int,
    itemName: String,
    onQtyChanged: (Int) -> Unit,
    onRequestRemove: () -> Unit = {},
    testTag: String,
    modifier: Modifier = Modifier,
    itemKey: String = testTag
) {
    var fieldValue by remember(itemKey) {
        val initial = qty.coerceAtLeast(1).toString()
        mutableStateOf(
            TextFieldValue(
                text = initial,
                selection = TextRange(0, initial.length)
            )
        )
    }
    var hasFocus by remember(itemKey) { mutableStateOf(false) }
    var needsSelectAll by remember(itemKey) { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    // Sync external qty changes (e.g. from + / - buttons) only when not actively editing
    LaunchedEffect(qty) {
        if (!hasFocus) {
            val s = qty.coerceAtLeast(1).toString()
            fieldValue = TextFieldValue(
                text = s,
                selection = TextRange(s.length)
            )
        }
    }

    fun commitOrRestore() {
        val parsed = fieldValue.text.toIntOrNull() ?: 0
        if (parsed <= 0) {
            val fallback = qty.coerceAtLeast(1).toString()
            fieldValue = TextFieldValue(text = fallback, selection = TextRange(fallback.length))
        } else {
            val clamped = parsed.coerceIn(1, 999)
            val normalized = clamped.toString()
            fieldValue = TextFieldValue(text = normalized, selection = TextRange(normalized.length))
            if (clamped != qty) {
                onQtyChanged(clamped)
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (hasFocus) 1.5.dp else 1.dp,
            color = if (hasFocus) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .widthIn(min = 52.dp, max = 72.dp)
            .heightIn(min = 40.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            BasicTextField(
                value = fieldValue,
                onValueChange = { incoming ->
                    if (incoming.text == fieldValue.text) {
                        if (needsSelectAll && incoming.selection.collapsed && fieldValue.text.isNotEmpty()) {
                            needsSelectAll = false
                            fieldValue = incoming.copy(selection = TextRange(0, fieldValue.text.length))
                        } else {
                            needsSelectAll = false
                            fieldValue = incoming
                        }
                        return@BasicTextField
                    }
                    needsSelectAll = false
                    val digits = incoming.text.filter { it.isDigit() }.take(3)
                    val trimmed = if (digits.length > 1) digits.trimStart('0').ifEmpty { "0" } else digits
                    val newSelection = if (trimmed == incoming.text) {
                        TextRange(
                            start = incoming.selection.start.coerceIn(0, trimmed.length),
                            end = incoming.selection.end.coerceIn(0, trimmed.length)
                        )
                    } else {
                        val removedChars = incoming.text.length - trimmed.length
                        val adjusted = (incoming.selection.end - removedChars).coerceIn(0, trimmed.length)
                        TextRange(adjusted)
                    }
                    fieldValue = TextFieldValue(
                        text = trimmed,
                        selection = newSelection
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        commitOrRestore()
                        focusManager.clearFocus()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { state ->
                        if (state.isFocused && !hasFocus) {
                            hasFocus = true
                            needsSelectAll = true
                            val s = fieldValue.text
                            fieldValue = fieldValue.copy(selection = TextRange(0, s.length))
                        } else if (!state.isFocused && hasFocus) {
                            hasFocus = false
                            needsSelectAll = false
                            commitOrRestore()
                        }
                    }
                    .testTag(testTag)
            )
            if (fieldValue.text.isEmpty() && !hasFocus) {
                Text(
                    text = qty.coerceAtLeast(1).toString(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun ConfirmRemoveCartItemDialog(
    menuName: String,
    onConfirmRemove: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = LocalWarungColors.current
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Hapus dari pesanan?") },
        text = {
            Text(
                text = "Jumlah $menuName diatur ke 0 atau kosong. Hapus menu ini dari Daftar Pesan?",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmRemove,
                colors = ButtonDefaults.buttonColors(containerColor = palette.expense),
                modifier = Modifier.testTag("confirm_remove_cart_item_button")
            ) {
                Text("Hapus")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_remove_cart_item_button")
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun QuickAddQuantityDialog(
    menu: MenuItem,
    onConfirm: (qty: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var qtyValue by remember(menu.id) {
        mutableStateOf(TextFieldValue("1", selection = TextRange(0, 1)))
    }
    var lastValidQty by remember(menu.id) { mutableStateOf(1) }
    var hasFocus by remember(menu.id) { mutableStateOf(false) }
    var needsSelectAll by remember(menu.id) { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { focusRequester.requestFocus() }
    }

    val parsedQty = qtyValue.text.toIntOrNull() ?: 0
    val maxAllowed = if (menu.trackStock) menu.stockQty.coerceAtLeast(0).coerceAtMost(999) else 999

    fun submit() {
        val candidate = if (parsedQty <= 0) lastValidQty else parsedQty
        when {
            menu.trackStock && candidate > maxAllowed -> errorMsg = "Stok tersisa hanya $maxAllowed"
            else -> onConfirm(candidate.coerceIn(1, 999))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Masukkan jumlah",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${menu.name} • ${Formatters.formatRupiah(menu.sellPrice)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qtyValue,
                    onValueChange = { incoming ->
                        if (incoming.text == qtyValue.text) {
                            if (needsSelectAll && incoming.selection.collapsed && qtyValue.text.isNotEmpty()) {
                                needsSelectAll = false
                                qtyValue = incoming.copy(selection = TextRange(0, qtyValue.text.length))
                            } else {
                                needsSelectAll = false
                                qtyValue = incoming
                            }
                            return@OutlinedTextField
                        }
                        needsSelectAll = false
                        val digits = incoming.text.filter { it.isDigit() }.take(3)
                        val clean = if (digits.length > 1) digits.trimStart('0').ifEmpty { "0" } else digits
                        val newSelection = if (clean == incoming.text) {
                            TextRange(
                                start = incoming.selection.start.coerceIn(0, clean.length),
                                end = incoming.selection.end.coerceIn(0, clean.length)
                            )
                        } else {
                            val removedChars = incoming.text.length - clean.length
                            val adjusted = (incoming.selection.end - removedChars).coerceIn(0, clean.length)
                            TextRange(adjusted)
                        }
                        qtyValue = TextFieldValue(
                            text = clean,
                            selection = newSelection
                        )
                        val p = clean.toIntOrNull() ?: 0
                        if (p >= 1) lastValidQty = p.coerceAtMost(999)
                        errorMsg = null
                    },
                    label = { Text("Jumlah porsi") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    supportingText = {
                        when {
                            errorMsg != null -> Text(errorMsg.orEmpty(), color = MaterialTheme.colorScheme.error)
                            parsedQty > 0 -> Text("Subtotal: ${Formatters.formatRupiah(menu.sellPrice * parsedQty)}")
                            menu.trackStock -> Text("Stok tersedia: $maxAllowed")
                        }
                    },
                    isError = errorMsg != null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused && !hasFocus) {
                                hasFocus = true
                                needsSelectAll = true
                                val s = qtyValue.text
                                qtyValue = qtyValue.copy(selection = TextRange(0, s.length))
                            } else if (!state.isFocused && hasFocus) {
                                hasFocus = false
                                needsSelectAll = false
                                if ((qtyValue.text.toIntOrNull() ?: 0) <= 0) {
                                    val fallback = lastValidQty.toString()
                                    qtyValue = TextFieldValue(fallback, TextRange(fallback.length))
                                }
                            }
                        }
                        .testTag("quick_add_qty_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                enabled = !menu.trackStock || maxAllowed >= 1,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_add_qty_confirm_button")
            ) {
                Text("Tambah")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

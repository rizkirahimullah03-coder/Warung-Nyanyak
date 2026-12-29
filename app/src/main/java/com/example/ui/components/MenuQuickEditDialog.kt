package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.MenuItem
import com.example.ui.theme.LocalWarungColors

/**
 * Dialog ringkas untuk mengubah nama, harga jual, dan harga modal menu secara cepat
 * (khusus CEO & Owner). Tidak menyentuh foto, varian, kategori, atau stok menu.
 */
@Composable
fun MenuQuickEditDialog(
    menu: MenuItem,
    initialCostPrice: Long = 0L,
    allMenus: List<MenuItem> = emptyList(),
    isSaving: Boolean = false,
    branchLabel: String = "",
    hasBranchPriceOverride: Boolean = false,
    canSelectBranchScope: Boolean = branchLabel.isNotBlank() && !branchLabel.equals("Semua Cabang", ignoreCase = true),
    onDismiss: () -> Unit,
    onSave: (newName: String, newSellPrice: Long) -> Unit = { _, _ -> },
    onSaveDetailed: ((
        newName: String,
        newSellPrice: Long,
        newCostPrice: Long?,
        applyToBranchOnly: Boolean
    ) -> Unit)? = null
) {
    val palette = LocalWarungColors.current
    var name by remember(menu.id, menu.name) { mutableStateOf(menu.name) }
    var priceInput by remember(menu.id, menu.sellPrice) {
        mutableStateOf(menu.sellPrice.takeIf { it > 0L }?.toString().orEmpty())
    }
    var costInput by remember(menu.id, initialCostPrice) {
        mutableStateOf(initialCostPrice.takeIf { it > 0L }?.toString().orEmpty())
    }
    var applyBranchOnly by remember(menu.id, hasBranchPriceOverride, canSelectBranchScope) {
        mutableStateOf(canSelectBranchScope && hasBranchPriceOverride)
    }
    var errorMessage by remember(menu.id) { mutableStateOf<String?>(null) }

    val parsedPrice = priceInput.toLongOrNull() ?: 0L
    val parsedCost = if (costInput.isBlank()) null else (costInput.toLongOrNull() ?: 0L)

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Ubah Nama & Harga",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { raw ->
                        if (raw.length <= 60) name = raw
                        errorMessage = null
                    },
                    label = { Text("Nama Menu *") },
                    placeholder = { Text("Contoh: Nasi Goreng Nyanyak") },
                    isError = errorMessage != null && name.trim().isBlank(),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_edit_menu_name_input")
                )

                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { raw ->
                        priceInput = raw.filter { it.isDigit() }.take(9)
                        errorMessage = null
                    },
                    label = { Text("Harga Jual *") },
                    prefix = { Text("Rp ") },
                    placeholder = { Text("0") },
                    isError = errorMessage != null && parsedPrice <= 0L,
                    visualTransformation = RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_edit_menu_price_input")
                )

                OutlinedTextField(
                    value = costInput,
                    onValueChange = { raw ->
                        costInput = raw.filter { it.isDigit() }.take(9)
                        errorMessage = null
                    },
                    label = { Text("Harga Modal (Opsional)") },
                    prefix = { Text("Rp ") },
                    placeholder = { Text("Kosongkan jika tetap") },
                    isError = errorMessage != null && parsedCost != null && parsedCost <= 0L,
                    visualTransformation = RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_edit_menu_cost_input")
                )

                if (canSelectBranchScope) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Berlaku untuk",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !applyBranchOnly,
                                onClick = { applyBranchOnly = false },
                                label = { Text("Semua Cabang", maxLines = 1) },
                                enabled = !isSaving,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("quick_edit_scope_all")
                            )
                            FilterChip(
                                selected = applyBranchOnly,
                                onClick = { applyBranchOnly = true },
                                label = { Text("Hanya Cabang Ini", maxLines = 1) },
                                enabled = !isSaving,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("quick_edit_scope_branch")
                            )
                        }
                    }
                }

                if (applyBranchOnly && canSelectBranchScope) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Harga khusus disimpan untuk $branchLabel. Perubahan nama berlaku untuk semua cabang.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else if (hasBranchPriceOverride && branchLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Harga khusus cabang $branchLabel akan ikut diperbarui.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.expenseText,
                        modifier = Modifier.testTag("quick_edit_menu_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    val isDuplicateInCategory = allMenus.any {
                        it.id != menu.id &&
                            it.category.trim().equals(menu.category.trim(), ignoreCase = true) &&
                            it.name.trim().equals(trimmed, ignoreCase = true)
                    }
                    when {
                        trimmed.isBlank() -> errorMessage = "Nama menu tidak boleh kosong."
                        isDuplicateInCategory -> errorMessage = "Nama menu \"$trimmed\" sudah ada di kategori ${menu.category}."
                        parsedPrice <= 0L -> errorMessage = "Harga jual harus lebih dari Rp 0."
                        parsedCost != null && parsedCost <= 0L -> errorMessage = "Harga modal harus lebih dari Rp 0 atau kosongkan."
                        else -> {
                            if (onSaveDetailed != null) {
                                onSaveDetailed(trimmed, parsedPrice, parsedCost, applyBranchOnly)
                            } else {
                                onSave(trimmed, parsedPrice)
                            }
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("quick_edit_menu_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(if (isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

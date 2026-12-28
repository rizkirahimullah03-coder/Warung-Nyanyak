package com.example.ui.components

import android.content.ActivityNotFoundException
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MenuCabangOverride
import com.example.model.MenuItem
import com.example.model.MenuOptionChoice
import com.example.model.MenuOptionGroup
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.ui.theme.secondaryOutlinedBorder
import com.example.ui.theme.secondaryOutlinedColors
import com.example.util.CompressedImageResult
import com.example.util.Formatters
import com.example.util.ImageCompressionProfile
import com.example.util.PhotoProcessingException
import com.example.util.ReceiptImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuFormSheet(
    editingMenu: MenuItem?,
    initialCostPrice: Long,
    visibleCategories: List<String>,
    isSaving: Boolean,
    saveError: String? = null,
    onClearSaveError: () -> Unit = {},
    onAddCategory: (String, (String) -> Unit) -> Unit,
    onProcessPhotoUri: (suspend (Uri) -> CompressedImageResult)? = null,
    onLoadFullPhoto: (suspend (String) -> String?)? = null,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        category: String,
        sellPrice: Long,
        costPrice: Long,
        available: Boolean,
        favorite: Boolean,
        bestSeller: Boolean,
        trackStock: Boolean,
        stockQty: Int,
        lowStockThreshold: Int,
        photoBase64: String,
        variantsJson: String
    ) -> Unit,
    branchName: String = "",
    branchOverride: MenuCabangOverride? = null,
    onSaveBranchOverride: ((
        enabled: Boolean,
        sellPriceOverride: Long,
        costPriceOverride: Long,
        available: Boolean,
        trackStock: Boolean,
        stockQty: Int,
        lowStockThreshold: Int
    ) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalWarungColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(editingMenu) { mutableStateOf(editingMenu?.name.orEmpty()) }
    var selectedCategory by remember(editingMenu, visibleCategories) {
        mutableStateOf(
            editingMenu?.category?.takeIf { it.isNotBlank() }
                ?: visibleCategories.firstOrNull()
                ?: "Makanan"
        )
    }
    var sellPriceInput by remember(editingMenu) {
        mutableStateOf(editingMenu?.sellPrice?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var costPriceInput by remember(editingMenu, initialCostPrice) {
        mutableStateOf(initialCostPrice.takeIf { it > 0L }?.toString().orEmpty())
    }
    var available by remember(editingMenu) { mutableStateOf(editingMenu?.available ?: true) }
    var favorite by remember(editingMenu) { mutableStateOf(editingMenu?.favorite ?: false) }
    var bestSeller by remember(editingMenu) { mutableStateOf(editingMenu?.bestSeller ?: false) }
    var trackStock by remember(editingMenu) { mutableStateOf(editingMenu?.trackStock ?: false) }
    var stockQtyInput by remember(editingMenu) {
        mutableStateOf((editingMenu?.stockQty ?: 20).toString())
    }
    var lowThresholdInput by remember(editingMenu) {
        mutableStateOf((editingMenu?.lowStockThreshold ?: 5).toString())
    }
    var photoBase64 by remember(editingMenu) {
        mutableStateOf(editingMenu?.effectivePhotoBase64.orEmpty().ifBlank { editingMenu?.thumbBase64.orEmpty() })
    }
    var photoIsRawFallback by remember(editingMenu) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(editingMenu?.id, editingMenu?.updatedAtMillis) {
        val menu = editingMenu ?: return@LaunchedEffect
        val fullKey = "${menu.id}_medium_${menu.updatedAtMillis}"
        val cached = com.example.util.MenuPhotoCache.getBase64(context, fullKey)
        if (!cached.isNullOrBlank()) {
            photoBase64 = cached
            return@LaunchedEffect
        }
        if (menu.effectivePhotoBase64.isBlank() && onLoadFullPhoto != null) {
            val fetched = onLoadFullPhoto(menu.id)
            if (!fetched.isNullOrBlank()) {
                com.example.util.MenuPhotoCache.putBase64(context, fullKey, fetched)
                photoBase64 = fetched
            }
        }
    }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var photoErrorMessage by remember(editingMenu) { mutableStateOf<String?>(null) }
    var photoErrorDetail by remember(editingMenu) { mutableStateOf<String?>(null) }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    var validationError by remember(editingMenu) { mutableStateOf<String?>(null) }
    var attemptedSubmit by remember(editingMenu) { mutableStateOf(false) }

    var branchEnabled by remember(editingMenu, branchOverride) {
        mutableStateOf(branchOverride?.enabled ?: true)
    }
    var branchSellOverrideInput by remember(editingMenu, branchOverride) {
        mutableStateOf(branchOverride?.sellPriceOverride?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var branchCostOverrideInput by remember(editingMenu, initialCostPrice, branchOverride) {
        mutableStateOf("")
    }

    val variantGroups = remember(editingMenu) {
        mutableStateListOf<MenuOptionGroup>().apply {
            editingMenu?.parseVariantGroups()?.let { addAll(it) }
        }
    }

    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }

    var editingChoiceTargetIndex by remember { mutableStateOf<Int?>(null) }
    var newChoiceLabel by remember { mutableStateOf("") }
    var newChoicePriceInput by remember { mutableStateOf("") }

    fun processPhotoUri(uri: Uri, cleanupFilePath: String? = null) {
        isProcessingPhoto = true
        photoErrorMessage = null
        photoErrorDetail = null
        photoIsRawFallback = false
        scope.launch {
            try {
                val result = if (onProcessPhotoUri != null) {
                    onProcessPhotoUri(uri)
                } else {
                    withContext(Dispatchers.IO) {
                        ReceiptImageHelper.compressUriToProfile(
                            context = context,
                            uri = uri,
                            profile = ImageCompressionProfile.MENU
                        )
                    }
                }
                photoBase64 = if (result.isRawFallback && result.mimeType != "image/jpeg") {
                    "data:${result.mimeType};base64,${result.base64}"
                } else {
                    result.base64
                }
                photoIsRawFallback = result.isRawFallback
                if (result.isRawFallback && !result.fallbackReason.isNullOrBlank()) {
                    Log.w("MenuFormSheet", "Menggunakan fallback foto asli (${result.jpegByteSize} B): ${result.fallbackReason}")
                    photoErrorDetail = "Fallback asli: ${result.fallbackReason}"
                } else {
                    photoErrorDetail = null
                }
                photoErrorMessage = null
            } catch (e: PhotoProcessingException) {
                Log.e("MenuFormSheet", "Gagal memproses foto menu untuk uri=$uri | Detail: ${e.rawDetail}", e)
                photoErrorMessage = e.userMessage
                photoErrorDetail = e.rawDetail
            } catch (e: Exception) {
                val detail = ReceiptImageHelper.describeThrowable(e)
                Log.e("MenuFormSheet", "Gagal memproses foto menu untuk uri=$uri | Detail: $detail", e)
                photoErrorMessage = e.message?.takeIf { it.isNotBlank() }
                    ?: ReceiptImageHelper.ERROR_GENERIC
                photoErrorDetail = detail
            } finally {
                if (!cleanupFilePath.isNullOrBlank()) {
                    try {
                        File(cleanupFilePath).delete()
                    } catch (_: Exception) {
                        // ignore cleanup error
                    }
                }
                isProcessingPhoto = false
            }
        }
    }

    val fallbackVisualPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) processPhotoUri(uri)
    }

    // Utama: GetContent("image/*") — paling kompatibel untuk semua foto HP, JPG, PNG, & screenshot tanpa capture
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) processPhotoUri(uri)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriStr = pendingCameraUriString
        val filePath = pendingCameraFilePath
        pendingCameraUriString = null
        pendingCameraFilePath = null
        if (success && !uriStr.isNullOrBlank()) {
            processPhotoUri(Uri.parse(uriStr), cleanupFilePath = filePath)
        } else if (!filePath.isNullOrBlank()) {
            try {
                File(filePath).delete()
            } catch (_: Exception) {
                // ignore
            }
        }
    }

    val sellPrice = sellPriceInput.toLongOrNull() ?: 0L
    val costPrice = costPriceInput.toLongOrNull() ?: 0L
    val marginPerPortion = sellPrice - costPrice
    val activeError = validationError ?: saveError

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingMenu == null) "Tambah Menu Produk" else "Ubah Menu Produk",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup")
                }
            }

            // Foto Menu: 1 tombol "Tambah Foto" (pilih Kamera/Galeri), pratinjau + Ganti & Hapus Foto
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val decodedPhoto = remember(photoBase64) {
                        ReceiptImageHelper.decodeBase64ToImageBitmap(photoBase64)
                    }
                    val isDrinkCategory = selectedCategory.equals("Minuman", ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(90.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !isProcessingPhoto) { showPhotoSourceDialog = true }
                    ) {
                        if (decodedPhoto != null) {
                            Image(
                                bitmap = decodedPhoto,
                                contentDescription = "Pratinjau Foto Menu",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("menu_photo_preview")
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = if (isDrinkCategory) Icons.Outlined.LocalCafe else Icons.Outlined.Fastfood,
                                    contentDescription = if (isDrinkCategory) "Ikon minuman pengganti" else "Ikon makanan pengganti",
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (decodedPhoto == null && photoBase64.isBlank()) {
                            OutlinedButton(
                                onClick = { showPhotoSourceDialog = true },
                                enabled = !isProcessingPhoto,
                                shape = RoundedCornerShape(12.dp),
                                colors = secondaryOutlinedColors(),
                                border = secondaryOutlinedBorder(enabled = !isProcessingPhoto),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("menu_add_photo_button")
                            ) {
                                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Tambah Foto", fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                text = "Otomatis dikecilkan maks. 600 px (< 150 KB).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showPhotoSourceDialog = true },
                                    enabled = !isProcessingPhoto,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = secondaryOutlinedColors(),
                                    border = secondaryOutlinedBorder(enabled = !isProcessingPhoto),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("menu_replace_photo_button")
                                ) {
                                    Text("Ganti", maxLines = 1)
                                }
                                TextButton(
                                    onClick = {
                                        photoBase64 = ""
                                        photoIsRawFallback = false
                                        photoErrorMessage = null
                                        photoErrorDetail = null
                                    },
                                    enabled = !isProcessingPhoto,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("menu_delete_photo_button")
                                ) {
                                    Text("Hapus Foto", color = palette.expenseText, maxLines = 1)
                                }
                            }
                            if (photoIsRawFallback) {
                                Text(
                                    text = "File asli dipakai (< 500 KB, disimpan di koleksi foto_menu).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isProcessingPhoto) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.testTag("menu_photo_processing")
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Memproses foto...", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                photoErrorMessage?.let { errMsg ->
                    Surface(
                        color = palette.expenseContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_photo_error")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = palette.expenseText,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "$errMsg Menu tetap bisa disimpan tanpa foto.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.expenseText
                                )
                                if (!photoErrorDetail.isNullOrBlank()) {
                                    Text(
                                        text = "Detail: $photoErrorDetail",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.expenseText.copy(alpha = 0.85f),
                                        modifier = Modifier.testTag("menu_photo_error_detail")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    if (it.length <= 60) name = it
                    validationError = null
                    onClearSaveError()
                },
                label = { Text("Nama Menu *") },
                placeholder = { Text("Contoh: Nasi Goreng Nyanyak") },
                isError = attemptedSubmit && name.trim().isBlank(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("menu_name_input")
            )

            // Kategori Menu + Kategori Baru
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Kategori Menu", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allChoices = remember(visibleCategories, selectedCategory) {
                        (visibleCategories + selectedCategory).distinct().filter { it.isNotBlank() }
                    }
                    allChoices.forEach { cat ->
                        val selected = selectedCategory == cat
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = PutihBersih
                            )
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showNewCategoryDialog = true },
                        leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Kategori Baru") },
                        modifier = Modifier.testTag("menu_new_category_chip")
                    )
                }
            }

            // Harga Jual & Harga Modal (Rahasia CEO & Owner)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = sellPriceInput,
                    onValueChange = { raw ->
                        sellPriceInput = raw.filter { it.isDigit() }.take(9).trimStart('0')
                        validationError = null
                        onClearSaveError()
                    },
                    label = { Text("Harga Jual *") },
                    prefix = { Text("Rp ") },
                    placeholder = { Text("0") },
                    isError = attemptedSubmit && sellPrice <= 0L,
                    visualTransformation = RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_sell_price_input")
                )
                OutlinedTextField(
                    value = costPriceInput,
                    onValueChange = { raw ->
                        costPriceInput = raw.filter { it.isDigit() }.take(9).trimStart('0')
                        validationError = null
                    },
                    label = { Text("Harga Modal") },
                    prefix = { Text("Rp ") },
                    placeholder = { Text("Opsional") },
                    visualTransformation = RupiahVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_cost_price_input")
                )
            }

            Surface(
                color = if (marginPerPortion >= 0) palette.incomeContainer else palette.expenseContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Estimasi Laba Kotor / Porsi",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = Formatters.formatRupiah(marginPerPortion),
                        style = rupiahTextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        color = if (marginPerPortion >= 0) palette.incomeText else palette.expenseText
                    )
                }
            }

            // Status Ketersediaan, Favorit & Terlaris
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Status Menu", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (available) "Tersedia (siap dijual di Kasir)" else "Habis (abu-abu di Kasir)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = available,
                    onCheckedChange = { available = it },
                    modifier = Modifier.testTag("menu_available_switch")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = favorite,
                    onClick = { favorite = !favorite },
                    leadingIcon = { Icon(Icons.Outlined.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Menu Favorit") }
                )
                FilterChip(
                    selected = bestSeller,
                    onClick = { bestSeller = !bestSeller },
                    leadingIcon = { Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Terlaris") }
                )
            }

            // Stok Opsional
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pantau Stok (Opsional)", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Kurangi stok otomatis saat terjual & beri peringatan menipis",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = trackStock, onCheckedChange = { trackStock = it })
            }

            if (trackStock) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = stockQtyInput,
                        onValueChange = { raw -> stockQtyInput = raw.filter { it.isDigit() }.take(5) },
                        label = { Text("Sisa Stok") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lowThresholdInput,
                        onValueChange = { raw -> lowThresholdInput = raw.filter { it.isDigit() }.take(4) },
                        label = { Text("Batas Menipis") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (editingMenu != null && branchName.isNotBlank() && onSaveBranchOverride != null) {
                HorizontalDivider()
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Pengaturan Khusus $branchName",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Nama, kategori, foto & varian dipakai bersama. Atur harga/ketersediaan khusus cabang ini (kosongkan = ikut harga umum).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Dijual di $branchName", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = branchEnabled,
                                onCheckedChange = { branchEnabled = it },
                                modifier = Modifier.testTag("menu_branch_enabled_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = branchSellOverrideInput,
                                onValueChange = { raw -> branchSellOverrideInput = raw.filter { it.isDigit() }.take(9).trimStart('0') },
                                label = { Text("Harga Jual Cabang") },
                                prefix = { Text("Rp ") },
                                placeholder = { Text("Ikut umum") },
                                visualTransformation = RupiahVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("menu_branch_sell_price_input")
                            )
                            OutlinedTextField(
                                value = branchCostOverrideInput,
                                onValueChange = { raw -> branchCostOverrideInput = raw.filter { it.isDigit() }.take(9).trimStart('0') },
                                label = { Text("Harga Modal Cabang") },
                                prefix = { Text("Rp ") },
                                placeholder = { Text("Opsional") },
                                visualTransformation = RupiahVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("menu_branch_cost_price_input")
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onSaveBranchOverride(
                                    branchEnabled,
                                    branchSellOverrideInput.toLongOrNull() ?: 0L,
                                    branchCostOverrideInput.toLongOrNull() ?: 0L,
                                    available,
                                    trackStock,
                                    stockQtyInput.toIntOrNull() ?: 0,
                                    lowThresholdInput.toIntOrNull() ?: 5
                                )
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("save_menu_branch_override_button")
                        ) {
                            Text("Simpan Khusus $branchName")
                        }
                    }
                }
            }

            // Varian & Tambahan per Menu
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Varian & Tambahan (Opsional)", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            variantGroups.add(
                                MenuOptionGroup(
                                    title = "Porsi",
                                    multiSelect = false,
                                    options = listOf(
                                        MenuOptionChoice("Biasa", 0L),
                                        MenuOptionChoice("Jumbo", 5000L)
                                    )
                                )
                            )
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("+ Porsi Jumbo") }
                    OutlinedButton(
                        onClick = {
                            variantGroups.add(
                                MenuOptionGroup(
                                    title = "Level Pedas",
                                    multiSelect = false,
                                    options = listOf(
                                        MenuOptionChoice("Tidak Pedas", 0L),
                                        MenuOptionChoice("Sedang", 0L),
                                        MenuOptionChoice("Pedas", 0L),
                                        MenuOptionChoice("Ekstra Pedas", 2000L)
                                    )
                                )
                            )
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("+ Pedas") }
                    OutlinedButton(
                        onClick = {
                            variantGroups.add(
                                MenuOptionGroup(
                                    title = "Suhu",
                                    multiSelect = false,
                                    options = listOf(
                                        MenuOptionChoice("Es", 0L),
                                        MenuOptionChoice("Panas", 0L)
                                    )
                                )
                            )
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("+ Es / Panas") }
                    OutlinedButton(
                        onClick = {
                            variantGroups.add(
                                MenuOptionGroup(
                                    title = "Tambahan",
                                    multiSelect = true,
                                    options = listOf(
                                        MenuOptionChoice("Telur Ceplok", 4000L),
                                        MenuOptionChoice("Kerupuk", 2000L)
                                    )
                                )
                            )
                        },
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("+ Tambahan") }
                }

                variantGroups.forEachIndexed { groupIdx, group ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = group.title,
                                    onValueChange = { title ->
                                        variantGroups[groupIdx] = group.copy(title = title.take(30))
                                    },
                                    label = { Text("Nama Grup Varian") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { variantGroups.removeAt(groupIdx) }) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Hapus grup varian",
                                        tint = palette.expense
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (group.multiSelect) "Boleh pilih banyak (Tambahan)" else "Pilih satu (Varian)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Switch(
                                    checked = group.multiSelect,
                                    onCheckedChange = { multi ->
                                        variantGroups[groupIdx] = group.copy(multiSelect = multi)
                                    }
                                )
                            }

                            group.options.forEachIndexed { optIdx, choice ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (choice.extraPrice > 0L) {
                                            "${choice.label} (+${Formatters.formatRupiah(choice.extraPrice)})"
                                        } else {
                                            "${choice.label} (Gratis)"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            val updated = group.options.toMutableList().apply { removeAt(optIdx) }
                                            variantGroups[groupIdx] = group.copy(options = updated)
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "Hapus opsi ${choice.label}",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            TextButton(
                                onClick = {
                                    newChoiceLabel = ""
                                    newChoicePriceInput = ""
                                    editingChoiceTargetIndex = groupIdx
                                }
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tambah Pilihan di ${group.title}")
                            }
                        }
                    }
                }
            }

            if (!activeError.isNullOrBlank()) {
                Surface(
                    color = palette.expenseContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.expense),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("menu_form_error")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = palette.expenseText,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = activeError,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.expenseText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    attemptedSubmit = true
                    val trimmedName = name.trim()
                    if (trimmedName.isBlank()) {
                        validationError = "Nama menu tidak boleh kosong."
                        return@Button
                    }
                    if (sellPrice <= 0L) {
                        validationError = "Harga jual harus diisi angka lebih dari Rp 0."
                        return@Button
                    }
                    if (selectedCategory.isBlank()) {
                        validationError = "Kategori menu wajib dipilih."
                        return@Button
                    }
                    validationError = null
                    onClearSaveError()
                    onSave(
                        editingMenu?.id,
                        trimmedName,
                        selectedCategory,
                        sellPrice,
                        costPrice,
                        available,
                        favorite,
                        bestSeller,
                        trackStock,
                        stockQtyInput.toIntOrNull() ?: 0,
                        lowThresholdInput.toIntOrNull() ?: 5,
                        photoBase64,
                        MenuItem.encodeVariantGroups(variantGroups)
                    )
                    if (editingMenu != null &&
                        onSaveBranchOverride != null &&
                        branchOverride != null &&
                        branchOverride.sellPriceOverride > 0L &&
                        sellPrice != editingMenu.sellPrice &&
                        branchSellOverrideInput == branchOverride.sellPriceOverride.toString()
                    ) {
                        onSaveBranchOverride(
                            branchEnabled,
                            sellPrice,
                            branchCostOverrideInput.toLongOrNull() ?: 0L,
                            available,
                            trackStock,
                            stockQtyInput.toIntOrNull() ?: 0,
                            lowThresholdInput.toIntOrNull() ?: 5
                        )
                    }
                },
                enabled = !isSaving && !isProcessingPhoto,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = PutihBersih
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("save_menu_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = PutihBersih,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isSaving) "Menyimpan..." else "Simpan",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showPhotoSourceDialog) {
        AlertDialog(
            onDismissRequest = { showPhotoSourceDialog = false },
            title = { Text("Pilih Sumber Foto Menu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            showPhotoSourceDialog = false
                            try {
                                val (uri, file) = ReceiptImageHelper.createTempCameraUri(context)
                                pendingCameraUriString = uri.toString()
                                pendingCameraFilePath = file.absolutePath
                                cameraLauncher.launch(uri)
                            } catch (e: Exception) {
                                val detail = ReceiptImageHelper.describeThrowable(e)
                                Log.e("MenuFormSheet", "Gagal membuka kamera: $detail", e)
                                pendingCameraUriString = null
                                pendingCameraFilePath = null
                                photoErrorMessage = ReceiptImageHelper.ERROR_GENERIC
                                photoErrorDetail = detail
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(enabled = true),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("menu_camera_option")
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ambil Foto", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            showPhotoSourceDialog = false
                            try {
                                galleryLauncher.launch("image/*")
                            } catch (_: ActivityNotFoundException) {
                                try {
                                    fallbackVisualPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                } catch (fallbackErr: Exception) {
                                    val detail = ReceiptImageHelper.describeThrowable(fallbackErr)
                                    Log.e("MenuFormSheet", "PickVisualMedia gagal: $detail", fallbackErr)
                                    photoErrorMessage = ReceiptImageHelper.ERROR_GENERIC
                                    photoErrorDetail = detail
                                }
                            } catch (e: Exception) {
                                val detail = ReceiptImageHelper.describeThrowable(e)
                                Log.e("MenuFormSheet", "GetContent gagal, coba PickVisualMedia: $detail", e)
                                try {
                                    fallbackVisualPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                } catch (fallbackErr: Exception) {
                                    val fbDetail = ReceiptImageHelper.describeThrowable(fallbackErr)
                                    Log.e("MenuFormSheet", "PickVisualMedia gagal: $fbDetail", fallbackErr)
                                    photoErrorMessage = ReceiptImageHelper.ERROR_GENERIC
                                    photoErrorDetail = "$detail | $fbDetail"
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = secondaryOutlinedColors(),
                        border = secondaryOutlinedBorder(enabled = true),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("menu_gallery_option")
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pilih dari Galeri", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPhotoSourceDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showNewCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false },
            title = { Text("Kategori Menu Baru") },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { if (it.length <= 40) newCategoryName = it },
                    label = { Text("Nama Kategori") },
                    placeholder = { Text("Misal: Camilan / Sambal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = newCategoryName.trim()
                        if (cleaned.isNotBlank()) {
                            onAddCategory(cleaned) { added ->
                                selectedCategory = added
                            }
                            newCategoryName = ""
                            showNewCategoryDialog = false
                        }
                    },
                    enabled = newCategoryName.isNotBlank()
                ) { Text("Tambah") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategoryDialog = false }) { Text("Batal") }
            }
        )
    }

    editingChoiceTargetIndex?.let { gIdx ->
        AlertDialog(
            onDismissRequest = { editingChoiceTargetIndex = null },
            title = { Text("Tambah Pilihan Varian") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newChoiceLabel,
                        onValueChange = { if (it.length <= 35) newChoiceLabel = it },
                        label = { Text("Nama Pilihan") },
                        placeholder = { Text("Misal: Keju / Jumbo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newChoicePriceInput,
                        onValueChange = { raw -> newChoicePriceInput = raw.filter { it.isDigit() }.take(8) },
                        label = { Text("Tambahan Harga (Rp, 0 jika gratis)") },
                        prefix = { Text("Rp ") },
                        visualTransformation = RupiahVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val lbl = newChoiceLabel.trim()
                        if (lbl.isNotBlank() && gIdx in variantGroups.indices) {
                            val group = variantGroups[gIdx]
                            val extra = newChoicePriceInput.toLongOrNull() ?: 0L
                            variantGroups[gIdx] = group.copy(
                                options = group.options + MenuOptionChoice(label = lbl, extraPrice = extra)
                            )
                            editingChoiceTargetIndex = null
                        }
                    },
                    enabled = newChoiceLabel.isNotBlank()
                ) { Text("Tambahkan") }
            },
            dismissButton = {
                TextButton(onClick = { editingChoiceTargetIndex = null }) { Text("Batal") }
            }
        )
    }
}


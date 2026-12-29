package com.example.data

import com.example.model.ALL_CABANG_ID
import com.example.model.DEFAULT_CABANG_ID
import com.example.model.DefaultMenuCategories
import com.example.model.DiscountMode
import com.example.model.EntryKind
import com.example.model.FeeInputMode
import com.example.model.MenuCabangOverride
import com.example.model.MenuCategory
import com.example.model.MenuCost
import com.example.model.MenuCostCabang
import com.example.model.MenuItem
import com.example.model.NotificationKind
import com.example.model.NotificationTargetKind
import com.example.model.OrderItemLine
import com.example.model.OrderPaymentSplit
import com.example.model.OrderStatus
import com.example.model.OrderType
import com.example.model.PaymentMethod
import com.example.model.SalesOrder
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WARUNG_ID
import com.example.util.Formatters
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class MenuSaveOutcome(
    val menuId: String,
    val storedInFotoMenu: Boolean = false,
    val photoSaved: Boolean = true,
    val photoErrorDetail: String? = null
)

interface PosGateway {
    suspend fun ensureDefaultMenuCategoriesIfNeeded()
    fun observeMenuCategories(): Flow<List<MenuCategory>>
    fun observeMenus(): Flow<List<MenuItem>>
    fun observeMenuPhotos(): Flow<Map<String, String>> = flowOf(emptyMap())
    suspend fun fetchMenuMediumPhoto(menuId: String): String? = null
    fun observeMenuCosts(role: UserRole): Flow<Map<String, Long>>
    fun observeMenuCabangOverrides(
        role: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ): Flow<Map<String, MenuCabangOverride>> = flowOf(emptyMap())
    fun observeMenuCostsCabang(
        role: UserRole,
        cabangId: String = DEFAULT_CABANG_ID
    ): Flow<Map<String, Long>> = flowOf(emptyMap())
    suspend fun saveMenuCabangOverride(
        menuId: String,
        cabangId: String,
        enabled: Boolean,
        sellPriceOverride: Long,
        costPriceOverride: Long?,
        available: Boolean,
        trackStock: Boolean,
        stockQty: Int,
        lowStockThreshold: Int,
        actorRole: UserRole
    ): Result<Unit> = Result.success(Unit)
    fun observeSalesOrders(
        role: UserRole,
        todayKey: String,
        cabangId: String = DEFAULT_CABANG_ID
    ): Flow<List<SalesOrder>>
    suspend fun addMenuCategory(name: String, actorRole: UserRole): Result<String>
    suspend fun updateMenuCategory(
        catId: String,
        newName: String,
        hidden: Boolean,
        actorRole: UserRole
    ): Result<Unit>

    suspend fun saveMenuItem(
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
        variantsJson: String,
        actorRole: UserRole
    ): Result<Unit>

    suspend fun saveMenuItemDetailed(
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
        variantsJson: String,
        actorRole: UserRole
    ): Result<MenuSaveOutcome> = saveMenuItem(
        existingId = existingId,
        name = name,
        category = category,
        sellPrice = sellPrice,
        costPrice = costPrice,
        available = available,
        favorite = favorite,
        bestSeller = bestSeller,
        trackStock = trackStock,
        stockQty = stockQty,
        lowStockThreshold = lowStockThreshold,
        photoBase64 = photoBase64,
        variantsJson = variantsJson,
        actorRole = actorRole
    ).map { MenuSaveOutcome(menuId = existingId.orEmpty()) }

    suspend fun updateMenuNameAndPrice(
        menuId: String,
        name: String,
        sellPrice: Long,
        actorRole: UserRole,
        costPrice: Long? = null,
        oldName: String = "",
        oldSellPrice: Long = 0L,
        oldCostPrice: Long = 0L,
        scopeLabel: String = "Semua Cabang"
    ): Result<Unit> = Result.failure(UnsupportedOperationException("updateMenuNameAndPrice belum diimplementasikan."))

    suspend fun toggleMenuFlags(
        menu: MenuItem,
        available: Boolean = menu.available,
        favorite: Boolean = menu.favorite,
        bestSeller: Boolean = menu.bestSeller,
        actorRole: UserRole
    ): Result<Unit>

    suspend fun deleteMenuItem(menuId: String, menuName: String, actorRole: UserRole): Result<Unit>

    suspend fun saveDraftOrder(
        existingDraftId: String?,
        existingReceiptNumber: String?,
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        items: List<OrderItemLine>,
        subtotal: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        finalTotal: Long,
        note: String,
        lampiranIds: List<String> = emptyList(),
        actorRole: UserRole,
        viaStaffMode: Boolean = false,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ): Result<SalesOrder>

    suspend fun completeOrderPayment(
        existingDraftId: String?,
        existingReceiptNumber: String?,
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        items: List<OrderItemLine>,
        subtotal: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        finalTotal: Long,
        cashTenderedOrPaid: Long,
        changeAmount: Long,
        paymentSummaryLabel: String,
        walletSplits: List<OrderPaymentSplit>,
        note: String,
        lampiranIds: List<String> = emptyList(),
        menusSnapshot: List<MenuItem>,
        actorRole: UserRole,
        viaStaffMode: Boolean = false,
        cabangId: String = DEFAULT_CABANG_ID,
        cabangName: String = ""
    ): Result<SalesOrder>

    suspend fun cancelOrReturnOrder(
        order: SalesOrder,
        targetStatus: OrderStatus,
        reason: String,
        menusSnapshot: List<MenuItem>,
        actorRole: UserRole
    ): Result<Unit>
}

class PosRepository(
    private val repository: WarungRepository,
    private val db: FirebaseFirestore = repository.firestoreDb,
    private val auth: FirebaseAuth = Firebase.auth
) : PosGateway {
    private suspend fun <T> awaitCommitOrOfflineQueued(task: Task<T>, timeoutMs: Long = 2800L) {
        withTimeoutOrNull(timeoutMs) {
            task.await()
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private fun requireVerifiedEmail(): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
        val email = user.email?.trim()?.lowercase()
        require(!email.isNullOrBlank()) { "Email Google tidak tersedia." }
        return email
    }

    private fun currentDisplayName(): String {
        val user = auth.currentUser
        return com.example.model.ActiveUserDisplayName.resolve(user?.email, user?.displayName)
    }

    override suspend fun ensureDefaultMenuCategoriesIfNeeded() {
        try {
            if (auth.currentUser == null) return
            val existingSnap = db.collection("menu_categories").get().await()
            val existingNames = existingSnap.documents
                .mapNotNull { it.getString("name")?.trim()?.lowercase() }
                .toSet()

            val batch = db.batch()
            var writes = 0
            DefaultMenuCategories.initial.forEachIndexed { idx, catName ->
                if (catName.lowercase() !in existingNames) {
                    val docId = "def_mcat_${catName.lowercase().replace(Regex("[^a-z0-9]"), "_")}"
                    batch.set(
                        db.collection("menu_categories").document(docId),
                        mapOf(
                            "warungId" to WARUNG_ID,
                            "name" to catName,
                            "hidden" to false,
                            "sortOrder" to (idx + 1),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    writes++
                }
            }
            if (writes > 0) awaitCommitOrOfflineQueued(batch.commit())
        } catch (_: Exception) {
            // Best-effort seed kategori menu default
        }
    }

    override fun observeMenuCategories(): Flow<List<MenuCategory>> = flow {
        requireUserId()
        emitAll(
            db.collection("menu_categories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MenuCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<MenuCategory> { it.sortOrder }.thenBy { it.name })
                }
        )
    }

    override fun observeMenus(): Flow<List<MenuItem>> = flow {
        requireUserId()
        emitAll(
            db.collection("menu")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MenuItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<MenuItem> { it.bestSeller }
                            .thenByDescending { it.favorite }
                            .thenBy { it.category.lowercase() }
                            .thenBy { it.name.lowercase() }
                    )
                }
        )
    }

    override fun observeMenuPhotos(): Flow<Map<String, String>> = flow {
        requireUserId()
        emitAll(
            db.collection("foto_menu")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val data = doc.getString("dataBase64").orEmpty()
                        if (data.isBlank()) return@mapNotNull null
                        val mime = doc.getString("mimeType").orEmpty().ifBlank { "image/jpeg" }
                        val formatted = if (mime == "image/jpeg" || data.startsWith("data:")) data else "data:$mime;base64,$data"
                        doc.id to formatted
                    }.toMap()
                }
                .catch { emit(emptyMap()) }
        )
    }

    /**
     * Muat foto ukuran sedang (600 px) satu menu secara lazy hanya saat detail/edit dibuka.
     */
    override suspend fun fetchMenuMediumPhoto(menuId: String): String? {
        if (menuId.isBlank()) return null
        return try {
            requireUserId()
            val doc = db.collection("foto_menu").document(menuId).get().await()
            val data = doc.getString("dataBase64").orEmpty()
            if (data.isBlank()) return null
            val mime = doc.getString("mimeType").orEmpty().ifBlank { "image/jpeg" }
            if (mime == "image/jpeg" || data.startsWith("data:")) data else "data:$mime;base64,$data"
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override fun observeMenuCosts(role: UserRole): Flow<Map<String, Long>> {
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            return flowOf(emptyMap())
        }
        return flow {
            requireUserId()
            emitAll(
                db.collection("menu_costs")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            MenuCost::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).associate { it.id to it.costPrice }
                    }
                    .catch { emit(emptyMap()) }
            )
        }
    }

    override fun observeMenuCabangOverrides(
        role: UserRole,
        cabangId: String
    ): Flow<Map<String, MenuCabangOverride>> = flow {
        requireUserId()
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
        val query = if (role == UserRole.CEO && safeCabangId == ALL_CABANG_ID) {
            db.collection("menu_cabang")
        } else {
            val targetId = if (safeCabangId == ALL_CABANG_ID) DEFAULT_CABANG_ID else safeCabangId
            db.collection("menu_cabang").whereEqualTo("cabangId", targetId)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MenuCabangOverride::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { it.menuId }
                }
                .catch { emit(emptyMap()) }
        )
    }

    override fun observeMenuCostsCabang(
        role: UserRole,
        cabangId: String
    ): Flow<Map<String, Long>> {
        if (role != UserRole.CEO && role != UserRole.OWNER) {
            return flowOf(emptyMap())
        }
        return flow {
            requireUserId()
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
            emitAll(
                db.collection("menu_costs_cabang")
                    .whereEqualTo("cabangId", safeCabangId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            MenuCostCabang::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).associate { it.menuId to it.costPrice }
                    }
                    .catch { emit(emptyMap()) }
            )
        }
    }

    override suspend fun saveMenuCabangOverride(
        menuId: String,
        cabangId: String,
        enabled: Boolean,
        sellPriceOverride: Long,
        costPriceOverride: Long?,
        available: Boolean,
        trackStock: Boolean,
        stockQty: Int,
        lowStockThreshold: Int,
        actorRole: UserRole
    ): Result<Unit> {
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat mengatur harga/stok per cabang."
            }
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
            require(menuId.isNotBlank() && safeCabangId != ALL_CABANG_ID) {
                "Pilih cabang spesifik untuk mengatur menu."
            }
            val docId = "${menuId}__${safeCabangId}"
            val now = System.currentTimeMillis()
            awaitCommitOrOfflineQueued(
                db.collection("menu_cabang").document(docId).set(
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "menuId" to menuId,
                        "cabangId" to safeCabangId,
                        "enabled" to enabled,
                        "sellPriceOverride" to sellPriceOverride.coerceIn(0L, 100_000_000L),
                        "available" to available,
                        "trackStock" to trackStock,
                        "stockQty" to stockQty.coerceAtLeast(0),
                        "lowStockThreshold" to lowStockThreshold.coerceAtLeast(0),
                        "updatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            if (costPriceOverride != null && costPriceOverride >= 0L) {
                awaitCommitOrOfflineQueued(
                    db.collection("menu_costs_cabang").document(docId).set(
                        mapOf(
                            "warungId" to WARUNG_ID,
                            "menuId" to menuId,
                            "cabangId" to safeCabangId,
                            "costPrice" to costPriceOverride.coerceIn(0L, 100_000_000L),
                            "updatedAtMillis" to now,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            repository.logActivity(
                action = "KELOLA_MENU",
                detail = "Atur menu cabang ($safeCabangId): ${if (enabled) "Aktif" else "Nonaktif"} • ${if (available) "Tersedia" else "Habis"}",
                actorRole = actorRole,
                cabangId = safeCabangId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun observeSalesOrders(
        role: UserRole,
        todayKey: String,
        cabangId: String
    ): Flow<List<SalesOrder>> = flow {
        requireUserId()
        val baseCol = db.collection("sales_orders")
        val query = when {
            role == UserRole.STAF -> {
                baseCol
                    .whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
                    .whereEqualTo("dateKey", todayKey)
            }
            cabangId != ALL_CABANG_ID -> {
                baseCol.whereEqualTo("cabangId", cabangId.ifBlank { DEFAULT_CABANG_ID })
            }
            else -> baseCol
        }
        emitAll(
            query
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SalesOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.orderAtMillis }
                }
        )
    }

    override suspend fun addMenuCategory(name: String, actorRole: UserRole): Result<String> {
        val cleaned = name.trim().take(40)
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat menambah kategori menu."
            }
            require(cleaned.isNotBlank()) { "Nama kategori menu tidak boleh kosong." }
            awaitCommitOrOfflineQueued(
                db.collection("menu_categories").document().set(
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "name" to cleaned,
                        "hidden" to false,
                        "sortOrder" to 100,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            repository.logActivity("KELOLA_MENU", "Tambah kategori menu: $cleaned", actorRole)
            Result.success(cleaned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateMenuCategory(
        catId: String,
        newName: String,
        hidden: Boolean,
        actorRole: UserRole
    ): Result<Unit> {
        val cleaned = newName.trim().take(40)
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat mengubah kategori menu."
            }
            require(catId.isNotBlank() && cleaned.isNotBlank()) { "Nama kategori menu tidak boleh kosong." }
            awaitCommitOrOfflineQueued(
                db.collection("menu_categories").document(catId)
                    .update(
                        mapOf(
                            "name" to cleaned,
                            "hidden" to hidden,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
            )
            repository.logActivity("KELOLA_MENU", "Perbarui kategori menu $cleaned", actorRole)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveMenuItem(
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
        variantsJson: String,
        actorRole: UserRole
    ): Result<Unit> = saveMenuItemDetailed(
        existingId = existingId,
        name = name,
        category = category,
        sellPrice = sellPrice,
        costPrice = costPrice,
        available = available,
        favorite = favorite,
        bestSeller = bestSeller,
        trackStock = trackStock,
        stockQty = stockQty,
        lowStockThreshold = lowStockThreshold,
        photoBase64 = photoBase64,
        variantsJson = variantsJson,
        actorRole = actorRole
    ).map { Unit }

    override suspend fun saveMenuItemDetailed(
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
        variantsJson: String,
        actorRole: UserRole
    ): Result<MenuSaveOutcome> {
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat mengelola menu."
            }
            val cleanedName = name.trim().take(60)
            val cleanedCat = category.trim().take(40)
            require(cleanedName.isNotBlank()) { "Nama menu wajib diisi." }
            require(cleanedCat.isNotBlank()) { "Kategori menu wajib dipilih." }
            require(sellPrice in 1L..100_000_000L) { "Harga jual harus lebih dari Rp 0." }
            require(costPrice in 0L..100_000_000L) { "Harga modal tidak valid." }

            // Pisahkan header data URL bila ada (contoh fallback asli PNG/WebP)
            val rawPhotoInput = photoBase64.trim()
            val detectedMime = if (rawPhotoInput.startsWith("data:") && rawPhotoInput.contains(";base64,")) {
                rawPhotoInput.substringAfter("data:").substringBefore(";base64,").lowercase(Locale.US)
                    .takeIf { it in setOf("image/jpeg", "image/png", "image/webp", "image/gif") }
                    ?: "image/jpeg"
            } else {
                "image/jpeg"
            }
            val cleanBase64 = rawPhotoInput.substringAfter("base64,", rawPhotoInput).trim()
            val approxBytes = (cleanBase64.length * 3) / 4

            val now = System.currentTimeMillis()
            val menuRef = if (existingId.isNullOrBlank()) {
                db.collection("menu").document()
            } else {
                db.collection("menu").document(existingId)
            }
            val menuId = menuRef.id
            val safeStock = stockQty.coerceAtLeast(0)
            val safeThreshold = lowStockThreshold.coerceAtLeast(0)

            // Hasilkan thumbnail ringan <= 200 px, < 20 KB untuk daftar menu & Kasir
            val thumbBase64 = if (cleanBase64.isNotBlank()) {
                com.example.util.ReceiptImageHelper.createThumbnailFromBase64(rawPhotoInput)?.base64.orEmpty()
            } else {
                ""
            }
            val storeCompactThumbOnly = thumbBase64.isNotBlank() && thumbBase64.length <= 30_000
            val shouldTryInline = cleanBase64.isNotBlank() &&
                !storeCompactThumbOnly &&
                detectedMime == "image/jpeg" &&
                cleanBase64.length <= 155_000

            var storedInline = false
            var storedInFotoMenu = false
            var photoSaved = true
            var photoErrorDetail: String? = null

            fun buildPayload(inlineFoto: String, thumbFoto: String): HashMap<String, Any> = hashMapOf<String, Any>(
                "warungId" to WARUNG_ID,
                "name" to cleanedName,
                "category" to cleanedCat,
                "sellPrice" to sellPrice,
                "available" to available,
                "favorite" to favorite,
                "bestSeller" to bestSeller,
                "trackStock" to trackStock,
                "stockQty" to safeStock,
                "lowStockThreshold" to safeThreshold,
                "foto" to inlineFoto,
                "thumbBase64" to thumbFoto,
                "photoBase64" to "",
                "variantsJson" to variantsJson.ifBlank { "[]" },
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            ).also {
                if (existingId.isNullOrBlank()) {
                    it["createdAt"] = FieldValue.serverTimestamp()
                }
            }

            // 1. Simpan dokumen menu dengan thumbnail ringan (<20 KB) agar daftar menu & Kasir cepat
            if (shouldTryInline) {
                try {
                    if (existingId.isNullOrBlank()) {
                        awaitCommitOrOfflineQueued(menuRef.set(buildPayload(cleanBase64, thumbBase64)))
                    } else {
                        awaitCommitOrOfflineQueued(menuRef.update(buildPayload(cleanBase64, thumbBase64)))
                    }
                    storedInline = true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val detail = com.example.util.ReceiptImageHelper.describeThrowable(e)
                    android.util.Log.e("PosRepository", "Simpan menu dengan foto inline gagal, coba tanpa foto + foto_menu: $detail", e)
                    photoErrorDetail = detail
                    if (existingId.isNullOrBlank()) {
                        awaitCommitOrOfflineQueued(menuRef.set(buildPayload("", thumbBase64)))
                    } else {
                        awaitCommitOrOfflineQueued(menuRef.update(buildPayload("", thumbBase64)))
                    }
                }
            } else {
                if (existingId.isNullOrBlank()) {
                    awaitCommitOrOfflineQueued(menuRef.set(buildPayload("", thumbBase64)))
                } else {
                    awaitCommitOrOfflineQueued(menuRef.update(buildPayload("", thumbBase64)))
                }
            }

            // 2. Simpan foto sedang (600 px) ke koleksi terpisah foto_menu/{menuId} (dimuat lazy saat detail dibuka)
            if (cleanBase64.isNotBlank() && !storedInline) {
                if (cleanBase64.length > 740_000 || approxBytes > 524_288) {
                    photoSaved = false
                    photoErrorDetail = "Foto terlalu besar (${approxBytes / 1024} KB, maks 500 KB)"
                    android.util.Log.e("PosRepository", "Foto menu melebihi batas koleksi foto_menu: $photoErrorDetail")
                } else {
                    try {
                        awaitCommitOrOfflineQueued(
                            db.collection("foto_menu").document(menuId).set(
                                mapOf(
                                    "warungId" to WARUNG_ID,
                                    "menuId" to menuId,
                                    "mimeType" to detectedMime,
                                    "dataBase64" to cleanBase64,
                                    "byteSize" to approxBytes.coerceAtLeast(1),
                                    "updatedAtMillis" to now,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        )
                        storedInFotoMenu = true
                        photoSaved = true
                        photoErrorDetail = null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        photoSaved = false
                        photoErrorDetail = com.example.util.ReceiptImageHelper.describeThrowable(e)
                        android.util.Log.e("PosRepository", "Gagal menyimpan ke koleksi foto_menu/$menuId: $photoErrorDetail", e)
                    }
                }
            } else if (cleanBase64.isBlank()) {
                // Bersihkan dokumen foto_menu lama bila foto dihapus
                try {
                    awaitCommitOrOfflineQueued(db.collection("foto_menu").document(menuId).delete())
                } catch (_: Exception) {
                    // Best-effort cleanup
                }
            }

            awaitCommitOrOfflineQueued(
                db.collection("menu_costs").document(menuId).set(
                    mapOf(
                        "warungId" to WARUNG_ID,
                        "menuId" to menuId,
                        "costPrice" to costPrice,
                        "updatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            val actionLabel = if (existingId.isNullOrBlank()) "Tambah" else "Ubah"
            repository.logActivity(
                action = "KELOLA_MENU",
                detail = "$actionLabel menu: $cleanedName (${Formatters.formatRupiah(sellPrice)})",
                actorRole = actorRole
            )
            Result.success(
                MenuSaveOutcome(
                    menuId = menuId,
                    storedInFotoMenu = storedInFotoMenu,
                    photoSaved = photoSaved,
                    photoErrorDetail = photoErrorDetail
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("PosRepository", "Gagal menyimpan menu", e)
            Result.failure(e)
        }
    }

    override suspend fun toggleMenuFlags(
        menu: MenuItem,
        available: Boolean,
        favorite: Boolean,
        bestSeller: Boolean,
        actorRole: UserRole
    ): Result<Unit> {
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat mengubah status menu."
            }
            awaitCommitOrOfflineQueued(
                db.collection("menu").document(menu.id).update(
                    mapOf(
                        "available" to available,
                        "favorite" to favorite,
                        "bestSeller" to bestSeller,
                        "updatedAtMillis" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            repository.logActivity(
                action = "KELOLA_MENU",
                detail = "Perbarui status menu ${menu.name} (${if (available) "Tersedia" else "Habis"})",
                actorRole = actorRole
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateMenuNameAndPrice(
        menuId: String,
        name: String,
        sellPrice: Long,
        actorRole: UserRole,
        costPrice: Long?,
        oldName: String,
        oldSellPrice: Long,
        oldCostPrice: Long,
        scopeLabel: String
    ): Result<Unit> {
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat mengubah menu."
            }
            require(menuId.isNotBlank()) { "ID menu tidak valid." }
            val cleanedName = name.trim().take(60)
            require(cleanedName.isNotBlank()) { "Nama menu tidak boleh kosong." }
            require(sellPrice in 1L..100_000_000L) { "Harga jual harus lebih dari Rp 0." }
            if (costPrice != null) {
                require(costPrice in 1L..100_000_000L) { "Harga modal harus lebih dari Rp 0." }
            }
            val now = System.currentTimeMillis()
            awaitCommitOrOfflineQueued(
                db.collection("menu").document(menuId).update(
                    mapOf(
                        "name" to cleanedName,
                        "sellPrice" to sellPrice,
                        "updatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )
            if (costPrice != null) {
                awaitCommitOrOfflineQueued(
                    db.collection("menu_costs").document(menuId).set(
                        mapOf(
                            "warungId" to WARUNG_ID,
                            "menuId" to menuId,
                            "costPrice" to costPrice,
                            "updatedAtMillis" to now,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            }
            val detailParts = buildList {
                if (oldName.isNotBlank() && oldName != cleanedName) {
                    add("Nama: \"$oldName\" -> \"$cleanedName\"")
                } else {
                    add("Menu: $cleanedName")
                }
                if (oldSellPrice > 0L && oldSellPrice != sellPrice) {
                    add("Jual: ${Formatters.formatRupiah(oldSellPrice)} -> ${Formatters.formatRupiah(sellPrice)}")
                } else {
                    add("Jual: ${Formatters.formatRupiah(sellPrice)}")
                }
                if (costPrice != null && oldCostPrice != costPrice) {
                    add("Modal: ${Formatters.formatRupiah(oldCostPrice)} -> ${Formatters.formatRupiah(costPrice)}")
                }
            }
            repository.logActivity(
                action = "KELOLA_MENU",
                detail = "Ubah menu ($scopeLabel) | ${detailParts.joinToString(" | ")}",
                actorRole = actorRole
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("PosRepository", "Gagal mengubah nama/harga menu", e)
            Result.failure(e)
        }
    }

    override suspend fun deleteMenuItem(menuId: String, menuName: String, actorRole: UserRole): Result<Unit> {
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat menghapus menu."
            }
            require(menuId.isNotBlank()) { "ID menu tidak valid." }
            awaitCommitOrOfflineQueued(db.collection("menu").document(menuId).delete())
            try {
                awaitCommitOrOfflineQueued(db.collection("menu_costs").document(menuId).delete())
            } catch (_: Exception) {
                // Abaikan jika menu_costs sudah kosong
            }
            try {
                awaitCommitOrOfflineQueued(db.collection("foto_menu").document(menuId).delete())
            } catch (_: Exception) {
                // Abaikan jika foto_menu sudah kosong
            }
            repository.logActivity("KELOLA_MENU", "Hapus menu: $menuName", actorRole)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun generateReceiptNumber(nowMillis: Long): String {
        val fmt = SimpleDateFormat("yyMMdd-HHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        return "WN-${fmt.format(Date(nowMillis))}"
    }

    override suspend fun saveDraftOrder(
        existingDraftId: String?,
        existingReceiptNumber: String?,
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        items: List<OrderItemLine>,
        subtotal: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        finalTotal: Long,
        note: String,
        lampiranIds: List<String>,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        cabangId: String,
        cabangName: String
    ): Result<SalesOrder> {
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            require(items.isNotEmpty()) { "Keranjang kasir masih kosong." }
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
            val safeCabangName = cabangName.trim().take(60)

            val now = System.currentTimeMillis()
            val todayKey = Formatters.todayDateKey()
            val docRef = if (existingDraftId.isNullOrBlank()) {
                db.collection("sales_orders").document()
            } else {
                db.collection("sales_orders").document(existingDraftId)
            }
            val receipt = existingReceiptNumber?.takeIf { it.isNotBlank() } ?: generateReceiptNumber(now)
            val itemsJson = SalesOrder.encodeOrderItems(items)
            val lampiranIdsJson = SalesOrder.encodeStringList(lampiranIds.filter { it.isNotBlank() }.distinct().take(3))

            val payload = hashMapOf<String, Any>(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabangId,
                "cabangName" to safeCabangName,
                "receiptNumber" to receipt,
                "status" to OrderStatus.DRAFT.value,
                "orderType" to orderType.value,
                "tableNumber" to tableNumber.trim().take(20),
                "platformName" to platformName.trim().take(40),
                "platformFee" to platformFee.coerceAtLeast(0L),
                "feeInputMode" to feeInputMode.value,
                "feeInputValue" to feeInputValue.coerceAtLeast(0L),
                "pickupDateKey" to pickupDateKey.trim(),
                "downPayment" to downPayment.coerceAtLeast(0L),
                "itemsJson" to itemsJson,
                "subtotal" to subtotal.coerceAtLeast(0L),
                "discountMode" to discountMode.value,
                "discountValue" to discountValue.coerceAtLeast(0L),
                "discountAmount" to discountAmount.coerceAtLeast(0L),
                "finalTotal" to finalTotal.coerceAtLeast(0L),
                "paidAmount" to 0L,
                "changeAmount" to 0L,
                "paymentMethod" to PaymentMethod.TUNAI.label,
                "paymentsJson" to "[]",
                "linkedTransactionIdsJson" to "[]",
                "lampiranIdsJson" to lampiranIdsJson,
                "note" to note.trim().take(200),
                "cashierUid" to uid,
                "cashierEmail" to email,
                "cashierName" to name,
                "cashierRole" to actorRole.value,
                "viaStaffMode" to viaStaffMode,
                "dateKey" to todayKey,
                "orderAtMillis" to now,
                "updatedAtMillis" to now,
                "cancelledByName" to "",
                "cancelReason" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingDraftId.isNullOrBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                awaitCommitOrOfflineQueued(docRef.set(payload))
            } else {
                awaitCommitOrOfflineQueued(docRef.update(payload))
            }

            val staffModeSuffix = if (viaStaffMode) " (via Mode Staf)" else ""
            repository.logActivity(
                action = "KASIR_DRAFT",
                detail = "Simpan sementara pesanan $receipt (${Formatters.formatRupiah(finalTotal)})$staffModeSuffix",
                actorRole = actorRole,
                cabangId = safeCabangId,
                cabangName = safeCabangName
            )

            Result.success(
                SalesOrder(
                    id = docRef.id,
                    warungId = WARUNG_ID,
                    cabangId = safeCabangId,
                    cabangName = safeCabangName,
                    receiptNumber = receipt,
                    status = OrderStatus.DRAFT.value,
                    orderType = orderType.value,
                    tableNumber = tableNumber.trim().take(20),
                    platformName = platformName.trim().take(40),
                    platformFee = platformFee.coerceAtLeast(0L),
                    feeInputMode = feeInputMode.value,
                    feeInputValue = feeInputValue.coerceAtLeast(0L),
                    pickupDateKey = pickupDateKey.trim(),
                    downPayment = downPayment.coerceAtLeast(0L),
                    itemsJson = itemsJson,
                    subtotal = subtotal.coerceAtLeast(0L),
                    discountMode = discountMode.value,
                    discountValue = discountValue.coerceAtLeast(0L),
                    discountAmount = discountAmount.coerceAtLeast(0L),
                    finalTotal = finalTotal.coerceAtLeast(0L),
                    paidAmount = 0L,
                    changeAmount = 0L,
                    paymentMethod = PaymentMethod.TUNAI.label,
                    lampiranIdsJson = lampiranIdsJson,
                    note = note.trim().take(200),
                    cashierUid = uid,
                    cashierEmail = email,
                    cashierName = name,
                    cashierRole = actorRole.value,
                    viaStaffMode = viaStaffMode,
                    dateKey = todayKey,
                    orderAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun completeOrderPayment(
        existingDraftId: String?,
        existingReceiptNumber: String?,
        orderType: OrderType,
        tableNumber: String,
        platformName: String,
        platformFee: Long,
        feeInputMode: FeeInputMode,
        feeInputValue: Long,
        pickupDateKey: String,
        downPayment: Long,
        items: List<OrderItemLine>,
        subtotal: Long,
        discountMode: DiscountMode,
        discountValue: Long,
        discountAmount: Long,
        finalTotal: Long,
        cashTenderedOrPaid: Long,
        changeAmount: Long,
        paymentSummaryLabel: String,
        walletSplits: List<OrderPaymentSplit>,
        note: String,
        lampiranIds: List<String>,
        menusSnapshot: List<MenuItem>,
        actorRole: UserRole,
        viaStaffMode: Boolean,
        cabangId: String,
        cabangName: String
    ): Result<SalesOrder> {
        return try {
            val uid = requireUserId()
            val email = requireVerifiedEmail()
            val name = currentDisplayName()
            require(items.isNotEmpty()) { "Keranjang kasir masih kosong." }
            val nonZeroSplits = walletSplits.filter { it.amount > 0L }
            require(nonZeroSplits.isNotEmpty()) { "Nominal pembayaran harus lebih dari Rp 0." }
            val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }.let { if (it == ALL_CABANG_ID) DEFAULT_CABANG_ID else it }
            val safeCabangName = cabangName.trim().take(60)

            val now = System.currentTimeMillis()
            val todayKey = Formatters.todayDateKey()
            val receipt = existingReceiptNumber?.takeIf { it.isNotBlank() } ?: generateReceiptNumber(now)
            val cleanLampiranIds = lampiranIds.filter { it.isNotBlank() }.distinct().take(3)
            val lampiranIdsJson = SalesOrder.encodeStringList(cleanLampiranIds)

            // Tentukan kategori pemasukan otomatis sesuai jenis pesanan & isi keranjang
            val txCategory = when (orderType) {
                OrderType.MAKOL -> "Makol"
                OrderType.PRE_ORDER -> "Pesanan"
                OrderType.MAKAN_DI_TEMPAT, OrderType.BAWA_PULANG -> {
                    val allDrinks = items.all { it.category.equals("Minuman", ignoreCase = true) }
                    if (allDrinks) "Minuman" else "Makanan"
                }
            }

            val itemsSummary = items.take(3).joinToString(", ") { "${it.qty}x ${it.menuName}" } +
                if (items.size > 3) " +${items.size - 3} menu" else ""
            val contextTag = when (orderType) {
                OrderType.MAKAN_DI_TEMPAT -> if (tableNumber.isNotBlank()) "Meja $tableNumber" else "Makan di Tempat"
                OrderType.BAWA_PULANG -> "Bawa Pulang"
                OrderType.MAKOL -> platformName.ifBlank { "Makol" }
                OrderType.PRE_ORDER -> "PO ${Formatters.formatDateIndonesian(pickupDateKey)}"
            }
            val baseNote = "Kasir $receipt ($contextTag): $itemsSummary" +
                if (note.isNotBlank()) " • $note" else ""

            val linkedTxIds = mutableListOf<String>()
            val totalSplitsNet = nonZeroSplits.sumOf { it.amount }
            nonZeroSplits.forEachIndexed { idx, split ->
                val isFirstSplit = idx == 0
                val txGross = if (orderType == OrderType.MAKOL && isFirstSplit) {
                    (split.amount + platformFee).coerceAtLeast(split.amount)
                } else {
                    split.amount
                }
                val txFee = if (orderType == OrderType.MAKOL && isFirstSplit) platformFee else 0L
                val txFeeMode = if (orderType == OrderType.MAKOL && isFirstSplit) feeInputMode else FeeInputMode.NONE
                val txFeeVal = if (orderType == OrderType.MAKOL && isFirstSplit) feeInputValue else 0L

                val txResult = repository.addTransaction(
                    type = TransactionType.PEMASUKAN,
                    entryKind = EntryKind.OPERASIONAL,
                    amount = split.amount,
                    grossAmount = txGross,
                    platformFee = txFee,
                    platformName = if (orderType == OrderType.MAKOL) platformName else "",
                    feeInputMode = txFeeMode,
                    feeInputValue = txFeeVal,
                    category = txCategory,
                    paymentMethod = split.paymentMethodEnum,
                    note = baseNote.take(200),
                    lampiranIds = if (isFirstSplit) cleanLampiranIds else emptyList(),
                    dateKey = todayKey,
                    transactionAtMillis = now,
                    actorRole = actorRole,
                    viaStaffMode = viaStaffMode,
                    emitNotification = false,
                    cabangId = safeCabangId,
                    cabangName = safeCabangName
                )
                txResult.getOrThrow().let { createdTx ->
                    linkedTxIds.add(createdTx.id)
                }
            }

            // Simpan / perbarui dokumen sales_orders
            val orderRef = if (existingDraftId.isNullOrBlank()) {
                db.collection("sales_orders").document()
            } else {
                db.collection("sales_orders").document(existingDraftId)
            }
            val itemsJson = SalesOrder.encodeOrderItems(items)
            val paymentsJson = SalesOrder.encodePaymentSplits(nonZeroSplits)
            val linkedJson = SalesOrder.encodeStringList(linkedTxIds)
            val cleanPaid = if (orderType == OrderType.PRE_ORDER) {
                totalSplitsNet
            } else {
                cashTenderedOrPaid.coerceAtLeast(totalSplitsNet)
            }

            val payload = hashMapOf<String, Any>(
                "warungId" to WARUNG_ID,
                "cabangId" to safeCabangId,
                "cabangName" to safeCabangName,
                "receiptNumber" to receipt,
                "status" to OrderStatus.PAID.value,
                "orderType" to orderType.value,
                "tableNumber" to tableNumber.trim().take(20),
                "platformName" to platformName.trim().take(40),
                "platformFee" to platformFee.coerceAtLeast(0L),
                "feeInputMode" to feeInputMode.value,
                "feeInputValue" to feeInputValue.coerceAtLeast(0L),
                "pickupDateKey" to pickupDateKey.trim(),
                "downPayment" to downPayment.coerceAtLeast(0L),
                "itemsJson" to itemsJson,
                "subtotal" to subtotal.coerceAtLeast(0L),
                "discountMode" to discountMode.value,
                "discountValue" to discountValue.coerceAtLeast(0L),
                "discountAmount" to discountAmount.coerceAtLeast(0L),
                "finalTotal" to finalTotal.coerceAtLeast(0L),
                "paidAmount" to cleanPaid,
                "changeAmount" to changeAmount.coerceAtLeast(0L),
                "paymentMethod" to paymentSummaryLabel.take(60),
                "paymentsJson" to paymentsJson,
                "linkedTransactionIdsJson" to linkedJson,
                "lampiranIdsJson" to lampiranIdsJson,
                "note" to note.trim().take(200),
                "cashierUid" to uid,
                "cashierEmail" to email,
                "cashierName" to name,
                "cashierRole" to actorRole.value,
                "viaStaffMode" to viaStaffMode,
                "dateKey" to todayKey,
                "orderAtMillis" to now,
                "updatedAtMillis" to now,
                "cancelledByName" to "",
                "cancelReason" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingDraftId.isNullOrBlank()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                awaitCommitOrOfflineQueued(orderRef.set(payload))
            } else {
                awaitCommitOrOfflineQueued(orderRef.update(payload))
            }

            // Kurangi stok menu (override cabang jika ada, else menu global)
            adjustMenuStockForItems(
                items = items,
                menusSnapshot = menusSnapshot,
                isRestoring = false,
                cabangId = safeCabangId
            )

            // Kirim 1 notifikasi ringkas penjualan kasir
            val staffModeSuffix = if (viaStaffMode) " (via Mode Staf)" else ""
            val timeDot = Formatters.formatTimeDotFromMillis(now)
            val detailBracket = if (orderType == OrderType.MAKOL && platformName.isNotBlank()) {
                "$platformName • Kasir $receipt"
            } else {
                "$paymentSummaryLabel • $contextTag"
            }
            repository.emitNotificationPublic(
                kind = NotificationKind.NEW_TX,
                title = "Penjualan Kasir Baru",
                prefixText = "Pemasukan $txCategory",
                amount = totalSplitsNet,
                suffixText = "($detailBracket) oleh $name$staffModeSuffix, $timeDot",
                targetKind = NotificationTargetKind.TRANSACTION,
                targetId = linkedTxIds.firstOrNull().orEmpty(),
                actorRole = actorRole,
                cabangId = safeCabangId,
                cabangName = safeCabangName
            )

            repository.logActivity(
                action = "KASIR_BAYAR",
                detail = "Penjualan $receipt ($contextTag) ${Formatters.formatRupiah(totalSplitsNet)} via $paymentSummaryLabel$staffModeSuffix",
                actorRole = actorRole,
                cabangId = safeCabangId,
                cabangName = safeCabangName
            )

            Result.success(
                SalesOrder(
                    id = orderRef.id,
                    warungId = WARUNG_ID,
                    cabangId = safeCabangId,
                    cabangName = safeCabangName,
                    receiptNumber = receipt,
                    status = OrderStatus.PAID.value,
                    orderType = orderType.value,
                    tableNumber = tableNumber.trim().take(20),
                    platformName = platformName.trim().take(40),
                    platformFee = platformFee.coerceAtLeast(0L),
                    feeInputMode = feeInputMode.value,
                    feeInputValue = feeInputValue.coerceAtLeast(0L),
                    pickupDateKey = pickupDateKey.trim(),
                    downPayment = downPayment.coerceAtLeast(0L),
                    itemsJson = itemsJson,
                    subtotal = subtotal.coerceAtLeast(0L),
                    discountMode = discountMode.value,
                    discountValue = discountValue.coerceAtLeast(0L),
                    discountAmount = discountAmount.coerceAtLeast(0L),
                    finalTotal = finalTotal.coerceAtLeast(0L),
                    paidAmount = cleanPaid,
                    changeAmount = changeAmount.coerceAtLeast(0L),
                    paymentMethod = paymentSummaryLabel.take(60),
                    paymentsJson = paymentsJson,
                    linkedTransactionIdsJson = linkedJson,
                    lampiranIdsJson = lampiranIdsJson,
                    note = note.trim().take(200),
                    cashierUid = uid,
                    cashierEmail = email,
                    cashierName = name,
                    cashierRole = actorRole.value,
                    viaStaffMode = viaStaffMode,
                    dateKey = todayKey,
                    orderAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun cancelOrReturnOrder(
        order: SalesOrder,
        targetStatus: OrderStatus,
        reason: String,
        menusSnapshot: List<MenuItem>,
        actorRole: UserRole
    ): Result<Unit> {
        return try {
            requireUserId()
            require(actorRole == UserRole.CEO || actorRole == UserRole.OWNER) {
                "Hanya CEO atau Owner yang dapat membatalkan/meretur pesanan."
            }
            require(targetStatus == OrderStatus.CANCELLED || targetStatus == OrderStatus.RETURNED) {
                "Status pembatalan tidak valid."
            }
            val now = System.currentTimeMillis()
            val actorName = currentDisplayName()
            val cleanReason = reason.trim().take(120).ifBlank { targetStatus.label }
            val orderCabangId = order.effectiveCabangId
            val orderCabangName = order.cabangName

            awaitCommitOrOfflineQueued(
                db.collection("sales_orders").document(order.id).update(
                    mapOf(
                        "status" to targetStatus.value,
                        "cancelledByName" to actorName,
                        "cancelReason" to cleanReason,
                        "updatedAtMillis" to now,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            )

            val linkedIds = order.parseLinkedTxIds()
            linkedIds.forEach { txId ->
                repository.softDeleteTransaction(
                    transactionId = txId,
                    summary = "${targetStatus.label} pesanan ${order.receiptNumber}",
                    category = "Kasir",
                    amount = order.paidAmount,
                    paymentMethod = order.paymentMethod,
                    actorRole = actorRole,
                    emitNotification = false,
                    cabangId = orderCabangId,
                    cabangName = orderCabangName
                )
            }

            if (order.orderStatusEnum == OrderStatus.PAID) {
                adjustMenuStockForItems(
                    items = order.parseItems(),
                    menusSnapshot = menusSnapshot,
                    isRestoring = true,
                    cabangId = orderCabangId
                )
                val timeDot = Formatters.formatTimeDotFromMillis(now)
                repository.emitNotificationPublic(
                    kind = NotificationKind.DELETE_TX,
                    title = "Pesanan ${targetStatus.label}",
                    prefixText = "${targetStatus.label} ${order.receiptNumber}",
                    amount = order.finalTotal,
                    suffixText = "($cleanReason) oleh $actorName, $timeDot",
                    targetKind = NotificationTargetKind.TRANSACTION,
                    targetId = linkedIds.firstOrNull().orEmpty(),
                    actorRole = actorRole,
                    cabangId = orderCabangId,
                    cabangName = orderCabangName
                )
            }

            repository.logActivity(
                action = if (targetStatus == OrderStatus.RETURNED) "RETUR_KASIR" else "BATAL_KASIR",
                detail = "${targetStatus.label} ${order.receiptNumber} (${Formatters.formatRupiah(order.finalTotal)}) - $cleanReason",
                actorRole = actorRole,
                cabangId = orderCabangId,
                cabangName = orderCabangName
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun adjustMenuStockForItems(
        items: List<OrderItemLine>,
        menusSnapshot: List<MenuItem>,
        isRestoring: Boolean,
        cabangId: String = DEFAULT_CABANG_ID
    ) {
        val qtyByMenu = items.groupBy { it.menuId }.mapValues { (_, list) -> list.sumOf { it.qty } }
        val safeCabangId = cabangId.ifBlank { DEFAULT_CABANG_ID }
        qtyByMenu.forEach { (menuId, totalQty) ->
            if (menuId.isBlank() || totalQty <= 0) return@forEach
            val localMenu = menusSnapshot.firstOrNull { it.id == menuId } ?: return@forEach
            if (!localMenu.trackStock) return@forEach
            try {
                val overrideRef = db.collection("menu_cabang").document("${menuId}__${safeCabangId}")
                val overrideSnap = withTimeoutOrNull(1400L) { overrideRef.get().await() }
                if (overrideSnap != null && overrideSnap.exists() && overrideSnap.getBoolean("trackStock") == true) {
                    val currentStock = overrideSnap.getLong("stockQty")?.toInt() ?: localMenu.stockQty
                    val updatedStock = if (isRestoring) currentStock + totalQty else (currentStock - totalQty).coerceAtLeast(0)
                    val updatedAvailable = if (updatedStock <= 0) false else (isRestoring || localMenu.available)
                    awaitCommitOrOfflineQueued(
                        overrideRef.update(
                            mapOf(
                                "stockQty" to updatedStock,
                                "available" to updatedAvailable,
                                "updatedAtMillis" to System.currentTimeMillis(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    )
                    return@forEach
                }
                val ref = db.collection("menu").document(menuId)
                val snap = withTimeoutOrNull(1800L) { ref.get().await() }
                val currentStock = snap?.getLong("stockQty")?.toInt() ?: localMenu.stockQty
                val updatedStock = if (isRestoring) {
                    currentStock + totalQty
                } else {
                    (currentStock - totalQty).coerceAtLeast(0)
                }
                val updatedAvailable = if (updatedStock <= 0) false else (isRestoring || localMenu.available)
                awaitCommitOrOfflineQueued(
                    ref.update(
                        mapOf(
                            "stockQty" to updatedStock,
                            "available" to updatedAvailable,
                            "updatedAtMillis" to System.currentTimeMillis(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                )
            } catch (_: Exception) {
                // Pembaruan stok tidak memblokir checkout utama
            }
        }
    }
}

package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.model.MenuItem
import com.example.model.PaymentMethod
import com.example.model.TransactionType
import com.example.model.UserRole
import com.example.model.WarungTransaction
import com.example.ui.components.LampiranAttachmentSection
import com.example.ui.components.LampiranItemStatus
import com.example.ui.components.LampiranViewerDialog
import com.example.ui.components.MenuFormSheet
import com.example.ui.components.PendingLampiranItem
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.ViewerAttachmentItem
import com.example.ui.screens.KasirScreen
import com.example.ui.screens.MenuProdukScreen
import com.example.ui.theme.KasWarungTheme
import com.example.util.Formatters
import com.example.util.ImageCompressionProfile
import com.example.util.ReceiptImageHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class PhotoUploadAndLampiranTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun compression_menuExifRotationAndAttachmentLimits_meetSpec() {
        // 1. Foto menu portrait 1200x800 dengan EXIF rotate 90 -> jadi portrait (height >= width), maks 600px, < 150 KB base64
        val wideMenuBmp = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(179, 52, 47))
        }
        val menuResult90 = ReceiptImageHelper.compressBitmapToProfile(
            source = wideMenuBmp,
            exifOrientation = ExifInterface.ORIENTATION_ROTATE_90,
            profile = ImageCompressionProfile.MENU,
            recycleSource = false
        )
        assertTrue("Sisi terpanjang menu harus <= 600px", maxOf(menuResult90.width, menuResult90.height) <= 600)
        assertTrue("Orientasi EXIF 90 harus menukar lebar & tinggi", menuResult90.height > menuResult90.width)
        assertTrue("Ukuran base64 menu harus < 150 KB", menuResult90.base64.length < 150 * 1024)
        assertTrue("Ukuran JPEG menu harus <= 110 KB", menuResult90.jpegByteSize <= 110 * 1024)

        val menuResult270 = ReceiptImageHelper.compressBitmapToProfile(
            source = wideMenuBmp,
            exifOrientation = ExifInterface.ORIENTATION_ROTATE_270,
            profile = ImageCompressionProfile.MENU,
            recycleSource = true
        )
        assertTrue("Orientasi EXIF 270 harus menukar lebar & tinggi", menuResult270.height > menuResult270.width)
        assertTrue("Base64 menu 270 harus < 150 KB", menuResult270.base64.length < 150 * 1024)

        // 2. Bukti screenshot besar 2400x1800 -> maks 1280px, JPEG < 400 KB, Base64 < 545 KB
        val largeScreenshotBmp = Bitmap.createBitmap(2400, 1800, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(250, 246, 240))
        }
        val largeAttResult = ReceiptImageHelper.compressBitmapToProfile(
            source = largeScreenshotBmp,
            profile = ImageCompressionProfile.ATTACHMENT,
            recycleSource = true
        )
        assertTrue("Sisi terpanjang lampiran harus <= 1280px", maxOf(largeAttResult.width, largeAttResult.height) <= 1280)
        assertTrue("Ukuran JPEG lampiran harus < 400 KB", largeAttResult.jpegByteSize < 400 * 1024)
        assertTrue("Ukuran Base64 lampiran harus < 545 KB", largeAttResult.base64.length < 545 * 1024)
        assertEquals("image/jpeg", largeAttResult.mimeType)

        // 3. Screenshot PNG via URI (1600x1200, di bawah batas 15 MB) dan guard > 15 MB
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pngFile = File.createTempFile("makol_screenshot_", ".png", context.cacheDir)
        val hugeFile = File.createTempFile("makol_huge_", ".png", context.cacheDir)
        try {
            val screenshotBmp = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(250, 246, 240))
            }
            FileOutputStream(pngFile).use { out ->
                screenshotBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            screenshotBmp.recycle()

            val attResult = ReceiptImageHelper.compressUriToProfile(
                context = context,
                uri = Uri.fromFile(pngFile),
                profile = ImageCompressionProfile.ATTACHMENT
            )
            assertTrue("Sisi terpanjang lampiran PNG harus <= 1280px", maxOf(attResult.width, attResult.height) <= 1280)
            assertTrue("Ukuran JPEG lampiran PNG harus < 400 KB", attResult.jpegByteSize < 400 * 1024)
            assertTrue("Ukuran Base64 lampiran PNG harus < 545 KB", attResult.base64.length < 545 * 1024)
            assertEquals("image/jpeg", attResult.mimeType)

            // File > 15 MB harus ditolak dengan pesan ERROR_TOO_LARGE_SOURCE
            java.io.RandomAccessFile(hugeFile, "rw").use { raf ->
                raf.setLength(16L * 1024L * 1024L)
            }
            var rejectedMessage: String? = null
            try {
                ReceiptImageHelper.compressUriToProfile(
                    context = context,
                    uri = Uri.fromFile(hugeFile),
                    profile = ImageCompressionProfile.ATTACHMENT
                )
            } catch (e: IllegalStateException) {
                rejectedMessage = e.message
            }
            assertEquals(ReceiptImageHelper.ERROR_TOO_LARGE_SOURCE, rejectedMessage)
        } finally {
            pngFile.delete()
            hugeFile.delete()
        }
    }

    @Test
    fun menuPhoto_chooserDialog_fallbackIcon_andPhotoDisplayInMenuAndKasir() {
        val sampleBmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(227, 176, 75))
        }
        val sampleBase64 = ReceiptImageHelper.compressBitmapToProfile(
            source = sampleBmp,
            profile = ImageCompressionProfile.MENU,
            recycleSource = true
        ).base64

        val menus = listOf(
            MenuItem(
                id = "m_photo",
                name = "Ayam Bakar",
                category = "Makanan",
                sellPrice = 25_000L,
                available = true,
                foto = sampleBase64
            ),
            MenuItem(
                id = "m_drink",
                name = "Es Jeruk",
                category = "Minuman",
                sellPrice = 8_000L,
                available = true,
                foto = ""
            )
        )

        var showForm by mutableStateOf(true)
        var showKasir by mutableStateOf(false)
        var savedName = ""
        var savedFoto = "SENTINEL"

        composeRule.setContent {
            KasWarungTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (!showKasir) {
                        MenuProdukScreen(
                            userRole = UserRole.CEO,
                            menus = menus,
                            menuCosts = emptyMap(),
                            menuCategories = emptyList(),
                            visibleCategories = listOf("Makanan", "Minuman"),
                            salesOrders = emptyList(),
                            isSaving = false,
                            onAddCategory = { _, _ -> },
                            onUpdateCategory = { _, _, _ -> },
                            onSaveMenu = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                            onToggleAvailability = {},
                            onToggleFavorite = {},
                            onToggleBestSeller = {},
                            onDeleteMenu = {}
                        )
                    } else {
                        KasirScreen(
                            userRole = UserRole.CEO,
                            menus = menus,
                            visibleMenuCategories = listOf("Makanan", "Minuman"),
                            cartItems = emptyList(),
                            editingDraftOrder = null,
                            salesOrders = emptyList(),
                            onAddToCart = { _, _, _, _, _ -> },
                            onClearDraft = {},
                            onOpenCartSheet = {},
                            onOpenOrdersSheet = {},
                            onOpenMenuProduk = {}
                        )
                    }
                    if (showForm) {
                        MenuFormSheet(
                            editingMenu = null,
                            initialCostPrice = 0L,
                            visibleCategories = listOf("Makanan", "Minuman"),
                            isSaving = false,
                            onAddCategory = { _, _ -> },
                            onDismiss = { showForm = false },
                            onSave = { _, name, _, _, _, _, _, _, _, _, _, photo, _ ->
                                savedName = name
                                savedFoto = photo
                                showForm = false
                            }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Tombol Tambah Foto membuka dialog pilihan Kamera & Galeri
        composeRule.onNodeWithTag("menu_add_photo_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_camera_option").assertIsDisplayed()
        composeRule.onNodeWithTag("menu_gallery_option").assertIsDisplayed()
        composeRule.onNodeWithText("Ambil Foto").assertIsDisplayed()
        composeRule.onNodeWithText("Pilih dari Galeri").assertIsDisplayed()
        composeRule.onNodeWithText("Batal").performClick()
        composeRule.waitForIdle()

        // 2. Simpan menu tanpa foto tetap berhasil (non-blocking)
        composeRule.onNodeWithTag("menu_name_input").performScrollTo().performTextInput("Soto Ayam")
        composeRule.onNodeWithTag("menu_sell_price_input").performScrollTo().performTextInput("18000")
        composeRule.onNodeWithTag("save_menu_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Soto Ayam", savedName)
        assertEquals("", savedFoto)

        // 3. Cek MenuProdukScreen: foto muncul untuk m_photo, ikon pengganti muncul untuk m_drink
        composeRule.onNodeWithTag("menu_card_photo_m_photo", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("menu_card_fallback_icon_m_drink", useUnmergedTree = true).assertIsDisplayed()

        // 4. Cek KasirScreen: foto muncul untuk m_photo, ikon pengganti muncul untuk m_drink
        composeRule.runOnUiThread { showKasir = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kasir_tile_photo_m_photo", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("kasir_tile_fallback_icon_m_drink", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun lampiran_retryUpload_viewerPagination_delete_andStafHidden() {
        val img1 = ReceiptImageHelper.compressBitmapToProfile(
            source = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) },
            profile = ImageCompressionProfile.ATTACHMENT,
            recycleSource = true
        )
        val img2 = ReceiptImageHelper.compressBitmapToProfile(
            source = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) },
            profile = ImageCompressionProfile.ATTACHMENT,
            recycleSource = true
        )
        val bmp1 = ReceiptImageHelper.decodeBase64ToImageBitmap(img1.base64)!!
        val bmp2 = ReceiptImageHelper.decodeBase64ToImageBitmap(img2.base64)!!

        val lampiranStore = linkedMapOf(
            "lamp_1" to bmp1,
            "lamp_2" to bmp2
        )
        val todayKey = Formatters.todayDateKey()
        val makolTx = WarungTransaction(
            id = "tx_makol",
            type = TransactionType.PEMASUKAN.value,
            amount = 80_000L,
            grossAmount = 100_000L,
            platformFee = 20_000L,
            platformName = "GrabFood",
            category = "Makol",
            paymentMethod = PaymentMethod.TRANSFER.label,
            receiptPhotoBase64 = "",
            lampiranIds = listOf("lamp_1", "lamp_2"),
            dateKey = todayKey
        )

        var uploadAttempts = 0
        var showViewer by mutableStateOf(false)
        var asStaf by mutableStateOf(false)

        composeRule.setContent {
            var pendingItems by remember {
                mutableStateOf(
                    listOf(
                        PendingLampiranItem(
                            localId = "local_fail",
                            status = LampiranItemStatus.FAILED,
                            previewBitmap = bmp1,
                            compressedImage = img1,
                            errorMessage = "Gagal mengunggah bukti"
                        ),
                        PendingLampiranItem(
                            localId = "local_ok",
                            status = LampiranItemStatus.UPLOADED,
                            previewBitmap = bmp2,
                            compressedImage = img2,
                            uploadedId = "lamp_2"
                        )
                    )
                )
            }

            KasWarungTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    LampiranAttachmentSection(
                        title = "Bukti Pesanan Online",
                        helperText = "Unggah hingga 3 screenshot pesanan",
                        items = pendingItems,
                        category = "Makol",
                        dateKey = todayKey,
                        onItemsChange = { pendingItems = it },
                        onUploadImage = { _, _, _ ->
                            uploadAttempts++
                            Result.success("lamp_1")
                        }
                    )

                    TransactionRowCard(
                        transaction = makolTx,
                        canEditOrDelete = !asStaf,
                        onViewPhoto = if (!asStaf && makolTx.hasAttachments) {
                            { showViewer = true }
                        } else {
                            null
                        }
                    )

                    if (showViewer) {
                        LampiranViewerDialog(
                            title = "Bukti • Makol",
                            canDelete = !asStaf,
                            onLoadItems = {
                                Result.success(
                                    lampiranStore.entries.mapIndexed { idx, (id, bmp) ->
                                        ViewerAttachmentItem(
                                            key = "lampiran_$id",
                                            lampiranId = id,
                                            isLegacyReceipt = false,
                                            imageBitmap = bmp,
                                            subtitle = "Lampiran ${idx + 1}"
                                        )
                                    }
                                )
                            },
                            onDeleteItem = { item ->
                                item.lampiranId?.let { lampiranStore.remove(it) }
                                Result.success(Unit)
                            },
                            onDismiss = { showViewer = false }
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Gagal unggah menampilkan tombol "Coba Lagi", dan klik retry berhasil
        composeRule.onNodeWithTag("retry_lampiran_button_0").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, uploadAttempts)
        composeRule.onNodeWithTag("retry_lampiran_button_0").assertDoesNotExist()

        // 2. CEO melihat ikon klip -> buka viewer -> lihat 1 / 2 -> next 2 / 2 -> hapus 1
        composeRule.onNodeWithTag("tx_lampiran_clip_tx_makol").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lampiran_viewer_fullscreen").assertIsDisplayed()
        composeRule.onNodeWithText("1 / 2", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("viewer_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2 / 2", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("viewer_delete_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_delete_lampiran_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, lampiranStore.size)
        assertFalse(lampiranStore.containsKey("lamp_2"))
        composeRule.onNodeWithText("1 / 1", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("viewer_close_button").performClick()
        composeRule.waitForIdle()

        // 3. Staf tidak melihat tombol klip / viewer untuk lampiran lama
        composeRule.runOnUiThread { asStaf = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_lampiran_clip_tx_makol").assertDoesNotExist()
    }

    @Test
    fun menuPhoto_handlesNoisyImage_transparentPng_andEmptyFile() {
        // 1. Foto menu dengan detail acak ekstrem (worst-case ukuran JPEG) tetap berhasil di bawah 150 KB
        val rng = java.util.Random(42L)
        val noisyBmp = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(1000 * 1000) {
            Color.rgb(rng.nextInt(256), rng.nextInt(256), rng.nextInt(256))
        }
        noisyBmp.setPixels(pixels, 0, 1000, 0, 0, 1000, 1000)
        val noisyRes = ReceiptImageHelper.compressBitmapToProfile(
            source = noisyBmp,
            profile = ImageCompressionProfile.MENU,
            recycleSource = true
        )
        assertTrue("Foto ramai harus tetap <= 110 KB JPEG", noisyRes.jpegByteSize <= 110 * 1024)
        assertTrue("Foto ramai harus tetap < 150 KB Base64", noisyRes.base64.length < 150 * 1024)
        assertTrue("Dimensi hasil harus > 0", noisyRes.width > 0 && noisyRes.height > 0)

        // 2. PNG transparan diratakan ke latar putih tanpa gagal kompresi JPEG
        val alphaBmp = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.TRANSPARENT)
            setPixel(200, 200, Color.RED)
        }
        val alphaRes = ReceiptImageHelper.compressBitmapToProfile(
            source = alphaBmp,
            profile = ImageCompressionProfile.MENU,
            recycleSource = true
        )
        assertTrue(alphaRes.base64.isNotBlank())
        assertTrue(ReceiptImageHelper.decodeBase64ToImageBitmap("data:image/jpeg;base64,${alphaRes.base64}") != null)

        // 3. File foto kosong mengembalikan pesan error yang jelas
        val context = ApplicationProvider.getApplicationContext<Context>()
        val emptyFile = File.createTempFile("menu_empty_", ".jpg", context.cacheDir)
        try {
            var emptyErr: String? = null
            try {
                ReceiptImageHelper.compressUriToProfile(
                    context = context,
                    uri = Uri.fromFile(emptyFile),
                    profile = ImageCompressionProfile.MENU
                )
            } catch (e: IllegalStateException) {
                emptyErr = e.message
            }
            assertEquals(ReceiptImageHelper.ERROR_EMPTY_FILE, emptyErr)
        } finally {
            emptyFile.delete()
        }
    }

    @Test
    fun menuPhoto_cameraJpg_galleryJpg_screenshotPngWhiteBg_andHeicErrorDetail() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cameraJpg = File.createTempFile("camera_menu_", ".jpg", context.cacheDir)
        val galleryJpg = File.createTempFile("gallery_menu_", ".jpg", context.cacheDir)
        val screenshotPng = File.createTempFile("screenshot_menu_", ".png", context.cacheDir)
        val heicFile = File.createTempFile("iphone_menu_", ".heic", context.cacheDir)

        try {
            // 1. Foto kamera JPG (landscape 1600x1200 + EXIF rotate 90)
            val camBmp = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(190, 80, 40))
            }
            FileOutputStream(cameraJpg).use { out ->
                camBmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            camBmp.recycle()
            ExifInterface(cameraJpg.absolutePath).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }
            val camRes = ReceiptImageHelper.compressUriToProfile(
                context = context,
                uri = Uri.fromFile(cameraJpg),
                profile = ImageCompressionProfile.MENU
            )
            assertTrue("Foto kamera harus <= 600 px", maxOf(camRes.width, camRes.height) <= 600)
            assertTrue("EXIF kamera 90° harus portrait", camRes.height > camRes.width)
            assertTrue("Foto kamera base64 < 150 KB", camRes.base64.length < 150 * 1024)
            assertFalse(camRes.isRawFallback)

            // 2. Foto galeri JPG (1280x960)
            val galBmp = Bitmap.createBitmap(1280, 960, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(220, 175, 70))
            }
            FileOutputStream(galleryJpg).use { out ->
                galBmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            galBmp.recycle()
            val galRes = ReceiptImageHelper.compressUriToProfile(
                context = context,
                uri = Uri.fromFile(galleryJpg),
                profile = ImageCompressionProfile.MENU
            )
            assertTrue("Foto galeri JPG <= 600 px", maxOf(galRes.width, galRes.height) <= 600)
            assertTrue("Foto galeri JPG base64 < 150 KB", galRes.base64.length < 150 * 1024)
            assertFalse(galRes.isRawFallback)

            // 3. Screenshot PNG transparan -> latar WAJIB putih (bukan hitam!)
            val pngBmp = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.TRANSPARENT)
                for (x in 300 until 600) {
                    for (y in 200 until 400) {
                        setPixel(x, y, Color.rgb(179, 52, 47))
                    }
                }
            }
            FileOutputStream(screenshotPng).use { out ->
                pngBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            pngBmp.recycle()
            val pngRes = ReceiptImageHelper.compressUriToProfile(
                context = context,
                uri = Uri.fromFile(screenshotPng),
                profile = ImageCompressionProfile.MENU
            )
            assertTrue("Screenshot PNG <= 600 px", maxOf(pngRes.width, pngRes.height) <= 600)
            assertTrue("Screenshot PNG base64 < 150 KB", pngRes.base64.length < 150 * 1024)
            val decodedBytes = android.util.Base64.decode(pngRes.base64, android.util.Base64.NO_WRAP)
            val decodedBmp = android.graphics.BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
            val cornerPixel = decodedBmp.getPixel(5, 5)
            val rgbInfo = "R=${Color.red(cornerPixel)}, G=${Color.green(cornerPixel)}, B=${Color.blue(cornerPixel)}, A=${Color.alpha(cornerPixel)}"
            assertTrue("Latar PNG transparan harus putih ($rgbInfo)", Color.red(cornerPixel) > 240 && Color.green(cornerPixel) > 240 && Color.blue(cornerPixel) > 240)
            decodedBmp.recycle()

            // 4. File HEIC tidak didukung -> pesan jelas + detail error asli
            val fakeHeicBytes = byteArrayOf(
                0x00, 0x00, 0x00, 0x18,
                'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
                'h'.code.toByte(), 'e'.code.toByte(), 'i'.code.toByte(), 'c'.code.toByte(),
                0x00, 0x00, 0x00, 0x00,
                'm'.code.toByte(), 'i'.code.toByte(), 'f'.code.toByte(), '1'.code.toByte(),
                0x00, 0x00, 0x00, 0x00
            )
            heicFile.writeBytes(fakeHeicBytes)
            var thrown: com.example.util.PhotoProcessingException? = null
            try {
                ReceiptImageHelper.compressUriToProfile(
                    context = context,
                    uri = Uri.fromFile(heicFile),
                    profile = ImageCompressionProfile.MENU
                )
            } catch (e: com.example.util.PhotoProcessingException) {
                thrown = e
            }
            assertTrue("File HEIC harus melempar PhotoProcessingException", thrown != null)
            assertEquals(ReceiptImageHelper.ERROR_UNSUPPORTED_FORMAT, thrown!!.userMessage)
            assertTrue("Detail error asli harus terisi", thrown.rawDetail.isNotBlank())
        } finally {
            cameraJpg.delete()
            galleryJpg.delete()
            screenshotPng.delete()
            heicFile.delete()
        }
    }

    @Test
    fun menuFormSheet_showsOriginalErrorDetail_whenPhotoFails() {
        var fakeFailed = false
        composeRule.setContent {
            KasWarungTheme {
                MenuFormSheet(
                    editingMenu = null,
                    initialCostPrice = 0L,
                    visibleCategories = listOf("Makanan", "Minuman"),
                    isSaving = false,
                    saveError = "Menu tersimpan, foto belum berhasil. Coba unggah lagi lewat Ubah Menu.\nDetail: Missing permissions",
                    onAddCategory = { _, _ -> },
                    onProcessPhotoUri = {
                        fakeFailed = true
                        throw com.example.util.PhotoProcessingException(
                            userMessage = ReceiptImageHelper.ERROR_GENERIC,
                            rawDetail = "Image load failed"
                        )
                    },
                    onDismiss = {},
                    onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("menu_form_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Detail: Missing permissions", substring = true).assertIsDisplayed()
    }
}

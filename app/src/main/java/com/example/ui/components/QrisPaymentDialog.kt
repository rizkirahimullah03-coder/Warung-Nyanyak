package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.ui.theme.rupiahTextStyle
import com.example.util.CompressedImageResult
import com.example.util.Formatters
import com.example.util.ImageCompressionProfile
import com.example.util.QrisDynamicHelper
import com.example.util.QrisVoiceAnnouncer
import com.example.util.ReceiptImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun QrisPaymentDialog(
    amountToPay: Long,
    qrisImageBase64: String?,
    qrisPayload: String? = null,
    canManageQris: Boolean,
    onUploadQrisImage: ((CompressedImageResult) -> Unit)? = null,
    onUploadQrisSetting: ((CompressedImageResult?, String) -> Unit)? = null,
    onPaymentReceived: (() -> Unit)? = null,
    onCancelPayment: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalWarungColors.current
    val scope = rememberCoroutineScope()
    var isProcessing by remember { mutableStateOf(false) }

    val decodedStaticImage = remember(qrisImageBase64) {
        if (qrisImageBase64.isNullOrBlank()) null
        else ReceiptImageHelper.decodeBase64ToImageBitmap(qrisImageBase64)
    }

    val effectiveStaticPayload = remember(qrisPayload, qrisImageBase64) {
        val explicit = QrisDynamicHelper.sanitizePayload(qrisPayload)
        if (QrisDynamicHelper.isValidQrisPayload(explicit)) {
            explicit
        } else if (!qrisImageBase64.isNullOrBlank()) {
            try {
                val bytes = Base64.decode(qrisImageBase64, Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                val decoded = bmp?.let { QrisDynamicHelper.decodeQrFromBitmap(it) }
                if (QrisDynamicHelper.isValidQrisPayload(decoded)) decoded.orEmpty() else ""
            } catch (_: Throwable) {
                ""
            }
        } else {
            ""
        }
    }

    val qrisMeta = remember(effectiveStaticPayload) {
        if (effectiveStaticPayload.isNotBlank()) QrisDynamicHelper.extractMetadata(effectiveStaticPayload)
        else null
    }

    val dynamicQrBitmap = remember(effectiveStaticPayload, amountToPay) {
        if (effectiveStaticPayload.isNotBlank() && amountToPay > 0L) {
            try {
                val dynamicStr = QrisDynamicHelper.buildDynamicQris(effectiveStaticPayload, amountToPay)
                QrisDynamicHelper.encodeQrBitmap(dynamicStr, sizePx = 720).asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }

    var showOriginalStatic by remember(dynamicQrBitmap) { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && (onUploadQrisSetting != null || onUploadQrisImage != null)) {
            isProcessing = true
            scope.launch {
                try {
                    val (result, extractedPayload) = withContext(Dispatchers.IO) {
                        val compressed = ReceiptImageHelper.compressUriToProfile(
                            context = context,
                            uri = uri,
                            profile = ImageCompressionProfile.ATTACHMENT
                        )
                        val decodedStr = try {
                            val bytes = Base64.decode(compressed.base64, Base64.DEFAULT)
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            val raw = bmp?.let { QrisDynamicHelper.decodeQrFromBitmap(it) }
                            if (QrisDynamicHelper.isValidQrisPayload(raw)) raw.orEmpty() else ""
                        } catch (_: Throwable) {
                            ""
                        }
                        compressed to decodedStr
                    }
                    if (onUploadQrisSetting != null) {
                        onUploadQrisSetting(result, extractedPayload)
                    } else {
                        onUploadQrisImage?.invoke(result)
                    }
                    if (extractedPayload.isNotBlank()) {
                        Toast.makeText(
                            context,
                            "Kode QRIS terdeteksi! Nominal pesanan akan otomatis terisi saat discan.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } catch (e: Throwable) {
                    Toast.makeText(
                        context,
                        "Gagal memproses gambar QRIS: ${e.message ?: "coba gambar lain"}",
                        Toast.LENGTH_LONG
                    ).show()
                } finally {
                    isProcessing = false
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp)
                .testTag("qris_payment_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_warung_logo_nyanyak),
                            contentDescription = "Logo Warung Nyanyak",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Column {
                            Text(
                                text = "QRIS Warung Nyanyak",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF2B2220)
                            )
                            Text(
                                text = if (dynamicQrBitmap != null) {
                                    qrisMeta?.acquirerLabel ?: "Nominal otomatis terkunci"
                                } else {
                                    "Tunjukkan ke pelanggan untuk scan"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF756864)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("qris_dialog_close_button")
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Tutup QRIS",
                            tint = Color(0xFF2B2220)
                        )
                    }
                }

                // Nominal Tagihan
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (dynamicQrBitmap != null) {
                                "Nominal Otomatis Terisi Saat Discan"
                            } else {
                                "Total Pembayaran QRIS"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = Formatters.formatRupiah(amountToPay),
                            style = rupiahTextStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("qris_dialog_amount_text")
                        )
                    }
                }

                if (dynamicQrBitmap != null && qrisMeta != null) {
                    Surface(
                        color = palette.incomeContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("qris_dynamic_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = palette.incomeText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = buildString {
                                    append("QR Dinamis aktif")
                                    if (qrisMeta.merchantName.isNotBlank()) append(" • ${qrisMeta.merchantName}")
                                    if (qrisMeta.isShopeePartner) append(" (Shopee Partner)")
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.incomeText
                            )
                        }
                    }
                }

                if (dynamicQrBitmap != null && decodedStaticImage != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !showOriginalStatic,
                            onClick = { showOriginalStatic = false },
                            label = { Text("QR Nominal Otomatis") }
                        )
                        FilterChip(
                            selected = showOriginalStatic,
                            onClick = { showOriginalStatic = true },
                            label = { Text("Poster Asli") }
                        )
                    }
                }

                // Area Gambar QRIS (latar putih bersih supaya mudah discan)
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFEBE3DA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isProcessing -> {
                                Column(
                                    modifier = Modifier.padding(vertical = 48.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "Memproses & membaca kode QRIS...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF756864)
                                    )
                                }
                            }
                            dynamicQrBitmap != null && !showOriginalStatic -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Image(
                                        bitmap = dynamicQrBitmap,
                                        contentDescription = "Kode QRIS Dinamis Warung Nyanyak",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(260.dp)
                                            .testTag("qris_dialog_image")
                                    )
                                    Text(
                                        text = "Berlaku untuk ShopeePay, GoPay, DANA, OVO, dan semua m-banking.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF756864),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            decodedStaticImage != null -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Image(
                                        bitmap = decodedStaticImage,
                                        contentDescription = "Kode QRIS Warung Nyanyak",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 240.dp, max = 360.dp)
                                            .testTag("qris_dialog_image")
                                    )
                                    if (dynamicQrBitmap == null) {
                                        Text(
                                            text = "Supaya harga otomatis muncul saat discan, CEO/Owner bisa menempel kode QRIS Shopee Partner di Profil & Pengaturan.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF875B06),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                            else -> {
                                Column(
                                    modifier = Modifier.padding(vertical = 28.dp, horizontal = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.QrCode2,
                                        contentDescription = null,
                                        tint = Color(0xFF9E8E88),
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Text(
                                        text = "QRIS Shopee Partner belum dipasang",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF2B2220),
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = if (canManageQris) {
                                            "Unggah gambar QRIS Shopee Partner yang jelas (atau tempel kode 000201... di Profil & Pengaturan) supaya nominal otomatis muncul."
                                        } else {
                                            "Minta CEO atau Owner memasang QRIS Shopee Partner di menu Profil & Pengaturan."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF756864),
                                        textAlign = TextAlign.Center
                                    )
                                    if (canManageQris && (onUploadQrisSetting != null || onUploadQrisImage != null)) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        OutlinedButton(
                                            onClick = { galleryLauncher.launch("image/*") },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("qris_dialog_upload_button")
                                        ) {
                                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Unggah QRIS Shopee Partner")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Shortcut cek pembayaran masuk di aplikasi Shopee Partner
                if (dynamicQrBitmap != null || decodedStaticImage != null) {
                    Text(
                        text = "Pastikan notifikasi uang masuk sudah tampil di Shopee Partner sebelum menyelesaikan pesanan.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF756864),
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(
                        onClick = {
                            val opened = QrisDynamicHelper.openShopeePartnerApp(context)
                            if (!opened) {
                                Toast.makeText(
                                    context,
                                    "Aplikasi Shopee Partner tidak ditemukan di HP ini.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("qris_open_shopee_partner_button")
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cek Notifikasi di Shopee Partner")
                    }
                }

                if (onPaymentReceived != null) {
                    Button(
                        onClick = {
                            QrisVoiceAnnouncer.announcePaymentReceived(context, amountToPay)
                            onPaymentReceived()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.income,
                            contentColor = PutihBersih
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .testTag("qris_payment_received_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Pembayaran Diterima",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onCancelPayment?.invoke() ?: onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.expense.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("qris_cancel_payment_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = null,
                            tint = palette.expenseText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Batal Bayar",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.expenseText
                        )
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.income,
                            contentColor = PutihBersih
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("qris_dialog_done_button")
                    ) {
                        Text("Tutup & Lanjutkan Pembayaran", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

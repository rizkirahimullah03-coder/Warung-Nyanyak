package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CardAppearanceSetting
import com.example.model.DeltaPercentHelper
import com.example.model.PercentDelta
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalLowPowerMode
import com.example.ui.theme.rupiahTextStyle
import com.example.util.Formatters
import com.example.util.ReceiptImageHelper
import com.example.viewmodel.WalletBalances
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val HeroCardShape = RoundedCornerShape(28.dp)
private val SubCardShape = RoundedCornerShape(18.dp)

@Composable
internal fun rememberDecodedCardPhoto(photoBase64: String): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoBase64) {
        value = if (photoBase64.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                ReceiptImageHelper.decodeBase64ToImageBitmap(photoBase64)
            }
        }
    }
    return bitmap
}

@Composable
internal fun CardBackgroundLayer(
    setting: CardAppearanceSetting,
    photoBitmap: ImageBitmap?,
    lowPower: Boolean,
    showDecorativeArcs: Boolean = true,
    bottomHeavyScrim: Boolean = false,
    modifier: Modifier = Modifier
) {
    val startColor = setting.resolvedStartColor
    val endColor = setting.resolvedEndColor
    val scrimAlpha = setting.effectivePhotoScrimAlpha()

    Box(
        modifier = modifier.background(
            Brush.linearGradient(colors = listOf(startColor, endColor))
        )
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val z = setting.safeZoom
                        scaleX = z
                        scaleY = z
                        translationX = setting.safeOffsetX * size.width * 0.35f * z
                        translationY = setting.safeOffsetY * size.height * 0.35f * z
                    }
            )
            // Gradasi gelap adaptif agar teks dan angka selalu terbaca tajam di atas foto terang
            val topAlpha = if (bottomHeavyScrim) (scrimAlpha * 0.55f).coerceIn(0.18f, 0.72f) else scrimAlpha
            val midAlpha = if (bottomHeavyScrim) (scrimAlpha * 0.70f).coerceIn(0.24f, 0.78f) else (scrimAlpha * 0.96f).coerceIn(0.30f, 0.80f)
            val botAlpha = if (bottomHeavyScrim) (scrimAlpha + 0.14f).coerceIn(0.45f, 0.86f) else (scrimAlpha + 0.08f).coerceIn(0.36f, 0.86f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = topAlpha),
                                Color.Black.copy(alpha = midAlpha),
                                Color.Black.copy(alpha = botAlpha)
                            )
                        )
                    )
            )
        } else if (showDecorativeArcs && !lowPower) {
            val accentColor = if (setting.isLightSolidBackground) {
                Color.Black.copy(alpha = 0.05f)
            } else {
                Color.White.copy(alpha = 0.06f)
            }
            val accentColorSoft = if (setting.isLightSolidBackground) {
                Color.Black.copy(alpha = 0.03f)
            } else {
                Color.White.copy(alpha = 0.04f)
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = accentColor,
                    radius = size.maxDimension * 0.42f,
                    center = Offset(size.width * 0.92f, size.height * 0.08f)
                )
                drawCircle(
                    color = accentColorSoft,
                    radius = size.maxDimension * 0.30f,
                    center = Offset(size.width * 0.06f, size.height * 0.96f)
                )
                drawCircle(
                    color = accentColorSoft,
                    radius = size.maxDimension * 0.18f,
                    center = Offset(size.width * 0.74f, size.height * 0.82f)
                )
            }
        }
    }
}

/**
 * 1. KARTU FOTO WARUNG (di bagian paling atas Beranda)
 * Sudut 28dp, foto pilihan pengguna dengan gradasi gelap bawah, nama warung & cabang,
 * alamat cabang kecil, jam berjalan + tanggal lengkap di pojok kanan atas, dan tombol
 * "Ganti foto" khusus CEO & Owner.
 */
@Composable
fun WarungPhotoBannerCard(
    warungName: String,
    branchName: String,
    branchAddress: String,
    setting: CardAppearanceSetting,
    canEditPhoto: Boolean,
    onClickChangePhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lowPower = LocalLowPowerMode.current
    val isCompactLandscape = LocalCompactLandscape.current
    val photoBitmap = rememberDecodedCardPhoto(setting.photoBase64)

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val delayMs = (60_000L - (nowMillis % 60_000L)).coerceIn(5_000L, 60_000L)
            delay(delayMs)
        }
    }

    val clockText = remember(nowMillis) {
        val sdf = SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        sdf.format(Date(nowMillis))
    }
    val fullDateText = remember(nowMillis) {
        val sdf = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        sdf.format(Date(nowMillis))
    }

    val titleText = remember(warungName, branchName) {
        val cleanBranch = branchName.trim()
        when {
            cleanBranch.isBlank() -> warungName
            cleanBranch.contains(warungName, ignoreCase = true) -> cleanBranch
            else -> "$warungName • $cleanBranch"
        }
    }
    val cardHeight = if (isCompactLandscape) 156.dp else 196.dp
    val onCard = if (photoBitmap != null) Color.White else setting.primaryTextColor
    val onCardMuted = if (photoBitmap != null) Color.White.copy(alpha = 0.85f) else setting.subtleTextColor

    Surface(
        shape = HeroCardShape,
        color = setting.resolvedStartColor,
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (lowPower) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.14f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight)
            .clip(HeroCardShape)
            .testTag("warung_photo_banner_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CardBackgroundLayer(
                setting = setting,
                photoBitmap = photoBitmap,
                lowPower = lowPower,
                showDecorativeArcs = true,
                bottomHeavyScrim = true,
                modifier = Modifier.fillMaxSize()
            )

            // Placeholder saat belum ada foto: logo WN + petunjuk singkat
            if (photoBitmap == null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .padding(bottom = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (lowPower) setting.subCardFillColor(true) else Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "WN",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp
                                ),
                                color = onCard
                            )
                        }
                    }
                    if (canEditPhoto) {
                        Text(
                            text = "Ketuk Ganti foto untuk memasang foto warung",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = onCardMuted,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("warung_photo_empty_hint")
                        )
                    }
                }
            }

            // Pojok kanan atas: jam berjalan & tanggal lengkap
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (lowPower) Color.Black.copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.34f),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.20f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .testTag("warung_photo_clock_badge")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$clockText WIB",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = InterFamily,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = fullDateText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bagian bawah: nama warung & cabang + alamat di kiri, tombol "Ganti foto" (CEO/Owner) di kanan
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = onCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("warung_photo_title")
                    )
                    if (branchAddress.isNotBlank()) {
                        Text(
                            text = branchAddress,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            color = onCardMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("warung_photo_address")
                        )
                    }
                }

                if (canEditPhoto) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (lowPower) Color(0xFF1F2421) else Color.Black.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onClickChangePhoto)
                            .semantics { contentDescription = "Ganti foto kartu warung" }
                            .testTag("warung_photo_change_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Ganti foto",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 2. KARTU RINGKASAN KEUANGAN (hijau hutan kalem #3A664F -> #2B4D3B bawaan)
 * - Tanpa ikon mata dan tanpa ikon salin; ketuk angka untuk tampil/sembunyi.
 * - Sub-kartu berdampingan "Uang Masuk" & "Laba Hari Ini" dengan lencana vs kemarin.
 * - Baris "PER DOMPET" dengan titik warna (Tunai, QRIS, Transfer, Saldo Platform).
 * - Tautan pojok kanan bawah "Lihat rincian saldo ›".
 * - Staf tetap hanya melihat data hari ini (tanpa Total Uang & saldo kumulatif & tanpa tombol Tema).
 */
@Composable
fun FinancialSummaryHeroCard(
    todayDateKey: String,
    totalUang: Long,
    uangMasukToday: Long,
    uangMasukYesterday: Long,
    labaToday: Long,
    labaYesterday: Long,
    walletBalances: WalletBalances,
    balancesVisible: Boolean,
    isStaf: Boolean,
    setting: CardAppearanceSetting,
    canCustomizeTheme: Boolean,
    onToggleBalances: () -> Unit,
    onClickTheme: () -> Unit,
    onClickSeeDetails: () -> Unit,
    onClickLabaDetail: () -> Unit = onToggleBalances,
    labaHasError: Boolean = false,
    modifier: Modifier = Modifier
) {
    val lowPower = LocalLowPowerMode.current
    val photoBitmap = rememberDecodedCardPhoto(setting.photoBase64)
    val shortDateUpper = remember(todayDateKey) {
        Formatters.formatDateIndonesian(todayDateKey).replace(".", "").uppercase(Locale.forLanguageTag("id-ID"))
    }
    val onCard = if (photoBitmap != null) Color.White else setting.primaryTextColor
    val onCardLabel = if (photoBitmap != null) Color.White.copy(alpha = 0.65f) else setting.secondaryTextColor
    val onCardSub = if (photoBitmap != null) Color.White.copy(alpha = 0.80f) else setting.subtleTextColor
    val subFill = if (photoBitmap != null) {
        if (lowPower) Color.Black.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.14f)
    } else {
        setting.subCardFillColor(lowPower)
    }
    val subBorder = if (photoBitmap != null) Color.White.copy(alpha = 0.22f) else setting.subCardBorderColor(lowPower)

    val incomeDelta: PercentDelta? = remember(uangMasukToday, uangMasukYesterday, isStaf) {
        if (isStaf) null else DeltaPercentHelper.computeVsYesterday(uangMasukToday, uangMasukYesterday)
    }
    val labaDelta: PercentDelta? = remember(labaToday, labaYesterday, isStaf) {
        if (isStaf) null else DeltaPercentHelper.computeVsYesterday(labaToday, labaYesterday)
    }
    val posColor = if (photoBitmap != null) Color(0xFF9BE6B8) else setting.positiveDeltaColor()
    val negColor = if (photoBitmap != null) Color(0xFFFFB4A9) else setting.negativeDeltaColor()

    Surface(
        shape = HeroCardShape,
        color = setting.resolvedStartColor,
        shadowElevation = if (lowPower) 0.dp else 4.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(HeroCardShape)
            .testTag("financial_summary_hero_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            CardBackgroundLayer(
                setting = setting,
                photoBitmap = photoBitmap,
                lowPower = lowPower,
                showDecorativeArcs = true,
                bottomHeavyScrim = false,
                modifier = Modifier.matchParentSize()
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header: label huruf kapital berspasi + tombol Tema (khusus CEO/Owner)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isStaf) {
                            "RINGKASAN HARI INI • $shortDateUpper"
                        } else {
                            "RINGKASAN KEUANGAN • $shortDateUpper"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp
                        ),
                        color = onCardLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (canCustomizeTheme) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = subFill,
                            border = BorderStroke(1.dp, subBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onClickTheme)
                                .semantics { contentDescription = "Atur tema dan foto kartu ringkasan" }
                                .testTag("summary_card_theme_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Palette,
                                    contentDescription = null,
                                    tint = onCard,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Tema",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ),
                                    color = onCard,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Bagian angka utama (khusus CEO/Owner: Total Uang)
                if (!isStaf) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Total Uang",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = onCard
                        )
                        Text(
                            text = "gabungan saldo semua dompet",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = onCardSub
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onToggleBalances)
                                .semantics { contentDescription = "Ketuk untuk menampilkan atau menyembunyikan angka" }
                                .padding(vertical = 2.dp)
                        ) {
                            AnimatedContent(
                                targetState = balancesVisible,
                                transitionSpec = {
                                    fadeIn(tween(if (lowPower) 0 else 180)) togetherWith
                                        fadeOut(tween(if (lowPower) 0 else 140))
                                },
                                label = "hero_total_uang_anim"
                            ) { revealed ->
                                Text(
                                    text = if (revealed) Formatters.formatRupiah(totalUang) else MASKED_RUPIAH,
                                    style = rupiahTextStyle(
                                        fontSize = 33.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Start
                                    ).copy(
                                        fontFamily = InterFamily,
                                        fontFeatureSettings = "tnum",
                                        letterSpacing = (-0.8).sp
                                    ),
                                    color = onCard,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("hero_total_uang_value")
                                )
                            }
                        }
                        if (!balancesVisible) {
                            Text(
                                text = "Ketuk angka untuk melihat",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = onCardLabel,
                                modifier = Modifier.testTag("hero_tap_hint")
                            )
                        }
                    }
                } else if (!balancesVisible) {
                    Text(
                        text = "Ketuk angka untuk melihat",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = onCardLabel,
                        modifier = Modifier.testTag("hero_tap_hint")
                    )
                }

                // Dua sub-kartu berdampingan: Uang Masuk & Laba Hari Ini
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroSubMetricCard(
                        title = "Uang Masuk",
                        subtitle = "hari ini",
                        amount = uangMasukToday,
                        delta = incomeDelta,
                        balancesVisible = balancesVisible,
                        fillColor = subFill,
                        borderColor = subBorder,
                        textColor = onCard,
                        subTextColor = onCardSub,
                        positiveColor = posColor,
                        negativeColor = negColor,
                        lowPower = lowPower,
                        valueTestTag = "hero_uang_masuk_value",
                        deltaTestTag = "hero_uang_masuk_delta",
                        onClick = onToggleBalances,
                        modifier = Modifier.weight(1f)
                    )
                    HeroSubMetricCard(
                        title = "Laba Hari Ini",
                        subtitle = "masuk - keluar",
                        amount = labaToday,
                        delta = if (labaHasError) null else labaDelta,
                        hintText = if (labaHasError) "Ketuk muat ulang" else "Lihat rincian ›",
                        balancesVisible = balancesVisible,
                        fillColor = subFill,
                        borderColor = subBorder,
                        textColor = onCard,
                        subTextColor = onCardSub,
                        positiveColor = posColor,
                        negativeColor = negColor,
                        lowPower = lowPower,
                        cardTestTag = "hero_laba_hari_ini_card",
                        valueTestTag = "hero_laba_hari_ini_value",
                        deltaTestTag = "hero_laba_hari_ini_delta",
                        clickContentDescription = if (labaHasError) {
                            "Ketuk untuk memuat ulang laba hari ini"
                        } else {
                            "Ketuk untuk melihat rincian laba hari ini"
                        },
                        onClick = onClickLabaDetail,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Baris PER DOMPET dengan titik warna (khusus CEO & Owner)
                if (!isStaf) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("hero_per_dompet_section")
                    ) {
                        Text(
                            text = "PER DOMPET",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.1.sp
                            ),
                            color = onCardLabel
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WalletDotChip(
                                label = "Tunai",
                                dotColor = Color(0xFF7AD9A2),
                                amount = walletBalances.tunai,
                                balancesVisible = balancesVisible,
                                textColor = onCard,
                                labelColor = onCardSub,
                                modifier = Modifier.weight(1f)
                            )
                            WalletDotChip(
                                label = "QRIS",
                                dotColor = Color(0xFF73B9FF),
                                amount = walletBalances.qris,
                                balancesVisible = balancesVisible,
                                textColor = onCard,
                                labelColor = onCardSub,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WalletDotChip(
                                label = "Transfer",
                                dotColor = Color(0xFFF6C85F),
                                amount = walletBalances.rekening,
                                balancesVisible = balancesVisible,
                                textColor = onCard,
                                labelColor = onCardSub,
                                modifier = Modifier.weight(1f)
                            )
                            WalletDotChip(
                                label = "Saldo Platform",
                                dotColor = Color(0xFFFF9F87),
                                amount = walletBalances.saldoPlatform,
                                balancesVisible = balancesVisible,
                                textColor = onCard,
                                labelColor = onCardSub,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Tautan pojok kanan bawah: Lihat rincian saldo ›
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onClickSeeDetails)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("summary_card_detail_link")
                    ) {
                        Text(
                            text = "Lihat rincian saldo",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            ),
                            color = onCard
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = onCard,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroSubMetricCard(
    title: String,
    subtitle: String,
    amount: Long,
    delta: PercentDelta?,
    balancesVisible: Boolean,
    fillColor: Color,
    borderColor: Color,
    textColor: Color,
    subTextColor: Color,
    positiveColor: Color,
    negativeColor: Color,
    lowPower: Boolean,
    valueTestTag: String,
    deltaTestTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hintText: String? = null,
    cardTestTag: String? = null,
    clickContentDescription: String = "Ketuk untuk menampilkan atau menyembunyikan $title"
) {
    Surface(
        shape = SubCardShape,
        color = fillColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(SubCardShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = clickContentDescription }
            .then(if (cardTestTag != null) Modifier.testTag(cardTestTag) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = subTextColor,
                maxLines = 1
            )
            AnimatedContent(
                targetState = balancesVisible,
                transitionSpec = {
                    fadeIn(tween(if (lowPower) 0 else 160)) togetherWith
                        fadeOut(tween(if (lowPower) 0 else 130))
                },
                label = "sub_metric_$title"
            ) { revealed ->
                Text(
                    text = if (revealed) Formatters.formatRupiah(amount) else MASKED_RUPIAH,
                    style = rupiahTextStyle(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Start
                    ).copy(
                        fontFamily = InterFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(valueTestTag)
                )
            }
            val badgeText = delta?.label ?: hintText ?: "-"
            val badgeColor = when {
                delta == null && hintText != null -> textColor.copy(alpha = 0.88f)
                delta == null -> subTextColor
                delta.isNegative -> negativeColor
                else -> positiveColor
            }
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = badgeColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(deltaTestTag)
            )
            if (delta != null && hintText != null) {
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = subTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WalletDotChip(
    label: String,
    dotColor: Color,
    amount: Long,
    balancesVisible: Boolean,
    textColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (balancesVisible) Formatters.formatCompactRupiah(amount) else "••••",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    fontSize = 11.5.sp
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Lembar bawah rincian Laba Hari Ini (Pemasukan, Pengeluaran, dan Laba).
 * Tanpa ikon mata dan tanpa ikon salin; ketuk angka untuk tampil/sembunyi.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabaHariIniDetailSheet(
    dateLabel: String,
    pemasukanHariIni: Long,
    pengeluaranHariIni: Long,
    labaHariIni: Long,
    transaksiHariIniCount: Int?,
    balancesVisible: Boolean,
    errorMessage: String?,
    onToggleBalances: () -> Unit,
    onRetry: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = com.example.ui.theme.LocalWarungColors.current
    val isPositive = labaHariIni >= 0L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("laba_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Rincian Laba Hari Ini",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = buildString {
                        append(dateLabel)
                        if (transaksiHariIniCount != null) {
                            append(" • ")
                            append(transaksiHariIniCount)
                            append(" transaksi operasional")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.expenseContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("laba_hari_ini_error")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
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
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.expenseText
                            )
                        }
                        if (onRetry != null) {
                            OutlinedButton(
                                onClick = {
                                    onRetry()
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Muat ulang")
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onToggleBalances)
                        .semantics { contentDescription = "Ketuk untuk menampilkan atau menyembunyikan rincian laba" }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pemasukan",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (balancesVisible) Formatters.formatRupiah(pemasukanHariIni) else MASKED_RUPIAH,
                                style = rupiahTextStyle(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End
                                ).copy(
                                    fontFamily = InterFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.incomeText,
                                modifier = Modifier.testTag("laba_breakdown_pemasukan")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pengeluaran",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (balancesVisible) Formatters.formatRupiah(pengeluaranHariIni) else MASKED_RUPIAH,
                                style = rupiahTextStyle(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End
                                ).copy(
                                    fontFamily = InterFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.expenseText,
                                modifier = Modifier.testTag("laba_breakdown_pengeluaran")
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Laba Hari Ini",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (balancesVisible) Formatters.formatRupiah(labaHariIni) else MASKED_RUPIAH,
                                style = rupiahTextStyle(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.End
                                ).copy(
                                    fontFamily = InterFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (balancesVisible && !isPositive) palette.expenseText else palette.incomeText,
                                modifier = Modifier.testTag("laba_breakdown_laba")
                            )
                        }
                        if (!balancesVisible) {
                            Text(
                                text = "Ketuk angka untuk melihat rincian",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("laba_detail_close_button")
            ) {
                Text("Tutup")
            }
        }
    }
}


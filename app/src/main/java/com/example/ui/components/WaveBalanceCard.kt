package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

// Warung Nyanyak signature warm heritage palette (marun dalam, merah bata elegan, terakota, emas sampanye, krem sutra, hijau zamrud)
object NyanyakPalette {
    val HeaderMaroonTop = Color(0xFF721A18)
    val HeaderBrickMid = Color(0xFFAB2F2A)
    val HeaderGoldBottom = Color(0xFFE4B450)
    val DarkHeaderMaroonTop = Color(0xFF300C0B)
    val DarkHeaderBrickMid = Color(0xFF631916)
    val DarkHeaderGoldBottom = Color(0xFF8C6B29)
    val CreamBackground = Color(0xFFFAF5EE)
    val CardWhite = Color(0xFFFFFFFF)
    val CardDark = Color(0xFF221B19)
    val InkLight = Color(0xFF241A18)
    val InkDark = Color(0xFFF5EDE7)
    val MutedBrown = Color(0xFF6F605A)
    val MutedBrownDark = Color(0xFFB6A69D)
    val CreamIconBg = Color(0xFFF5EDE2)
    val DarkIconBg = Color(0xFF352B27)
    val DividerWarm = Color(0xFFE8DDD1)
    val DividerDark = Color(0xFF3A2F2B)
    val BrickRed = Color(0xFFAB2F2A)
    val Terracotta = Color(0xFFCA4F33)
    val SoftGold = Color(0xFFE4B450)
    val LeafGreen = Color(0xFF237D5B)
    val LeafGreenBright = Color(0xFF47B388)
    val LeafGreenDarkText = Color(0xFF6EE7B7)
    val KeluarLight = Color(0xFFB8452A)
    val KeluarDark = Color(0xFFFDBA74)
    val NegativeLight = Color(0xFFB72121)
    val NegativeDark = Color(0xFFFCA5A5)
    val BellDotRed = Color(0xFFFF5247)
    val DarkBackground = Color(0xFF161110)
    val GoldBadgeBg = Color(0xFFF6E3B6)
    val GoldBadgeBgDark = Color(0xFF4A381D)

    val HeroCardShape = RoundedCornerShape(
        topStart = 28.dp,
        topEnd = 24.dp,
        bottomEnd = 24.dp,
        bottomStart = 24.dp
    )
    val StandardCardShape = RoundedCornerShape(22.dp)
}

data class WaveCardColors(
    val isDark: Boolean,
    val cardBg: Color,
    val ink: Color,
    val muted: Color,
    val iconBg: Color,
    val divider: Color,
    val border: Color,
    val incomeText: Color,
    val expenseText: Color,
    val negativeText: Color,
    val accentGold: Color,
    val accentBrick: Color,
    val shadowElevation: Dp,
    val headerTop: Color,
    val headerMid: Color,
    val headerBottom: Color,
    val screenBg: Color
)

@Composable
fun rememberWaveCardColors(isDark: Boolean): WaveCardColors {
    val lowPower = com.example.ui.theme.LocalLowPowerMode.current
    val primary = MaterialTheme.colorScheme.primary
    val semantic = com.example.ui.theme.LocalWarungColors.current
    val primaryDark = semantic.primaryDark
    val accent = semantic.goldAccent
    return remember(isDark, lowPower, primary, primaryDark, accent) {
        if (isDark) {
            WaveCardColors(
                isDark = true,
                cardBg = NyanyakPalette.CardDark,
                ink = NyanyakPalette.InkDark,
                muted = NyanyakPalette.MutedBrownDark,
                iconBg = NyanyakPalette.DarkIconBg,
                divider = NyanyakPalette.DividerDark,
                border = Color(0xFF3E322D),
                incomeText = NyanyakPalette.LeafGreenDarkText,
                expenseText = NyanyakPalette.KeluarDark,
                negativeText = NyanyakPalette.NegativeDark,
                accentGold = accent,
                accentBrick = primary,
                shadowElevation = if (lowPower) 0.dp else 3.dp,
                headerTop = com.example.model.ThemeColorMath.darken(primary, 0.58f),
                headerMid = primaryDark,
                headerBottom = com.example.model.ThemeColorMath.darken(accent, 0.38f),
                screenBg = NyanyakPalette.DarkBackground
            )
        } else {
            WaveCardColors(
                isDark = false,
                cardBg = NyanyakPalette.CardWhite,
                ink = NyanyakPalette.InkLight,
                muted = NyanyakPalette.MutedBrown,
                iconBg = NyanyakPalette.CreamIconBg,
                divider = NyanyakPalette.DividerWarm,
                border = NyanyakPalette.DividerWarm.copy(alpha = 0.72f),
                incomeText = NyanyakPalette.LeafGreen,
                expenseText = NyanyakPalette.KeluarLight,
                negativeText = NyanyakPalette.NegativeLight,
                accentGold = accent,
                accentBrick = primary,
                shadowElevation = if (lowPower) 0.dp else 5.dp,
                headerTop = primaryDark,
                headerMid = primary,
                headerBottom = com.example.model.ThemeColorMath.blend(primary, accent, 0.72f),
                screenBg = NyanyakPalette.CreamBackground
            )
        }
    }
}

enum class WaveAccentVariant {
    PRIMARY_HERO,
    INCOME_GREEN_GOLD,
    WALLET_COMPACT,
    LABA_POSITIVE,
    LABA_NEGATIVE
}

/**
 * Hiasan gelombang pita berlapis di pojok kanan atas kartu putih/gelap.
 * Selalu terpotong rapi di sudut kartu (RoundedCornerShape(24.dp)) dan tidak menutupi teks kiri.
 */
@Composable
fun WaveRibbonDecoration(
    variant: WaveAccentVariant,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val accentColor = com.example.ui.theme.LocalWarungColors.current.goldAccent
    val midToneColor = remember(primaryColor, accentColor) {
        com.example.model.ThemeColorMath.blend(primaryColor, accentColor, 0.35f)
    }
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) {
                return@drawWithCache onDrawBehind { }
            }

            when (variant) {
                WaveAccentVariant.PRIMARY_HERO -> {
                    val basePath = Path().apply {
                        moveTo(w * 0.42f, 0f)
                        cubicTo(w * 0.50f, h * 0.46f, w * 0.74f, h * 0.50f, w, h * 0.78f)
                        lineTo(w, 0f)
                        close()
                    }
                    val baseBrush = Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.92f),
                            midToneColor.copy(alpha = 0.96f),
                            primaryColor
                        ),
                        start = Offset(w * 0.45f, 0f),
                        end = Offset(w, h * 0.75f)
                    )
                    val midPath = Path().apply {
                        moveTo(w * 0.54f, 0f)
                        cubicTo(w * 0.62f, h * 0.36f, w * 0.80f, h * 0.38f, w, h * 0.60f)
                        lineTo(w, 0f)
                        close()
                    }
                    val midBrush = Brush.linearGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.92f),
                            midToneColor.copy(alpha = 0.88f)
                        ),
                        start = Offset(w * 0.55f, 0f),
                        end = Offset(w, h * 0.55f)
                    )
                    val goldCorner = Path().apply {
                        moveTo(w * 0.70f, 0f)
                        cubicTo(w * 0.76f, h * 0.22f, w * 0.89f, h * 0.24f, w, h * 0.38f)
                        lineTo(w, 0f)
                        close()
                    }
                    val goldColor = accentColor.copy(alpha = 0.65f)
                    val ribbon1 = Path().apply {
                        moveTo(w * 0.48f, 0f)
                        cubicTo(w * 0.57f, h * 0.40f, w * 0.77f, h * 0.44f, w, h * 0.68f)
                    }
                    val ribbon1Stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    val ribbon1Color = Color.White.copy(alpha = 0.58f)
                    val ribbon2 = Path().apply {
                        moveTo(w * 0.64f, 0f)
                        cubicTo(w * 0.70f, h * 0.28f, w * 0.85f, h * 0.30f, w, h * 0.48f)
                    }
                    val ribbon2Stroke = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                    val ribbon2Color = Color.White.copy(alpha = 0.42f)

                    onDrawBehind {
                        drawPath(path = basePath, brush = baseBrush)
                        drawPath(path = midPath, brush = midBrush)
                        drawPath(path = goldCorner, color = goldColor)
                        drawPath(path = ribbon1, color = ribbon1Color, style = ribbon1Stroke)
                        drawPath(path = ribbon2, color = ribbon2Color, style = ribbon2Stroke)
                    }
                }

                WaveAccentVariant.INCOME_GREEN_GOLD -> {
                    val basePath = Path().apply {
                        moveTo(w * 0.58f, 0f)
                        cubicTo(w * 0.65f, h * 0.44f, w * 0.82f, h * 0.48f, w, h * 0.72f)
                        lineTo(w, 0f)
                        close()
                    }
                    val baseBrush = Brush.linearGradient(
                        colors = listOf(
                            NyanyakPalette.SoftGold.copy(alpha = 0.88f),
                            NyanyakPalette.LeafGreenBright.copy(alpha = 0.90f),
                            NyanyakPalette.LeafGreen
                        ),
                        start = Offset(w * 0.60f, 0f),
                        end = Offset(w, h * 0.70f)
                    )
                    val innerPath = Path().apply {
                        moveTo(w * 0.70f, 0f)
                        cubicTo(w * 0.76f, h * 0.30f, w * 0.88f, h * 0.32f, w, h * 0.48f)
                        lineTo(w, 0f)
                        close()
                    }
                    val innerColor = NyanyakPalette.LeafGreen.copy(alpha = 0.82f)
                    val ribbon = Path().apply {
                        moveTo(w * 0.65f, 0f)
                        cubicTo(w * 0.72f, h * 0.35f, w * 0.85f, h * 0.38f, w, h * 0.58f)
                    }
                    val ribbonStroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                    val ribbonColor = Color.White.copy(alpha = 0.55f)

                    onDrawBehind {
                        drawPath(path = basePath, brush = baseBrush)
                        drawPath(path = innerPath, color = innerColor)
                        drawPath(path = ribbon, color = ribbonColor, style = ribbonStroke)
                    }
                }

                WaveAccentVariant.WALLET_COMPACT -> {
                    val waveH = h.coerceAtMost(130.dp.toPx())
                    val basePath = Path().apply {
                        moveTo(w * 0.56f, 0f)
                        cubicTo(w * 0.64f, waveH * 0.52f, w * 0.82f, waveH * 0.56f, w, waveH * 0.84f)
                        lineTo(w, 0f)
                        close()
                    }
                    val baseBrush = Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.80f),
                            midToneColor.copy(alpha = 0.86f),
                            primaryColor.copy(alpha = 0.92f)
                        ),
                        start = Offset(w * 0.56f, 0f),
                        end = Offset(w, waveH * 0.82f)
                    )
                    val inner = Path().apply {
                        moveTo(w * 0.70f, 0f)
                        cubicTo(w * 0.76f, waveH * 0.34f, w * 0.88f, waveH * 0.36f, w, waveH * 0.56f)
                        lineTo(w, 0f)
                        close()
                    }
                    val innerColor = primaryColor.copy(alpha = 0.85f)
                    val ribbon = Path().apply {
                        moveTo(w * 0.64f, 0f)
                        cubicTo(w * 0.71f, waveH * 0.41f, w * 0.86f, waveH * 0.44f, w, waveH * 0.68f)
                    }
                    val ribbonStroke = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
                    val ribbonColor = Color.White.copy(alpha = 0.50f)

                    onDrawBehind {
                        drawPath(path = basePath, brush = baseBrush)
                        drawPath(path = inner, color = innerColor)
                        drawPath(path = ribbon, color = ribbonColor, style = ribbonStroke)
                    }
                }

                WaveAccentVariant.LABA_POSITIVE, WaveAccentVariant.LABA_NEGATIVE -> {
                    val c1 = if (variant == WaveAccentVariant.LABA_POSITIVE) {
                        NyanyakPalette.SoftGold.copy(alpha = 0.85f)
                    } else {
                        NyanyakPalette.Terracotta.copy(alpha = 0.88f)
                    }
                    val c2 = if (variant == WaveAccentVariant.LABA_POSITIVE) {
                        NyanyakPalette.LeafGreen
                    } else {
                        NyanyakPalette.BrickRed
                    }
                    val basePath = Path().apply {
                        moveTo(w * 0.62f, 0f)
                        cubicTo(w * 0.68f, h * 0.46f, w * 0.84f, h * 0.50f, w, h * 0.74f)
                        lineTo(w, 0f)
                        close()
                    }
                    val baseBrush = Brush.linearGradient(
                        colors = listOf(c1, c2),
                        start = Offset(w * 0.62f, 0f),
                        end = Offset(w, h * 0.74f)
                    )
                    val ribbon = Path().apply {
                        moveTo(w * 0.70f, 0f)
                        cubicTo(w * 0.76f, h * 0.36f, w * 0.88f, h * 0.38f, w, h * 0.56f)
                    }
                    val ribbonStroke = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                    val ribbonColor = Color.White.copy(alpha = 0.50f)

                    onDrawBehind {
                        drawPath(path = basePath, brush = baseBrush)
                        drawPath(path = ribbon, color = ribbonColor, style = ribbonStroke)
                    }
                }
            }
        }
    )
}

/**
 * Efek skala mengecil halus saat kartu ditekan.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.978f
): Modifier = composed {
    if (com.example.ui.theme.LocalLowPowerMode.current) return@composed this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "card_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Kartu putih/gelap modern bersudut membulat 24.dp dengan hiasan gelombang di pojok kanan atas.
 */
@Composable
fun WaveSurfaceCard(
    colors: WaveCardColors,
    waveVariant: WaveAccentVariant,
    modifier: Modifier = Modifier,
    shape: Shape = NyanyakPalette.StandardCardShape,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scaleMod = if (onClick != null) Modifier.pressScale(interactionSource) else Modifier
    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true),
            onClick = onClick
        )
    } else {
        Modifier
    }

    Surface(
        shape = shape,
        color = colors.cardBg,
        border = BorderStroke(0.8.dp, colors.border),
        shadowElevation = colors.shadowElevation,
        modifier = modifier
            .fillMaxWidth()
            .then(scaleMod)
            .clip(shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val sheen = Brush.verticalGradient(
                        colors = if (colors.isDark) {
                            listOf(
                                Color.White.copy(alpha = 0.03f),
                                Color.Transparent
                            )
                        } else {
                            listOf(
                                Color.White,
                                colors.screenBg.copy(alpha = 0.28f)
                            )
                        }
                    )
                    onDrawBehind {
                        drawRect(brush = sheen)
                    }
                }
                .then(clickMod)
        ) {
            WaveRibbonDecoration(
                variant = waveVariant,
                modifier = Modifier.matchParentSize()
            )
            content()
        }
    }
}

/**
 * Ikon mata tipis di samping angka saldo.
 * Tertutup (masked) = VisibilityOff (mata tercoret). Terbuka = Visibility (mata terbuka).
 */
@Composable
fun ThinEyeToggleButton(
    isVisible: Boolean,
    onToggle: () -> Unit,
    tint: Color,
    countdownSeconds: Int = 0,
    showCountdown: Boolean = false,
    contentDescriptionLabel: String = if (isVisible) "Sembunyikan saldo" else "Tampilkan saldo",
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(
            onClick = onToggle,
            modifier = modifier.semantics { contentDescription = contentDescriptionLabel }
        ) {
            if (com.example.ui.theme.LocalLowPowerMode.current) {
                Icon(
                    imageVector = if (isVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            } else {
                AnimatedContent(
                    targetState = isVisible,
                    transitionSpec = {
                        (fadeIn(tween(160)) + scaleIn(initialScale = 0.85f, animationSpec = tween(160))) togetherWith
                            (fadeOut(tween(130)) + scaleOut(targetScale = 0.85f, animationSpec = tween(130)))
                    },
                    label = "thin_eye_icon_anim"
                ) { revealed ->
                    Icon(
                        imageVector = if (revealed) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
        if (showCountdown && isVisible && countdownSeconds > 0) {
            Surface(
                color = tint.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "${countdownSeconds}d",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tint,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private val jakartaTzRef: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
private val idLocaleRef: Locale = Locale.forLanguageTag("id-ID")

private val cardParserTl = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = jakartaTzRef
    }
}

private val cardDayMonthYearTl = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM yyyy", idLocaleRef).apply {
        timeZone = jakartaTzRef
    }
}

private val cardDayNameMonthYearTl = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE, d MMM yyyy", idLocaleRef).apply {
        timeZone = jakartaTzRef
    }
}

/**
 * Format tanggal untuk kartu saldo: "Hari Ini, 22 Des 2026", "Kemarin, 21 Des 2026", atau "Sen, 20 Des 2026".
 */
fun formatBalanceCardDate(dateKey: String, todayKey: String = Formatters.todayDateKey()): String {
    val yesterdayKey = Formatters.shiftDateKey(todayKey, -1)
    return try {
        val parser = cardParserTl.get() ?: return Formatters.formatCardDateLabel(dateKey, todayKey)
        val date = parser.parse(dateKey) ?: return Formatters.formatCardDateLabel(dateKey, todayKey)
        when (dateKey) {
            todayKey -> {
                val formatted = cardDayMonthYearTl.get()?.format(date)?.replace(".", "")
                    ?: return Formatters.formatCardDateLabel(dateKey, todayKey)
                "Hari Ini, $formatted"
            }
            yesterdayKey -> {
                val formatted = cardDayMonthYearTl.get()?.format(date)?.replace(".", "")
                    ?: return Formatters.formatCardDateLabel(dateKey, todayKey)
                "Kemarin, $formatted"
            }
            else -> {
                cardDayNameMonthYearTl.get()?.format(date)?.replace(".", "")
                    ?: Formatters.formatCardDateLabel(dateKey, todayKey)
            }
        }
    } catch (_: Exception) {
        Formatters.formatCardDateLabel(dateKey, todayKey)
    }
}

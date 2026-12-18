package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.EmasLatar
import com.example.ui.theme.InterFamily
import com.example.ui.theme.LocalWarungColors
import com.example.ui.theme.PutihBersih
import com.example.util.Formatters

const val MASKED_RUPIAH = "Rp •••••••"

@Composable
fun HiddenBalanceText(
    amount: Long,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    showEyeIcon: Boolean = false,
    eyeTint: Color = color,
    textAlign: TextAlign = TextAlign.End
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggleVisibility)
            .padding(vertical = 2.dp)
    ) {
        AnimatedContent(
            targetState = isVisible,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(180)) },
            label = "hidden_balance"
        ) { revealed ->
            Text(
                text = if (revealed) Formatters.formatRupiah(amount) else MASKED_RUPIAH,
                style = style.copy(
                    fontFamily = InterFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        if (showEyeIcon) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = if (isVisible) "Sembunyikan saldo" else "Tampilkan saldo selama 10 detik",
                    tint = eyeTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun BalanceEyePill(
    isVisible: Boolean,
    countdownSeconds: Int,
    onToggle: () -> Unit,
    onLightBackground: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    val bgColor = if (onLightBackground) {
        palette.goldContainer
    } else {
        PutihBersih.copy(alpha = 0.16f)
    }
    val contentColor = if (onLightBackground) {
        palette.gold
    } else {
        PutihBersih
    }
    val borderColor = if (onLightBackground) {
        palette.goldAccent
    } else {
        palette.goldAccent.copy(alpha = 0.7f)
    }

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = if (isVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                contentDescription = if (isVisible) "Sembunyikan saldo" else "Tampilkan saldo",
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = if (isVisible) "Tutup (${countdownSeconds}d)" else "Lihat",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor
            )
        }
    }
}

@Composable
fun WnMonogramLogo(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalWarungColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, palette.goldAccent),
        color = Color.Transparent,
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(listOf(palette.heroStart, palette.heroEnd))
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "WN",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.42f).sp,
                    letterSpacing = (-0.5).sp
                ),
                color = EmasLatar
            )
        }
    }
}

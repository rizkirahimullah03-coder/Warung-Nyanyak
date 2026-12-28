package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggleVisibility)
            .semantics { contentDescription = "Tampilkan atau sembunyikan saldo" }
            .padding(horizontal = 4.dp, vertical = 4.dp)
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
    }
}

@Composable
fun BalanceRevealHintText(
    balancesVisible: Boolean,
    countdownSeconds: Int,
    modifier: Modifier = Modifier
) {
    Text(
        text = if (balancesVisible && countdownSeconds > 0) {
            "Tersembunyi otomatis dalam ${countdownSeconds}d"
        } else {
            "Ketuk angka untuk melihat"
        },
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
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

    if (isVisible && countdownSeconds > 0) {
        Surface(
            onClick = onToggle,
            shape = RoundedCornerShape(20.dp),
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = modifier
                .minimumInteractiveComponentSize()
                .semantics { contentDescription = "Tampilkan atau sembunyikan saldo" }
        ) {
            Text(
                text = "Sembunyi (${countdownSeconds}d)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
        border = BorderStroke(1.2.dp, palette.goldAccent),
        color = PutihBersih,
        modifier = modifier.size(size)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_warung_logo_nyanyak),
            contentDescription = "Logo Warung Nyanyak",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(RoundedCornerShape(8.dp))
        )
    }
}

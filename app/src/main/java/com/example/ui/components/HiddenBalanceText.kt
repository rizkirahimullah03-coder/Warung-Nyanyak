package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.ui.theme.EmasAksen
import com.example.ui.theme.EmasLatar
import com.example.ui.theme.MaroonGelap
import com.example.ui.theme.MaroonPrimary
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
    textAlign: TextAlign = TextAlign.Start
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
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "hidden_balance"
        ) { revealed ->
            Text(
                text = if (revealed) Formatters.formatRupiah(amount) else MASKED_RUPIAH,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign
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
                    imageVector = if (isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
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
    onLightBackground: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bgColor = if (onLightBackground) MaterialTheme.colorScheme.primaryContainer else PutihBersih.copy(alpha = 0.16f)
    val contentColor = if (onLightBackground) MaterialTheme.colorScheme.primary else PutihBersih
    val borderColor = if (onLightBackground) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else EmasAksen.copy(alpha = 0.55f)

    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = if (isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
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
    Surface(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, EmasAksen),
        color = Color.Transparent,
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.linearGradient(listOf(MaroonPrimary, MaroonGelap))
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

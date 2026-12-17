package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RedWhiteColorScheme = lightColorScheme(
    primary = MerahUtama,
    onPrimary = PutihBersih,
    primaryContainer = MerahLembut,
    onPrimaryContainer = MerahTinta,
    secondary = MerahGelap,
    onSecondary = PutihBersih,
    secondaryContainer = PermukaanSekunder,
    onSecondaryContainer = TeksGelap,
    tertiary = EmasAksen,
    onTertiary = PutihBersih,
    tertiaryContainer = EmasLatar,
    onTertiaryContainer = TeksGelap,
    background = LatarPutihHangat,
    onBackground = TeksGelap,
    surface = PermukaanKartu,
    onSurface = TeksGelap,
    surfaceVariant = PermukaanSekunder,
    onSurfaceVariant = TeksAbu,
    outline = GarisTepi,
    outlineVariant = GarisTepi,
    error = MerahPengeluaran,
    onError = PutihBersih,
    errorContainer = MerahPengeluaranLatar,
    onErrorContainer = MerahTinta
)

private val WarungShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KasWarungTheme(
    content: @Composable () -> Unit
) {
    // Selalu gunakan tema merah dan putih sesuai permintaan pengguna
    MaterialTheme(
        colorScheme = RedWhiteColorScheme,
        typography = WarungTypography,
        shapes = WarungShapes,
        content = content
    )
}

package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class WarungSemanticColors(
    val isDark: Boolean,
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val gold: Color,
    val goldContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val cardElevated: Color
)

val LocalWarungColors = staticCompositionLocalOf {
    WarungSemanticColors(
        isDark = false,
        income = HijauPemasukan,
        incomeContainer = HijauPemasukanLatar,
        expense = MerahPengeluaran,
        expenseContainer = MerahPengeluaranLatar,
        gold = EmasGelap,
        goldContainer = EmasLatar,
        heroStart = MaroonPrimary,
        heroEnd = MaroonGelap,
        cardElevated = PutihBersih
    )
}

private val LightFintechColorScheme = lightColorScheme(
    primary = MaroonPrimary,
    onPrimary = PutihBersih,
    primaryContainer = MaroonLembut,
    onPrimaryContainer = MaroonTinta,
    secondary = MaroonGelap,
    onSecondary = PutihBersih,
    secondaryContainer = PermukaanSekunder,
    onSecondaryContainer = TeksGelap,
    tertiary = EmasAksen,
    onTertiary = TeksGelap,
    tertiaryContainer = EmasLatar,
    onTertiaryContainer = EmasGelap,
    background = LatarPutihFintech,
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
    onErrorContainer = MaroonTinta
)

private val DarkFintechColorScheme = darkColorScheme(
    primary = DarkMaroonPrimary,
    onPrimary = PutihBersih,
    primaryContainer = DarkMaroonContainer,
    onPrimaryContainer = Color(0xFFFFD9E0),
    secondary = DarkGoldAccent,
    onSecondary = Color(0xFF281E00),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkTeksUtama,
    tertiary = DarkGoldAccent,
    onTertiary = Color(0xFF281E00),
    tertiaryContainer = DarkGoldContainer,
    onTertiaryContainer = DarkGoldAccent,
    background = DarkBackground,
    onBackground = DarkTeksUtama,
    surface = DarkSurface,
    onSurface = DarkTeksUtama,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTeksAbu,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = MerahPengeluaranDark,
    onError = Color(0xFF420808),
    errorContainer = MerahPengeluaranLatarDark,
    onErrorContainer = Color(0xFFFFDAD6)
)

private val WarungShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KasWarungTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkFintechColorScheme else LightFintechColorScheme
    val semanticColors = if (darkTheme) {
        WarungSemanticColors(
            isDark = true,
            income = HijauPemasukanDark,
            incomeContainer = HijauPemasukanLatarDark,
            expense = MerahPengeluaranDark,
            expenseContainer = MerahPengeluaranLatarDark,
            gold = DarkGoldAccent,
            goldContainer = DarkGoldContainer,
            heroStart = Color(0xFF6B0B24),
            heroEnd = Color(0xFF3E0413),
            cardElevated = DarkSurface
        )
    } else {
        WarungSemanticColors(
            isDark = false,
            income = HijauPemasukan,
            incomeContainer = HijauPemasukanLatar,
            expense = MerahPengeluaran,
            expenseContainer = MerahPengeluaranLatar,
            gold = EmasGelap,
            goldContainer = EmasLatar,
            heroStart = MaroonPrimary,
            heroEnd = MaroonGelap,
            cardElevated = PutihBersih
        )
    }

    CompositionLocalProvider(LocalWarungColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WarungTypography,
            shapes = WarungShapes,
            content = content
        )
    }
}

package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeSettings
import com.example.model.ThemeColorMath

@Immutable
data class WarungSemanticColors(
    val isDark: Boolean,
    val primaryDark: Color,
    val income: Color,
    val incomeText: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseText: Color,
    val expenseContainer: Color,
    val goldAccent: Color,
    val gold: Color,
    val goldContainer: Color,
    val warning: Color,
    val warningText: Color,
    val warningContainer: Color,
    val info: Color,
    val infoText: Color,
    val infoContainer: Color,
    val disabledCard: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val cardElevated: Color
)

val LocalWarungColors = staticCompositionLocalOf {
    WarungSemanticColors(
        isDark = false,
        primaryDark = WarungColorVars.LightPrimaryDark,
        income = WarungColorVars.LightIncome,
        incomeText = WarungColorVars.LightIncomeText,
        incomeContainer = WarungColorVars.LightIncomeContainer,
        expense = WarungColorVars.LightExpense,
        expenseText = WarungColorVars.LightExpenseText,
        expenseContainer = WarungColorVars.LightExpenseContainer,
        goldAccent = WarungColorVars.LightGoldAccent,
        gold = WarungColorVars.LightGoldText,
        goldContainer = WarungColorVars.LightGoldContainer,
        warning = WarungColorVars.LightWarning,
        warningText = WarungColorVars.LightWarningText,
        warningContainer = WarungColorVars.LightWarningContainer,
        info = WarungColorVars.LightInfo,
        infoText = WarungColorVars.LightInfoText,
        infoContainer = WarungColorVars.LightInfoContainer,
        disabledCard = WarungColorVars.LightDisabledCard,
        heroStart = WarungColorVars.LightPrimary,
        heroEnd = WarungColorVars.LightPrimaryDark,
        cardElevated = WarungColorVars.LightBackground
    )
}

val LocalLowPowerMode = staticCompositionLocalOf { false }

val LocalThemeSettings = staticCompositionLocalOf { AppThemeSettings.defaults() }

private val WarungShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun secondaryOutlinedColors(): ButtonColors = ButtonDefaults.outlinedButtonColors(
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.primary
)

@Composable
fun secondaryOutlinedBorder(enabled: Boolean = true): BorderStroke = BorderStroke(
    width = 1.dp,
    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
)

@Composable
fun KasWarungTheme(
    darkTheme: Boolean = false,
    lowPowerMode: Boolean = false,
    themeSettings: AppThemeSettings = AppThemeSettings.defaults(),
    content: @Composable () -> Unit
) {
    val computed = remember(darkTheme, themeSettings.safePrimaryHex, themeSettings.safeAccentHex) {
        val rawPrimary = ThemeColorMath.parseColor(themeSettings.safePrimaryHex, WarungColorVars.LightPrimary)
        val rawAccent = ThemeColorMath.parseColor(themeSettings.safeAccentHex, WarungColorVars.LightGoldAccent)

        // Di mode gelap, sedikit cerahkan warna utama bila terlalu gelap agar tetap terbaca
        val effectivePrimary = if (darkTheme && ThemeColorMath.relativeLuminance(rawPrimary) < 0.08) {
            ThemeColorMath.lighten(rawPrimary, 0.34f)
        } else if (darkTheme) {
            ThemeColorMath.lighten(rawPrimary, 0.14f)
        } else {
            rawPrimary
        }

        val primaryDark = ThemeColorMath.darken(effectivePrimary, if (darkTheme) 0.35f else 0.28f)
        val primarySoft = ThemeColorMath.softContainer(effectivePrimary, darkTheme)
        val onPrimary = ThemeColorMath.pickOnColor(effectivePrimary)
        val primaryInk = if (darkTheme) ThemeColorMath.lighten(effectivePrimary, 0.78f) else ThemeColorMath.darken(rawPrimary, 0.45f)

        val effectiveAccent = if (darkTheme) ThemeColorMath.lighten(rawAccent, 0.08f) else rawAccent
        val accentText = if (darkTheme) {
            ThemeColorMath.lighten(rawAccent, 0.18f)
        } else {
            if (ThemeColorMath.relativeLuminance(rawAccent) > 0.35) ThemeColorMath.darken(rawAccent, 0.42f) else rawAccent
        }
        val accentContainer = ThemeColorMath.softContainer(rawAccent, darkTheme)
        val onAccent = ThemeColorMath.pickOnColor(effectiveAccent)

        // Warna pemasukan (hijau daun) & pengeluaran (terakota) TIDAK PERNAH ikut berubah
        val scheme = if (darkTheme) {
            darkColorScheme(
                primary = effectivePrimary,
                onPrimary = onPrimary,
                primaryContainer = primarySoft,
                onPrimaryContainer = primaryInk,
                secondary = primaryDark,
                onSecondary = ThemeColorMath.pickOnColor(primaryDark),
                secondaryContainer = WarungColorVars.DarkSurfaceVariant,
                onSecondaryContainer = WarungColorVars.DarkTextPrimary,
                tertiary = effectiveAccent,
                onTertiary = onAccent,
                tertiaryContainer = accentContainer,
                onTertiaryContainer = accentText,
                background = WarungColorVars.DarkBackground,
                onBackground = WarungColorVars.DarkTextPrimary,
                surface = WarungColorVars.DarkCard,
                onSurface = WarungColorVars.DarkTextPrimary,
                surfaceVariant = WarungColorVars.DarkSurfaceVariant,
                onSurfaceVariant = WarungColorVars.DarkTextSecondary,
                outline = WarungColorVars.DarkDivider,
                outlineVariant = WarungColorVars.DarkDivider,
                error = WarungColorVars.DarkExpense,
                onError = WarungColorVars.DarkBackground,
                errorContainer = WarungColorVars.DarkExpenseContainer,
                onErrorContainer = WarungColorVars.DarkTextPrimary
            )
        } else {
            lightColorScheme(
                primary = effectivePrimary,
                onPrimary = onPrimary,
                primaryContainer = primarySoft,
                onPrimaryContainer = primaryInk,
                secondary = primaryDark,
                onSecondary = ThemeColorMath.pickOnColor(primaryDark),
                secondaryContainer = WarungColorVars.LightSurfaceVariant,
                onSecondaryContainer = WarungColorVars.LightTextPrimary,
                tertiary = effectiveAccent,
                onTertiary = onAccent,
                tertiaryContainer = accentContainer,
                onTertiaryContainer = accentText,
                background = WarungColorVars.LightBackground,
                onBackground = WarungColorVars.LightTextPrimary,
                surface = WarungColorVars.LightCard,
                onSurface = WarungColorVars.LightTextPrimary,
                surfaceVariant = WarungColorVars.LightSurfaceVariant,
                onSurfaceVariant = WarungColorVars.LightTextSecondary,
                outline = WarungColorVars.LightDivider,
                outlineVariant = WarungColorVars.LightDivider,
                error = WarungColorVars.LightExpense,
                onError = WarungColorVars.LightCard,
                errorContainer = WarungColorVars.LightExpenseContainer,
                onErrorContainer = WarungColorVars.LightExpenseText
            )
        }

        val semantic = if (darkTheme) {
            WarungSemanticColors(
                isDark = true,
                primaryDark = primaryDark,
                income = WarungColorVars.DarkIncome,
                incomeText = WarungColorVars.DarkIncome,
                incomeContainer = WarungColorVars.DarkIncomeContainer,
                expense = WarungColorVars.DarkExpense,
                expenseText = WarungColorVars.DarkExpense,
                expenseContainer = WarungColorVars.DarkExpenseContainer,
                goldAccent = effectiveAccent,
                gold = accentText,
                goldContainer = accentContainer,
                warning = WarungColorVars.DarkWarning,
                warningText = WarungColorVars.DarkWarning,
                warningContainer = WarungColorVars.DarkWarningContainer,
                info = WarungColorVars.DarkInfo,
                infoText = WarungColorVars.DarkInfo,
                infoContainer = WarungColorVars.DarkInfoContainer,
                disabledCard = WarungColorVars.DarkDisabledCard,
                heroStart = primaryDark,
                heroEnd = ThemeColorMath.darken(rawPrimary, 0.50f),
                cardElevated = WarungColorVars.DarkSurfaceVariant
            )
        } else {
            WarungSemanticColors(
                isDark = false,
                primaryDark = primaryDark,
                income = WarungColorVars.LightIncome,
                incomeText = WarungColorVars.LightIncomeText,
                incomeContainer = WarungColorVars.LightIncomeContainer,
                expense = WarungColorVars.LightExpense,
                expenseText = WarungColorVars.LightExpenseText,
                expenseContainer = WarungColorVars.LightExpenseContainer,
                goldAccent = effectiveAccent,
                gold = accentText,
                goldContainer = accentContainer,
                warning = WarungColorVars.LightWarning,
                warningText = WarungColorVars.LightWarningText,
                warningContainer = WarungColorVars.LightWarningContainer,
                info = WarungColorVars.LightInfo,
                infoText = WarungColorVars.LightInfoText,
                infoContainer = WarungColorVars.LightInfoContainer,
                disabledCard = WarungColorVars.LightDisabledCard,
                heroStart = effectivePrimary,
                heroEnd = primaryDark,
                cardElevated = WarungColorVars.LightBackground
            )
        }

        scheme to semantic
    }

    CompositionLocalProvider(
        LocalWarungColors provides computed.second,
        LocalLowPowerMode provides lowPowerMode,
        LocalThemeSettings provides themeSettings
    ) {
        MaterialTheme(
            colorScheme = computed.first,
            typography = WarungTypography,
            shapes = WarungShapes,
            content = content
        )
    }
}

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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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

private val LightWarmColorScheme = lightColorScheme(
    primary = WarungColorVars.LightPrimary,
    onPrimary = WarungColorVars.LightCard,
    primaryContainer = WarungColorVars.LightPrimarySoft,
    onPrimaryContainer = WarungColorVars.LightPrimaryInk,
    secondary = WarungColorVars.LightPrimaryDark,
    onSecondary = WarungColorVars.LightCard,
    secondaryContainer = WarungColorVars.LightSurfaceVariant,
    onSecondaryContainer = WarungColorVars.LightTextPrimary,
    tertiary = WarungColorVars.LightGoldAccent,
    onTertiary = WarungColorVars.LightTextPrimary,
    tertiaryContainer = WarungColorVars.LightGoldContainer,
    onTertiaryContainer = WarungColorVars.LightGoldText,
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

private val DarkWarmColorScheme = darkColorScheme(
    primary = WarungColorVars.DarkPrimary,
    onPrimary = WarungColorVars.LightCard,
    primaryContainer = WarungColorVars.DarkPrimaryContainer,
    onPrimaryContainer = WarungColorVars.DarkPrimaryInk,
    secondary = WarungColorVars.DarkGoldAccent,
    onSecondary = WarungColorVars.DarkBackground,
    secondaryContainer = WarungColorVars.DarkSurfaceVariant,
    onSecondaryContainer = WarungColorVars.DarkTextPrimary,
    tertiary = WarungColorVars.DarkGoldAccent,
    onTertiary = WarungColorVars.DarkBackground,
    tertiaryContainer = WarungColorVars.DarkGoldContainer,
    onTertiaryContainer = WarungColorVars.DarkGoldAccent,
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

val LocalLowPowerMode = staticCompositionLocalOf { false }

@Composable
fun KasWarungTheme(
    darkTheme: Boolean = false,
    lowPowerMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkWarmColorScheme else LightWarmColorScheme
    val semanticColors = if (darkTheme) {
        WarungSemanticColors(
            isDark = true,
            primaryDark = WarungColorVars.DarkPrimaryDark,
            income = WarungColorVars.DarkIncome,
            incomeText = WarungColorVars.DarkIncome,
            incomeContainer = WarungColorVars.DarkIncomeContainer,
            expense = WarungColorVars.DarkExpense,
            expenseText = WarungColorVars.DarkExpense,
            expenseContainer = WarungColorVars.DarkExpenseContainer,
            goldAccent = WarungColorVars.DarkGoldAccent,
            gold = WarungColorVars.DarkGoldAccent,
            goldContainer = WarungColorVars.DarkGoldContainer,
            warning = WarungColorVars.DarkWarning,
            warningText = WarungColorVars.DarkWarning,
            warningContainer = WarungColorVars.DarkWarningContainer,
            info = WarungColorVars.DarkInfo,
            infoText = WarungColorVars.DarkInfo,
            infoContainer = WarungColorVars.DarkInfoContainer,
            disabledCard = WarungColorVars.DarkDisabledCard,
            heroStart = WarungColorVars.DarkPrimaryDark,
            heroEnd = Color(0xFF6B1C19),
            cardElevated = WarungColorVars.DarkSurfaceVariant
        )
    } else {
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

    CompositionLocalProvider(
        LocalWarungColors provides semanticColors,
        LocalLowPowerMode provides lowPowerMode
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = WarungTypography,
            shapes = WarungShapes,
            content = content
        )
    }
}

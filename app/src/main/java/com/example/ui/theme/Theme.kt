package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ExamForgeLightScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = Color.White,
    primaryContainer = DeepNavyContainer,
    onPrimaryContainer = Color.White,
    secondary = AcademicTeal,
    onSecondary = Color.White,
    secondaryContainer = AcademicTealSoft,
    onSecondaryContainer = DeepNavy,
    tertiary = BurnishedGold,
    onTertiary = DeepNavyDark,
    tertiaryContainer = BurnishedGoldSoft,
    onTertiaryContainer = DeepNavy,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorSoft,
    onErrorContainer = StatusError,
)

private val ExamForgeDarkScheme = darkColorScheme(
    primary = BurnishedGold,
    onPrimary = DeepNavyDark,
    primaryContainer = DeepNavyElevated,
    onPrimaryContainer = DarkOnSurface,
    secondary = AcademicTeal,
    onSecondary = Color.White,
    secondaryContainer = AcademicTealContainerDark,
    onSecondaryContainer = AcademicTealSoft,
    tertiary = BurnishedGold,
    onTertiary = DeepNavyDark,
    tertiaryContainer = BurnishedGoldContainerDark,
    onTertiaryContainer = BurnishedGoldSoft,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = Color(0xFFF27E8A),
    onError = DeepNavyDark,
    errorContainer = StatusErrorDark,
    onErrorContainer = StatusErrorSoft,
)

val ExamForgeShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun ExamForgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ExamForgeDarkScheme else ExamForgeLightScheme
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ExamForgeTypography,
            shapes = ExamForgeShapes,
            content = content,
        )
    }
}

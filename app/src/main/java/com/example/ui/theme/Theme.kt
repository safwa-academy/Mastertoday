package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = OnCobaltContainerLight,
    secondary = CobaltDark,
    onSecondary = Color.White,
    secondaryContainer = SurfaceSubtleLight,
    onSecondaryContainer = InkPrimary,
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = Color(0xFF065F46),
    background = ChalkBackground,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceSubtleLight,
    onSurfaceVariant = InkSecondary,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = RoseDanger,
    onError = Color.White,
    errorContainer = RoseContainerLight,
    onErrorContainer = Color(0xFF9F1239)
)

private val DarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = Color(0xFF0B1948),
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = OnCobaltContainerDark,
    secondary = CobaltLight,
    onSecondary = Color.White,
    secondaryContainer = SlateSurfaceElevated,
    onSecondaryContainer = DarkInkPrimary,
    tertiary = EmeraldOnDark,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = EmeraldOnDark,
    background = MidnightBackground,
    onBackground = DarkInkPrimary,
    surface = SlateSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = DarkInkSecondary,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = RoseOnDark,
    onError = Color(0xFF4C0519),
    errorContainer = RoseContainerDark,
    onErrorContainer = RoseOnDark
)

val UniMasterShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class SemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val violet: Color,
    val violetContainer: Color,
    val isDark: Boolean
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        success = EmeraldSuccess,
        successContainer = EmeraldContainerLight,
        warning = AmberWarning,
        warningContainer = AmberContainerLight,
        danger = RoseDanger,
        dangerContainer = RoseContainerLight,
        violet = VioletAccent,
        violetContainer = VioletContainerLight,
        isDark = false
    )
}

@Composable
fun UniMasterTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        SemanticColors(
            success = EmeraldOnDark,
            successContainer = EmeraldContainerDark,
            warning = AmberOnDark,
            warningContainer = AmberContainerDark,
            danger = RoseOnDark,
            dangerContainer = RoseContainerDark,
            violet = VioletOnDark,
            violetContainer = VioletContainerDark,
            isDark = true
        )
    } else {
        SemanticColors(
            success = EmeraldSuccess,
            successContainer = EmeraldContainerLight,
            warning = AmberWarning,
            warningContainer = AmberContainerLight,
            danger = RoseDanger,
            dangerContainer = RoseContainerLight,
            violet = VioletAccent,
            violetContainer = VioletContainerLight,
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = UniMasterTypography,
            shapes = UniMasterShapes,
            content = content
        )
    }
}

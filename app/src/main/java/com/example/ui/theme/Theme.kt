package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val JubaDarkColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = NavyDeep,
    primaryContainer = CyanSoftContainer,
    onPrimaryContainer = CyanMint,
    secondary = CyanMint,
    onSecondary = NavyDeep,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldSuccess,
    tertiary = AmberAlert,
    onTertiary = NavyDeep,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberAlert,
    background = NavyDeep,
    onBackground = TextPure,
    surface = NavySurface,
    onSurface = TextPure,
    surfaceVariant = NavyElevated,
    onSurfaceVariant = TextSecondary,
    outline = NavyOutline,
    outlineVariant = NavyVoid,
    error = RedCritical,
    onError = TextPure,
    errorContainer = RedContainer,
    onErrorContainer = RedCritical
)

val JubaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JubaOsTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = JubaDarkColorScheme,
            typography = Typography,
            shapes = JubaShapes,
            content = content
        )
    }
}

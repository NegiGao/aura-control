package tech.devline.scropy_ui.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val AuraDarkColorScheme = darkColorScheme(
    primary = AuraCyanDark,
    onPrimary = AuraOnCyanDark,
    primaryContainer = AuraCyanContainerDark,
    onPrimaryContainer = AuraOnCyanContainerDark,
    secondary = AuraSlateDark,
    onSecondary = AuraOnSlateDark,
    secondaryContainer = AuraSlateContainerDark,
    onSecondaryContainer = AuraOnSlateContainerDark,
    tertiary = AuraAmberDark,
    tertiaryContainer = AuraAmberContainerDark,
    onTertiaryContainer = AuraOnAmberContainerDark,
    background = AuraCanvasDark,
    onBackground = AuraInkDark,
    surface = AuraSurfaceDark,
    onSurface = AuraInkDark,
    surfaceVariant = AuraSurfaceVariantDark,
    onSurfaceVariant = AuraInkMutedDark,
    surfaceContainer = AuraSurfaceContainerDark,
    surfaceContainerHigh = AuraSurfaceContainerHighDark,
    outline = AuraOutlineDark,
    outlineVariant = AuraOutlineVariantDark,
    error = AuraErrorDark,
)

private val AuraLightColorScheme = lightColorScheme(
    primary = AuraCyanLight,
    onPrimary = AuraOnCyanLight,
    primaryContainer = AuraCyanContainerLight,
    onPrimaryContainer = AuraOnCyanContainerLight,
    secondary = AuraSlateLight,
    onSecondary = AuraOnSlateLight,
    secondaryContainer = AuraSlateContainerLight,
    onSecondaryContainer = AuraOnSlateContainerLight,
    tertiary = AuraAmberLight,
    tertiaryContainer = AuraAmberContainerLight,
    onTertiaryContainer = AuraOnAmberContainerLight,
    background = AuraCanvasLight,
    onBackground = AuraInkLight,
    surface = AuraSurfaceLight,
    onSurface = AuraInkLight,
    surfaceVariant = AuraSurfaceVariantLight,
    onSurfaceVariant = AuraInkMutedLight,
    surfaceContainer = AuraSurfaceContainerLight,
    surfaceContainerHigh = AuraSurfaceContainerHighLight,
    outline = AuraOutlineLight,
    outlineVariant = AuraOutlineVariantLight,
    error = AuraErrorLight,
)

private val AuraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun ScropyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> AuraDarkColorScheme
        else -> AuraLightColorScheme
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

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AuraShapes,
        content = content
    )
}

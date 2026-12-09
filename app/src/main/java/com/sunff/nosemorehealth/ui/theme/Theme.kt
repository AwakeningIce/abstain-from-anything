package com.sunff.nosemorehealth.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// 这个 app 只有一种观感：深色。
// 高危时段在睡前，浅色屏刺眼；也不用动态取色，取色会让配色随壁纸漂移。
private val NsmhColors = darkColorScheme(
    primary = Mist,
    onPrimary = Ink0,
    primaryContainer = Ink3,
    onPrimaryContainer = Mist,
    inversePrimary = MistDim,
    secondary = Fade,
    onSecondary = Ink0,
    secondaryContainer = Ink2,
    onSecondaryContainer = Paper,
    tertiary = MistDim,
    onTertiary = Ink0,
    tertiaryContainer = Ink2,
    onTertiaryContainer = Mist,
    background = Ink0,
    onBackground = Paper,
    surface = Ink0,
    onSurface = Paper,
    surfaceVariant = Ink2,
    onSurfaceVariant = Fade,
    surfaceContainerLowest = Ink0,
    surfaceContainerLow = Ink1,
    surfaceContainer = Ink1,
    surfaceContainerHigh = Ink2,
    surfaceContainerHighest = Ink3,
    surfaceDim = Ink0,
    surfaceBright = Ink2,
    inverseSurface = Paper,
    inverseOnSurface = Ink0,
    outline = MistDim,
    outlineVariant = Ink2,
    error = Scar,
    onError = Paper,
    errorContainer = Ink2,
    onErrorContainer = Paper,
    scrim = Ink0
)

@Composable
fun NoSeMoreHealthTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NsmhColors,
        typography = Typography,
        content = content
    )
}

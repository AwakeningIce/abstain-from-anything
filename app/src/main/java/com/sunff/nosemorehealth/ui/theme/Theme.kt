package com.sunff.nosemorehealth.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * 这个 app 只有深色一种观感：高危时段在睡前，浅色屏刺眼。
 *
 * 底色是**纯黑**（#000000，OLED 上像素直接不发光），卡片与容器靠灰阶分层。
 * 强调色优先用系统壁纸取色（Android 12+ 的 Material You），
 * 取不到时退回下面这套低饱和墨绿。
 */
private val FallbackColors = darkColorScheme(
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

/**
 * 把任何一套深色方案压到 OLED 黑上。
 *
 * 只动"面"这四个：background / surface / surfaceContainerLowest / surfaceDim。
 * 卡片用的 surfaceContainer* 系列**故意不压黑** —— 全压成 #000 之后，
 * 卡片和页面背景就分不出来，界面会塌成一块黑板。
 *
 * scrim 也压黑：遮罩用纯黑，比半透明深灰更干净。
 */
private fun ColorScheme.onOled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceDim = Color.Black,
    scrim = Color.Black
)

/**
 * 取色规则：
 *
 * - Android 12（API 31）以上：跟着系统壁纸取色。换壁纸，按钮和高亮跟着换。
 * - 更低版本：用 [FallbackColors]（墨绿）。minSdk 是 26，这条兜底不是可选项。
 *
 * 两种来源都会过一遍 [onOled]，所以不管壁纸是什么颜色，底色恒为纯黑。
 */
@Composable
fun NoSeMoreHealthTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        FallbackColors
    }

    MaterialTheme(
        colorScheme = base.onOled(),
        typography = Typography,
        content = content
    )
}

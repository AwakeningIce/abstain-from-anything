package com.sunff.nosemorehealth.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import top.yukonga.miuix.kmp.theme.Colors

/**
 * miuix 的 [Colors] → Material 3 的 [ColorScheme]。
 *
 * 用途：迁移期间两套主题同时活着。miuix 组件读 `MiuixTheme.colorScheme`，
 * 尚未迁移的屏仍然读 `MaterialTheme.colorScheme`。把后者从前者派生出来，
 * 颜色就只有一个来源——不会出现一屏墨绿、一屏 Monet 的自相矛盾。
 *
 * ## 语义对位（这一步错了整屏颜色就偏）
 *
 * miuix 的深色里 `surface` 是纯黑、`background` 是 #242424。名字几乎一样但意思不同：
 * miuix 的 `Scaffold` / `NavigationBar` / `TopAppBar` 全部用 `surface` 当容器色，
 * 而 `background` 在 `basic/` 里**一次都没被用作容器**（它只当文字底，走 `onBackground`）。
 *
 * 所以：
 * - M3 `background`（页面底）← miuix **`surface`**，不是 miuix 的 `background`
 * - M3 `surface`（容器/卡片面）← miuix `surface`
 * - miuix `background`(#242424) 在这里**不占槽位**，直接丢弃
 *
 * 这样换完之后页面底仍然是纯黑，卡片仍然是 #242424 —— 与 v1.1.2 的层次一致，
 * 变的只有强调色。
 *
 * ## 哪些是近似
 *
 * M3 有 5 档 surface 容器，miuix 只有 3 档（container / High / Highest）。
 * 缺的两档按"最暗的贴 surface、最亮的贴 Highest"补齐。因为 M3 只是过渡期用，
 * 逐屏迁到 miuix 组件后这些槽位的引用会一点点减少，不值得为它做插值。
 */
internal fun Colors.toMaterial3(): ColorScheme = darkColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primaryContainer,
    onPrimaryContainer = onPrimaryContainer,
    // miuix 没有独立的 inversePrimary，用 primaryVariant —— 它是 primary 的邻近变体，
    // 在反色场景（snackbar、反色按钮）里最接近。
    inversePrimary = primaryVariant,

    secondary = secondary,
    onSecondary = onSecondary,
    secondaryContainer = secondaryContainer,
    onSecondaryContainer = onSecondaryContainer,

    // miuix 没有 M3 的 tertiary 槽。用 secondaryVariant 顶上：
    // 它同样是一个"比 secondary 更弱的强调色"，语义最近。
    tertiary = secondaryVariant,
    onTertiary = onSecondaryVariant,
    tertiaryContainer = tertiaryContainer,
    onTertiaryContainer = onTertiaryContainer,

    background = surface,
    onBackground = onSurface,

    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surfaceVariant,
    // miuix 的 surfaceVariant 是底色，onSurfaceSecondary 才是画在它上面的次级文字。
    onSurfaceVariant = onSurfaceSecondary,
    surfaceTint = primary,

    inverseSurface = onBackground,
    inverseOnSurface = background,

    error = error,
    onError = onError,
    errorContainer = errorContainer,
    onErrorContainer = onErrorContainer,

    outline = outline,
    outlineVariant = dividerLine,
    // miuix 的 windowDimming 就是它的遮罩色（Dialog / Dropdown / BottomSheet 用）。
    scrim = windowDimming,

    // —— 下面五档是近似，见文件头「哪些是近似」——
    surfaceDim = surface,
    surfaceBright = surfaceContainerHighest,
    surfaceContainerLowest = surface,
    surfaceContainerLow = surfaceContainer,
    surfaceContainer = surfaceContainer,
    surfaceContainerHigh = surfaceContainerHigh,
    surfaceContainerHighest = surfaceContainerHighest
)

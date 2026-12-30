package com.sunff.nosemorehealth.ui.theme

import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.material.LocalMaterialNoneEnabled
import com.haooz.nexioui.material.LocalUseFakeProgressiveBlur
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.navigationback.LocalNexioPredictiveBackEnabled
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioTextStyles
import com.haooz.nexioui.theme.NexioTheme

/**
 * 全局主题：只整体替换 token，不在控件上逐个传颜色（NexioUI 手册 §12.1）。
 *
 * NexioTheme 在根上注入 `LocalOverscrollFactory provides NexioOverscrollFactory`，
 * 因此全仓每一个 `verticalScroll` / `LazyColumn` 都自动获得同一套弹簧越界回弹；
 * 页面只需用 `scrollEdge(..., overscroll = false)` 上报滚动位置驱动顶栏折叠，
 * 不要在各页再叠 `overScrollVertical()` 或打开 `scrollEdge` 自带引擎，避免多重回弹。
 *
 * 这个 app 只有深色一种观感：高危时段在睡前，浅色屏刺眼，页面底恒为纯黑。
 * 强调色不用系统 Monet —— 只从几套低饱和中性色预设里选，
 * 而 NexioUI 的 `isDynamicColor = false` 正是为这种固定色板准备的。
 *
 * @param accentIndex 当前强调色预设索引，来自设置页的色调选择器。
 */
@Composable
fun NoSeMoreHealthTheme(
    accentIndex: Int = 0,
    content: @Composable () -> Unit
) {
    val accent = AccentPresets[accentIndex.coerceIn(0, AccentPresets.lastIndex)]
    val colorScheme = remember(accent) {
        NexioDarkColorScheme.copy(
            background = Ink0,
            surface = Ink0,
            primary = accent.primary,
            onPrimary = Ink0,
            primaryContainer = Ink3,
            onPrimaryContainer = Paper,
            secondary = accent.dim,
            onSecondary = Ink0,
            secondaryVariant = accent.dim,
            onSurface = Paper,
            onBackground = Paper,
            onSurfaceVariant = Fade,
            onSurfaceVariantSummary = Fade,
            onSurfaceVariantActions = accent.primary,
            surfaceVariant = Ink1,
            surfaceContainer = Ink1,
            surfaceContainerHigh = Ink2,
            surfaceContainerHighest = Ink3,
            onSurfaceContainer = Paper,
            onSurfaceContainerHigh = Paper,
            onSurfaceContainerHighest = Paper,
            outline = accent.dim,
            error = Scar,
            // 以下令牌若沿用库默认会露出蓝色（disabled/tertiary/slider）与亮灰
            // （secondaryContainer，TextField 底色），整体按当前预设派生。
            onSecondaryVariant = Paper,
            disabledSecondaryVariant = accent.disabledNeutral,
            secondaryContainer = Ink2,
            onSecondaryContainer = Fade,
            tertiaryContainer = Ink3,
            onTertiaryContainer = accent.primary,
            onSurfaceSecondary = OnSurfaceSecondary,
            disabledPrimarySlider = accent.dim.copy(alpha = 0.45f),
            disabledPrimaryButton = accent.disabledButton,
            disabledOnPrimaryButton = accent.disabledOnButton,
            disabledSecondary = accent.disabledNeutral,
            disabledOnPrimary = accent.disabledOnButton,
            disabledOnSurface = accent.disabledOnNeutral,
            disabledOnSecondaryVariant = accent.disabledOnNeutral,
            sliderBackground = accent.dim.copy(alpha = 0.15f),
            sliderKeyPoint = accent.dim.copy(alpha = 0.30f),
            sliderKeyPointForeground = accent.primary
        )
    }
    CompositionLocalProvider(
        LocalAccent provides accent,
        LocalMaterialNoneEnabled provides NexioMaterial.isNone(),
        // 手册 §2.2：关掉系统预测返回与实时渐进模糊，统一用省电且更细腻的假渐进模糊。
        LocalNexioPredictiveBackEnabled provides false,
        LocalUseFakeProgressiveBlur provides true
    ) {
        NexioTheme(
            isDark = true,
            colorScheme = colorScheme,
            textStyles = AppTextStyles,
            isDynamicColor = false,
            content = content
        )
    }
}

/** 材质档：与 NexioUI gallery 保持一致，顺序即 SegmentedControl 的选项顺序。 */
val MaterialLevels: List<NexioMaterialLevel> = listOf(
    NexioMaterialLevel.Soft,
    NexioMaterialLevel.Liquid,
    NexioMaterialLevel.Frosted,
    NexioMaterialLevel.None
)
val MaterialLevelLabels: List<String> = listOf("柔光", "液态", "磨砂", "无")

/**
 * 中文行高统一收在这里，业务页只选档位、不再逐个写 fontSize / lineHeight
 * （NexioUI 手册 §2.2：字号从 NexioTheme.textStyles 取，同页最多三档）。
 * 行高按中文字符实测留足上下呼吸：小字不低于 1.5 倍，标题收在 1.3 倍左右。
 */
/** 红线 7：所有文本档位统一开 tnum 等宽数字，版本号 / 时间 / 统计数字跳动时不抖。 */
private fun tnum(style: TextStyle): TextStyle =
    style.copy(fontFeatureSettings = "tnum")

val AppTextStyles = NexioTextStyles(
    main = tnum(TextStyle(fontSize = 17.sp, lineHeight = 26.sp)),
    paragraph = tnum(TextStyle(fontSize = 17.sp, lineHeight = 28.sp)),
    body1 = tnum(TextStyle(fontSize = 16.sp, lineHeight = 24.sp)),
    body2 = tnum(TextStyle(fontSize = 14.sp, lineHeight = 21.sp)),
    button = tnum(TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)),
    footnote1 = tnum(TextStyle(fontSize = 13.sp, lineHeight = 20.sp)),
    footnote2 = tnum(TextStyle(fontSize = 12.sp, lineHeight = 18.sp)),
    headline1 = tnum(TextStyle(fontSize = 17.sp, lineHeight = 24.sp)),
    headline2 = tnum(TextStyle(fontSize = 16.sp, lineHeight = 23.sp)),
    subtitle = tnum(TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)),
    title1 = tnum(TextStyle(fontSize = 32.sp, lineHeight = 40.sp)),
    title2 = tnum(TextStyle(fontSize = 24.sp, lineHeight = 32.sp)),
    title3 = tnum(TextStyle(fontSize = 20.sp, lineHeight = 27.sp)),
    title4 = tnum(TextStyle(fontSize = 18.sp, lineHeight = 25.sp))
)

/** 眉批（「当前周期」「读一条」等）：字距统一在这里，业务页不再散落 letterSpacing。 */
val KickerStyle = AppTextStyles.footnote1.copy(letterSpacing = 3.sp)

/** 卡片与页面节奏：全部对齐 NexioUI 手册 §2.3（手机水平 16dp、卡片间距 12dp）。 */
val PageHorizontalPadding = 16.dp
val AppCardSpacing = 12.dp
val AppCardPadding = PaddingValues(18.dp)

/**
 * 按钮尺寸：主操作与弹层提交按钮等高；标题栏槽按钮固定宽度，高度随库内最小高度自然排，
 * 避免锁死高度在实机字体缩放时裁掉文字下缘。
 */
val PrimaryActionHeight = 52.dp
val SlotButtonWidth = 96.dp
val SlotWideButtonWidth = 144.dp

/**
 * 主 tab 与统计页分段切换共用的动画规格：临界阻尼，无过冲、无回弹。
 *
 * 此前 ζ=0.75 的欠阻尼弹簧会让页面横移越过目标再弹回，切页时能明显看到回弹；
 * 改为 ζ=1f 临界阻尼，保留平滑起止但完全不越过目标。
 */
val PageSwitchSpring = spring<Float>(
    dampingRatio = 1f,
    stiffness = 260f,
    visibilityThreshold = 0.0005f
)

/** 首页那颗不计天数的超大数字：Times New Roman 粗体、略扁，其余文字一律系统默认字体。 */
val HeroNumber = TextStyle(
    fontFamily = FontFamily(Font(DeviceFontFamilyName("Times New Roman"), FontWeight.Bold)),
    fontSize = 72.sp,
    lineHeight = 76.sp,
    letterSpacing = (-2).sp,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum"
)

/** 救援页十分钟倒计时：tnum 等宽数字，秒数跳动时整行不抖。 */
val CountdownStyle = TextStyle(
    fontSize = 44.sp,
    fontWeight = FontWeight.Light,
    fontFeatureSettings = "tnum"
)

/** 救援页长句文案：24sp 中文按默认行高会挤成一团，放到 36sp 才读得下去。 */
val QuoteStyle = AppTextStyles.title2.copy(lineHeight = 36.sp)

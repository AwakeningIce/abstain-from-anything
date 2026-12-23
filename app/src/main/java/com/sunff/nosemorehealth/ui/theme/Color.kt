package com.sunff.nosemorehealth.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 中性冷静的强调色预设。低饱和、偏冷、不刺激，用来压住冲动而不是唤起它；
 * 刻意避开红色与高饱和暖色，破戒标记仍用中性暗灰。
 *
 * 只给预设，不开放自由调色：全站强调色与派生色统一由 [LocalAccent] 下发。
 */
enum class AccentPreset(
    val label: String,
    val primary: Color,
    val dim: Color,
    val disabledButton: Color,
    val disabledOnButton: Color,
    val disabledNeutral: Color,
    val disabledOnNeutral: Color
) {
    MIST(
        label = "墨绿",
        primary = Color(0xFF9BB3A6),
        dim = Color(0xFF5E7A6B),
        disabledButton = Color(0xFF26332C),
        disabledOnButton = Color(0xFF6E7E74),
        disabledNeutral = Color(0xFF272D29),
        disabledOnNeutral = Color(0xFF69726D)
    ),
    SLATE(
        label = "雾蓝",
        primary = Color(0xFF96AEC0),
        dim = Color(0xFF5B7488),
        disabledButton = Color(0xFF253038),
        disabledOnButton = Color(0xFF6D7F8E),
        disabledNeutral = Color(0xFF272D32),
        disabledOnNeutral = Color(0xFF6A747B)
    ),
    GRAPHITE(
        label = "石墨",
        primary = Color(0xFFA5A9A8),
        dim = Color(0xFF6D7371),
        disabledButton = Color(0xFF2C2F2E),
        disabledOnButton = Color(0xFF767C7A),
        disabledNeutral = Color(0xFF2B2E2D),
        disabledOnNeutral = Color(0xFF6E7472)
    ),
    DUSK(
        label = "灰紫",
        primary = Color(0xFFA69EB8),
        dim = Color(0xFF6C6480),
        disabledButton = Color(0xFF2D2A34),
        disabledOnButton = Color(0xFF7C748C),
        disabledNeutral = Color(0xFF2C2A30),
        disabledOnNeutral = Color(0xFF73707A)
    )
}

val AccentPresets: List<AccentPreset> = AccentPreset.entries
val AccentLabels: List<String> = AccentPresets.map { it.label }

val LocalAccent = compositionLocalOf { AccentPreset.MIST }

// 深色底 + 低饱和中性色。背景恒为纯黑，OLED 像素不点亮；卡片与页面底靠深灰分层。
val Ink0 = Color(0xFF000000)      // 背景
val Ink1 = Color(0xFF171A18)      // 卡片
val Ink2 = Color(0xFF212623)      // 次级容器
val Ink3 = Color(0xFF2A302C)      // 最高层容器 / 选中底
val Paper = Color(0xFFE6EAE7)     // 主文字
val Fade = Color(0xFF7C8481)      // 次级文字
val Scar = Color(0xFF4A4A4A)      // 破戒标记
val Void = Color(0xFF1C1F1D)      // 未确认 / 空

// 所有强调色都从 LocalAccent 取，业务代码照旧写名字，切换预设即全站生效。
val Mist: Color
    @Composable get() = LocalAccent.current.primary
val MistDim: Color
    @Composable get() = LocalAccent.current.dim

// 语义派生色：与上面这套固定深色色板配套，统一收在主题层，
// 业务代码只引用名字，不写散落的 .copy(alpha = …)（NexioUI 手册 §14.10）。
val CellClean: Color
    @Composable get() = Mist.copy(alpha = 0.55f)
val CellUnconfirmed: Color
    @Composable get() = MistDim.copy(alpha = 0.55f)
val HeatEmpty: Color
    @Composable get() = MistDim.copy(alpha = 0.35f)

/** 星期 × 小时：按样本权重从弱到强，仍是主题主色的一档透明度。 */
@Composable
fun heatColor(ratio: Float): Color = Mist.copy(alpha = 0.16f + 0.74f * ratio.coerceIn(0f, 1f))

val BreathFill: Color
    @Composable get() = Mist.copy(alpha = 0.09f)
val BreathRing: Color
    @Composable get() = Mist.copy(alpha = 0.42f)
val BarTrack: Color
    @Composable get() = MistDim.copy(alpha = 0.6f)

// 主题色板补齐：NexioDarkColorScheme 里未覆写的 disabled / tertiary / slider / 输入框
// 容器令牌默认是蓝色系与亮灰，不在控件上逐处改色，统一按当前预设派生。
val OnSurfaceSecondary = Paper.copy(alpha = 0.8f)
val DisabledButton: Color
    @Composable get() = LocalAccent.current.disabledButton
val DisabledOnButton: Color
    @Composable get() = LocalAccent.current.disabledOnButton
val DisabledNeutral: Color
    @Composable get() = LocalAccent.current.disabledNeutral
val DisabledOnNeutral: Color
    @Composable get() = LocalAccent.current.disabledOnNeutral
val SliderBackground: Color
    @Composable get() = MistDim.copy(alpha = 0.15f)
val DisabledPrimarySlider: Color
    @Composable get() = MistDim.copy(alpha = 0.45f)
val SliderKeyPoint: Color
    @Composable get() = MistDim.copy(alpha = 0.30f)

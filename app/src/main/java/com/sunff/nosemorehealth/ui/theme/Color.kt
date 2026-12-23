package com.sunff.nosemorehealth.ui.theme

import androidx.compose.ui.graphics.Color

// 深色底 + 低饱和墨绿。刻意避开红色警示：
// 破戒用中性暗灰，让"如实记录"在视觉上不带惩罚性。
val Ink0 = Color(0xFF000000)      // 背景（OLED 纯黑：这些像素真的不发光）
val Ink1 = Color(0xFF171A18)      // 卡片
val Ink2 = Color(0xFF212623)      // 次级容器
val Ink3 = Color(0xFF2A302C)      // 最高层容器 / 选中底
val Mist = Color(0xFF9BB3A6)      // 主色（深色下提亮）
val MistDim = Color(0xFF5E7A6B)   // 主色（浅色态 / 描边）
val Paper = Color(0xFFE6EAE7)     // 主文字
val Fade = Color(0xFF7C8481)      // 次级文字
val Scar = Color(0xFF4A4A4A)      // 破戒标记
val Void = Color(0xFF1C1F1D)      // 未确认 / 空

// 语义派生色：与上面这套固定深色色板配套，统一收在主题层，
// 业务代码只引用名字，不写散落的 .copy(alpha = …)（NexioUI 手册 §14.10）。
val CellClean = Mist.copy(alpha = 0.55f)          // 热力图 / 档案小图：度过
val CellUnconfirmed = MistDim.copy(alpha = 0.55f) // 热力图：未确认
val HeatEmpty = MistDim.copy(alpha = 0.35f)       // 星期 × 小时：无样本
/** 星期 × 小时：按样本权重从弱到强，仍是主题主色的一档透明度。 */
fun heatColor(ratio: Float): Color = Mist.copy(alpha = 0.16f + 0.74f * ratio.coerceIn(0f, 1f))
val BreathFill = Mist.copy(alpha = 0.09f)         // 救援呼吸圆：填充
val BreathRing = Mist.copy(alpha = 0.42f)         // 救援呼吸圆：描边
val BarTrack = MistDim.copy(alpha = 0.6f)         // 救援倒计时进度条轨道

// 主题色板补齐：NexioDarkColorScheme 里未覆写的 disabled / tertiary / slider / 输入框
// 容器令牌默认是蓝色系（0xFF253E64 等）与亮灰（0xFF434343），不在控件上逐处改色，
// 统一在这里按墨绿语义派生（NexioUI 手册 §2.1 / §12.1 / §14.10）。
val OnSurfaceSecondary = Paper.copy(alpha = 0.8f)
val DisabledButton = Color(0xFF26332C)            // disabledPrimaryButton
val DisabledOnButton = Color(0xFF6E7E74)          // disabledOnPrimaryButton / disabledOnPrimary
val DisabledNeutral = Color(0xFF272D29)           // disabledSecondaryVariant / disabledSecondary
val DisabledOnNeutral = Color(0xFF69726D)         // disabledOnSurface / disabledOnSecondaryVariant
val SliderBackground = MistDim.copy(alpha = 0.15f)
val DisabledPrimarySlider = MistDim.copy(alpha = 0.45f)
val SliderKeyPoint = MistDim.copy(alpha = 0.30f)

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

package com.sunff.nosemorehealth.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * 这个 app 只有深色一种观感：高危时段在睡前，浅色屏刺眼。
 *
 * ## 两套主题共存（迁移期）
 *
 * `MiuixTheme` 在外、`MaterialTheme` 在内，后者的配色**从前者派生**（见 [toMaterial3]）。
 * 好处是：还没迁移的屏继续读 `MaterialTheme.colorScheme`，已经迁移的屏读
 * `MiuixTheme.colorScheme`，两者颜色同源 —— 不会一屏墨绿一屏 Monet。
 * 迁移完成后这个嵌套可以拆掉，`MaterialTheme` 整层删除。
 *
 * ## 取色
 *
 * 用 [ColorSchemeMode.MonetDark]：固定深色（不看系统浅色设置），但强调色跟壁纸走。
 * miuix 在 Android 13+ 会先读 `theme_customization_overlay_packages` ——
 * 小米的 HyperOS 往这里写调色板 —— 读不到才退回系统 `system_accent*`。
 * 所以它在小米机器上比我们直接调 `dynamicDarkColorScheme` 更贴合系统观感。
 *
 * 深色里 miuix 的 `surface` 本身就是纯黑，所以页面底仍然是 OLED 不发光的黑；
 * 变的只有强调色（原来是我们自己从壁纸取的，现在交给 miuix）。
 *
 * ## 关于纯黑
 *
 * v1.1.2 那句"像素不发光"在这一版仍然成立（页面底 = `surface` = 黑），
 * 但**不再由这里保证**，而是 miuix 配色的既定结果。
 * P12 会加一个"不发光开关"（纯黑 ↔ 柔和深灰），届时用
 * `MiuixTheme(colors = controller.currentColors().copy(...))` 做，不用改这一层。
 */
@Composable
fun NoSeMoreHealthTheme(content: @Composable () -> Unit) {
    // remember 一次就够：ThemeController 内部是 mutableState，壁纸变了由
    // currentColors() 重组带回，不需要重建 controller。
    val controller = remember { ThemeController(colorSchemeMode = ColorSchemeMode.MonetDark) }

    MiuixTheme(controller = controller) {
        MaterialTheme(
            colorScheme = MiuixTheme.colorScheme.toMaterial3(),
            typography = Typography,
            content = content
        )
    }
}

/**
 * 把一套深色方案压到 OLED 黑上。
 *
 * **当前未使用。** 保留是因为 P12 的"不发光开关"要用同一套判据：只压"面"、不压卡片，
 * 否则卡片和页面底就分不出来，界面会塌成一块黑板。
 *
 * 注意 P12 的实现对象不是这里的 M3 [ColorScheme]，而是 miuix 的 `Colors`——
 * 那时这个函数要么改成 `Colors.copy(...)` 的等价写法，要么直接删除。
 * 留着它是为了不丢掉"哪四个槽该压"这条判断。
 */
@Suppress("unused")
private fun ColorScheme.onOled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceDim = Color.Black,
    scrim = Color.Black
)

package com.sunff.nosemorehealth.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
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
 * 注意它给出来的 `surface` **不是**纯黑，是壁纸派生出来的一档近黑深灰
 * （本机实测 `#141519`）。所以纯黑不能靠"miuix 深色本来就是黑"来保证，
 * 得自己压 —— 见下面的 [pureBlack]。
 *
 * @param pureBlack 不发光开关。开（默认）时把页面底压到纯黑，像素不点亮；
 *   关掉就是 miuix 原样给的那档柔和深灰。
 */
@Composable
fun NoSeMoreHealthTheme(
    pureBlack: Boolean = true,
    content: @Composable () -> Unit
) {
    // remember 一次就够：ThemeController 内部是 mutableState，壁纸变了由
    // currentColors() 重组带回，不需要重建 controller。
    val controller = remember { ThemeController(colorSchemeMode = ColorSchemeMode.MonetDark) }

    MiuixTheme(controller = controller) {
        val base = MiuixTheme.colorScheme
        val colors = remember(base, pureBlack) { if (pureBlack) base.unlit() else base }

        /*
         * 这里必须再套一层 `MiuixTheme(colors = …)`，不能拿它替掉外面那层。
         *
         * 两个重载做的事不一样：`MiuixTheme(controller = …)` 会把 `LocalColorSchemeMode`
         * 也供下去，`MiuixTheme(colors = …)` **不供**。少了这个，`MiuixTheme.isDynamicColor`
         * 就成了 false —— 而玻璃那一整套材质、卡片填充、导航指示色、对话框按钮的着色
         * 全都按它分了两条分支。实测直接用 colors 重载：卡片填充从 `(40,40,44)` 掉到
         * `(19,19,19)`、导航指示从偏蓝 `(54,57,66)` 变成中性灰 `(52,52,52)`，
         * 等于把 P4–P11 确认过的观感悄悄换了一套。
         *
         * 套在里层就没这个问题：`LocalColors` 被内层覆盖成压过色的那一份，
         * 而 `LocalColorSchemeMode` 没有内层来源，继续用外层的 MonetDark。
         */
        MiuixTheme(colors = colors) {
            MaterialTheme(
                colorScheme = MiuixTheme.colorScheme.toMaterial3(),
                typography = Typography,
                content = content
            )
        }
    }
}

/**
 * 把页面底压到纯黑。
 *
 * **只压"面"，不压卡片。** `surfaceContainer` / `surfaceContainerHigh` /
 * `surfaceContainerHighest` 那一串是卡片的填充，miuix 深色里它们挤在 40～45 灰阶；
 * 连它们一起压黑，卡片就和页面底糊成一块黑板，界面上只剩文字浮着。
 * 压 `surface` 一个槽就够：页面底、Scaffold 容器、玻璃背板的兜底色、
 * 以及 M3 那套里的 `background` / `surface`，全都从它派生（见 [toMaterial3]）。
 *
 * `background`（miuix 的 #242424）不用动：它在这个 app 里不承担容器，
 * 只参与点击涟漪的取色。
 */
private fun Colors.unlit(): Colors = copy(
    surface = Color.Black
)

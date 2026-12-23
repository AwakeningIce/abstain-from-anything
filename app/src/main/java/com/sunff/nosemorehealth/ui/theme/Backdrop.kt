package com.sunff.nosemorehealth.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup

/**
 * 整页唯一的玻璃采样层，由 RootScreen 的 Scaffold 创建并下发。
 *
 * NexioUI 手册 §2.5.2：同一页面必须共用一个 `rememberLayerBackdrop()`，
 * 玻璃节点画在录制层之外，不能在半路新建 backdrop。所有弹窗、底栏、按钮
 * 都从这一个 Local 取同一份引用。
 */
val LocalPageBackdrop = compositionLocalOf<GlassBackdrop?> { null }

/**
 * SoftGlass 0.1.11（及 0.1.12）的融球 AGSL 在 `glassMeltedLook`/`glassSelfLook` 两个
 * `GlassLook` 结构体之间用了三元表达式，Android Skia 拒绝编译该 shader，玻璃靠近时
 * 会出现黑块与撕裂。这里用组件库公开的 `GlassMeltGroup(config = GlassMeltConfig(enabled = false))`
 * 关闭子树融球邻接入链，保留柔光玻璃、按压高光、渐进模糊与折射，不改组件库文件。
 *
 * 组件库内部（NexioNavStack / DialogLayout / PopupHost）会各自新建默认融球组，
 * 因此二级页与弹层的内容 lambda 也要各自包一层，才能覆盖它们的 LocalGlassMeltRegistry。
 */
@Composable
fun NoMelt(content: @Composable () -> Unit) {
    GlassMeltGroup(config = GlassMeltConfig(enabled = false), content = content)
}

@Composable
fun requirePageBackdrop(): GlassBackdrop =
    LocalPageBackdrop.current ?: error("页面缺少 rememberLayerBackdrop() / LocalPageBackdrop")

/**
 * 标题栏槽里的固定尺寸按钮。
 *
 * NexioUI 的 `TextButton` 内部强制 `fillMaxWidth()`，直接给按钮传 `Modifier.width(96.dp)`
 * 会被覆盖，实机上就会撑满标题栏、挤歪标题与关闭键。必须用外层定宽 Box 锁住宽度，
 * 再让按钮 `fillMaxWidth()` 填满这个槽，并锁定高度。
 */
@Composable
fun SlotTextButton(
    text: String,
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    width: Dp = SlotButtonWidth
) {
    Box(modifier.width(width)) {
        TextButton(
            text = text,
            onClick = onClick,
            backdrop = backdrop,
            modifier = Modifier
                .fillMaxWidth()
                .height(SlotButtonHeight),
            enabled = enabled,
            primary = primary
        )
    }
}

/**
 * 挂在 Scaffold 的 `snackbarHost` 槽里，用 NexioUI 的 Card + NexioText 画提示。
 *
 * 位置由 Scaffold 安排在底栏之上，不自己算 navigationBars 高度。
 */
@Composable
fun NexioSnackbar(message: String?, modifier: Modifier = Modifier) {
    if (message == null) return
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Card(
            insideMargin = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp,
                vertical = 10.dp
            )
        ) {
            NexioText(message, style = NexioTheme.textStyles.footnote1)
        }
    }
}

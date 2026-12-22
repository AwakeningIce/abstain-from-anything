package com.sunff.nosemorehealth.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop

/**
 * 整页唯一的玻璃采样层，由 RootScreen 的 Scaffold 创建并下发。
 *
 * NexioUI 手册 §2.5.2：同一页面必须共用一个 `rememberLayerBackdrop()`，
 * 玻璃节点画在录制层之外，不能在半路新建 backdrop。所有弹窗、底栏、按钮
 * 都从这一个 Local 取同一份引用。
 */
val LocalPageBackdrop = compositionLocalOf<GlassBackdrop?> { null }

@Composable
fun requirePageBackdrop(): GlassBackdrop =
    LocalPageBackdrop.current ?: error("页面缺少 rememberLayerBackdrop() / LocalPageBackdrop")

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

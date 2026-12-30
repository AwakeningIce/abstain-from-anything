package com.sunff.nosemorehealth.ui.theme

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.textbutton.TextButtonDefaults
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.Continuity
import com.haooz.softglass.shape.continuousBackground

/**
 * 业务侧 UI 实战手册对齐层（不动组件库源码）。
 *
 * 对应 `NEXIOUI_SOFTGLASS_UI_GUIDE.md`：
 * - 红线 2/3：圆角卡片内用 0.5.dp 淡色分隔线，统一 SoftGlass G2 连续圆角；
 * - §2.3：`glazeContinuousBorder` 安全描边，屏蔽 `Outline.Rounded -> Outline.Generic` 真机强转崩溃；
 * - 红线 9：轻提示统一走系统 Toast，取消上一条避免堆积；
 * - §2.3：`SecondaryGlassButton` 显式柔和 fillColor，把投影压到 0.06f。
 */

/**
 * 安全版 G2 连续圆角描边。
 *
 * SoftGlass 的 `continuousBorder` 内部把 `Outline` 硬转为 `Outline.Generic`，
 * 正圆/满圆角在高密度真机上会返回 `Outline.Rounded` 直接抛 ClassCastException
 * （re-0.1.11 的真机救援页闪退即此根因）。这里对三种 Outline 分别建 Path，
 * 并在 `drawWithCache` 阶段缓存，既保留连续圆角又不再触发强转。
 */
fun Modifier.glazeContinuousBorder(
    width: Dp,
    color: Color,
    cornerRadius: Dp,
    continuity: Continuity = Continuity.Default,
): Modifier = drawWithCache {
    val widthPx = width.toPx()
    val innerW = size.width - widthPx
    val innerH = size.height - widthPx
    val cachedPath = if (widthPx > 0f && innerW > 0f && innerH > 0f) {
        val maxRadius = minOf(innerW, innerH) * 0.5f
        val innerRadius = (cornerRadius.toPx() - widthPx / 2f).coerceIn(0f, maxRadius)
        val outline = continuity.createRoundedRectangleOutline(
            Size(innerW, innerH),
            innerRadius,
            innerRadius,
            innerRadius,
            innerRadius,
        )
        when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        }
    } else {
        null
    }
    onDrawBehind {
        if (cachedPath != null) {
            translate(widthPx / 2f, widthPx / 2f) {
                drawPath(path = cachedPath, color = color, style = Stroke(widthPx))
            }
        }
    }
}

/** 卡片内分隔线：0.5.dp 淡色线，水平内缩 20.dp（红线 3）。 */
@Composable
fun CardDivider(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 20.dp,
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .height(0.5.dp)
            .background(NexioTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    )
}

/** 统一轻提示：系统原生 Toast，自动取消上一条防堆积，主线程安全（红线 9）。 */
class AppToastState(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeToast: Toast? = null

    fun show(message: String) {
        if (message.isBlank()) return
        val block = {
            activeToast?.cancel()
            activeToast = Toast.makeText(appContext, message, Toast.LENGTH_SHORT).also { it.show() }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else mainHandler.post(block)
    }
}

val LocalAppToast = staticCompositionLocalOf<AppToastState?> { null }

@Composable
fun rememberAppToast(): AppToastState {
    val context = LocalContext.current
    return remember(context.applicationContext) { AppToastState(context) }
}

/** 悬浮在背景上的轻盈白透玻璃按钮（显式柔和 fillColor → 0.06f 极淡投影）。 */
@Composable
fun SecondaryGlassButton(
    text: String,
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: Dp = TextButtonDefaults.MinHeight,
) {
    val scheme = NexioTheme.colorScheme
    val fill = scheme.surfaceContainer.copy(alpha = NexioMaterial.solidSurfaceAlpha(0.84f))
    TextButton(
        text = text,
        onClick = onClick,
        backdrop = backdrop,
        modifier = modifier,
        enabled = enabled,
        minHeight = minHeight,
        primary = false,
        fillColor = fill,
        textColor = scheme.onSurface.copy(alpha = 0.88f)
    )
}

/** G2 连续圆角胶囊标签，不使用 RoundedCornerShape（红线 2）。 */
@Composable
fun AppTag(
    text: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
) {
    val scheme = NexioTheme.colorScheme
    Box(
        modifier
            .continuousBackground(scheme.tertiaryContainer, cornerRadius)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote2,
            color = scheme.onTertiaryContainer,
            maxLines = 1
        )
    }
}

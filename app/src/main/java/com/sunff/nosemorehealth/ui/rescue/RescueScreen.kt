package com.sunff.nosemorehealth.ui.rescue

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressbar.ProgressBar
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousClip
import com.sunff.nosemorehealth.data.Granularity
import com.sunff.nosemorehealth.domain.ALTERNATIVES
import com.sunff.nosemorehealth.domain.RescueStep
import com.sunff.nosemorehealth.ui.home.RelapseSheet
import com.sunff.nosemorehealth.ui.theme.AppCardPadding
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing
import com.sunff.nosemorehealth.ui.theme.BreathFill
import com.sunff.nosemorehealth.ui.theme.BreathRing
import com.sunff.nosemorehealth.ui.theme.CountdownStyle
import com.sunff.nosemorehealth.ui.theme.KickerStyle
import com.sunff.nosemorehealth.ui.theme.LocalPageBackdrop
import com.sunff.nosemorehealth.ui.theme.QuoteStyle
import kotlinx.coroutines.delay
import java.util.Locale

private enum class Phase { MIDDLE, QUOTE, EXIT, ALTERNATIVES }

/** 底部玻璃操作条的一项：玻璃按钮必须画在 layerBackdrop 录制层之外，才不会采样自身。 */
private data class BottomAction(
    val text: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val primary: Boolean = true,
    val fillColor: Color? = null,
    val textColor: Color? = null,
)

private const val BREATHE_SECONDS = 60

/** 「延迟十分钟」是真的十分钟，不是一句口号。 */
private const val DELAY_MINUTES = 10

/** 赌类要写清楚的两个数：多少钱、输了会怎样。 */
private const val COST_LINE_MIN_CHARS = 8

/** 救援页玻璃主按钮锁高，保证「看不清东西的手」也能一次点中。 */
private val PrimaryButtonHeight = 52.dp

/** 章节编号列宽：两位数等宽对齐，让清单有秩序感。 */
private val IndexWidth = 28.dp

/** 主卡片留得比普通卡片更舒展，用来拉开主次层次。 */
private val FeatureCardPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp)
private val SectionGap = AppCardSpacing

/**
 * 救援页卡片外壳：库内标准 `Card`（G2 连续圆角 + 主题容器色）。
 *
 * 真机稳定性优先：不在一页内自绘多个 `drawBackdrop + RuntimeShader` 玻璃层。
 * 玻璃质感由录制层之外的库内玻璃 `TextButton`、`OverlayDialog`、`BlurBottomSheet`
 * 与呼吸光环的 G2 连续形状提供。
 */
@Composable
private fun SafeCard(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = AppCardPadding,
    content: @Composable ColumnScope.() -> Unit
) = Card(
    modifier = modifier,
    insideMargin = insideMargin,
    content = content
)

/** 录制层里的不透明页底：只给纯色，避免全屏渐变在录制节点上叠出额外的 GPU 负担。 */
@Composable
private fun Modifier.ambientGlow(): Modifier =
    this.background(NexioTheme.colorScheme.surface)

/**
 * 救援流程：**中段动作（按类目）** → 一条文案 → 三个出口。
 *
 * 外壳统一的三件事：有计时、没有跳过键、按返回要承认「我放弃」；
 * 中段按类目换：呼吸 / 十分钟延迟 / 先算一笔账。
 *
 * 材质严格按 NexioUI + SoftGlass 手册（§2.5.2）：
 * - 整页唯一 `rememberLayerBackdrop()` + `Scaffold`（内置 popupHost），弹层与页面共用同一个 backdrop；
 * - **所有采样该 backdrop 的玻璃按钮都必须画在 `layerBackdrop` 之外** —— 放进录制子树会形成
 *   RenderNode 自引用，RenderThread 在 `prepareTreeImpl` 无限递归直至栈溢出崩溃。
 *   因此玻璃主操作统一放在 `Scaffold` 的 `bottomBar` 槽（录制层的兄弟），采到的是页内真实内容；
 * - 卡片走库内 `Card`，链接走 `FlatTextButton`（不自采样），呼吸光环用双层 G2 连续形状 + 描边明暗；
 * - 每个阶段都走同一份 `verticalScroll + scrollEndHaptic + heightIn(min = maxHeight + 80.dp)`。
 */
@Composable
fun RescueScreen(
    sessionKey: Int,
    backRequest: Int = 0,
    onClose: () -> Unit,
    onNotice: (String) -> Unit = {}
) {
    // 每次进入救援都用新的 ViewModel，否则上一次的"已记录"标记会挡住这一次的写入
    val vm: RescueViewModel = viewModel(key = "rescue-$sessionKey")
    val resolved by vm.resolved.collectAsState()
    val startedAt = remember { System.currentTimeMillis() }

    // 全部用 rememberSaveable：转屏会重建 Activity，用 remember 的话十分钟倒计时会被
    // 一次旋转重置，「不许跳过」就有了一条捷径。
    var phase by rememberSaveable { mutableStateOf(Phase.MIDDLE) }
    var typed by rememberSaveable { mutableStateOf("") }
    var confirmQuit by rememberSaveable { mutableStateOf(false) }
    var showRelapse by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    var consequence by rememberSaveable { mutableStateOf("") }

    val daily = resolved?.category?.granularity == Granularity.DAILY
    val delayDeadline = rememberSaveable { System.currentTimeMillis() + DELAY_MINUTES * 60_000L }
    val breatheDeadline = rememberSaveable { System.currentTimeMillis() + BREATHE_SECONDS * 1_000L }

    fun elapsed() = System.currentTimeMillis() - startedAt
    fun finishResisted() {
        vm.finish(OUTCOME_RESISTED, elapsed(), typed)
        onNotice("已记成「忍住了」")
        onClose()
    }
    fun finishGaveUp() {
        vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
        onNotice("已记成「我放弃」，这次没有算作忍住")
        onClose()
    }

    val amountValue = amount.toIntOrNull()
    val costValid = amountValue != null && amountValue > 0 &&
        consequence.trim().length >= COST_LINE_MIN_CHARS

    // 玻璃按钮全部画在录制层之外（Scaffold.bottomBar），避免采样自身造成 RenderNode 环。
    val bottomActions: List<BottomAction> = when (phase) {
        Phase.MIDDLE -> when (resolved?.category?.rescueStep) {
            RescueStep.COST_ACCOUNTING -> listOf(
                BottomAction(
                    text = if (costValid) "我算完了" else "先把两个框填了",
                    onClick = {
                        typed = "准备输 ${amountValue ?: 0} 元。如果全输：${consequence.trim()}"
                        phase = Phase.QUOTE
                    },
                    enabled = costValid,
                    fillColor = if (costValid) null else NexioTheme.colorScheme.secondaryVariant,
                    textColor = if (costValid) null else NexioTheme.colorScheme.onSurfaceVariant,
                )
            )
            else -> emptyList()
        }
        Phase.QUOTE -> listOf(
            BottomAction(text = "读完了", onClick = { phase = Phase.EXIT })
        )
        Phase.EXIT -> listOf(
            BottomAction(text = "忍住了", onClick = { finishResisted() }),
            BottomAction(text = "看看替代清单", primary = false, onClick = { phase = Phase.ALTERNATIVES }),
        )
        Phase.ALTERNATIVES -> listOf(
            BottomAction(text = "忍住了", onClick = { finishResisted() })
        )
    }

    val backdrop = rememberLayerBackdrop()
    val dialogBackdrop = overlayDialogBackdrop(backdrop)
    // 返回手势由 NexioNavStack 统一接管：把返回请求转成页内「确认放弃」弹窗（§10.3 / §10.4）。
    LaunchedEffect(backRequest) {
        if (backRequest > 0) confirmQuit = true
    }

    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NexioTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (bottomActions.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(NexioTheme.colorScheme.surface)
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bottomActions.forEach { action ->
                            GlassAction(
                                text = action.text,
                                onClick = action.onClick,
                                backdrop = backdrop,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = action.enabled,
                                primary = action.primary,
                                fillColor = action.fillColor,
                                textColor = action.textColor
                            )
                        }
                    }
                }
            }
        ) { inner ->
            // 录制层固定 alwaysRecord，只放不透明底与非玻璃内容；
            // 采样它的玻璃按钮在 bottomBar（本 Box 的兄弟），不会形成自引用 RenderNode 环。
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop, alwaysRecord = true)
            ) {
            Box(Modifier.fillMaxSize().ambientGlow())

            BoxWithConstraints(Modifier.fillMaxSize()) {
                val minContentHeight = maxHeight + 80.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp)
                        .verticalScroll(rememberScrollState())
                        .scrollEndHaptic(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = minContentHeight),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(40.dp))
                        when (phase) {
                            Phase.MIDDLE -> {
                                val r = resolved
                                if (r == null) {
                                    // 类目还没读出来：给一个可见的加载态，不闪错的中段，也不留黑屏。
                                    Spacer(Modifier.height(120.dp))
                                    CircularProgressIndicator(progress = null)
                                    Spacer(Modifier.height(12.dp))
                                    ChapterHeader("01", "正在准备这一段")
                                } else {
                                    when (r.category.rescueStep) {
                                        RescueStep.BREATHING -> BreathePanel(
                                            deadline = breatheDeadline,
                                            typed = typed,
                                            onTypedChange = { typed = it },
                                            onDone = { phase = Phase.QUOTE },
                                            onGiveUp = ::finishGaveUp
                                        )

                                        RescueStep.DELAY_10 -> DelayPanel(
                                            deadline = delayDeadline,
                                            typed = typed,
                                            onTypedChange = { typed = it },
                                            onDone = { phase = Phase.QUOTE },
                                            onGiveUp = ::finishGaveUp
                                        )

                                        RescueStep.COST_ACCOUNTING -> CostPanel(
                                            amount = amount,
                                            onAmountChange = { amount = it },
                                            consequence = consequence,
                                            onConsequenceChange = { consequence = it },
                                            onGiveUp = ::finishGaveUp
                                        )
                                    }
                                }
                            }

                            Phase.QUOTE -> {
                                val q by vm.quote.collectAsState()
                                QuotePanel(text = q.text, from = q.from)
                            }

                            Phase.EXIT -> ExitPanel(
                                daily = daily,
                                onRelapse = { showRelapse = true },
                                onGiveUp = ::finishGaveUp
                            )

                            Phase.ALTERNATIVES -> AlternativesPanel(
                                onBack = { phase = Phase.EXIT }
                            )
                        }
                        Spacer(Modifier.height(28.dp))
                    }
                }
            }
            }
        }

        OverlayDialog(
            show = confirmQuit,
            onDismissRequest = { confirmQuit = false },
            liquidGlassBackdrop = dialogBackdrop,
            title = "现在就退出？",
            summary = if (phase == Phase.MIDDLE && resolved?.category?.rescueStep == RescueStep.DELAY_10) {
                "锁屏或者切到别的应用不算，回来接着计时。点下面这个才算记成「我放弃」。"
            } else {
                "这次会被记成「我放弃」，不是「忍住了」。"
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SectionGap)
            ) {
                // 「继续」放右边并做成玻璃主按钮：这一屏要推的是回去，不是放弃（§13.6）。
                GlassAction(
                    text = "算我放弃",
                    onClick = {
                        confirmQuit = false
                        finishGaveUp()
                    },
                    backdrop = dialogBackdrop,
                    modifier = Modifier.weight(1f),
                    primary = false
                )
                GlassAction(
                    text = "继续",
                    onClick = { confirmQuit = false },
                    backdrop = dialogBackdrop,
                    modifier = Modifier.weight(1f),
                    primary = true
                )
            }
        }

        RelapseSheet(
            show = showRelapse,
            backdrop = backdrop,
            onDismiss = { showRelapse = false },
            // 救援流程里的破戒就是「刚才」发生的，表单上那个时刻不改写 —
            // `relapseAndFinish` 自己取当刻，第四条参数只对首页那张表有意义。
            onSubmit = { tags, place, note, _ ->
                showRelapse = false
                vm.relapseAndFinish(tags, place, note, elapsed(), typed) {
                    onNotice("已记录破戒")
                    onClose()
                }
            },
            triggers = resolved?.triggerTags ?: emptyList(),
            places = resolved?.places ?: emptyList(),
            daily = daily
        )
    }
}

/** 章节眉批：序号 + 字距放开的小标题，给整页一个克制的秩序感。 */
@Composable
private fun ChapterHeader(number: String, title: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        NexioText(
            number,
            style = NexioTheme.textStyles.footnote2,
            color = NexioTheme.colorScheme.primary
        )
        Spacer(Modifier.width(10.dp))
        NexioText(
            title,
            style = KickerStyle,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 页内细线进度，直接走库内 ProgressBar（§8.1），不改高度、不自绘轨道。 */
@Composable
private fun SectionProgress(progress: Float, modifier: Modifier = Modifier) {
    ProgressBar(
        progress = progress.coerceIn(0f, 1f),
        modifier = modifier.fillMaxWidth()
    )
}

/** 纯文字链接：alpha = 0f 去掉容器填充，和玻璃按钮拉开材质层次。 */
@Composable
private fun QuietLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = NexioTheme.colorScheme.onSurfaceVariant,
    style: TextStyle = NexioTheme.textStyles.footnote1
) {
    FlatTextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(
            alpha = 0f,
            textColor = color
        ),
        textStyle = style
    )
}

/** 「我放弃」。不用玻璃、不用主色，但一直看得见 —— 不给出口等于骗人。 */
@Composable
private fun GiveUpLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    QuietLink(
        text = "我放弃",
        onClick = onClick,
        modifier = modifier,
        color = NexioTheme.colorScheme.onSurfaceVariant,
        style = NexioTheme.textStyles.footnote1
    )
}

/** 全页统一的主操作：库内玻璃胶囊 TextButton（§5.2 / §13.6），锁高、自带光照与折射。 */
@Composable
private fun GlassAction(
    text: String,
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    fillColor: Color? = null,
    textColor: Color? = null
) {
    TextButton(
        text = text,
        onClick = onClick,
        backdrop = backdrop,
        modifier = modifier,
        enabled = enabled,
        minHeight = PrimaryButtonHeight,
        primary = primary,
        fillColor = fillColor,
        textColor = textColor
    )
}

/**
 * 60 秒呼吸。按墙上时钟算，锁屏或切出去也照走。
 * 双层 G2 同心圆盘随 4 秒吸气 / 4 秒呼气真实扩张与收回，配合描边与填充明暗起伏；
 * 只做 RenderNode 的 scale 变换，不采样 backdrop，不会形成录制层自引用。
 */
@Composable
private fun BreathePanel(
    deadline: Long,
    typed: String,
    onTypedChange: (String) -> Unit,
    onDone: () -> Unit,
    onGiveUp: () -> Unit
) {
    var remainingMs by remember { mutableLongStateOf(deadline - System.currentTimeMillis()) }

    LaunchedEffect(deadline) {
        while (true) {
            val left = deadline - System.currentTimeMillis()
            remainingMs = left
            if (left <= 0L) {
                onDone()
                break
            }
            delay(200L)
        }
    }

    val transition = rememberInfiniteTransition(label = "breathe")
    // 4 秒吸气 0→1、4 秒呼气 1→0，与下面 8 秒的「吸气/呼气」文案严格同相。
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val cycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cycle"
    )

    val shown = remainingMs.coerceAtLeast(0L)
    val seconds = (shown + 999L) / 1000L
    val outerScale = 0.84f + 0.22f * breath
    val outerRingAlpha = 0.16f + 0.58f * breath
    val outerFillAlpha = 0.04f + 0.09f * breath
    val innerRingAlpha = 0.48f - 0.30f * breath
    val innerFillAlpha = 0.14f - 0.08f * breath

    ChapterHeader("01", "现在不是做决定的时候")
    Spacer(Modifier.height(SectionGap))

    SafeCard(insideMargin = FeatureCardPadding) {
        // 呼吸圆盘不能用 SoftGlass 的 continuousBorder：它内部 `Outline.toPath()` 硬转
        // `Outline.Generic`，而正圆在真机密度下会返回 `Outline.Rounded`，触发
        // ClassCastException 直接闪退（模拟器因像素舍入差异恰好绕开）。
        // 用库内 continuousBackground + continuousClip 叠两层同心圆，
        // 外露 1dp 描边、内填呼吸色，两者都安全处理 Outline.Rounded。
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .size(212.dp)
                .scale(outerScale)
                .continuousBackground(BreathRing.copy(alpha = outerRingAlpha), 106.dp)
                .continuousClip(106.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .continuousBackground(NexioTheme.colorScheme.surface, 105.dp)
                    .continuousBackground(BreathFill.copy(alpha = outerFillAlpha), 105.dp)
                    .continuousClip(105.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(148.dp)
                        .continuousBackground(BreathRing.copy(alpha = innerRingAlpha), 74.dp)
                        .continuousClip(74.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(146.dp)
                            .continuousBackground(NexioTheme.colorScheme.surface, 73.dp)
                            .continuousBackground(BreathFill.copy(alpha = innerFillAlpha), 73.dp)
                            .continuousClip(73.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        NexioText(
                            text = if (cycle < 0.5f) "吸气" else "呼气",
                            style = NexioTheme.textStyles.title4,
                            color = NexioTheme.colorScheme.primary,
                            modifier = Modifier.scale(1f / outerScale)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        NexioText(
            "$seconds 秒",
            style = NexioTheme.textStyles.footnote2,
            color = NexioTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        SectionProgress(shown.toFloat() / (BREATHE_SECONDS * 1_000L))
    }

    Spacer(Modifier.height(SectionGap))
    SafeCard() {
        NexioText(
            "这一分钟，写一句也行",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        TextField(
            value = typed,
            onValueChange = onTypedChange,
            modifier = Modifier.fillMaxWidth(),
            label = "我现在想的是……",
            useLabelAsPlaceholder = true,
            minLines = 2
        )
    }

    Spacer(Modifier.height(28.dp))
    GiveUpLink(onGiveUp, modifier = Modifier.fillMaxWidth())
}

/**
 * 十分钟延迟。倒计时按**墙上时钟**算而不是累加 tick：锁屏、切出去、系统休眠都会让 tick 停摆，
 * 但时间本身在走。回来时下一 tick 直接算出「已经过点了」，不会被冻结在半路。
 */
@Composable
private fun DelayPanel(
    deadline: Long,
    typed: String,
    onTypedChange: (String) -> Unit,
    onDone: () -> Unit,
    onGiveUp: () -> Unit
) {
    var leftMs by remember { mutableLongStateOf(deadline - System.currentTimeMillis()) }

    LaunchedEffect(deadline) {
        while (true) {
            val left = deadline - System.currentTimeMillis()
            leftMs = left
            if (left <= 0L) {
                onDone()
                break
            }
            delay(500L)
        }
    }

    val total = DELAY_MINUTES * 60_000L
    val shown = leftMs.coerceAtLeast(0L)
    val minutes = shown / 60_000L
    val seconds = (shown % 60_000L) / 1000L

    ChapterHeader("01", "先放十分钟")
    Spacer(Modifier.height(SectionGap))

    SafeCard(insideMargin = FeatureCardPadding) {
        NexioText(
            "手已经伸过去了，那就先别动十分钟。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(28.dp))
        NexioText(
            "还剩",
            style = NexioTheme.textStyles.footnote2,
            color = NexioTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        NexioText(
            String.format(Locale.US, "%02d:%02d", minutes, seconds),
            style = CountdownStyle,
            color = NexioTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        SectionProgress(shown.toFloat() / total)
        Spacer(Modifier.height(18.dp))
        NexioText(
            "锁屏或者切到别的应用都行，计时不会停。十分钟后回来看还想不想。",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }

    Spacer(Modifier.height(SectionGap))
    SafeCard() {
        NexioText(
            "现在特别想看什么",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        TextField(
            value = typed,
            onValueChange = onTypedChange,
            modifier = Modifier.fillMaxWidth(),
            label = "写下来，十分钟后自己看一眼",
            useLabelAsPlaceholder = true,
            minLines = 2
        )
    }

    Spacer(Modifier.height(28.dp))
    GiveUpLink(onGiveUp, modifier = Modifier.fillMaxWidth())
}

/**
 * 赌类的中段：先把钱和后果写清楚。
 * 这里没有计时门槛 —— 门槛就是「两个框都填了」。
 */
@Composable
private fun CostPanel(
    amount: String,
    onAmountChange: (String) -> Unit,
    consequence: String,
    onConsequenceChange: (String) -> Unit,
    onGiveUp: () -> Unit
) {
    ChapterHeader("01", "先算一笔账")
    Spacer(Modifier.height(SectionGap))

    SafeCard(insideMargin = FeatureCardPadding) {
        NexioText(
            "在下注之前，把这两个数写清楚。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        NexioText(
            "这次准备输多少（元）",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        TextField(
            value = amount,
            onValueChange = { input -> onAmountChange(input.filter { it.isDigit() }.take(7)) },
            modifier = Modifier.fillMaxWidth(),
            label = "写你真实打算押的数",
            useLabelAsPlaceholder = true,
            singleLine = true
        )

        Spacer(Modifier.height(20.dp))
        NexioText(
            "如果全输了，接下来一周会怎样（至少 $COST_LINE_MIN_CHARS 字）",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        TextField(
            value = consequence,
            onValueChange = onConsequenceChange,
            modifier = Modifier.fillMaxWidth(),
            label = "比如：房租交不上，得跟人开口借，然后下一次还想追回来",
            useLabelAsPlaceholder = true,
            minLines = 3
        )

        Spacer(Modifier.height(26.dp))
        GiveUpLink(onGiveUp, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun QuotePanel(text: String, from: String?) {
    Spacer(Modifier.height(160.dp))

    // 严格照 gallery 的 SmallTitle + Card + HorizontalDivider 组合：
    // 标题栏 / 引文正文 / 出处栏三段由库内分割线分开，不再自绘装饰短线。
    SafeCard(insideMargin = PaddingValues(0.dp)) {
        SmallTitle(
            text = "02　读一条",
            textColor = NexioTheme.colorScheme.primary,
            insideMargin = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
        )
        HorizontalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NexioText(
                text = text,
                style = QuoteStyle,
                color = NexioTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
        // 古文标出处：那不是装饰，是「这句话不是我们编的」。
        if (from != null) {
            HorizontalDivider()
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                NexioText(
                    "—— $from",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    }
}

@Composable
private fun ExitPanel(
    daily: Boolean,
    onRelapse: () -> Unit,
    onGiveUp: () -> Unit
) {
    Spacer(Modifier.height(152.dp))
    ChapterHeader("03", "刚才那阵过去了")
    Spacer(Modifier.height(SectionGap))

    SafeCard(insideMargin = FeatureCardPadding) {
        NexioText(
            "现在做什么都行，除了刚才那件事。",
            style = NexioTheme.textStyles.body1,
            color = NexioTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }

    Spacer(Modifier.height(64.dp))
    QuietLink(
        text = if (daily) "今天还是失控了" else "我要记录破戒",
        onClick = onRelapse,
        modifier = Modifier.fillMaxWidth(),
        style = NexioTheme.textStyles.body2
    )
    GiveUpLink(onGiveUp, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun AlternativesPanel(onBack: () -> Unit) {
    ChapterHeader("03", "挑一件，现在就做")
    Spacer(Modifier.height(SectionGap))

    ALTERNATIVES.forEachIndexed { index, item ->
        SafeCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp),
            insideMargin = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NexioText(
                    String.format(Locale.US, "%02d", index + 1),
                    style = NexioTheme.textStyles.footnote2,
                    color = NexioTheme.colorScheme.primary,
                    modifier = Modifier.width(IndexWidth)
                )
                NexioText(
                    item,
                    style = NexioTheme.textStyles.body1,
                    color = NexioTheme.colorScheme.onSurface
                )
            }
        }
    }

    Spacer(Modifier.height(24.dp))
    Spacer(Modifier.height(6.dp))
    QuietLink(
        text = "返回",
        onClick = onBack,
        modifier = Modifier.fillMaxWidth(),
        style = NexioTheme.textStyles.footnote1
    )
}

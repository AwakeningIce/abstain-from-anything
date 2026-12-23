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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.progressindicator.LinearProgressIndicator
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.continuousBackground
import com.haooz.softglass.shape.continuousBorder
import com.haooz.softglass.shape.continuousSurface
import com.haooz.softglass.shape.continuousClip
import com.sunff.nosemorehealth.data.Granularity
import com.sunff.nosemorehealth.domain.ALTERNATIVES
import com.sunff.nosemorehealth.domain.RescueStep
import com.sunff.nosemorehealth.ui.home.RelapseSheet
import com.sunff.nosemorehealth.ui.theme.BarTrack
import com.sunff.nosemorehealth.ui.theme.BreathFill
import com.sunff.nosemorehealth.ui.theme.BreathRing
import com.sunff.nosemorehealth.ui.theme.AppCardPadding
import com.sunff.nosemorehealth.ui.theme.CountdownStyle
import com.sunff.nosemorehealth.ui.theme.KickerStyle
import com.sunff.nosemorehealth.ui.theme.LocalPageBackdrop
import com.sunff.nosemorehealth.ui.theme.QuoteStyle
import com.sunff.nosemorehealth.ui.theme.PrimaryActionHeight
import kotlinx.coroutines.delay
import java.util.Locale

private enum class Phase { MIDDLE, QUOTE, EXIT, ALTERNATIVES }

private const val BREATHE_SECONDS = 60

/** 「延迟十分钟」是真的十分钟，不是一句口号。 */
private const val DELAY_MINUTES = 10

/** 赌类要写清楚的两个数：多少钱、输了会怎样。 */
private const val COST_LINE_MIN_CHARS = 8

/** 主按钮的固定高度。这一屏的按钮要能被「看不清东西的手」一次点中。 */
private val PrimaryButtonHeight = 52.dp

/**
 * 救援流程：**中段动作（按类目）** → 一条文案 → 三个出口。
 *
 * 外壳统一的三件事：有计时、没有跳过键、按返回要承认「我放弃」。
 * 变的是中段 —— 呼吸接不住「手已经点下去了」（短视频），也算不清一笔赌账：
 *
 * - `BREATHING`：60 秒呼吸，同期可以打字。适合冲动是波峰、十几分钟会落的行为。
 * - `DELAY_10`：十分钟倒计时，按墙上时钟算，锁屏或切出去也照走。要对抗的是手，不是念头。
 * - `COST_ACCOUNTING`：先把金额和后果写下来才能继续。这一类的冲动里混着数字，光呼吸没用。
 */
@Composable
fun RescueScreen(sessionKey: Int, backRequest: Int = 0, onClose: () -> Unit) {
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

    val daily = resolved?.category?.granularity == Granularity.DAILY
    val delayDeadline = rememberSaveable { System.currentTimeMillis() + DELAY_MINUTES * 60_000L }

    fun elapsed() = System.currentTimeMillis() - startedAt

    val backdrop = rememberLayerBackdrop()
    val pageVisible = LocalPageVisible.current
    val contentFrozen = LocalContentFrozen.current
    // 返回手势由 NexioNavStack 统一接管：把返回请求转成页内「确认放弃」弹窗（§10.3 / §10.4）。
    LaunchedEffect(backRequest) {
        if (backRequest > 0) confirmQuit = true
    }

    // 救援页是 NexioNavStack 的二级页，自带一份整页采样层和 Scaffold 弹层宿主（内置 NexioPopupHost）。
    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NexioTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { inner ->
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop, alwaysRecord = pageVisible && !contentFrozen)) {
                Box(Modifier.fillMaxSize().background(NexioTheme.colorScheme.surface))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    // 中段要能一边计时一边打字；键盘弹起来时把内容顶上去，别让输入框被压在下面。
                    .imePadding()
                    // Scaffold 的 insets 被置零，底部手势条由这里避让，别压住「我放弃」。
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
            ) {
        when (phase) {
            Phase.MIDDLE -> {
                val r = resolved
                if (r == null) {
                    // 类目还没读出来：占一屏空白，别让计时从错的秒数起跑。
                    Box(Modifier.fillMaxSize())
                } else {
                    when (r.category.rescueStep) {
                        RescueStep.BREATHING -> BreathePanel(
                            typed = typed,
                            onTypedChange = { typed = it },
                            onDone = { phase = Phase.QUOTE },
                            onGiveUp = {
                                vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
                                onClose()
                            }
                        )

                        RescueStep.DELAY_10 -> DelayPanel(
                            deadline = delayDeadline,
                            typed = typed,
                            onTypedChange = { typed = it },
                            onDone = { phase = Phase.QUOTE },
                            onGiveUp = {
                                vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
                                onClose()
                            }
                        )

                        RescueStep.COST_ACCOUNTING -> CostPanel(
                            onDone = {
                                typed = it
                                phase = Phase.QUOTE
                            },
                            onGiveUp = {
                                vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
                                onClose()
                            }
                        )
                    }
                }
            }

            Phase.QUOTE -> {
                val q by vm.quote.collectAsState()
                QuotePanel(
                    text = q.text,
                    from = q.from,
                    onRead = { phase = Phase.EXIT }
                )
            }

            Phase.EXIT -> ExitPanel(
                daily = daily,
                onResisted = {
                    vm.finish(OUTCOME_RESISTED, elapsed(), typed)
                    onClose()
                },
                onAlternatives = { phase = Phase.ALTERNATIVES },
                onRelapse = { showRelapse = true },
                onGiveUp = {
                    vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
                    onClose()
                }
            )

            Phase.ALTERNATIVES -> AlternativesPanel(
                onResisted = {
                    vm.finish(OUTCOME_RESISTED, elapsed(), typed)
                    onClose()
                },
                onBack = { phase = Phase.EXIT }
            )
        }
    }
    }
    }
    }

    OverlayDialog(
        show = confirmQuit,
        onDismissRequest = { confirmQuit = false },
        liquidGlassBackdrop = overlayDialogBackdrop(backdrop),
        renderInRootScaffold = true,
        title = "现在就退出？",
            summary = if (phase == Phase.MIDDLE && resolved?.category?.rescueStep == RescueStep.DELAY_10) {
                "锁屏或者切到别的应用不算，回来接着计时。点下面这个才算记成「我放弃」。"
            } else {
                "这次会被记成「我放弃」，不是「忍住了」。"
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 「继续」放右边并做成主按钮：这一屏要推的是回去，不是放弃。
                Button(
                    onClick = {
                        confirmQuit = false
                        vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
                        onClose()
                    },
                    modifier = Modifier.weight(1f).height(PrimaryActionHeight),
                    colors = ButtonDefaults.buttonColors()
                ) {
                    NexioText("算我放弃", style = NexioTheme.textStyles.button)
                }
                Button(
                    onClick = { confirmQuit = false },
                    modifier = Modifier.weight(1f).height(PrimaryActionHeight),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    NexioText("继续", style = NexioTheme.textStyles.button)
                }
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
            vm.relapseAndFinish(tags, place, note, elapsed(), typed) { onClose() }
        },
        triggers = resolved?.triggerTags ?: emptyList(),
        places = resolved?.places ?: emptyList(),
        daily = daily
    )
}

/**
 * 中段顶部那句「现在不是做决定的时候」。
 *
 * 字距是刻意放开的：这一屏的所有小标题都靠字距和灰度退到背景里，
 * 让屏幕中央那个圆（或者那串数字）独占注意力。
 */
@Composable
private fun Kicker(text: String) {
    NexioText(
        text,
        style = KickerStyle,
        color = NexioTheme.colorScheme.onSurfaceVariant
    )
}

/** 会一边计时一边往回缩的那根细线。3dp 是刻意的：它是进度提示，不是主角。 */
@Composable
private fun DrainingBar(progress: Float, fraction: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = progress.coerceIn(0f, 1f),
        modifier = modifier
            .fillMaxWidth(fraction)
            .continuousClip(2.dp),
        colors = ProgressIndicatorDefaults.progressIndicatorColors(
            foregroundColor = NexioTheme.colorScheme.primary,
            backgroundColor = BarTrack
        ),
        height = 3.dp
    )
}

/**
 * 纯文字链接。字号只从 NexioTheme.textStyles 取，不再临时改 fontSize。
 * `alpha = 0f` 去掉 FlatTextButton 的容器填充，免得页面底部多出几个灰药丸跟主按钮抢视线。
 */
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

/** 「我放弃」。不用主色、不用按钮形态，但一直看得见 —— 不给出口等于骗人。 */
@Composable
private fun GiveUpLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    QuietLink(
        text = "我放弃",
        onClick = onClick,
        modifier = modifier,
        color = NexioTheme.colorScheme.disabledOnSurface,
        style = NexioTheme.textStyles.footnote1
    )
}

@Composable
private fun BreathePanel(
    typed: String,
    onTypedChange: (String) -> Unit,
    onDone: () -> Unit,
    onGiveUp: () -> Unit
) {
    var remaining by remember { mutableIntStateOf(BREATHE_SECONDS) }

    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1000L)
            remaining -= 1
        }
        onDone()
    }

    val transition = rememberInfiniteTransition(label = "breathe")
    val scale by transition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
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

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(56.dp))
        Kicker("现在不是做决定的时候")

        Spacer(Modifier.height(40.dp))

        // 圆不换成卡片：它要「呼吸」，要跟着缩放，玻璃卡片在这件事上没有优势。
        Box(
            modifier = Modifier
                .size(210.dp)
                .scale(scale)
                .continuousSurface(BreathFill, 105.dp)
                .continuousBorder(1.dp, BreathRing, 105.dp),
            contentAlignment = Alignment.Center
        ) {
            NexioText(
                text = if (cycle < 0.5f) "吸气" else "呼气",
                style = KickerStyle,
                color = NexioTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(20.dp))

        NexioText(
            "$remaining 秒",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        DrainingBar(progress = remaining / BREATHE_SECONDS.toFloat(), fraction = 0.6f)

        Spacer(Modifier.height(36.dp))

        NexioText(
            "这一分钟，写一句也行",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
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

        Spacer(Modifier.weight(1f))
        GiveUpLink(onGiveUp)
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * 十分钟延迟。
 *
 * 倒计时按**墙上时钟**算而不是累加 tick：锁屏、切出去、系统休眠都会让 tick 停摆，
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

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(56.dp))
        Kicker("先放十分钟")
        Spacer(Modifier.height(10.dp))
        NexioText(
            "手已经伸过去了，那就先别动十分钟。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(34.dp))
        NexioText(
            String.format(Locale.US, "%02d:%02d", minutes, seconds),
            style = CountdownStyle,
            color = NexioTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(14.dp))
        DrainingBar(progress = shown.toFloat() / total, fraction = 0.7f)

        Spacer(Modifier.height(28.dp))
        NexioText(
            "锁屏或者切到别的应用都行，计时不会停。十分钟后回来看还想不想。",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(28.dp))
        NexioText(
            "现在特别想看什么",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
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

        Spacer(Modifier.weight(1f))
        GiveUpLink(onGiveUp)
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * 赌类的中段：先把钱和后果写清楚。
 *
 * 这里没有计时门槛 —— 门槛就是「两个框都填了」。写「准备输 3000」比盯着进度条
 * 走完六十秒有用得多，多此一举的计时反而会让人只顾着等。
 */
@Composable
private fun CostPanel(onDone: (String) -> Unit, onGiveUp: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var consequence by remember { mutableStateOf("") }

    val amountValue = amount.toIntOrNull()
    val valid = amountValue != null && amountValue > 0 &&
        consequence.trim().length >= COST_LINE_MIN_CHARS

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minContentHeight = maxHeight + 80.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .scrollEndHaptic()
        ) {
            Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
        Spacer(Modifier.height(56.dp))
        Kicker("先算一笔账")
        Spacer(Modifier.height(10.dp))
        NexioText(
            "在下注之前，把这两个数写清楚。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(26.dp))
        NexioText(
            "这次准备输多少（元）",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        TextField(
            value = amount,
            onValueChange = { input -> amount = input.filter { it.isDigit() }.take(7) },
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
            onValueChange = { consequence = it },
            modifier = Modifier.fillMaxWidth(),
            label = "比如：房租交不上，得跟人开口借，然后下一次还想追回来",
            useLabelAsPlaceholder = true,
            minLines = 3
        )

        Spacer(Modifier.height(26.dp))
        Button(
            onClick = {
                onDone("准备输 ${amountValue ?: 0} 元。如果全输：${consequence.trim()}")
            },
            enabled = valid,
            modifier = Modifier.fillMaxWidth(),
            minHeight = PrimaryButtonHeight,
            // 这个按钮在没填完时**换了文案**（"先把两个框填了"），那句话本身就是提示，
            // 所以禁用态得读得清。NexioTheme 的禁用配色偏暗，
            // 对比度约 2:1 —— 提示等于没说。改成中性灰底 + 50% 白字（约 3.4:1）。
            colors = ButtonDefaults.buttonColors(
                color = NexioTheme.colorScheme.primary,
                contentColor = NexioTheme.colorScheme.onPrimary,
                disabledColor = NexioTheme.colorScheme.secondaryVariant,
                disabledContentColor = NexioTheme.colorScheme.onSurfaceVariant
            )
        ) {
            NexioText(
                if (valid) "我算完了" else "先把两个框填了",
                style = NexioTheme.textStyles.button
            )
        }

        GiveUpLink(onGiveUp, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun QuotePanel(text: String, from: String?, onRead: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minContentHeight = maxHeight + 80.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .scrollEndHaptic(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = minContentHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
        Kicker("读一条")
        Spacer(Modifier.height(24.dp))
        NexioText(
            text = text,
            style = QuoteStyle,
            color = NexioTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        // 古文标出处：那不是装饰，是「这句话不是我们编的」。
        if (from != null) {
            Spacer(Modifier.height(12.dp))
            NexioText(
                "—— $from",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(40.dp))
        Button(
            onClick = onRead,
            modifier = Modifier.fillMaxWidth(),
            minHeight = PrimaryButtonHeight,
            colors = ButtonDefaults.buttonColorsPrimary()
        ) {
            NexioText("读完了", style = NexioTheme.textStyles.button)
        }
        Spacer(Modifier.height(36.dp))
            }
        }
    }
}

@Composable
private fun ExitPanel(
    daily: Boolean,
    onResisted: () -> Unit,
    onAlternatives: () -> Unit,
    onRelapse: () -> Unit,
    onGiveUp: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.weight(1f))
        NexioText(
            "刚才那阵过去了",
            style = NexioTheme.textStyles.title2,
            color = NexioTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        NexioText(
            "现在做什么都行，除了刚才那件事。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))

        Button(
            onClick = onResisted,
            modifier = Modifier.fillMaxWidth(),
            minHeight = PrimaryButtonHeight,
            colors = ButtonDefaults.buttonColorsPrimary()
        ) {
            NexioText("忍住了", style = NexioTheme.textStyles.button)
        }
        Spacer(Modifier.height(10.dp))
        // 次要动作就用 NexioTheme 的次要容器色填底、浅字，
        // 在纯黑页面上比卡片里明显得多（P10 那个「按钮消失」的问题只发生在卡片内）。
        Button(
            onClick = onAlternatives,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 46.dp
        ) {
            NexioText("看看替代清单", style = NexioTheme.textStyles.button)
        }
        Spacer(Modifier.height(6.dp))
        QuietLink(
            text = if (daily) "今天还是失控了" else "我要记录破戒",
            onClick = onRelapse,
            modifier = Modifier.fillMaxWidth(),
            style = NexioTheme.textStyles.body2
        )
        GiveUpLink(onGiveUp, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun AlternativesPanel(onResisted: () -> Unit, onBack: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minContentHeight = maxHeight + 80.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .scrollEndHaptic()
        ) {
            Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
        Spacer(Modifier.height(64.dp))
        NexioText(
            "挑一件，现在就做",
            style = NexioTheme.textStyles.title2,
            color = NexioTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(20.dp))

        ALTERNATIVES.forEach { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                insideMargin = AppCardPadding
            ) {
                NexioText(
                    item,
                    style = NexioTheme.textStyles.body1,
                    color = NexioTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onResisted,
            modifier = Modifier.fillMaxWidth(),
            minHeight = PrimaryButtonHeight,
            colors = ButtonDefaults.buttonColorsPrimary()
        ) {
            NexioText("忍住了", style = NexioTheme.textStyles.button)
        }
        QuietLink(
            text = "返回",
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            style = NexioTheme.textStyles.footnote1
        )
        Spacer(Modifier.height(24.dp))
            }
        }
    }
}

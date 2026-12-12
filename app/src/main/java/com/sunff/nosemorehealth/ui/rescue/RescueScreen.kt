package com.sunff.nosemorehealth.ui.rescue

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.data.Granularity
import com.sunff.nosemorehealth.domain.ALTERNATIVES
import com.sunff.nosemorehealth.domain.RescueStep
import com.sunff.nosemorehealth.ui.home.RelapseSheet
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

private enum class Phase { MIDDLE, QUOTE, EXIT, ALTERNATIVES }

private const val BREATHE_SECONDS = 60

/** 「延迟十分钟」是真的十分钟，不是一句口号。 */
private const val DELAY_MINUTES = 10

/** 赌类要写清楚的两个数：多少钱、输了会怎样。 */
private const val COST_LINE_MIN_CHARS = 8

/**
 * 倒计时用的数字样式。
 *
 * `tnum`（tabular numbers）不是装饰：默认的比例数字里 1 比 0 窄，秒数每跳一下就重新
 * 排版一次，居中显示时整行会左右抖。等宽之后只有字形在变，位置不动。
 */
private val CountdownStyle = TextStyle(
    fontSize = 44.sp,
    fontWeight = FontWeight.Light,
    fontFeatureSettings = "tnum"
)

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
fun RescueScreen(sessionKey: Int, onClose: () -> Unit) {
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

    BackHandler { confirmQuit = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
            // 中段要能一边计时一边打字；键盘弹起来时把内容顶上去，别让输入框被压在下面。
            .imePadding()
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

    if (confirmQuit) {
        GlassDialog(
            show = true,
            onDismissRequest = { confirmQuit = false },
            // 救援页是独立全屏，外面没有记录层；给 null 走不透明底。
            backdrop = null,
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
                GlassDialogButton(
                    onClick = {
                        confirmQuit = false
                        vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
                        onClose()
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Normal
                ) {
                    Text("算我放弃", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = { confirmQuit = false },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary
                ) {
                    Text("继续", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }

    // 破戒表单已经是 miuix 玻璃面板，需要「最近的一个 miuix Scaffold」当浮层宿主。
    // 救援页的宿主由 RootScreen 补上（它在这里的上一层套了一个透明空壳）。
    RelapseSheet(
        show = showRelapse,
        // 救援页背景是它自己的整屏内容，不在 RootScreen 的记录层里，所以玻璃采不到东西；
        // 给 null 走不透明兜底，比给一个错的 backdrop 磨出一片糊更好。
        backdrop = null,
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
private fun Kicker(text: String, letterSpacing: Int = 2) {
    Text(
        text,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceSecondary,
        letterSpacing = letterSpacing.sp
    )
}

/** 会一边计时一边往回缩的那根细线。3dp 是刻意的：它是进度提示，不是主角。 */
@Composable
private fun DrainingBar(progress: Float, fraction: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier
            .fillMaxWidth(fraction)
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp)),
        colors = ProgressIndicatorDefaults.progressIndicatorColors(
            foregroundColor = MiuixTheme.colorScheme.primary,
            backgroundColor = MiuixTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        height = 3.dp
    )
}

/**
 * 纯文字链接。
 *
 * 必须显式给 `Color.Transparent`：`TextButton` 的默认容器是 `secondaryVariant`，
 * 不覆盖的话页面底部会多出几个灰药丸，跟主按钮抢视线。
 */
@Composable
private fun QuietLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.onSurfaceSecondary,
    fontSize: Int = 13
) {
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(
            color = Color.Transparent,
            textColor = color
        ),
        textStyle = MiuixTheme.textStyles.footnote1.copy(fontSize = fontSize.sp)
    )
}

/** 「我放弃」。不用主色、不用按钮形态，但一直看得见 —— 不给出口等于骗人。 */
@Composable
private fun GiveUpLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    QuietLink(
        text = "我放弃",
        onClick = onClick,
        modifier = modifier,
        color = MiuixTheme.colorScheme.disabledOnSurface,
        fontSize = 12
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
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.09f))
                .border(1.dp, MiuixTheme.colorScheme.primary.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (cycle < 0.5f) "吸气" else "呼气",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.primary,
                letterSpacing = 4.sp
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "$remaining 秒",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceSecondary
        )
        Spacer(Modifier.height(10.dp))
        DrainingBar(progress = remaining / BREATHE_SECONDS.toFloat(), fraction = 0.6f)

        Spacer(Modifier.height(36.dp))

        Text(
            "这一分钟，写一句也行",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        GlassTextField(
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
        Text(
            "手已经伸过去了，那就先别动十分钟。",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(34.dp))
        Text(
            String.format(Locale.US, "%02d:%02d", minutes, seconds),
            style = CountdownStyle,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(14.dp))
        DrainingBar(progress = shown.toFloat() / total, fraction = 0.7f)

        Spacer(Modifier.height(28.dp))
        Text(
            "锁屏或者切到别的应用都行，计时不会停。十分钟后回来看还想不想。",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(28.dp))
        Text(
            "现在特别想看什么",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        GlassTextField(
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(56.dp))
        Kicker("先算一笔账")
        Spacer(Modifier.height(10.dp))
        Text(
            "在下注之前，把这两个数写清楚。",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceSecondary
        )

        Spacer(Modifier.height(26.dp))
        Text(
            "这次准备输多少（元）",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceSecondary
        )
        Spacer(Modifier.height(8.dp))
        GlassTextField(
            value = amount,
            onValueChange = { input -> amount = input.filter { it.isDigit() }.take(7) },
            modifier = Modifier.fillMaxWidth(),
            label = "写你真实打算押的数",
            useLabelAsPlaceholder = true,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Spacer(Modifier.height(20.dp))
        Text(
            "如果全输了，接下来一周会怎样（至少 $COST_LINE_MIN_CHARS 字）",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceSecondary
        )
        Spacer(Modifier.height(8.dp))
        GlassTextField(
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
            // 所以禁用态得读得清。miuix 默认的禁用配色实测是填充 (56,57,61)、文字 (101,101,106)，
            // 对比度约 2:1 —— 提示等于没说。改成中性灰底 + 50% 白字（约 3.4:1）。
            colors = ButtonDefaults.buttonColors(
                color = MiuixTheme.colorScheme.primary,
                contentColor = MiuixTheme.colorScheme.onPrimary,
                disabledColor = MiuixTheme.colorScheme.secondaryVariant,
                disabledContentColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        ) {
            Text(
                if (valid) "我算完了" else "先把两个框填了",
                style = MiuixTheme.textStyles.button
            )
        }

        GiveUpLink(onGiveUp, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun QuotePanel(text: String, from: String?, onRead: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Kicker("读一条", letterSpacing = 3)
        Spacer(Modifier.height(24.dp))
        Text(
            text = text,
            style = MiuixTheme.textStyles.title2,
            color = MiuixTheme.colorScheme.onSurface,
            // 中文长句在 24sp 上按默认行高会挤成一块；放到 36sp 才读得下去。
            lineHeight = 36.sp,
            textAlign = TextAlign.Center
        )
        // 古文标出处：那不是装饰，是「这句话不是我们编的」。
        if (from != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                "—— $from",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceSecondary
            )
        }
        Spacer(Modifier.height(40.dp))
        Button(
            onClick = onRead,
            modifier = Modifier.fillMaxWidth(),
            minHeight = PrimaryButtonHeight,
            colors = ButtonDefaults.buttonColorsPrimary()
        ) {
            Text("读完了", style = MiuixTheme.textStyles.button)
        }
        Spacer(Modifier.height(36.dp))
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
        Text(
            "刚才那阵过去了",
            style = MiuixTheme.textStyles.title2,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "现在做什么都行，除了刚才那件事。",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceSecondary
        )
        Spacer(Modifier.weight(1f))

        Button(
            onClick = onResisted,
            modifier = Modifier.fillMaxWidth(),
            minHeight = PrimaryButtonHeight,
            colors = ButtonDefaults.buttonColorsPrimary()
        ) {
            Text("忍住了", style = MiuixTheme.textStyles.button)
        }
        Spacer(Modifier.height(10.dp))
        // 次要动作就用 miuix 的默认按钮：`secondaryVariant` 填底、浅字，
        // 在纯黑页面上比卡片里明显得多（P10 那个「按钮消失」的问题只发生在卡片内）。
        Button(
            onClick = onAlternatives,
            modifier = Modifier.fillMaxWidth(),
            minHeight = 46.dp
        ) {
            Text("看看替代清单", style = MiuixTheme.textStyles.button)
        }
        Spacer(Modifier.height(6.dp))
        QuietLink(
            text = if (daily) "今天还是失控了" else "我要记录破戒",
            onClick = onRelapse,
            modifier = Modifier.fillMaxWidth(),
            fontSize = 14
        )
        GiveUpLink(onGiveUp, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun AlternativesPanel(onResisted: () -> Unit, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(Modifier.height(64.dp))
        Text(
            "挑一件，现在就做",
            style = MiuixTheme.textStyles.title2,
            color = MiuixTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(20.dp))

        ALTERNATIVES.forEach { item ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    item,
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurface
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
            Text("忍住了", style = MiuixTheme.textStyles.button)
        }
        QuietLink(
            text = "返回",
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            fontSize = 12
        )
        Spacer(Modifier.height(24.dp))
    }
}

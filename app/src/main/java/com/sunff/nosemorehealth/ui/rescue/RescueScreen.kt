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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import java.util.Locale

private enum class Phase { MIDDLE, QUOTE, EXIT, ALTERNATIVES }

private const val BREATHE_SECONDS = 60

/** 「延迟十分钟」是真的十分钟，不是一句口号。 */
private const val DELAY_MINUTES = 10

/** 赌类要写清楚的两个数：多少钱、输了会怎样。 */
private const val COST_LINE_MIN_CHARS = 8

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
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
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

    if (confirmQuit) {
        AlertDialog(
            onDismissRequest = { confirmQuit = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("现在就退出？", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    if (phase == Phase.MIDDLE && resolved?.category?.rescueStep == RescueStep.DELAY_10) {
                        "锁屏或者切到别的应用不算，回来接着计时。点下面这个才算记成「我放弃」。"
                    } else {
                        "这次会被记成「我放弃」，不是「忍住了」。"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmQuit = false
                    vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
                    onClose()
                }) { Text("算我放弃", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            },
            dismissButton = {
                TextButton(onClick = { confirmQuit = false }) {
                    Text("继续", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    // 破戒表单已经是 miuix 玻璃面板，需要「最近的一个 miuix Scaffold」当浮层宿主。
    // 救援页的宿主由 RootScreen 补上（它在这里的上一层套了一个透明空壳）。
    RelapseSheet(
        show = showRelapse,
        // 救援页背景是它自己的整屏内容，不在 RootScreen 的记录层里，所以玻璃采不到东西；
        // 给 null 走不透明兜底，比给一个错的 backdrop 磨出一片糊更好。
        backdrop = null,
        onDismiss = { showRelapse = false },
        onSubmit = { tags, place, note ->
            showRelapse = false
            vm.relapseAndFinish(tags, place, note, elapsed(), typed) { onClose() }
        },
        triggers = resolved?.triggerTags ?: emptyList(),
        places = resolved?.places ?: emptyList(),
        daily = daily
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
        Text(
            "现在不是做决定的时候",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 2.sp
        )

        Spacer(Modifier.height(40.dp))

        Box(
            modifier = Modifier
                .size(210.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.09f))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (cycle < 0.5f) "吸气" else "呼气",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 4.sp
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "$remaining 秒",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { remaining / BREATHE_SECONDS.toFloat() },
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            drawStopIndicator = {}
        )

        Spacer(Modifier.height(36.dp))

        Text(
            "这一分钟，写一句也行",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = typed,
            onValueChange = onTypedChange,
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(
                    "我现在想的是……",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        )

        Spacer(Modifier.weight(1f))
        TextButton(onClick = onGiveUp) {
            Text(
                "我放弃",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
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
        Text(
            "先放十分钟",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "手已经伸过去了，那就先别动十分钟。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(34.dp))
        Text(
            String.format(Locale.US, "%02d:%02d", minutes, seconds),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(14.dp))
        LinearProgressIndicator(
            progress = { (shown.toFloat() / total).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            drawStopIndicator = {}
        )

        Spacer(Modifier.height(28.dp))
        Text(
            "锁屏或者切到别的应用都行，计时不会停。十分钟后回来看还想不想。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(28.dp))
        Text(
            "现在特别想看什么",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = typed,
            onValueChange = onTypedChange,
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(
                    "写下来，十分钟后自己看一眼",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        )

        Spacer(Modifier.weight(1f))
        TextButton(onClick = onGiveUp) {
            Text(
                "我放弃",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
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
        Text(
            "先算一笔账",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "在下注之前，把这两个数写清楚。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(26.dp))
        Text(
            "这次准备输多少（元）",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = amount,
            onValueChange = { input -> amount = input.filter { it.isDigit() }.take(7) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            placeholder = {
                Text(
                    "写你真实打算押的数",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        )

        Spacer(Modifier.height(20.dp))
        Text(
            "如果全输了，接下来一周会怎样（至少 $COST_LINE_MIN_CHARS 字）",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = consequence,
            onValueChange = { consequence = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            shape = RoundedCornerShape(14.dp),
            placeholder = {
                Text(
                    "比如：房租交不上，得跟人开口借，然后下一次还想追回来",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        )

        Spacer(Modifier.height(26.dp))
        Button(
            onClick = {
                onDone("准备输 ${amountValue ?: 0} 元。如果全输：${consequence.trim()}")
            },
            enabled = valid,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                if (valid) "我算完了" else "先把两个框填了",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }

        TextButton(onClick = onGiveUp, modifier = Modifier.fillMaxWidth()) {
            Text(
                "我放弃",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                fontSize = 12.sp
            )
        }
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
        Text(
            "读一条",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 3.sp
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        // 古文标出处：那不是装饰，是「这句话不是我们编的」。
        if (from != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                "—— $from",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(40.dp))
        Button(
            onClick = onRead,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text("读完了", fontSize = 15.sp, fontWeight = FontWeight.Medium)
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
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "现在做什么都行，除了刚才那件事。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))

        Button(
            onClick = onResisted,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text("忍住了", fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(10.dp))
        FilledTonalButton(
            onClick = onAlternatives,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text("看看替代清单", fontSize = 14.sp)
        }
        TextButton(onClick = onRelapse, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (daily) "今天还是失控了" else "我要记录破戒",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }
        TextButton(onClick = onGiveUp, modifier = Modifier.fillMaxWidth()) {
            Text(
                "我放弃",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                fontSize = 11.sp
            )
        }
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
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(20.dp))

        ALTERNATIVES.forEach { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        item,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onResisted,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text("忍住了", fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("返回", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Spacer(Modifier.height(24.dp))
    }
}

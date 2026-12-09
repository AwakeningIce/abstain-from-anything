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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.domain.ALTERNATIVES
import com.sunff.nosemorehealth.ui.home.RelapseSheet
import kotlinx.coroutines.delay

private enum class Phase { BREATHE, QUOTE, EXIT, ALTERNATIVES }

private const val BREATHE_SECONDS = 60

/**
 * 救援流程：呼吸 60 秒（同期可以打字）→ 一条文案 → 三个出口。
 *
 * 刻意不做"跳过"按钮：任何跳过键都会在第一次使用时变成默认路径。
 * 想中途离开只能按返回，并且会记一次"我放弃"。
 */
@Composable
fun RescueScreen(sessionKey: Int, onClose: () -> Unit) {
    // 每次进入救援都用新的 ViewModel，否则上一次的"已记录"标记会挡住这一次的写入
    val vm: RescueViewModel = viewModel(key = "rescue-$sessionKey")
    val startedAt = remember { System.currentTimeMillis() }

    var phase by remember { mutableStateOf(Phase.BREATHE) }
    var remaining by remember { mutableIntStateOf(BREATHE_SECONDS) }
    var typed by remember { mutableStateOf("") }
    var confirmQuit by remember { mutableStateOf(false) }
    var showRelapse by remember { mutableStateOf(false) }

    fun elapsed() = System.currentTimeMillis() - startedAt

    BackHandler { confirmQuit = true }

    LaunchedEffect(Unit) {
        while (remaining > 0) {
            delay(1000L)
            remaining -= 1
        }
        phase = Phase.QUOTE
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        when (phase) {
            Phase.BREATHE -> BreathePanel(
                remaining = remaining,
                typed = typed,
                onTypedChange = { typed = it },
                onGiveUp = {
                    vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
                    onClose()
                }
            )

            Phase.QUOTE -> QuotePanel(
                text = vm.quote.text,
                onRead = { phase = Phase.EXIT }
            )

            Phase.EXIT -> ExitPanel(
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
            text = { Text("这次会被记成「我放弃」，不是「忍住了」。", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    confirmQuit = false
                    vm.finish(OUTCOME_GAVE_UP, elapsed(), typed)
                    onClose()
                }) { Text("退出", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            },
            dismissButton = {
                TextButton(onClick = { confirmQuit = false }) {
                    Text("继续", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showRelapse) {
        RelapseSheet(
            onDismiss = { showRelapse = false },
            onSubmit = { tags, place, note ->
                showRelapse = false
                vm.relapseAndFinish(tags, place, note, elapsed(), typed) { onClose() }
            }
        )
    }
}

@Composable
private fun BreathePanel(
    remaining: Int,
    typed: String,
    onTypedChange: (String) -> Unit,
    onGiveUp: () -> Unit
) {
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

@Composable
private fun QuotePanel(text: String, onRead: () -> Unit) {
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
            Text("我要记录破戒", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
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

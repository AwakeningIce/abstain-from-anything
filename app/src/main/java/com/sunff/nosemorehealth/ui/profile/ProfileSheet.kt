package com.sunff.nosemorehealth.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunff.nosemorehealth.data.Outcome
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.Category
import com.sunff.nosemorehealth.domain.SubTag
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")

fun dateOf(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DATE)

/**
 * 结局文案。达成过的档案结束之后仍然显示「已达成（已结束）」——
 * 它确实到过那一步，只是后来又停了；标成「未成功」是篡改。
 */
fun outcomeLabel(outcome: String, ended: Boolean = false): String = when (outcome) {
    Outcome.ACTIVE -> if (ended) "已结束" else "进行中"
    Outcome.ACHIEVED -> if (ended) "已达成（已结束）" else "已达成"
    Outcome.ENDED -> "未成功"
    else -> outcome
}

/**
 * 档案面板。首页标题点开就是这个 —— 「正在戒什么」本来就该出现在最上面。
 *
 * 这里没有「删除」：档案只能结束。删掉难看的档案跟改记录是同一件事，
 * 只是绕了个弯。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(
    profiles: List<ProfileEntity>,
    active: ProfileEntity?,
    activeDays: Int,
    onDismiss: () -> Unit,
    onOpenHistory: (ProfileEntity) -> Unit,
    onEndActive: () -> Unit,
    onStartNew: () -> Unit
) {
    val ended = profiles.filter { it.endedAt != null }.sortedByDescending { it.endedAt }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
        ) {
            Text("档案", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "一次只戒一类。换目标不是切视图，是结束一段、开始一段。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(18.dp))

            if (active == null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("现在没有进行中的一段", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "开一段新的，从第 0 天开始。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                active.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "进行中",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                            MiniStat("第 $activeDays 天", "当前周期")
                            MiniStat("${active.goalDays} 天", "目标")
                            MiniStat(dateOf(active.startedAt).substring(5), "开始")
                        }
                        if (active.isImported) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "从备份恢复 · 源链头 ${active.sourceHead?.take(8) ?: "—"}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = onEndActive) {
                                Text("结束这段", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onStartNew,
                enabled = active == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("开始新的", fontWeight = FontWeight.Medium, fontSize = 15.sp)
            }

            if (active != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "想换目标，先结束当前这一段 —— 结束要写一句为什么，它会永久留在下面。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (ended.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                Text(
                    "历史档案",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(8.dp))
                ended.forEach { p ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onOpenHistory(p) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(p.displayName, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "${dateOf(p.startedAt)} → ${p.endedAt?.let { dateOf(it) } ?: "现在"}" +
                                        if (p.isImported) " · 导入" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                outcomeLabel(p.outcome, p.endedAt != null),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (p.outcome == Outcome.ACHIEVED) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun MiniStat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 开新档案。类目是参数，不是分支 —— 加类目不用改这里。
 *
 * 目标天数开档后不可改：能改就等于能把「90 天」改成「30 天」通关。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartProfileSheet(
    onDismiss: () -> Unit,
    onConfirm: (Category, SubTag?, Int) -> Unit
) {
    var category by rememberSaveable { mutableStateOf(Categories.PORN.id) }
    var subTagId by rememberSaveable { mutableStateOf<String?>(null) }
    var goalText by rememberSaveable { mutableStateOf(Category.DEFAULT_GOAL_DAYS.toString()) }
    var customGoal by rememberSaveable { mutableStateOf(false) }

    val cat = Categories.byId(category)
    val goal = goalText.toIntOrNull() ?: 0
    val needSub = cat.requiresSubTag && cat.subTag(subTagId) == null
    val valid = goal in 1..3650 && !needSub

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
        ) {
            Text("开始新的一段", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "选一类要戒的东西。之前那段会留在历史里，这一段从第 0 天算。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(18.dp))
            Text(
                "戒什么",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Categories.ALL.take(3).forEach { c ->
                    FilterChip(
                        selected = category == c.id,
                        onClick = {
                            category = c.id
                            subTagId = null
                        },
                        label = { Text(c.name) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Categories.ALL.drop(3).forEach { c ->
                    FilterChip(
                        selected = category == c.id,
                        onClick = {
                            category = c.id
                            subTagId = null
                        },
                        label = { Text(c.name) }
                    )
                }
            }

            if (cat.requiresSubTag) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "具体是哪个",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cat.subTags.take(2).forEach { s ->
                        FilterChip(
                            selected = subTagId == s.id,
                            onClick = { subTagId = s.id },
                            label = { Text(s.name) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cat.subTags.drop(2).forEach { s ->
                        FilterChip(
                            selected = subTagId == s.id,
                            onClick = { subTagId = s.id },
                            label = { Text(s.name) }
                        )
                    }
                }
                if (needSub) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "「${cat.name}」本身没有判定标准，得选到具体哪一类。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "多少天算戒住",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.GOAL_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = !customGoal && goalText == preset.toString(),
                        onClick = {
                            customGoal = false
                            goalText = preset.toString()
                        },
                        label = { Text("$preset") }
                    )
                }
                FilterChip(
                    selected = customGoal,
                    onClick = { customGoal = true },
                    label = { Text("自定义") }
                )
            }
            if (customGoal) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it.filter(Char::isDigit).take(4) },
                    label = { Text("天数") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "开档后这个数就锁住了，不能改小 —— 否则「达标」可以自己给自己发。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!cat.detailed) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "这一类还没写专属文案和标签，先用一套通用标签顶替；预警前两周会明显不准。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { onConfirm(cat, cat.subTag(subTagId), goal) },
                enabled = valid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("开始", fontWeight = FontWeight.Medium, fontSize = 15.sp)
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "今天算第 0 天，明天是第 1 天。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** 结束一段必须写理由：放弃本身也是一条该被记下的数据。 */
@Composable
fun EndProfileDialog(
    displayName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("结束「$displayName」") },
        text = {
            Column {
                Text(
                    "结束不是删除。这一段会永久留在档案列表里，没达成的标「未成功」，达成过的仍写「已达成」，记录和链都还在。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("为什么结束") },
                    placeholder = { Text("一句就够，写给以后的自己看") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(reason.trim()) },
                enabled = reason.isNotBlank()
            ) { Text("结束") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("再想想") }
        }
    )
}

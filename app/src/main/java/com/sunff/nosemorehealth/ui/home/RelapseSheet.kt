package com.sunff.nosemorehealth.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val TRIGGERS = listOf("无聊", "独处", "熬夜", "情绪差", "刷到内容")
private val PLACES = listOf("床上", "厕所", "沙发", "其他")

const val NOTE_MIN_CHARS = 30

/**
 * 破戒记录表单。用官方 ModalBottomSheet 承载，而不是自绘 Dialog：
 * 输入法弹起、系统边距、返回键这类事情交给组件库，比手写可靠。
 *
 * 硬规则没变：触发源、地点必须选，正文至少 30 字，否则「记下」点不动。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RelapseSheet(
    onDismiss: () -> Unit,
    onSubmit: (tags: List<String>, place: String, note: String) -> Unit,
    triggers: List<String> = TRIGGERS,
    places: List<String> = PLACES,
    /** 日结类目：一天只判一次，文案从「这次」变成「今天」。 */
    daily: Boolean = false
) {
    var tags by remember { mutableStateOf(setOf<String>()) }
    var place by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val length = note.trim().length
    val valid = tags.isNotEmpty() && place.isNotEmpty() && length >= NOTE_MIN_CHARS
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    if (daily) "今天失控了" else "记录这次",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (daily) {
                        "一天只判一次。今天记过就改不了，明天重新算。只写事实，不写评价。"
                    } else {
                        "只写事实，不写评价。这段话比天数有用得多。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(18.dp))
                FieldLabel("当时是什么状态（可多选）")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    triggers.forEach { trigger ->
                        FilterChip(
                            selected = trigger in tags,
                            onClick = {
                                tags = if (trigger in tags) tags - trigger else tags + trigger
                            },
                            label = { Text(trigger, fontSize = 13.sp) },
                            shape = RoundedCornerShape(10.dp),
                            colors = chipColors()
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                FieldLabel("在哪")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    places.forEach { item ->
                        FilterChip(
                            selected = item == place,
                            onClick = { place = item },
                            label = { Text(item, fontSize = 13.sp) },
                            shape = RoundedCornerShape(10.dp),
                            colors = chipColors()
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                FieldLabel("发生了什么（至少 $NOTE_MIN_CHARS 字）")
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = {
                        Text(
                            if (daily) {
                                "比如：十点半躺下，想刷五分钟就睡，再抬头已经一点……"
                            } else {
                                "比如：躺床上刷手机，本来在等睡意，刷到一个推荐……"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                )
                Text(
                    "$length / $NOTE_MIN_CHARS",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (length >= NOTE_MIN_CHARS) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        "算了",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onSubmit(tags.toList(), place, note.trim()) },
                    enabled = valid,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text("记下", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
    selectedLabelColor = MaterialTheme.colorScheme.onSurface
)

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

/** 通用提示弹窗。用系统 AlertDialog，深色主题下自动跟随配色。 */
@Composable
fun NoticeDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("知道了", color = MaterialTheme.colorScheme.primary)
            }
        }
    )
}

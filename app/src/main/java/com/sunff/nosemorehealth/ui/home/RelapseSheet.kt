package com.sunff.nosemorehealth.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.numberpicker.NumberPicker
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.sunff.nosemorehealth.ui.theme.requirePageBackdrop
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private val TRIGGERS = listOf("无聊", "独处", "熬夜", "情绪差", "刷到内容")
private val PLACES = listOf("床上", "厕所", "沙发", "其他")

const val NOTE_MIN_CHARS = 30

/**
 * 破戒记录表单，承载在 `BlurBottomSheet` 上。
 *
 * `show` 由调用方持有、这里始终留在组合树里 —— 收起动画要它一直在场才播得出来。
 * 每次重新打开时把四个字段清空：面板关掉再开会留着上一次写了一半的字。
 *
 * 硬规则没变：触发源、地点必须选，正文至少 30 字，否则「记下」点不动。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelapseSheet(
    show: Boolean,
    backdrop: GlassBackdrop?,
    onDismiss: () -> Unit,
    onSubmit: (tags: List<String>, place: String, note: String, occurredAt: Long) -> Unit,
    triggers: List<String> = TRIGGERS,
    places: List<String> = PLACES,
    daily: Boolean = false
) {
    val sheetBackdrop = backdrop ?: requirePageBackdrop()
    var tags by rememberSaveable { mutableStateOf(setOf<String>()) }
    var place by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }

    var timeOpen by rememberSaveable { mutableStateOf(false) }
    var hour by rememberSaveable { mutableIntStateOf(0) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var openedHour by rememberSaveable { mutableIntStateOf(0) }
    var openedMinute by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(show) {
        if (show) {
            tags = emptySet()
            place = ""
            note = ""
            val now = LocalTime.now()
            hour = now.hour
            minute = now.minute
            openedHour = now.hour
            openedMinute = now.minute
            timeOpen = false
        }
    }

    LaunchedEffect(hour, openedHour, openedMinute) {
        val max = if (hour >= openedHour) openedMinute else 59
        if (minute > max) minute = max
    }

    val length = note.trim().length
    val valid = tags.isNotEmpty() && place.isNotEmpty() && length >= NOTE_MIN_CHARS

    BlurBottomSheet(
        show = show,
        title = if (daily) "今天失控了" else "记录这次",
        dimBackground = false,
        liquidGlassBackdrop = overlayDialogBackdrop(sheetBackdrop),
        onDismissRequest = onDismiss,
        endAction = {
            IconButton(
                onClick = onDismiss,
                backdrop = sheetBackdrop,
                icon = NexioIcons.Close,
                contentDescription = "关闭"
            )
        }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                // BlurBottomSheet 只做 imePadding，半屏态还会下移状态栏高度把底边溢出屏幕，
                // 底部系统手势条必须由调用方避让（手册 §3.1 / §9.3）。
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            NexioText(
                if (daily) {
                    "一天只判一次。今天记过就改不了，明天重新算。只写事实，不写评价。"
                } else {
                    "只写事实，不写评价。这段话比天数有用得多。"
                },
                style = NexioTheme.textStyles.footnote2,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            if (!daily) {
                FieldLabel("什么时候")
                Card(modifier = Modifier.fillMaxWidth()) {
                    BasicComponent(
                        title = "今天 %02d:%02d".format(hour, minute),
                        onClick = { timeOpen = true },
                        endActions = {
                            NexioText(
                                "改时间",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantActions
                            )
                        }
                    )
                }
                Spacer(Modifier.height(16.dp))
            }

            FieldLabel("当时是什么状态（可多选）")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                triggers.forEach { trigger ->
                    TagChip(
                        label = trigger,
                        selected = trigger in tags,
                        onClick = {
                            tags = if (trigger in tags) tags - trigger else tags + trigger
                        }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            FieldLabel("在哪")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                places.forEach { item ->
                    TagChip(
                        label = item,
                        selected = item == place,
                        onClick = { place = item }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            FieldLabel("发生了什么（至少 $NOTE_MIN_CHARS 字）")
            TextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = if (daily) {
                    "比如：十点半躺下，想刷五分钟就睡，再抬头已经一点……"
                } else {
                    "比如：躺床上刷手机，本来在等睡意，刷到一个推荐……"
                },
                useLabelAsPlaceholder = true,
                textStyle = NexioTheme.textStyles.body2,
                minLines = 3,
                maxLines = 6
            )
            NexioText(
                "$length / $NOTE_MIN_CHARS",
                style = NexioTheme.textStyles.footnote2,
                color = if (length >= NOTE_MIN_CHARS) {
                    NexioTheme.colorScheme.primary
                } else {
                    NexioTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            )

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors()
                ) {
                    NexioText("算了", style = NexioTheme.textStyles.button)
                }
                Button(
                    onClick = {
                        val picked = LocalDate.now()
                            .atTime(hour, minute)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                        onSubmit(
                            tags.toList(),
                            place,
                            note.trim(),
                            picked.coerceAtMost(System.currentTimeMillis())
                        )
                    },
                    enabled = valid,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    NexioText("记下", style = NexioTheme.textStyles.button)
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    // 时间滚轮。用 OverlayDialog 注册到根 Scaffold 的 popupHost，压在表单之上；
    // 关掉滚轮时下面那张表一个字都不会丢。
    OverlayDialog(
        show = show && timeOpen,
        title = "发生时间",
        summary = "只能选今天已经过去的时刻。",
        liquidGlassBackdrop = overlayDialogBackdrop(sheetBackdrop),
        onDismissRequest = { timeOpen = false },
        renderInRootScaffold = true
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NumberPicker(
                    value = hour,
                    onValueChange = { hour = it },
                    range = 0..openedHour,
                    label = { "%02d".format(it) },
                    modifier = Modifier.weight(1f)
                )
                NexioText(
                    ":",
                    style = NexioTheme.textStyles.title1,
                    color = NexioTheme.colorScheme.onBackground
                )
                NumberPicker(
                    value = minute,
                    onValueChange = { minute = it },
                    range = 0..if (hour >= openedHour) openedMinute else 59,
                    label = { "%02d".format(it) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        hour = openedHour
                        minute = openedMinute
                        timeOpen = false
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors()
                ) {
                    NexioText("取消", style = NexioTheme.textStyles.button)
                }
                Button(
                    onClick = { timeOpen = false },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    NexioText("确定", style = NexioTheme.textStyles.button)
                }
            }
        }
    }
}

/**
 * 标签：表单面板里的平铺按钮，尺寸/圆角/内边距全走 ButtonDefaults（手册 §2.5.1 / §5.3）。
 * 选中用主色实心，未选中用 6% 淡底 + 灰字，一眼分出选了什么。
 */
@Composable
private fun TagChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FlatTextButton(
        text = label,
        onClick = onClick,
        textStyle = NexioTheme.textStyles.footnote1,
        colors = if (selected) {
            ButtonDefaults.textButtonColorsPrimary()
        } else {
            ButtonDefaults.textButtonColors(
                color = NexioTheme.colorScheme.onSurface,
                textColor = NexioTheme.colorScheme.onSurfaceVariant
            )
        }
    )
}

@Composable
private fun FieldLabel(text: String) {
    NexioText(
        text,
        style = NexioTheme.textStyles.footnote1,
        color = NexioTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

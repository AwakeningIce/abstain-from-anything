package com.sunff.nosemorehealth.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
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
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private val TRIGGERS = listOf("无聊", "独处", "熬夜", "情绪差", "刷到内容")
private val PLACES = listOf("床上", "厕所", "沙发", "其他")

const val NOTE_MIN_CHARS = 30

/** 面板内容统一 16dp 横向边距，与其它页面一致。 */
private val SheetInside = DpSize(16.dp, 0.dp)

/**
 * 破戒记录表单，承载在 `GlassBottomSheet` 上。
 *
 * `show` 由调用方持有、这里始终留在组合树里 —— 收起动画要它一直在场才播得出来。
 * 每次重新打开时把四个字段清空：面板关掉再开会留着上一次写了一半的字，
 * 会让人以为自己刚才提交过了。
 *
 * 硬规则没变：触发源、地点必须选，正文至少 30 字，否则「记下」点不动。
 *
 * @param onSubmit 第四个参数是**发生**时刻。事件级破戒可以往前拨到今天的任何一分钟 ——
 *   人常常是过了一阵才回来记的，把时刻强行钉成「点下按钮的那一刻」是在编数据。
 *   日结类目没有这个入口：那种粒度只认哪一天。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelapseSheet(
    show: Boolean,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onSubmit: (tags: List<String>, place: String, note: String, occurredAt: Long) -> Unit,
    triggers: List<String> = TRIGGERS,
    places: List<String> = PLACES,
    /** 日结类目：一天只判一次，文案从「这次」变成「今天」。 */
    daily: Boolean = false
) {
    var tags by rememberSaveable { mutableStateOf(setOf<String>()) }
    var place by rememberSaveable { mutableStateOf("") }
    val note = rememberTextFieldState("")

    // 发生时刻。时分两列滚轮，日期固定是今天 —— 跨天的补记会改写「天数」那套账，
    // 不该藏在一次随手记录里。
    var timeOpen by rememberSaveable { mutableStateOf(false) }
    var hour by rememberSaveable { mutableIntStateOf(0) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    // 打开表单那一刻的「现在」。既用来定可选上限（不能选未来），
    // 也用来做初始值 —— 不拨就是刚才。
    var openedHour by rememberSaveable { mutableIntStateOf(0) }
    var openedMinute by rememberSaveable { mutableIntStateOf(0) }

    // 面板是常驻的，状态会跨开关存活。每次打开清一遍，等于「新的一张表」。
    LaunchedEffect(show) {
        if (show) {
            tags = emptySet()
            place = ""
            note.setTextAndPlaceCursorAtEnd("")
            val now = LocalTime.now()
            hour = now.hour
            minute = now.minute
            openedHour = now.hour
            openedMinute = now.minute
            timeOpen = false
        }
    }

    // 从「当前小时」拨回更早的小时，分钟的上限就放开到 59；
    // 再拨回来时把超出当前分钟的分钟数收回去，否则滚轮显示的数和实际记录的会不一样。
    LaunchedEffect(hour, openedHour, openedMinute) {
        val max = if (hour >= openedHour) openedMinute else 59
        if (minute > max) minute = max
    }

    val length = note.text.trim().length
    val valid = tags.isNotEmpty() && place.isNotEmpty() && length >= NOTE_MIN_CHARS

    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = if (daily) "今天失控了" else "记录这次",
        insideMargin = SheetInside,
        endAction = {
            GlassIconButton(onClick = onDismiss) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = "关闭",
                    tint = MiuixTheme.colorScheme.onBackground
                )
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                if (daily) {
                    "一天只判一次。今天记过就改不了，明天重新算。只写事实，不写评价。"
                } else {
                    "只写事实，不写评价。这段话比天数有用得多。"
                },
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )

            Spacer(Modifier.height(16.dp))

            // 日结类目不给时刻：它是「今天失控了」，记到分钟是假精度。
            if (!daily) {
                FieldLabel("什么时候")
                Card(modifier = Modifier.fillMaxWidth()) {
                    // 时间本身就是这一行的标题。再写一遍「发生时间 / 今天 02:35」
                    // 等于用三行说同一件事，而上面那行标签已经交代过了。
                    BasicComponent(
                        title = "今天 %02d:%02d".format(hour, minute),
                        onClick = { timeOpen = true },
                        endActions = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                modifier = Modifier.size(16.dp)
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
            GlassTextField(
                state = note,
                modifier = Modifier.fillMaxWidth(),
                // 例子放占位符里，字段名已经写在上面那行小字上了 —— 两处都写会重复。
                label = if (daily) {
                    "比如：十点半躺下，想刷五分钟就睡，再抬头已经一点……"
                } else {
                    "比如：躺床上刷手机，本来在等睡意，刷到一个推荐……"
                },
                useLabelAsPlaceholder = true,
                textStyle = MiuixTheme.textStyles.body2,
                lineLimits = TextFieldLineLimits.MultiLine(
                    minHeightInLines = 3,
                    maxHeightInLines = 6
                )
            )
            Text(
                "$length / $NOTE_MIN_CHARS",
                style = MiuixTheme.textStyles.footnote2,
                color = if (length >= NOTE_MIN_CHARS) {
                    MiuixTheme.colorScheme.primary
                } else {
                    MiuixTheme.colorScheme.onBackgroundVariant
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
                    Text("算了", style = MiuixTheme.textStyles.button)
                }
                Button(
                    onClick = {
                        // 选到的那一分钟 → 今天那个时刻的毫秒。再夹一次上限：
                        // 表单开着的时候时间也在走，夹住才不会记出未来时刻。
                        val picked = LocalDate.now()
                            .atTime(hour, minute)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                        onSubmit(
                            tags.toList(),
                            place,
                            note.text.toString().trim(),
                            picked.coerceAtMost(System.currentTimeMillis())
                        )
                    },
                    enabled = valid,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    Text("记下", style = MiuixTheme.textStyles.button)
                }
            }

            // 28dp 而不是 16dp：表单高度正好撑到屏幕下沿，按钮离手势条太近会误触。
            Spacer(Modifier.height(28.dp))
        }
    }

    // 时间滚轮。和表单并存、各自一个 sheet：整块面板留在 DOM 里，
    // 关掉滚轮时下面那张表一个字都不会丢。
    //
    // miuix 没有现成的 TimePicker（M3 那个是表盘，跟这套轮盘语言是两种东西），
    // 用两列 `NumberPicker` 拼 —— 和设置页的预警时间是同一个做法。
    GlassBottomSheet(
        show = show && timeOpen,
        onDismissRequest = { timeOpen = false },
        backdrop = backdrop,
        title = "发生时间",
        insideMargin = SheetInside,
        endAction = {
            GlassIconButton(onClick = { timeOpen = false }) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                    contentDescription = "关闭",
                    tint = MiuixTheme.colorScheme.onBackground
                )
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = padding.calculateTopPadding())
        ) {
            Text(
                "只能选今天已经过去的时刻。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NumberPicker(
                    value = hour,
                    onValueChange = { hour = it },
                    // 上限封在当前小时：滚不到未来。
                    range = 0..openedHour,
                    label = { "%02d".format(it) },
                    modifier = Modifier.weight(1f)
                )
                Text(
                    ":",
                    style = MiuixTheme.textStyles.title1,
                    color = MiuixTheme.colorScheme.onBackground
                )
                NumberPicker(
                    value = minute,
                    onValueChange = { minute = it },
                    // 当前这一小时里只能到「现在」那一分；更早的小时就是整点 59 分。
                    range = 0..if (hour >= openedHour) openedMinute else 59,
                    label = { "%02d".format(it) },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        // 取消就退回打开表单时的时刻，不留下一个拨到一半的值。
                        hour = openedHour
                        minute = openedMinute
                        timeOpen = false
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors()
                ) {
                    Text("取消", style = MiuixTheme.textStyles.button)
                }
                Button(
                    onClick = { timeOpen = false },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    Text("确定", style = MiuixTheme.textStyles.button)
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * 标签。miuix 没有 FilterChip，用最小号的 Button 拼一个：
 * 未选中是中性灰（secondaryVariant），选中是 primary 实心 —— 一眼能分出选了什么。
 */
@Composable
private fun TagChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        cornerRadius = 10.dp,
        minWidth = 44.dp,
        minHeight = 34.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        colors = if (selected) {
            ButtonDefaults.buttonColors(
                color = MiuixTheme.colorScheme.primary,
                contentColor = MiuixTheme.colorScheme.onPrimary
            )
        } else {
            ButtonDefaults.buttonColors(
                color = MiuixTheme.colorScheme.secondaryVariant,
                contentColor = MiuixTheme.colorScheme.onSecondaryVariant
            )
        }
    ) {
        Text(label, style = MiuixTheme.textStyles.footnote1)
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onBackgroundVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

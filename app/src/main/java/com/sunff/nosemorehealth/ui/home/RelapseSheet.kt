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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val TRIGGERS = listOf("无聊", "独处", "熬夜", "情绪差", "刷到内容")
private val PLACES = listOf("床上", "厕所", "沙发", "其他")

const val NOTE_MIN_CHARS = 30

/** 面板内容统一 16dp 横向边距，与其它页面一致。 */
private val SheetInside = DpSize(16.dp, 0.dp)

/**
 * 破戒记录表单，承载在 `GlassBottomSheet` 上。
 *
 * `show` 由调用方持有、这里始终留在组合树里 —— 收起动画要它一直在场才播得出来。
 * 每次重新打开时把三个字段清空：面板关掉再开会留着上一次写了一半的字，
 * 会让人以为自己刚才提交过了。
 *
 * 硬规则没变：触发源、地点必须选，正文至少 30 字，否则「记下」点不动。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelapseSheet(
    show: Boolean,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onSubmit: (tags: List<String>, place: String, note: String) -> Unit,
    triggers: List<String> = TRIGGERS,
    places: List<String> = PLACES,
    /** 日结类目：一天只判一次，文案从「这次」变成「今天」。 */
    daily: Boolean = false
) {
    var tags by rememberSaveable { mutableStateOf(setOf<String>()) }
    var place by rememberSaveable { mutableStateOf("") }
    val note = rememberTextFieldState("")

    // 面板是常驻的，状态会跨开关存活。每次打开清一遍，等于「新的一张表」。
    LaunchedEffect(show) {
        if (show) {
            tags = emptySet()
            place = ""
            note.setTextAndPlaceCursorAtEnd("")
        }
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
                    onClick = { onSubmit(tags.toList(), place, note.text.toString().trim()) },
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

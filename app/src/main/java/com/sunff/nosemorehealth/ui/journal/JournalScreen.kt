package com.sunff.nosemorehealth.ui.journal

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.haooz.nexioui.basiccomponent.BasicComponent
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.sunff.nosemorehealth.data.JournalEntity
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.Quote
import com.sunff.nosemorehealth.domain.Quotes
import com.sunff.nosemorehealth.ui.theme.AppCardPadding
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing
import com.sunff.nosemorehealth.ui.theme.PageHorizontalPadding
import java.time.LocalTime

private const val NOTE_MIN_CHARS = 10

@Composable
fun JournalScreen(
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    scrollBehavior: SharedScrollBehavior? = null,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    minContentHeight: Dp = 0.dp,
) {
    val vm: JournalViewModel = viewModel()
    val ui by vm.ui.collectAsState()

    var backfillOpen by rememberSaveable { mutableStateOf(false) }

    // 补足滚动内容高度：内容不足一屏时 verticalScroll 没有滚动区间，
    // 全局 NexioOverscrollFactory 进不了越界分支，回弹就会消失。
    BoxWithConstraints(modifier.fillMaxSize()) {
        val minScrollContent = maxOf(maxHeight + 80.dp, minContentHeight)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .scrollEdge(scrollState, scrollBehavior, overscroll = false)
                .scrollEndHaptic()
                .padding(horizontal = PageHorizontalPadding)
        ) {
            Column(Modifier.fillMaxWidth().heightIn(min = minScrollContent)) {
        Spacer(Modifier.height(AppCardSpacing + topPadding))

        NexioText(
            text = if (ui.unconfirmed > 0) {
                "还有 ${ui.unconfirmed} 天没有任何记录，那几天的天数是虚的。"
            } else {
                "每天留一句，或者读完一条就走。"
            },
            style = NexioTheme.textStyles.footnote1,
            color = if (ui.unconfirmed > 0) {
                NexioTheme.colorScheme.onBackground
            } else {
                NexioTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 6.dp)
        )

        Spacer(Modifier.height(16.dp))

        val todayEntry = ui.today
        if (todayEntry != null) {
            SealedCard(todayEntry, "今天")
        } else {
            if (ui.relapseToday) {
                NexioText(
                    "今天已经通过破戒记录留过字了，这里可以空着。",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 10.dp)
                )
            }
            key(ui.todayIndex) {
                JournalEditor(
                    dayIndex = ui.todayIndex,
                    title = "今天",
                    commitLabel = "封存今天",
                    onWriteText = { vm.writeText(ui.todayIndex, it, false) },
                    onReadQuote = { vm.markQuoteRead(ui.todayIndex, false) }
                )
            }
        }

        if (ui.yesterday == null) {
            Spacer(Modifier.height(4.dp))
            if (!backfillOpen) {
                FlatTextButton(
                    text = "补一句昨天的",
                    onClick = { backfillOpen = true },
                    textStyle = NexioTheme.textStyles.footnote1,
                    textColor = NexioTheme.colorScheme.primary
                )
            } else {
                key(ui.yesterdayIndex) {
                    JournalEditor(
                        dayIndex = ui.yesterdayIndex,
                        title = "补写 · 昨天",
                        commitLabel = "封存昨天",
                        onWriteText = { vm.writeText(ui.yesterdayIndex, it, true) },
                        onReadQuote = { vm.markQuoteRead(ui.yesterdayIndex, true) }
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        SmallTitle(
            text = "过往",
            insideMargin = PaddingValues(start = 6.dp, bottom = 6.dp)
        )

        if (ui.history.isEmpty()) {
            NexioText(
                "还没有记录。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ui.history.forEachIndexed { index, entry ->
                        if (index > 0) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                        HistoryRow(entry)
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp + bottomPadding))
            }
        }
    }
}

@Composable
private fun JournalEditor(
    dayIndex: Long,
    title: String,
    commitLabel: String,
    onWriteText: (String) -> Unit,
    onReadQuote: () -> Unit
) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable(dayIndex) { mutableStateOf("") }
    val quote: Quote = remember(dayIndex) {
        Quotes.pickForHour(LocalTime.now().hour, seedMinute = dayIndex * 37 + 11)
    }
    val length = text.trim().length

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(AppCardPadding)) {
            NexioText(
                title,
                style = NexioTheme.textStyles.title4,
                color = NexioTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(12.dp))

            // 卡片里不能放带 backdrop 的 SegmentedControl：它画在整页 layerBackdrop
            // 录制层内会采到自己（SoftGlass README §七.1，RootScreen 的统计页同理）。
            // 已有一层卡片，用无玻璃的 FlatTextButton（手册 §5.3）：选中主色实心，未选中淡底灰字。
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlatTextButton(
                    text = "写一句",
                    onClick = { mode = 0 },
                    modifier = Modifier.weight(1f),
                    textStyle = NexioTheme.textStyles.button,
                    colors = if (mode == 0) {
                        ButtonDefaults.textButtonColorsPrimary()
                    } else {
                        ButtonDefaults.textButtonColors(
                            color = NexioTheme.colorScheme.onSurface,
                            textColor = NexioTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                FlatTextButton(
                    text = "读一条",
                    onClick = { mode = 1 },
                    modifier = Modifier.weight(1f),
                    textStyle = NexioTheme.textStyles.button,
                    colors = if (mode == 1) {
                        ButtonDefaults.textButtonColorsPrimary()
                    } else {
                        ButtonDefaults.textButtonColors(
                            color = NexioTheme.colorScheme.onSurface,
                            textColor = NexioTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }

            Spacer(Modifier.height(14.dp))

            if (mode == 0) {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = "今天什么感觉？一句话就够。",
                    useLabelAsPlaceholder = true,
                    textStyle = NexioTheme.textStyles.body2,
                    minLines = 3,
                    maxLines = 6
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    NexioText(
                        "$length / $NOTE_MIN_CHARS",
                        style = NexioTheme.textStyles.footnote1,
                        color = if (length >= NOTE_MIN_CHARS) {
                            NexioTheme.colorScheme.primary
                        } else {
                            NexioTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onWriteText(text.trim()) },
                    enabled = length >= NOTE_MIN_CHARS,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    NexioText(commitLabel, style = NexioTheme.textStyles.button)
                }
            } else {
                NexioText(
                    text = quote.text,
                    style = NexioTheme.textStyles.paragraph,
                    color = NexioTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onReadQuote,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    NexioText("读完了", style = NexioTheme.textStyles.button)
                }
            }
        }
    }
}

@Composable
private fun SealedCard(entry: JournalEntity, label: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(AppCardPadding)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                NexioText(
                    label,
                    style = NexioTheme.textStyles.title4,
                    color = NexioTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                NexioText(
                    if (entry.backfilled) "补写 · 已封存" else "已封存",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            val body = if (entry.content.isNotBlank()) {
                entry.content
            } else {
                "读完了 ${entry.quotesRead} 条文案。"
            }
            NexioText(
                body,
                style = NexioTheme.textStyles.body2,
                color = NexioTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun HistoryRow(entry: JournalEntity) {
    val date = DayCut.localDateOf(entry.dayIndex)
    val weekday = "周" + listOf("一", "二", "三", "四", "五", "六", "日")[date.dayOfWeek.value - 1]
    val body = if (entry.content.isNotBlank()) entry.content else "读完了 ${entry.quotesRead} 条文案"

    BasicComponent(
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        endActions = if (entry.backfilled) {
            {
                NexioText(
                    "补写",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            null
        }
    ) {
        NexioText(
            "${date.monthValue} 月 ${date.dayOfMonth} 日 · $weekday",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(3.dp))
        NexioText(
            body,
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurface,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

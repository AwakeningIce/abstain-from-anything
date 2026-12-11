package com.sunff.nosemorehealth.ui.journal

import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunff.nosemorehealth.data.JournalEntity
import com.sunff.nosemorehealth.domain.DayCut
import com.sunff.nosemorehealth.domain.Quote
import com.sunff.nosemorehealth.domain.Quotes
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalTime

private const val NOTE_MIN_CHARS = 10

private val CardInside = PaddingValues(18.dp)

@Composable
fun JournalScreen(
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    // 滚动内容的最小高度。由 `RootScreen` 传视口高度 + 1dp 进来。
    //
    // 为什么需要：`verticalScroll` 的滚动余量是「内容高 − 视口高」。内容不足一屏时
    // 余量是 0，拖动整段被丢弃 —— 页面看着是死的（不滚、也不回弹），
    // 和内容较长的设置页完全是两种手感。补 1dp 余量之后拖动会被交给 overscroll，
    // 短页面也能像长页面那样有拉伸回弹。
    minContentHeight: Dp = 0.dp,
) {
    val vm: JournalViewModel = viewModel()
    val ui by vm.ui.collectAsState()

    var backfillOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .heightIn(min = minContentHeight)
            .padding(horizontal = 16.dp)
    ) {
        // 顶栏那份留白进滚动内侧：内容从玻璃顶栏底下穿过去（同首页）。
        Spacer(Modifier.height(topPadding + 16.dp))

        Text(
            text = if (ui.unconfirmed > 0) {
                "还有 ${ui.unconfirmed} 天没有任何记录，那几天的天数是虚的。"
            } else {
                "每天留一句，或者读完一条就走。"
            },
            style = MiuixTheme.textStyles.footnote1,
            color = if (ui.unconfirmed > 0) {
                MiuixTheme.colorScheme.onBackground
            } else {
                MiuixTheme.colorScheme.onBackgroundVariant
            },
            modifier = Modifier.padding(horizontal = 6.dp)
        )

        Spacer(Modifier.height(16.dp))

        val todayEntry = ui.today
        if (todayEntry != null) {
            SealedCard(todayEntry, "今天")
        } else {
            if (ui.relapseToday) {
                Text(
                    "今天已经通过破戒记录留过字了，这里可以空着。",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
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
                TextButton(
                    text = "补一句昨天的",
                    onClick = { backfillOpen = true },
                    textStyle = MiuixTheme.textStyles.footnote1,
                    colors = MiuixTheme.colorScheme.let {
                        top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColors(
                            textColor = it.primary
                        )
                    }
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

        Spacer(Modifier.height(20.dp))
        SmallTitle(
            text = "过往",
            insideMargin = PaddingValues(start = 6.dp, bottom = 6.dp)
        )

        if (ui.history.isEmpty()) {
            Text(
                "还没有记录。",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ui.history.forEachIndexed { index, entry ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MiuixTheme.colorScheme.dividerLine,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        HistoryRow(entry)
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp + bottomPadding))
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
    val state = rememberTextFieldState("")
    val quote: Quote = remember(dayIndex) {
        Quotes.pickForHour(LocalTime.now().hour, seedMinute = dayIndex * 37 + 11)
    }
    val length = state.text.trim().length

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardInside)) {
            Text(
                title,
                style = MiuixTheme.textStyles.title4,
                color = MiuixTheme.colorScheme.onSurfaceContainer
            )

            Spacer(Modifier.height(12.dp))

            // TabRow 的默认配色是按「坐在页面底色上」设计的：未选中项填 surface（= 页面底）
            // 再描 1dp outline。放进卡片里就会变成两个洞。这里改成透明底 + 声调色选中。
            TabRow(
                tabs = listOf("写一句", "读一条"),
                selectedTabIndex = mode,
                onTabSelected = { mode = it },
                modifier = Modifier.fillMaxWidth(),
                colors = TabRowDefaults.tabRowColors(
                    backgroundColor = Color.Transparent,
                    selectedBackgroundColor = MiuixTheme.colorScheme.secondaryContainer,
                    contentColor = MiuixTheme.colorScheme.onSurfaceContainerVariant,
                    selectedContentColor = MiuixTheme.colorScheme.onSurfaceContainer,
                )
            )

            Spacer(Modifier.height(14.dp))

            if (mode == 0) {
                GlassTextField(
                    state = state,
                    modifier = Modifier.fillMaxWidth(),
                    label = "今天什么感觉？一句话就够。",
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.MultiLine(
                        minHeightInLines = 3,
                        maxHeightInLines = 6
                    )
                )
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$length / $NOTE_MIN_CHARS",
                        style = MiuixTheme.textStyles.footnote2,
                        color = if (length >= NOTE_MIN_CHARS) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurfaceContainerVariant
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onWriteText(state.text.toString()) },
                    enabled = length >= NOTE_MIN_CHARS,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    Text(commitLabel, style = MiuixTheme.textStyles.button)
                }
            } else {
                Text(
                    text = quote.text,
                    style = MiuixTheme.textStyles.paragraph,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onReadQuote,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    Text("读完了", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

@Composable
private fun SealedCard(entry: JournalEntity, label: String) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(CardInside)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    style = MiuixTheme.textStyles.title4,
                    color = MiuixTheme.colorScheme.onSurfaceContainer
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (entry.backfilled) "补写 · 已封存" else "已封存",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            val body = if (entry.content.isNotBlank()) {
                entry.content
            } else {
                "读完了 ${entry.quotesRead} 条文案。"
            }
            Text(
                body,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainer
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
                Text(
                    "补写",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                )
            }
        } else {
            null
        }
    ) {
        Text(
            "${date.monthValue} 月 ${date.dayOfMonth} 日 · $weekday",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
        Spacer(Modifier.height(3.dp))
        Text(
            body,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceContainer,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

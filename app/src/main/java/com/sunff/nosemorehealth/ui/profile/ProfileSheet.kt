package com.sunff.nosemorehealth.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.sunff.nosemorehealth.data.Outcome
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.Category
import com.sunff.nosemorehealth.domain.SubTag
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd")

/** 面板内容统一用 16dp 横向内边距，跟其它页面的 16dp 页面边距对齐。 */
private val SheetInside = DpSize(16.dp, 0.dp)

private val CardInside = PaddingValues(16.dp)

/** 目标天数只收数字、最多四位 —— 四位数已经到 3650 的上限附近，再多没有意义。 */
private val DigitsMax4 = InputTransformation {
    val typed = asCharSequence()
    if (typed.length > 4 || typed.any { !it.isDigit() }) revertAllChanges()
}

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
 *
 * `show` 由外面持有、这里始终留在组合树里 —— 收起动画要它一直在场才播得出来；
 * 条件组合（`if (open) ProfileSheet(...)`）会在关闭的瞬间把整棵树抽掉，只剩背景一黑。
 */
@Composable
fun ProfileSheet(
    show: Boolean,
    profiles: List<ProfileEntity>,
    active: ProfileEntity?,
    activeDays: Int,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onOpenHistory: (ProfileEntity) -> Unit,
    onEndActive: () -> Unit,
    onStartNew: () -> Unit
) {
    val ended = profiles.filter { it.endedAt != null }.sortedByDescending { it.endedAt }

    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = "档案",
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
                // 顶栏高度由面板算好传进来：内容从这里往下排，标题那一行不会被盖住。
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                "一次只戒一类。换目标不是切视图，是结束一段、开始一段。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )

            Spacer(Modifier.height(14.dp))

            if (active == null) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = CardInside
                ) {
                    Text(
                        "现在没有进行中的一段",
                        style = MiuixTheme.textStyles.title4,
                        color = MiuixTheme.colorScheme.onSurfaceContainer
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "开一段新的，从第 0 天开始。",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                    )
                }
            } else {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = CardInside
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            active.displayName,
                            style = MiuixTheme.textStyles.title4,
                            color = MiuixTheme.colorScheme.onSurfaceContainer
                        )
                        Text(
                            "进行中",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.primary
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
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(
                        color = MiuixTheme.colorScheme.dividerLine,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        // 破坏性动作用 error 色，不用 primary：这一下是收尾，不是推进。
                        // 底色给透明 —— TextButton 默认填 secondaryVariant，在卡片上会多出一个药丸。
                        TextButton(
                            text = "结束这段",
                            onClick = onEndActive,
                            textStyle = MiuixTheme.textStyles.footnote1,
                            colors = ButtonDefaults.textButtonColors(
                                color = Color.Transparent,
                                disabledColor = Color.Transparent,
                                textColor = MiuixTheme.colorScheme.error
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = onStartNew,
                enabled = active == null,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary()
            ) {
                Text("开始新的", style = MiuixTheme.textStyles.button)
            }

            if (active != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "想换目标，先结束当前这一段 —— 结束要写一句为什么，它会永久留在下面。",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant
                )
            }

            if (ended.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                SmallTitle(text = "历史档案", insideMargin = PaddingValues(bottom = 6.dp))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        ended.forEachIndexed { index, p ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MiuixTheme.colorScheme.dividerLine,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                            HistoryRow(p) { onOpenHistory(p) }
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
        Text(
            value,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurfaceContainer
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
    }
}

@Composable
private fun HistoryRow(p: ProfileEntity, onClick: () -> Unit) {
    BasicComponent(
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        onClick = onClick,
        endActions = {
            Text(
                outcomeLabel(p.outcome, p.endedAt != null),
                style = MiuixTheme.textStyles.footnote2,
                color = if (p.outcome == Outcome.ACHIEVED) {
                    MiuixTheme.colorScheme.primary
                } else {
                    MiuixTheme.colorScheme.onSurfaceContainerVariant
                }
            )
        }
    ) {
        Text(
            p.displayName,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceContainer
        )
        Spacer(Modifier.height(3.dp))
        Text(
            "${dateOf(p.startedAt)} → ${p.endedAt?.let { dateOf(it) } ?: "现在"}" +
                if (p.isImported) " · 导入" else "",
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceContainerVariant
        )
    }
}

/**
 * 开新档案。类目是参数，不是分支 —— 加类目不用改这里。
 *
 * 目标天数开档后不可改：能改就等于能把「90 天」改成「30 天」通关。
 */
@Composable
fun StartProfileSheet(
    show: Boolean,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onConfirm: (Category, SubTag?, Int) -> Unit
) {
    var category by rememberSaveable { mutableStateOf(Categories.PORN.id) }
    var subTagId by rememberSaveable { mutableStateOf<String?>(null) }
    var custom by rememberSaveable { mutableStateOf(false) }
    // 天数的唯一真源是输入框的文字：选预设也是往里写字，不再维护第二份 goalText，
    // 否则「切到自定义」时输入框和预设会各说各话。
    val goalInput = rememberTextFieldState(Category.DEFAULT_GOAL_DAYS.toString())

    val cat = Categories.byId(category)
    val goal = goalInput.text.toString().toIntOrNull() ?: 0
    val needSub = cat.requiresSubTag && cat.subTag(subTagId) == null
    val valid = goal in 1..3650 && !needSub

    val presets = Category.GOAL_PRESETS
    // 下拉的当前项按「天数是不是预设」算；手填了 45 就显示「自定义」，填回 90 就显示「90 天」。
    val goalIndex = presets.indexOf(goal).takeIf { it >= 0 } ?: presets.size

    GlassBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = "开始新的一段",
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
                "选一类要戒的东西。之前那段会留在历史里，这一段从第 0 天算。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )

            Spacer(Modifier.height(14.dp))

            // 没有用分段控件（TabRow）：五个类目名全是三个汉字，一行放不下的结果是
            // 被截成「戒手…」「自定…」。下拉不受宽度限制，也是 MIUI 表单的常见形态。
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(vertical = 4.dp)
            ) {
                GlassDropdownPreference(
                    title = "戒什么",
                    items = Categories.ALL.map { it.name },
                    selectedIndex = Categories.ALL.indexOfFirst { it.id == category }
                        .coerceAtLeast(0),
                    onSelectedIndexChange = { index ->
                        category = Categories.ALL[index].id
                        subTagId = null
                    },
                    backdrop = backdrop
                )

                if (cat.requiresSubTag) {
                    RowDivider()
                    GlassDropdownPreference(
                        title = "具体是哪个",
                        summary = if (needSub) {
                            "「${cat.name}」本身没有判定标准，得选到具体哪一类。"
                        } else {
                            null
                        },
                        items = cat.subTags.map { it.name },
                        // -1 = 还没选。下拉用 getOrNull 取当前值，-1 就是空着，不会越界。
                        selectedIndex = cat.subTags.indexOfFirst { it.id == subTagId },
                        onSelectedIndexChange = { subTagId = cat.subTags[it].id },
                        backdrop = backdrop
                    )
                }

                RowDivider()
                GlassDropdownPreference(
                    title = "多少天算戒住",
                    items = presets.map { "$it 天" } + "自定义",
                    selectedIndex = goalIndex,
                    onSelectedIndexChange = { index ->
                        if (index < presets.size) {
                            custom = false
                            goalInput.setTextAndPlaceCursorAtEnd(presets[index].toString())
                        } else {
                            custom = true
                            goalInput.setTextAndPlaceCursorAtEnd("")
                        }
                    },
                    backdrop = backdrop
                )

                if (custom) {
                    GlassTextField(
                        state = goalInput,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
                        label = "天数 · 1 到 3650",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = DigitsMax4
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "开档后这个数就锁住了，不能改小 —— 否则「达标」可以自己给自己发。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )

            if (!cat.detailed) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "这一类还没写专属文案和标签，先用一套通用标签顶替；预警前两周会明显不准。",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant
                )
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { onConfirm(cat, cat.subTag(subTagId), goal) },
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColorsPrimary()
            ) {
                Text("开始", style = MiuixTheme.textStyles.button)
            }

            Spacer(Modifier.height(8.dp))
            Text(
                "今天算第 0 天，明天是第 1 天。",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** 表单里两行之间的分隔线，左右留出与行内容一致的 16dp。 */
@Composable
private fun RowDivider() {
    HorizontalDivider(
        color = MiuixTheme.colorScheme.dividerLine,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

/** 结束一段必须写理由：放弃本身也是一条该被记下的数据。 */
@Composable
fun EndProfileDialog(
    show: Boolean,
    displayName: String,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val reason = rememberTextFieldState("")
    val filled = reason.text.isNotBlank()

    GlassDialog(
        show = show,
        onDismissRequest = onDismiss,
        backdrop = backdrop,
        title = "结束「$displayName」",
        summary = "结束不是删除。这一段会永久留在档案列表里，没达成的标「未成功」，" +
            "达成过的仍写「已达成」，记录和链都还在。"
    ) {
        Column(Modifier.fillMaxWidth()) {
            GlassTextField(
                state = reason,
                modifier = Modifier.fillMaxWidth(),
                label = "为什么结束 · 一句就够，写给以后的自己看",
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4)
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassDialogButton(
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Normal,
                    onClick = onDismiss
                ) {
                    Text("再想想", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Destructive,
                    enabled = filled,
                    onClick = { onConfirm(reason.text.toString().trim()) }
                ) {
                    Text("结束", style = MiuixTheme.textStyles.button)
                }
            }
        }
    }
}

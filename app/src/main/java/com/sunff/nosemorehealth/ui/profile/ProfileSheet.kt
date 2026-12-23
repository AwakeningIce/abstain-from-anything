package com.sunff.nosemorehealth.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.iconbutton.IconButtonDefaults
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.textbutton.TextButtonDefaults
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.sunff.nosemorehealth.data.Outcome
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.Category
import com.sunff.nosemorehealth.domain.SubTag
import com.sunff.nosemorehealth.ui.theme.AppCardPadding
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing
import com.sunff.nosemorehealth.ui.theme.NoMelt
import com.sunff.nosemorehealth.ui.theme.requirePageBackdrop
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
    backdrop: GlassBackdrop?,
    onDismiss: () -> Unit,
    onOpenHistory: (ProfileEntity) -> Unit,
    onEndActive: () -> Unit,
    onStartNew: () -> Unit
) {
    val sheetBackdrop = backdrop ?: requirePageBackdrop()
    val ended = profiles.filter { it.endedAt != null }.sortedByDescending { it.endedAt }

    BlurBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        dimBackground = false,
        liquidGlassBackdrop = overlayDialogBackdrop(sheetBackdrop),
        title = "档案",
        startAction = {
            IconButton(
                onClick = onDismiss,
                backdrop = sheetBackdrop,
                icon = NexioIcons.Close,
                contentDescription = "关闭",
                modifier = Modifier.padding(start = 16.dp),
                iconSize = IconButtonDefaults.IconSize,
                // 与右侧 TextButton 的库内默认最小高度等高，不压扁任何一侧。
                buttonHeight = TextButtonDefaults.MinHeight
            )
        },
        // 按手册 §9.3 / §13.2 用库内 TextButton 做常驻主操作；外层定宽只为约束
        // TextButton 内部 fillMaxWidth 的横向尺寸，高度直接走库内 MinHeight = 48dp。
        // 宽度按库内实际排版反算：17sp 四字约 68dp + TextButtonDefaults.HorizontalPadding
        // 左右各 24dp = 116dp，取 132dp，既保证不折行，又与左侧 48dp 圆形按钮视觉平衡。
        // 注意：绝不能把 TextButton 压到 IconButtonDefaults.ButtonHeight(42dp)，
        // 否则 12dp×2 的 VerticalPadding + 17sp 文字会超出，按钮下缘与阴影被裁。
        endAction = {
            Box(
                Modifier
                    .padding(end = 16.dp)
                    .width(132.dp)
            ) {
                TextButton(
                    text = "开始新的",
                    onClick = onStartNew,
                    backdrop = sheetBackdrop,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = active == null
                )
            }
        }
    ) {
        NoMelt {
        // 严格照 gallery SheetBody(topInset = 66.dp)：先滚动，再左右 16dp / 底部 65dp，
        // 内容顶部用 Spacer 让出悬浮标题栏，底部留出手势条与弹窗圆角。
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 65.dp)
        ) {
            Spacer(Modifier.height(66.dp))
            NexioText(
                "一次只戒一类。换目标不是切视图，是结束一段、开始一段。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(AppCardSpacing))

            if (active == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = AppCardPadding
                ) {
                    NexioText(
                        "现在没有进行中的一段",
                        style = NexioTheme.textStyles.title4,
                        color = NexioTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    NexioText(
                        "开一段新的，从第 0 天开始。",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = AppCardPadding
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NexioText(
                            active.displayName,
                            style = NexioTheme.textStyles.title4,
                            color = NexioTheme.colorScheme.onSurface
                        )
                        NexioText(
                            "进行中",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.primary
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
                        NexioText(
                            "从备份恢复 · 源链头 ${active.sourceHead?.take(8) ?: "—"}…",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(top = 10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        // 破坏性动作用 error 色，不用 primary：这一下是收尾，不是推进。
                        FlatTextButton(
                            text = "结束这段",
                            onClick = onEndActive,
                            textStyle = NexioTheme.textStyles.footnote1,
                            colors = ButtonDefaults.textButtonColors(
                                alpha = 0f,
                                textColor = NexioTheme.colorScheme.error
                            )
                        )
                    }
                }
            }

            if (active != null) {
                Spacer(Modifier.height(AppCardSpacing))
                NexioText(
                    "想换目标，先结束当前这一段 —— 结束要写一句为什么，它会永久留在下面。",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
            }

            if (ended.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                SmallTitle(text = "历史档案", insideMargin = PaddingValues(bottom = AppCardSpacing))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        ended.forEachIndexed { index, p ->
                            if (index > 0) {
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                            HistoryRow(p) { onOpenHistory(p) }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun MiniStat(value: String, label: String) {
    Column {
        NexioText(
            value,
            style = NexioTheme.textStyles.body1,
            color = NexioTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(2.dp))
        NexioText(
            label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HistoryRow(p: ProfileEntity, onClick: () -> Unit) {
    BasicComponent(
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        onClick = onClick,
        endActions = {
            NexioText(
                outcomeLabel(p.outcome, p.endedAt != null),
                style = NexioTheme.textStyles.footnote1,
                color = if (p.outcome == Outcome.ACHIEVED) {
                    NexioTheme.colorScheme.primary
                } else {
                    NexioTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    ) {
        NexioText(
            p.displayName,
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(3.dp))
        NexioText(
            "${dateOf(p.startedAt)} → ${p.endedAt?.let { dateOf(it) } ?: "现在"}" +
                if (p.isImported) " · 导入" else "",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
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
    backdrop: GlassBackdrop?,
    onDismiss: () -> Unit,
    onConfirm: (Category, SubTag?, Int, String) -> Unit
) {
    val sheetBackdrop = backdrop ?: requirePageBackdrop()
    val dropdownBackdrop = overlayDialogBackdrop(sheetBackdrop)
    var category by rememberSaveable { mutableStateOf(Categories.PORN.id) }
    var subTagId by rememberSaveable { mutableStateOf<String?>(null) }
    var customName by rememberSaveable { mutableStateOf("") }
    var custom by rememberSaveable { mutableStateOf(false) }
    // 天数的唯一真源是输入框的文字：选预设也是往里写字，不再维护第二份 goalText，
    // 否则「切到自定义」时输入框和预设会各说各话。
    var goalInput by rememberSaveable { mutableStateOf(Category.DEFAULT_GOAL_DAYS.toString()) }

    val cat = Categories.byId(category)
    val goal = goalInput.toIntOrNull() ?: 0
    val needSub = cat.requiresSubTag && cat.subTag(subTagId) == null
    val needCustomName = cat.id == Categories.CUSTOM.id
    val displayName = if (needCustomName) customName.trim() else cat.displayNameOf(subTagId)
    val valid = goal in 1..3650 && !needSub && (!needCustomName || displayName.isNotEmpty())

    val presets = Category.GOAL_PRESETS
    // 下拉的当前项按「天数是不是预设」算；手填了 45 就显示「自定义」，填回 90 就显示「90 天」。
    val goalIndex = presets.indexOf(goal).takeIf { it >= 0 } ?: presets.size

    // 用 OverlayDialog 而非 BlurBottomSheet：库内 OverlayDialog 自带内层弹层宿主
    // （NexioDialogInnerHost），其中的 OptionDropdownMenu 能在同一窗口正确锚定并画出玻璃下拉；
    // BlurBottomSheet 在独立 Popup 窗口里会让下拉锚点失效，触发文字消失但列表不出现。
    OverlayDialog(
        show = show,
        onDismissRequest = onDismiss,
        enableWindowDim = false,
        liquidGlassBackdrop = dropdownBackdrop,
        title = "开始新的一段",
        summary = "选一类要戒的东西。之前那段会留在历史里，这一段从第 0 天算。"
    ) {
        NoMelt {
        Column(Modifier.fillMaxWidth()) {

            // 没有用分段控件（TabRow）：五个类目名全是三个汉字，一行放不下的结果是
            // 被截成「戒手…」「自定…」。下拉不受宽度限制，也是 MIUI 表单的常见形态。
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(vertical = 4.dp)
            ) {
                OptionDropdownMenu(
                    title = "戒什么",
                    entry = DropdownEntry(
                        items = Categories.ALL.map { c ->
                            DropdownItem(
                                text = c.name,
                                selected = c.id == category,
                                onClick = {
                                    category = c.id
                                    subTagId = null
                                    if (c.id != Categories.CUSTOM.id) customName = ""
                                }
                            )
                        }
                    ),
                    liquidGlassBackdrop = dropdownBackdrop
                )

                if (needCustomName) {
                    RowDivider()
                    TextField(
                        value = customName,
                        onValueChange = { customName = it.take(24) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        label = "要戒什么（自己填）",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        maxLength = 24
                    )
                }

                if (cat.requiresSubTag) {
                    RowDivider()
                    OptionDropdownMenu(
                        title = "具体是哪个",
                        summary = if (needSub) {
                            "「${cat.name}」本身没有判定标准，得选到具体哪一类。"
                        } else {
                            null
                        },
                        entry = DropdownEntry(
                            items = cat.subTags.map { tag ->
                                DropdownItem(
                                    text = tag.name,
                                    selected = tag.id == subTagId,
                                    onClick = { subTagId = tag.id }
                                )
                            }
                        ),
                        liquidGlassBackdrop = dropdownBackdrop
                    )
                }

                RowDivider()
                OptionDropdownMenu(
                    title = "多少天算戒住",
                    entry = DropdownEntry(
                        items = presets.mapIndexed { index, preset ->
                            DropdownItem(
                                text = "$preset 天",
                                selected = !custom && goalIndex == index,
                                onClick = {
                                    custom = false
                                    goalInput = preset.toString()
                                }
                            )
                        } + DropdownItem(
                            text = "自定义",
                            selected = custom,
                            onClick = {
                                custom = true
                                goalInput = ""
                            }
                        )
                    ),
                    liquidGlassBackdrop = dropdownBackdrop
                )

                if (custom) {
                    TextField(
                        value = goalInput,
                        onValueChange = { input ->
                            if (input.length <= 4 && input.all { it.isDigit() }) goalInput = input
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
                        label = "天数 · 1 到 3650",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        maxLength = 4
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            NexioText(
                "开档后这个数就锁住了，不能改小 —— 否则「达标」可以自己给自己发。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )

            if (!cat.detailed) {
                Spacer(Modifier.height(8.dp))
                NexioText(
                    "这一类还没写专属文案和标签，先用一套通用标签顶替；预警前两周会明显不准。",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            NexioText(
                "今天算第 0 天，明天是第 1 天。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlatTextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    enabled = valid,
                    onClick = { onConfirm(cat, cat.subTag(subTagId), goal, displayName) }
                ) {
                    NexioText("开始", style = NexioTheme.textStyles.button)
                }
            }
        }
        }
    }
}

/** 表单里两行之间的分隔线，左右留出与行内容一致的 16dp。 */
@Composable
private fun RowDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

/** 结束一段必须写理由：放弃本身也是一条该被记下的数据。 */
@Composable
fun EndProfileDialog(
    show: Boolean,
    displayName: String,
    backdrop: GlassBackdrop?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val sheetBackdrop = backdrop ?: requirePageBackdrop()
    var reason by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(show) { if (show) reason = "" }
    val filled = reason.isNotBlank()

    OverlayDialog(
        show = show,
        onDismissRequest = onDismiss,
        liquidGlassBackdrop = overlayDialogBackdrop(sheetBackdrop),
        renderInRootScaffold = true,
        title = "结束「$displayName」",
        summary = "结束不是删除。这一段会永久留在档案列表里，没达成的标「未成功」，" +
            "达成过的仍写「已达成」，记录和链都还在。"
    ) {
        NoMelt {
        Column(Modifier.fillMaxWidth()) {
            TextField(
                value = reason,
                onValueChange = { reason = it },
                modifier = Modifier.fillMaxWidth(),
                label = "为什么结束 · 一句就够，写给以后的自己看",
                useLabelAsPlaceholder = true,
                textStyle = NexioTheme.textStyles.body2,
                minLines = 2,
                maxLines = 4
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(),
                    onClick = onDismiss
                ) {
                    NexioText("再想想", style = NexioTheme.textStyles.button)
                }
                Button(
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    enabled = filled,
                    onClick = { onConfirm(reason.trim()) }
                ) {
                    NexioText("结束", style = NexioTheme.textStyles.button)
                }
            }
        }
        }
    }
}

package com.sunff.nosemorehealth.ui.onboarding

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.divider.HorizontalDivider
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.OptionDropdownMenu
import com.haooz.nexioui.navstack.LocalContentFrozen
import com.haooz.nexioui.navstack.LocalPageVisible
import com.haooz.nexioui.overlaydialog.overlayDialogBackdrop
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.continuousSurface
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.Category
import com.sunff.nosemorehealth.ui.settings.ImportBackupButton
import com.sunff.nosemorehealth.ui.theme.AppCardPadding
import com.sunff.nosemorehealth.ui.theme.KickerStyle
import com.sunff.nosemorehealth.ui.theme.LocalPageBackdrop
import com.sunff.nosemorehealth.ui.theme.PrimaryActionHeight
import kotlinx.coroutines.launch

/** 用户在第一页选完的东西，结束时交给外面去开档案。 */
data class OnboardingChoice(
    val categoryId: String,
    val subTagId: String?,
    val displayName: String,
    val goalDays: Int
)

private data class Page(val kicker: String, val title: String, val body: String)

private val PAGES = listOf(
    Page(
        kicker = "两套数字",
        // 标题里的换行是手打的，不是排出来的。这两个标题都在 11 字以上，
        // 32sp 在 363dp 宽的机器上一定会折 —— 交给系统折的结果是「的」单独占一行。
        title = "会归零的，\n和不会归零的",
        body = "首页最上面那个数字是「当前周期」——破戒就归零，紧张感留着。\n\n" +
            "紧挨着下面还有一行：「最长纪录」和「近 30 天次数」。它们永不归零。\n\n" +
            "一次失误不该抹掉四十天的全部成果。那才是让人卸载这个 app 的真正原因。"
    ),
    Page(
        kicker = "如实",
        title = "记录留痕，不抹掉",
        body = "破戒记录没有删除入口，正文、标签、地点也一字不改；只有发生时间能往回改最近 3 天，" +
            "改了哪一夜会重算天数，改动也会在记录链里留下一笔。\n\n" +
            "每条记录写入时会串一个摘要，改一个字就会断链，首页会直接告诉你「记录链断裂」。\n\n" +
            "漏掉的日子标成灰色，天数照涨，但数字会自己带上可信度。"
    ),
    Page(
        kicker = "预警",
        title = "提醒是算出来的，\n不是猜的",
        body = "每次你按「我有点想」，都会留下一个精确到分钟的时间点，什么都不用填。\n\n" +
            "这些时间点攒起来会画成「小时 × 星期」的分布，峰值前半小时推一条提醒。\n\n" +
            "样本不足五个时不会用数据硬算，退回到你手设的两个时间点——前两周它多半是安静的，这是正常的。"
    )
)

/** 三条必须滑到底才能继续的声明。承诺越重，越要在开始前说清。 */
private val DISCLAIMERS = listOf(
    "数据只在这台手机上。卸载、刷机、换手机都会永久丢失——它能导出成一份明文 JSON，" +
        "但没有任何云端备份。这是纯本地的代价，不是 bug。" to
        "除此之外，它不联网、不登录、不上传，除可选的文案包外没有一次网络请求。",
    "记录写入后不可删除，正文与标签也不可修改；只有发生时间可以往回改最近 3 天，每次改动都会留痕。" +
        "数据库层面没有删除方法，档案也只能「结束」，不能「删除」。" to
        "这是设计，不是权限没做全。你以后会想抹掉某一段，那时候请记得这句话是你自己点过头的。",
    "「成功」只是让你可以选择结束。达成之后接着攒，天数不会重算；" +
        "没达成就想换也可以，但要写一句为什么，那一段会永久标着「未成功」。" to
        "这个 app 不庆祝达标，也不显示进度条——终点一旦可见，人就会开始倒数。"
)

/** 表单卡片里两行之间的分隔线，左右留出与行内容一致的 16dp。 */
@Composable
private fun RowDivider() {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

/**
 * 首次引导。
 *
 * `replay = true` 是「重看一遍首次说明」，走同一套页面但不创建档案，
 * 也不允许改类目 —— 声明可以复读，已经开出去的一段不能被引导页悄悄换掉。
 * 复读时只有三页正文，选择页和声明页都不出现（都带副作用，复读没有它们的份）。
 *
 * 这一屏是从 `RootScreen` 提前 return 的独立全屏，因此自己建一份整页采样层 +
 * `Scaffold`（内置 `NexioPopupHost`）托管选择页的下拉与导入确认弹窗。
 */
@Composable
fun OnboardingScreen(
    replay: Boolean,
    onDone: (OnboardingChoice?) -> Unit,
    onImported: () -> Unit = {}
) {
    val backdrop = rememberLayerBackdrop()
    val pages = if (replay) PAGES.size else PAGES.size + 2
    val pager = rememberPagerState(pageCount = { pages })
    val scope = rememberCoroutineScope()

    var categoryId by rememberSaveable { mutableStateOf(Categories.PORN.id) }
    var subTagId by rememberSaveable { mutableStateOf<String?>(null) }
    var customName by rememberSaveable { mutableStateOf("") }
    var customGoal by rememberSaveable { mutableStateOf(false) }
    var goalText by rememberSaveable { mutableStateOf(Category.DEFAULT_GOAL_DAYS.toString()) }

    val cat = Categories.byId(categoryId)
    val goalDays = goalText.toIntOrNull() ?: 0
    val needCustomName = cat.id == Categories.CUSTOM.id
    val chosen = (!cat.requiresSubTag || cat.subTag(subTagId) != null) &&
        (!needCustomName || customName.trim().isNotEmpty()) &&
        goalDays in 1..3650

    val pickPage = if (replay) -1 else PAGES.size
    val declarePage = if (replay) -1 else PAGES.size + 1
    val last = pager.currentPage == pages - 1

    val declScroll = rememberScrollState()
    val scrolledToEnd by remember {
        derivedStateOf {
            declScroll.maxValue == 0 || declScroll.value >= declScroll.maxValue - 8
        }
    }

    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NexioTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { inner ->
            Box(Modifier.fillMaxSize().layerBackdrop(
                backdrop,
                alwaysRecord = LocalPageVisible.current && !LocalContentFrozen.current
            )) {
                Box(Modifier.fillMaxSize().background(NexioTheme.colorScheme.surface))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
            ) {
                Spacer(Modifier.height(16.dp))

                HorizontalPager(
                    state = pager,
                    modifier = Modifier.weight(1f),
                    userScrollEnabled = true,
                    verticalAlignment = Alignment.Top
                ) { index ->
                    when (index) {
                        in PAGES.indices -> TextPage(PAGES[index])

                        pickPage -> PickPage(
                            categoryId = categoryId,
                            subTagId = subTagId,
                            customName = customName,
                            customGoal = customGoal,
                            goalText = goalText,
                            backdrop = backdrop,
                            onCategory = {
                                categoryId = it
                                subTagId = null
                                if (it != Categories.CUSTOM.id) customName = ""
                            },
                            onSubTag = { subTagId = it },
                            onCustomName = { customName = it.take(24) },
                            onGoalText = {
                                goalText = it.filter { c -> c.isDigit() }.take(4)
                                customGoal = goalText.toIntOrNull() !in Category.GOAL_PRESETS
                            },
                            onCustomGoal = {
                                customGoal = true
                                goalText = ""
                            }
                        )

                        declarePage -> DeclarePage(declScroll)
                    }
                }

                PageDots(total = pages, current = pager.currentPage)

                Spacer(Modifier.height(24.dp))

                val blockedByChoice = pager.currentPage == pickPage && !chosen && !replay
                val blockedByScroll = last && !replay && !scrolledToEnd

                Button(
                    onClick = {
                        if (last) {
                            onDone(
                                if (replay) null else OnboardingChoice(
                                    categoryId = cat.id,
                                    subTagId = cat.subTag(subTagId)?.id,
                                    displayName = if (needCustomName) customName.trim()
                                    else cat.displayNameOf(subTagId),
                                    goalDays = goalDays
                                )
                            )
                        } else {
                            scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                        }
                    },
                    enabled = !blockedByChoice && !blockedByScroll,
                    modifier = Modifier.fillMaxWidth().height(PrimaryActionHeight),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    val label = when {
                        last && blockedByScroll -> "滑到底再继续"
                        // 复读走到最后一页时按下去只是关掉这一屏。写「开始」会让人以为
                        // 又要开一段新的，写「看完了」才对应它真正做的事。
                        last && replay -> "看完了"
                        last -> "开始"
                        blockedByChoice -> when {
                            needCustomName && customName.isBlank() -> "先填要戒什么"
                            goalDays !in 1..3650 -> "先填 1 到 3650 天"
                            else -> "先选到具体哪一类"
                        }
                        else -> "继续"
                    }
                    NexioText(label, style = NexioTheme.textStyles.button)
                }

                if (last) {
                    Spacer(Modifier.height(6.dp))
                } else {
                    FlatTextButton(
                        text = "跳过",
                        onClick = { onDone(null) },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = NexioTheme.textStyles.footnote1,
                        colors = ButtonDefaults.textButtonColors(
                            alpha = 0f,
                            textColor = NexioTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }

                // 换机的人只有这一个入口：一旦走完引导，库就不是空的，
                // 「恢复成当前档案」这条路就永远关上了。所以这里必须留一个。
                if (!replay) {
                    ImportBackupButton(
                        subtle = true,
                        label = "已经有备份？从备份恢复",
                        backdrop = backdrop,
                        onImported = onImported
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                }
            }
            }
        }
    }
}

/**
 * 正文页。三页都是纯排版，不放卡片 —— 第一印象不该是一堆框，
 * 而且这三段话本来就该读上去，不是被"装"在什么地方。
 */
@Composable
private fun TextPage(page: Page) {
    // 补足滚动内容高度，正文不足一屏时也能下拉回弹（全局 NexioOverscrollFactory）。
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minContentHeight = maxHeight + 40.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .scrollEndHaptic()
                .padding(top = 40.dp)
        ) {
            Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
                NexioText(
                    page.kicker,
                    style = KickerStyle,
                    color = NexioTheme.colorScheme.primary
                )
                Spacer(Modifier.height(16.dp))
                NexioText(
                    page.title,
                    style = NexioTheme.textStyles.title1,
                    color = NexioTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(20.dp))
                NexioText(
                    page.body,
                    style = NexioTheme.textStyles.paragraph,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * 选择页。形态和「开始新的一段」面板完全一致（三行下拉），
 * 不是两排 `FilterChip` —— 类目名全是三个汉字，一排塞不下，塞下也会被截成「戒手…」。
 *
 * 选「自定义」类目或自定义天数时，紧跟一行输入框，不让人点了没反应。
 */
@Composable
private fun PickPage(
    categoryId: String,
    subTagId: String?,
    customName: String,
    customGoal: Boolean,
    goalText: String,
    backdrop: com.haooz.softglass.backdrop.GlassBackdrop,
    onCategory: (String) -> Unit,
    onSubTag: (String?) -> Unit,
    onCustomName: (String) -> Unit,
    onGoalText: (String) -> Unit,
    onCustomGoal: () -> Unit
) {
    val cat = Categories.byId(categoryId)
    val presets = Category.GOAL_PRESETS
    val goal = goalText.toIntOrNull() ?: 0
    val goalIndex = presets.indexOf(goal).takeIf { it >= 0 } ?: presets.size
    val needCustomName = cat.id == Categories.CUSTOM.id
    val needSub = cat.requiresSubTag && cat.subTag(subTagId) == null
    val dropdownBackdrop = overlayDialogBackdrop(backdrop)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minContentHeight = maxHeight + 40.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .scrollEndHaptic()
                .padding(top = 36.dp)
        ) {
            Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
        NexioText(
            "先选一类",
            style = KickerStyle,
            color = NexioTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        NexioText(
            "这次要戒什么",
            style = NexioTheme.textStyles.title1,
            color = NexioTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(12.dp))
        NexioText(
            "一次只戒一类。想换的时候结束这一段的记录会留着，新的一段从第 0 天算。",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(vertical = 4.dp)
        ) {
            OptionDropdownMenu(
                entry = DropdownEntry(
                    items = Categories.ALL.map { c ->
                        DropdownItem(
                            text = c.name,
                            selected = c.id == categoryId,
                            onClick = { onCategory(c.id) }
                        )
                    }
                ),
                title = "戒什么",
                liquidGlassBackdrop = dropdownBackdrop
            )

            if (needCustomName) {
                RowDivider()
                TextField(
                    value = customName,
                    onValueChange = onCustomName,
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
                    entry = DropdownEntry(
                        items = cat.subTags.map { tag ->
                            DropdownItem(
                                text = tag.name,
                                selected = tag.id == subTagId,
                                onClick = { onSubTag(tag.id) }
                            )
                        }
                    ),
                    title = "具体是哪个",
                    summary = if (needSub) {
                        "「${cat.name}」本身没有判定标准，得选到具体哪一类。"
                    } else {
                        null
                    },
                    liquidGlassBackdrop = dropdownBackdrop
                )
            }

            RowDivider()
            OptionDropdownMenu(
                entry = DropdownEntry(
                    items = presets.mapIndexed { index, days ->
                        DropdownItem(
                            text = "$days 天",
                            selected = !customGoal && goalIndex == index,
                            onClick = { onGoalText(days.toString()) }
                        )
                    } + DropdownItem(
                        text = "自定义",
                        selected = customGoal,
                        onClick = onCustomGoal
                    )
                ),
                title = "多少天算戒住",
                liquidGlassBackdrop = dropdownBackdrop
            )

            if (customGoal) {
                RowDivider()
                TextField(
                    value = goalText,
                    onValueChange = onGoalText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    label = "天数 · 1 到 3650",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    maxLength = 4
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        NexioText(
            "开档后这个数不能改小。达成那天它只提示一次，不庆祝。",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * 声明页。三条装进一张卡片，三个序号用 primary —— 它们是一组，
 * 不该读成三段互不相干的说明。
 */
@Composable
private fun DeclarePage(scroll: ScrollState) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minContentHeight = maxHeight + 40.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .scrollEndHaptic()
                .padding(top = 36.dp)
        ) {
            Column(Modifier.fillMaxWidth().heightIn(min = minContentHeight)) {
        NexioText(
            "三件事",
            style = KickerStyle,
            color = NexioTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        NexioText(
            "开始之前，先确认",
            style = NexioTheme.textStyles.title1,
            color = NexioTheme.colorScheme.onSurface
        )

        Spacer(Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = AppCardPadding
        ) {
            DISCLAIMERS.forEachIndexed { i, (main, note) ->
                if (i > 0) {
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(16.dp))
                }
                NexioText(
                    "0${i + 1}",
                    style = KickerStyle,
                    color = NexioTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                NexioText(
                    main,
                    style = NexioTheme.textStyles.body1,
                    color = NexioTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                NexioText(
                    note,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        NexioText(
            "这三条不是免责声明，是这个工具成立的前提。",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(40.dp))
            }
        }
    }
}

/** 页码点。当前页是一小段横杠，其余是点 —— 五页的时候这比五个方点好数。 */
@Composable
private fun PageDots(total: Int, current: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        repeat(total) { index ->
            val active = index == current
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (active) 18.dp else 6.dp, 6.dp)
                    .continuousSurface(
                        if (active) NexioTheme.colorScheme.primary
                        else NexioTheme.colorScheme.outline,
                        3.dp
                    )
            )
        }
    }
}

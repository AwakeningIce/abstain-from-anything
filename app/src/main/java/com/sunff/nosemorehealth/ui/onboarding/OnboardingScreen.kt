package com.sunff.nosemorehealth.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunff.nosemorehealth.domain.Categories
import com.sunff.nosemorehealth.domain.Category
import com.sunff.nosemorehealth.ui.settings.ImportBackupButton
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
        title = "会归零的，和不会归零的",
        body = "首页最上面那个数字是「当前周期」——破戒就归零，紧张感留着。\n\n" +
            "紧挨着下面还有一行：「最长纪录」和「近 30 天次数」。它们永不归零。\n\n" +
            "一次失误不该抹掉四十天的全部成果。那才是让人卸载这个 app 的真正原因。"
    ),
    Page(
        kicker = "如实",
        title = "记录只能往后加",
        body = "破戒记录没有编辑和删除入口，数据库里也没有这两个方法——不是藏起来不给点，是没有这条路。\n\n" +
            "每条记录写入时会串一个摘要，改一个字就会断链，首页会直接告诉你「记录链断裂」。\n\n" +
            "漏掉的日子标成灰色，天数照涨，但数字会自己带上可信度。"
    ),
    Page(
        kicker = "预警",
        title = "提醒是算出来的，不是猜的",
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
    "记录写入后不可修改、不可删除。数据库层面就没有 UPDATE / DELETE 这两个方法，" +
        "档案也只能「结束」，不能「删除」。" to
        "这是设计，不是权限没做全。你以后会想删掉某一段，那时候请记得这句话是你自己点过头的。",
    "「成功」只是让你可以选择结束。达成之后接着攒，天数不会重算；" +
        "没达成就想换也可以，但要写一句为什么，那一段会永久标着「未成功」。" to
        "这个 app 不庆祝达标，也不显示进度条——终点一旦可见，人就会开始倒数。"
)

/**
 * 首次引导。
 *
 * `replay = true` 是「重看一遍首次说明」，走同一套页面但不创建档案，
 * 也不允许改类目 —— 声明可以复读，已经开出去的一段不能被引导页悄悄换掉。
 */
@Composable
fun OnboardingScreen(
    replay: Boolean,
    onDone: (OnboardingChoice?) -> Unit,
    onImported: () -> Unit = {}
) {
    val pages = if (replay) PAGES.size else PAGES.size + 2
    val pager = rememberPagerState(pageCount = { pages })
    val scope = rememberCoroutineScope()

    var categoryId by rememberSaveable { mutableStateOf(Categories.PORN.id) }
    var subTagId by rememberSaveable { mutableStateOf<String?>(null) }
    var goalText by rememberSaveable { mutableStateOf(Category.DEFAULT_GOAL_DAYS.toString()) }

    val cat = Categories.byId(categoryId)
    val goal = goalText.toIntOrNull() ?: 0
    val chosen = !cat.requiresSubTag || cat.subTag(subTagId) != null

    val pickPage = if (replay) -1 else PAGES.size
    val declarePage = if (replay) -1 else PAGES.size + 1
    val last = pager.currentPage == pages - 1

    val declScroll = rememberScrollState()
    val scrolledToEnd by remember {
        derivedStateOf {
            declScroll.maxValue == 0 || declScroll.value >= declScroll.maxValue - 8
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp)
    ) {
        Spacer(Modifier.height(24.dp))

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f),
            userScrollEnabled = true,
            verticalAlignment = Alignment.Top
        ) { index ->
            when (index) {
                in PAGES.indices -> {
                    val page = PAGES[index]
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 48.dp)
                    ) {
                        Text(
                            page.kicker,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 3.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            page.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(18.dp))
                        Text(
                            page.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                pickPage -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 40.dp)
                    ) {
                        Text(
                            "先选一类",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 3.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "这次要戒什么",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "一次只戒一类。想换的时候结束这一段的记录会留着，新的一段从第 0 天算。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))

                        if (replay) {
                            Text(
                                "类目在「首页标题 ▾」里改，这里只是复读说明。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Categories.ALL.take(3).forEach { c ->
                                    FilterChip(
                                        selected = categoryId == c.id,
                                        onClick = {
                                            categoryId = c.id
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
                                        selected = categoryId == c.id,
                                        onClick = {
                                            categoryId = c.id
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
                                if (!chosen) {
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
                                        selected = goalText == preset.toString(),
                                        onClick = { goalText = preset.toString() },
                                        label = { Text("$preset") }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "开档后这个数不能改小。达成那天它只提示一次，不庆祝。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                declarePage -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(declScroll)
                            .padding(top = 40.dp)
                    ) {
                        Text(
                            "三件事",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 3.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "开始之前，先确认",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(18.dp))

                        DISCLAIMERS.forEachIndexed { i, (main, note) ->
                            Text(
                                "0${i + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 2.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                main,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            if (i < DISCLAIMERS.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(Modifier.height(16.dp))
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            "这三条不是免责声明，是这个工具成立的前提。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(40.dp))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            repeat(pages) { index ->
                val active = pager.currentPage == index
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (active) 18.dp else 6.dp, 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
        }

        Spacer(Modifier.height(26.dp))

        val blockedByChoice = pager.currentPage == pickPage && !chosen && !replay
        val blockedByScroll = last && !replay && !scrolledToEnd

        Button(
            onClick = {
                if (last) {
                    onDone(
                        if (replay) null else OnboardingChoice(
                            categoryId = cat.id,
                            subTagId = cat.subTag(subTagId)?.id,
                            displayName = cat.displayNameOf(subTagId),
                            goalDays = goal
                        )
                    )
                } else {
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }
            },
            enabled = !blockedByChoice && !blockedByScroll,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            val label = when {
                last && blockedByScroll -> "滑到底再继续"
                last -> "开始"
                blockedByChoice -> "先选到具体哪一类"
                else -> "继续"
            }
            Text(label, fontWeight = FontWeight.Medium, fontSize = 15.sp)
        }

        if (last) {
            Spacer(Modifier.height(6.dp))
        } else {
            TextButton(
                onClick = { onDone(null) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("跳过", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }

        // 换机的人只有这一个入口：一旦走完引导，库就不是空的，
        // 「恢复成当前档案」这条路就永远关上了。所以这里必须留一个。
        if (!replay) {
            ImportBackupButton(
                subtle = true,
                label = "已经有备份？从备份恢复",
                onImported = onImported
            )
        } else {
            Spacer(Modifier.height(8.dp))
        }
    }
}

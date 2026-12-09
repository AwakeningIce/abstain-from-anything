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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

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

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pager = rememberPagerState(pageCount = { PAGES.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == PAGES.lastIndex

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
            verticalAlignment = Alignment.CenterVertically
        ) { index ->
            val page = PAGES[index]
            Column(modifier = Modifier.fillMaxWidth()) {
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            PAGES.indices.forEach { index ->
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

        Button(
            onClick = {
                if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                if (last) "开始" else "继续",
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp
            )
        }

        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text("跳过", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }

        Spacer(Modifier.height(8.dp))
    }
}

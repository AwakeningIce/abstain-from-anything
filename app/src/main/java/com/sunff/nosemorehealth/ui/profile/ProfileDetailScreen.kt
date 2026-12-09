package com.sunff.nosemorehealth.ui.profile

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunff.nosemorehealth.data.Graph
import com.sunff.nosemorehealth.data.Outcome
import com.sunff.nosemorehealth.data.ProfileEntity
import com.sunff.nosemorehealth.domain.DayState
import com.sunff.nosemorehealth.domain.TrackStats
import com.sunff.nosemorehealth.ui.theme.Scar

/**
 * 已结束档案的只读视图。
 *
 * 「只读」不是懒得做编辑：这一段已经封存，天数与热力图都按结束那天定格，
 * 和主数据同一套规则 —— 能改就能洗白。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileDetailScreen(profileId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { Graph.repo(context) }
    var profile by remember { mutableStateOf<ProfileEntity?>(null) }
    var stats by remember { mutableStateOf<TrackStats?>(null) }

    LaunchedEffect(profileId) {
        val p = repo.profileById(profileId)
        profile = p
        stats = p?.let { repo.statsOf(it) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("历史档案", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("返回", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { inner ->
        val p = profile
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
        ) {
            if (p == null || stats == null) {
                Spacer(Modifier.height(40.dp))
                Text("这一段找不到了。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }

            Spacer(Modifier.height(8.dp))
            Text(p.displayName, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                "${dateOf(p.startedAt)} → ${p.endedAt?.let { dateOf(it) } ?: "现在"} · ${outcomeLabel(p.outcome, p.endedAt != null)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // 导入的档案要说清楚它凭什么可信：本机只认得那个链头，认不得逐条内容。
            if (p.isImported) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "从备份导入 · 源链头 ${p.sourceHead?.take(10) ?: "—"}…\n" +
                        "这一段的明细不在本机记录链上：本机能对账的只有导入时那个链头。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!p.endReason.isNullOrBlank()) {                Spacer(Modifier.height(14.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "为什么结束",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(p.endReason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    BigStat("${stats!!.longestDays}", "最长")
                    BigStat("${stats!!.last30Count}", "结束前 30 天")
                    BigStat("${stats!!.totalCount}", "累计破戒")
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "这一段已封存：记录只能看，不能改也不能删。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(18.dp))
            MiniHeatmap(stats!!)

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun BigStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MiniHeatmap(stats: TrackStats) {
    val cells = stats.cells
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        cells.chunked(7).forEach { week ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { cell ->
                    val color = when (cell.state) {
                        DayState.CLEAN -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        DayState.RELAPSE -> Scar
                        DayState.UNCONFIRMED -> MaterialTheme.colorScheme.surfaceContainerHighest
                        DayState.BLANK -> MaterialTheme.colorScheme.background
                    }
                    Box(
                        Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color)
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LegendDot(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), "度过")
        LegendDot(Scar, "破戒")
        LegendDot(MaterialTheme.colorScheme.surfaceContainerHighest, "未确认")
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.size(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

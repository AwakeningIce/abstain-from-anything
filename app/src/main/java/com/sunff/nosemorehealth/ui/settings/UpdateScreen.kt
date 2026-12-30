package com.sunff.nosemorehealth.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.progressindicator.LinearProgressIndicator
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.scrollhaptic.scrollEndHaptic
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topappbar.topBarContentTopPadding
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.sunff.nosemorehealth.BuildConfig
import com.sunff.nosemorehealth.data.UpdateCenter
import com.sunff.nosemorehealth.data.UpdateUi
import com.sunff.nosemorehealth.data.Updates
import com.sunff.nosemorehealth.ui.theme.AppCardSpacing
import com.sunff.nosemorehealth.ui.theme.AppTag
import com.sunff.nosemorehealth.ui.theme.CardDivider
import com.sunff.nosemorehealth.ui.theme.LocalPageBackdrop
import com.sunff.nosemorehealth.ui.theme.NoMelt
import com.sunff.nosemorehealth.ui.theme.PageHorizontalPadding
import com.sunff.nosemorehealth.ui.theme.PrimaryActionHeight
import java.io.File

/**
 * 独立「检查更新」页（手册 §9 系统更新风格）。
 *
 * 与「关于应用」彻底分开：这里只放版本头、本次更新说明、注意事项和底部全宽操作区，
 * 所有动作就地完成，不再弹窗打断；左侧返回键走库内 `IconButton + NexioIcons`。
 */
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scheme = NexioTheme.colorScheme
    val backdrop = rememberLayerBackdrop()
    val scrollBehavior = rememberSharedScrollBehavior()
    val listState = rememberLazyListState()

    val state by UpdateCenter.state.collectAsState()
    val percent by UpdateCenter.percent.collectAsState()
    var notice by remember { mutableStateOf<String?>(null) }

    // 只在空闲时自动查一次；正在下载 / 已有结果时直接沿用进程级状态，进度不归零。
    LaunchedEffect(Unit) {
        if (state == UpdateUi.Idle) UpdateCenter.check()
    }

    val topPadding = topBarContentTopPadding(scrollBehavior)
    val pageRecordKey = remember(
        state, percent, notice, listState.firstVisibleItemIndex,
        listState.firstVisibleItemScrollOffset, topPadding
    ) {
        listOf(state, percent, notice, listState.firstVisibleItemIndex,
            listState.firstVisibleItemScrollOffset, topPadding)
    }
    val pageMustRecord = remember(listState, scrollBehavior) {
        { listState.isScrollInProgress || scrollBehavior.edge.overScrollPx != 0f }
    }

    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = scheme.surface,
            contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
            topBar = {
                ProgressiveBlurTopBar(
                    backdrop = backdrop,
                    height = topPadding,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CollapsibleTopAppBar(
                        title = "检查更新",
                        showLargeTitle = false,
                        scrollBehavior = scrollBehavior,
                        startAction = { alpha, shadow ->
                            IconButton(
                                onClick = onBack,
                                backdrop = backdrop,
                                icon = NexioIcons.ChevronBackward,
                                contentDescription = "返回",
                                backdropAlpha = alpha,
                                shadowAlpha = shadow
                            )
                        }
                    )
                }
            }
        ) { inner ->
            Box(Modifier.fillMaxSize()) {
                NoMelt {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .layerBackdrop(
                                backdrop = backdrop,
                                recordKey = pageRecordKey,
                                mustRecord = pageMustRecord,
                            )
                    ) {
                        Box(Modifier.fillMaxSize().background(scheme.surface))
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(scrollBehavior.nestedScrollConnection)
                                .scrollEdge(listState, scrollBehavior)
                                .scrollEndHaptic(),
                            contentPadding = PaddingValues(
                                top = topPadding + 8.dp,
                                start = PageHorizontalPadding,
                                end = PageHorizontalPadding,
                                bottom = inner.calculateBottomPadding() + 148.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(AppCardSpacing)
                        ) {
                            item(key = "update_hero") { UpdateVersionHero(state) }
                            item(key = "current_notes") { CurrentUpdateCard(state) }
                            item(key = "notes") { NoticeCard() }
                        }
                    }
                }

                // 底部渐变遮罩 + 全宽圆角大按钮，不弹窗打扰。
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.32f to scheme.surface.copy(alpha = 0.92f),
                                1f to scheme.surface
                            )
                        )
                        .padding(horizontal = PageHorizontalPadding)
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp)
                ) {
                    Spacer(Modifier.height(24.dp))
                    UpdateActionArea(
                        state = state,
                        percent = percent,
                        notice = notice,
                        onNotice = { notice = it },
                        context = context
                    )
                }
            }
        }
    }
}

/** 居中双色品牌版本号头，数字全开 tnum 等宽（手册 §9.3）。 */
@Composable
private fun UpdateVersionHero(state: UpdateUi) {
    val scheme = NexioTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NexioText(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = scheme.onSurface)) { append("戒掉任何事 ") }
                withStyle(
                    SpanStyle(
                        color = scheme.primary,
                        fontSize = 38.sp,
                        letterSpacing = (-0.6).sp
                    )
                ) { append(Updates.currentVersion()) }
            },
            style = NexioTheme.textStyles.title4.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        NexioText(
            "${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE} · beta",
            style = NexioTheme.textStyles.footnote2,
            color = scheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center
        )
        if (state is UpdateUi.Available) {
            Spacer(Modifier.height(10.dp))
            AppTag("有新版本 ${Updates.displayTag(state.info.version)}")
        }
    }
}

/** 本次更新说明：发现远端新版本时显示远端说明，否则概述当前版本。 */
@Composable
private fun CurrentUpdateCard(state: UpdateUi) {
    val scheme = NexioTheme.colorScheme
    val remote = (state as? UpdateUi.Available)?.info
    Column(Modifier.fillMaxWidth()) {
        SmallTitle("本次更新", insideMargin = PaddingValues(start = 2.dp, end = 2.dp, bottom = 10.dp))
        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(0.dp)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NexioText(
                        if (remote != null) "新版本 ${Updates.displayTag(remote.version)}" else "当前版本",
                        style = NexioTheme.textStyles.subtitle,
                        color = scheme.onSurface
                    )
                    Spacer(Modifier.weight(1f))
                    NexioText(
                        Updates.displayTag(Updates.currentVersion()),
                        style = NexioTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantActions
                    )
                }
                Spacer(Modifier.height(10.dp))
                val notes = if (remote != null) {
                    readableNotes(remote.notes)
                } else {
                    "沿用当前版本：NexioUI + SoftGlass 标准界面，本地记录链与高危时段预警保持可用。" +
                        "点下方按钮可查看 GitHub 最新正式版的发布说明。"
                }
                NexioText(
                    notes.ifBlank { "这一版没有附带更新说明。" },
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariant,
                    maxLines = 10,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CardDivider(horizontalPadding = 18.dp)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexioText(
                    "更新来源",
                    style = NexioTheme.textStyles.body2,
                    color = scheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                NexioText(
                    "GitHub Releases",
                    style = NexioTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantActions
                )
            }
        }
    }
}

@Composable
private fun NoticeCard() {
    Column(Modifier.fillMaxWidth()) {
        SmallTitle("注意事项", insideMargin = PaddingValues(start = 2.dp, end = 2.dp, bottom = 10.dp))
        Card(Modifier.fillMaxWidth(), insideMargin = PaddingValues(18.dp)) {
            NexioText(
                "· 更新不会清空本机记录，也不需要账号。\n" +
                    "· 下载完会核对 sha256，安装需允许「安装未知应用」。\n" +
                    "· beta 版可以直接升到最新正式版；正式版不反向跨线。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UpdateActionArea(
    state: UpdateUi,
    percent: Int,
    notice: String?,
    onNotice: (String?) -> Unit,
    context: Context
) {
    when (val s = state) {
        UpdateUi.Idle, UpdateUi.Checking -> {
            FullWidthButton("检查更新", primary = false) { UpdateCenter.check() }
        }

        is UpdateUi.UpToDate -> {
            NexioText(
                "已是最新 · 远端 ${Updates.displayTag(s.version)}",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            FullWidthButton("重新检查", primary = false) { UpdateCenter.check() }
        }

        is UpdateUi.OtherLine -> {
            NexioText(
                "远端最新是 ${Updates.displayTag(s.latest)}，两条版本线不混排。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            FullWidthButton("重新检查", primary = false) { UpdateCenter.check() }
        }

        is UpdateUi.Available -> {
            FullWidthButton("立即更新 (${Updates.displayTag(s.info.version)})") {
                onNotice(null)
                UpdateCenter.download(context, s.info)
            }
        }

        is UpdateUi.Downloading -> {
            NexioText(
                "正在下载 ${Updates.displayTag(s.version)} · $percent%",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = percent / 100f,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            FullWidthButton("后台继续", primary = false) { onNotice(null) }
        }

        is UpdateUi.Ready -> {
            NexioText(
                notice ?: "下载完成，点「立即安装」交给系统。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            FullWidthButton("立即安装") { onNotice(installApk(context, s.file)) }
        }

        is UpdateUi.Error -> {
            NexioText(
                if (s.duringDownload) "${s.message}；重试会接着下" else s.message,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            FullWidthButton(if (s.duringDownload) "继续下载" else "重试") {
                onNotice(null)
                val info = s.info
                if (info != null) UpdateCenter.download(context, info)
                else UpdateCenter.check()
            }
        }
    }
}

@Composable
private fun FullWidthButton(
    text: String,
    primary: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        minHeight = PrimaryActionHeight,
        colors = if (primary) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors()
    ) {
        NexioText(text, style = NexioTheme.textStyles.button)
    }
}

/** 交给系统装。返回 null 表示已拉起安装器，否则是需要先处理的原因。 */
private fun installApk(context: Context, file: File): String? {
    if (!context.packageManager.canRequestPackageInstalls()) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        return "先去允许「安装未知应用」，回来再点一次"
    }
    return runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        null
    }.getOrElse { "系统没接住安装请求：${it.message ?: "未知原因"}" }
}

/** 把 Markdown 的标题井号、粗体星号清掉，列表符号换成中文间隔号。 */
private fun readableNotes(raw: String): String =
    raw.lineSequence()
        .map { it.trimEnd() }
        .map { line ->
            line.trimStart()
                .removePrefix("### ").removePrefix("## ").removePrefix("# ")
                .let { if (it.startsWith("- ") || it.startsWith("* ")) "· " + it.drop(2) else it }
                .replace("**", "")
                .replace("`", "")
        }
        .joinToString("\n")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()

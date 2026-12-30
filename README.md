# abstain-from-anything

**从「戒一个」到「戒任何」：一个只存在本机的习惯记录器。它唯一不可妥协的规则是：改动必须留痕。**

> A local-only Android habit tracker for whatever you're trying to stop — built around one rule:
> **every correction leaves a mark.**

用来处理一件不想跟任何人讨论的习惯。不联账号、不上传、不打卡、不排名，也不打算做成产品。

Android 上的应用名和包名仍然是 `NSMH` / `com.sunff.nosemorehealth`——应用名一改，已有的库和备份就对不上，
所以仓库换了名字，应用没换。

> **源码和安装包都在这里。** Releases 里那个包是同一份源码构建的，签名是一把个人密钥；
> 嫌麻烦就直接装，介意"签名在别人手上"就自己构建一份，两条路都在 [安装](#安装) 里写清楚了。

---

## re-0.1.12（NexioUI / SoftGlass 界面重构转正、图标重绘、去切页回弹，已推送 main）

`versionCode 53` / `versionName re-0.1.12`，基于 beta-2.41 ~ beta-2.48 的本机迭代转正。

- **主界面壳层重写，消除切页跳动与回弹**：新增 `ui/MainShell.kt`，四页各自持有独立的
  `SharedScrollBehavior`，不再共用一份 `heightOffset` 互相串写；首页大标题固定，其余三页严格走库内
  `CollapsibleTopAppBar(title, largeTitle, scrollBehavior)`。顶栏、底栏、四页内容共用同一 `shift`
  位移与 `PageSwitchSpring`，底栏常驻一只不随切页重建；切页动画由 ζ=0.75 的欠阻尼弹簧改为
  ζ=1f 临界阻尼，不再越过目标弹回。统计页 `SegmentedControl` 按手册 §4.1 归入 `Scaffold.topBar`
  的录制层外部兄弟层，消除此前 `computeClipAndTransformImpl` 递归 512 帧的 HWUI `SIGSEGV`。
- **更新页与关于页分开**：新增独立 `ui/settings/UpdateScreen.kt`（返回箭头、版本号 Hero、本次更新、
  注意事项、底部全宽操作按钮），删除旧 `UpdateDialog.kt` / `UpdateRow.kt`；设置页末组拆为
  「检查更新」（`NexioIcons.Update`）与「关于应用」（`NexioIcons.Info`），左侧图标全部取自组件库。
- **桌面图标按 Glaze / Heaven 风格重绘**：像素扫描量化参考图后（外环 20 / 竖条 17 / 横梁 12，
  白底 203），改为纯白底 + 纯渐变圆头笔画，无阴影无高光；一笔同宽圆润 N（9.2）把斜梁经两处
  切线连续大圆角顺接左右竖柱，中柱（8.4，浅一档绿）顶端搭进斜梁并由深绿 N 压住形成前后层次，
  三根竖条底部齐平；关于页 Hero 前景缩放同步到 1.65f，与桌面图标视觉占比一致。
- **验证**：`:app:testDebugUnitTest`、`:app:assembleRelease` 全绿；真机逐页切换、统计滚动折叠、
  检查更新页、关于页与桌面三图标并排确认，crash buffer 为空。
- **产物**：`dist/abstain-from-anything-re-0.1.12.apk`（5,375,876 字节，
  sha256 `adbb6b6e8ed20621d0f727a52bb45373903b6748d9c9ea1e30c8c1deb15ca6f4`）。
  已推送 `origin/main`，GitHub Releases 上 `re-0.1.12` 为正式发布并设为 latest。

## re-0.1.11（修复真机救援页 Outline 强转崩溃、beta 可直更正式版，已推送 main）

`versionCode 44` / `versionName re-0.1.11`，基于 beta-2.39 / beta-2.40 的真机回归转正。

- **真机「我有点想」闪退修掉了**：真机崩溃日志反混淆（`mapping.txt` 的 `pg_map_id` 对应）显示
  `java.lang.ClassCastException: androidx.compose.ui.graphics.Outline$Rounded cannot be cast to
  androidx.compose.ui.graphics.Outline$Generic`，栈顶是 SoftGlass 的
  `ShapeModifiersKt.continuousBorder` 内部 `Outline.toPath() = (this as Outline.Generic).path`。
  呼吸圆盘是正圆，`continuousBorder` 算出的内缩圆恰好满足 `createCircleOutline` 的胶囊判定，
  返回 `Outline.Rounded` 而硬转 `Outline.Generic`；真机像素密度下必然命中，模拟器因舍入差异绕开，
  所以之前只测模拟器没发现。按"不动组件库"的原则，把应用层所有 `continuousBorder` 调用
  （`RescueScreen` 呼吸圆盘两处、`HomeScreen` 日历空格一处）改成库内
  `continuousBackground` + `continuousClip` 叠层描边，两者都安全处理 `Outline.Rounded`。
- **beta 版可在应用内直接更新最新正式版**：`Updates.check()` 对 `beta-` 版本线放开跨线升级，
  同 tag 仍算「已是最新」，正式版仍不反向跨线，下载照旧校验大小与 sha256。
- **验证**：`:app:test`（91 项全绿）、`:app:assembleRelease` 通过；真机 `nezha`（2512BPNDAC）
  覆盖安装后，首页「我有点想」→ 60 秒呼吸律动 → 引文 / 出口 / 替代清单 / 放弃系统 Toast、
  统计 / 日志 / 我的、外观材质与预览、关于与更新、beta 检查更新弹出「有新版本 re-0.1.10 · 更新」
  全部通过，crash buffer 为空。
- **产物**：`dist/abstain-from-anything-re-0.1.11.apk`（5,264,312 字节，
  sha256 `25d6ec89b1317287abebbda9017d8fdcc462bc9148b2299fd5fcdfb06ce34f24`）。
  已推送 `origin/main`，GitHub Releases 上 `re-0.1.11` 为正式发布并设为 latest。

## re-0.1.10（救援页稳定性、自定义档案闭环与材质/色调预设，已推送 main）

`versionCode 41` / `versionName re-0.1.10`，把 beta-2.30 ~ beta-2.38 的本机迭代一次性转正。

- **救援页真机崩溃修掉了**：根因是 `RescueScreen` 把采样 `backdrop` 的库内玻璃按钮放在
  `layerBackdrop(backdrop, alwaysRecord = true)` 的录制子树内部，玻璃按钮在绘制时采样了自己所在的
  RenderNode，形成自引用环，RenderThread 在 `RenderNode::prepareTreeImpl` 递归爆栈（`SIGSEGV`）。
  呼吸段没有玻璃按钮所以不崩，一进引用 / 算账 / 出口段就必崩。现在所有采样 `backdrop` 的按钮
  统一移到 `Scaffold` 的 `bottomBar` 槽（录制层的兄弟，仍采页内真实内容，玻璃质感保留），
  算账表单状态上提为 `rememberSaveable`。同时修掉首次引导盖住通知直达救援、以及上一次救援的
  返回请求计数带到下一次救援的问题。
- **救援页呼吸与引文**：呼吸圆盘恢复 4 秒吸气 / 4 秒呼气真实扩张与收回，配合描边与填充明暗起伏
  （只做 RenderNode `scale` 变换，不采样 backdrop）；引文页按 gallery 标准重排为
  `SmallTitle + Card + HorizontalDivider` 三段式卡片，去掉自绘装饰短线。
- **结果提示接系统 Toast**：删掉自绘 `NexioSnackbar`，救援页「我放弃」「忍住了」「记录破戒」
  与改期越界提示统一走 `Toast.makeText`，关页后仍可见。
- **开档闭环**：`StartProfileSheet` 改回库内 `OverlayDialog` 的标题 / 摘要 / 底部双按钮排版，
  解决「开始」按钮截字；「戒什么」与「多少天算戒住」都支持自定义输入，自定义名称落库并驱动
  首页大标题；顶栏槽按钮 `SlotTextButton` 去掉锁死 40dp，改 `heightIn(min = TextButtonDefaults.MinHeight)`，
  一次修好「记下」「开始」及所有同源按钮的下缘截字。
- **外观与玻璃材质页**：移除「不发光」开关（底色固定纯黑）；用库内 `SegmentedControl` 接入
  四档材质（柔光 / 液态 / 磨砂 / 无，对应 `NexioMaterialLevel`）与四档低饱和中性色调预设
  （墨绿 / 雾蓝 / 石墨 / 灰紫），都不开放自由调色；新增用库内 `Button` / `FlatTextButton` /
  `SwitchPreference` / `ProgressBar` 搭的配色效果预览，切换即时联动并持久化。
- **验证**：`:app:testDebugUnitTest`（90 项全绿）、`:app:assembleRelease` 通过；
  `apksigner verify` 确认签名证书与 1.6.0 / re-0.1.9 一致。模拟器逐项回归：首页 / 统计 / 日志 /
  设置四页、搜索态、全部设置二级页、导出与导入（SAF）、冷启动直达救援、真实 60 秒呼吸与
  引文 / 出口 / 替代清单、三条中段分支（呼吸 / 十分钟 / 算账）、返回确认、放弃与忍住 Toast、
  破戒表单提交与改时间、结束这段与自定义开档、首页大标题联动、四档材质与四档色调切换及重启持久化，
  全程 crash buffer 为空。
- **产物**：`dist/abstain-from-anything-re-0.1.10.apk`（5,264,312 字节，
  sha256 `8f42aeda0691d90c6d52d31ac41487fb9d0e55e9dd7a9d6f60d27134c2e5d4f7`）。
  已推送 `origin/main`，GitHub Releases 上 `re-0.1.10` 为正式发布并设为 latest。

## re-0.1.9（体积压缩与构建优化，已推送 main）

`versionCode 31` / `versionName re-0.1.9`。这一版把之前只在本机的 beta-2.09 ~ beta-2.29
迭代一起带上 `main`（搜索态收敛、底栏常驻、全局回弹、库内动画与各类排版修正），
并集中压缩安装包与运行时代码体积。

- **APK 从 13,205,948 字节降到 5,231,548 字节（-60.4%，约 12.6 MiB → 5.0 MiB）**。
  `classes.dex` 从 12.33 MiB 降到 4.73 MiB；比用 miuix 的 v1.6.0（9,177,714 字节）还小 43%。
  安装、下载、应用内更新都要过这一层，体积是实打实的收益。
- **怎么压的**：
  1. R8 `packageScope` 由只优化 `androidx.**` 扩到 `androidx.**, kotlinx.**, com.haooz.**, com.sunff.**`，
     让 NexioUI / SoftGlass 里没用到的组件（下拉、平板导航、滑块、日历区间、进度条等）和自身代码
     真正参与收缩与混淆；只放行 `kotlin.**`——Kotlin 2.5 stdlib 的内部类在 full mode 下会被降权，
     启动时抛 `IllegalAccessError`，这条不能碰。
  2. 打开 `isShrinkResources = true`。
  3. `ui-tooling-preview` 由 `implementation` 移到 `debugImplementation`，不进 release 依赖图。
- **检查更新对齐正式包定位**：`Updates.parseVersion` 以前会剥掉 `re-` 前缀把 `re-0.1.9` 当成
  `0.1.9`，于是「检查更新」会把用户往旧版 `v1.6.0` 推；随后收紧解析又把 `re-` 归进
  `BetaChannel`，弹窗写「这是测试包」——两处都不对。现在 `Updates.compareVersions` 先按 tag 判等：
  `re-0.1.9` 与远端同 tag 直接报「已经是最新」，跨版本线才用中性的「版本线不同」，
  不再出现「测试包」字样；只有两边都是纯数字版本才排先后。补了 3 条单测（共 90 项）。
- **验证**：`:app:testDebugUnitTest`（90 项全绿）、`:app:assembleRelease` 通过；
  `apksigner verify` 确认签名证书指纹与 v1.6.0 一致；host GPU 模拟器逐页冒烟——首页 / 统计 / 日志 /
  设置、搜索展开与收起、二级设置页、检查更新弹窗、开档、破戒时间轮盘，均无 `IllegalAccessError` /
  `NoClassDefFoundError` / shader / Fatal 错误。
- **产物**：`dist/abstain-from-anything-re-0.1.9.apk`（5,231,548 字节，
  sha256 `f4ad92bbb6675ebf98296ed42dca12f951feb5142f8edd9e1030161d6f16ffce`）。
  已推送 `origin/main`；GitHub Releases 上 `re-0.1.9` 是正式发布（已设为 latest）并附带同一份 APK，
  应用内「检查更新」显示「已经是最新」。

## beta-2.23（本机测试线：消除统计页顶部空帧、恢复记录页回弹，后随 re-0.1.9 推送）

`versionCode 24` / `versionName beta-2.23`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **统计页顶部残余闪烁**：beta-2.22 为抹平首页 52dp 与统计页大标题高度差，把 `heightOffset`
  推到完全折叠再弹簧展开；库内小标题淡入有约 0.3s 延迟，切页第一帧顶栏会整个空掉。
  现移除这段折叠弹簧与预置 offset，切页只做 gallery 式纯横移，`heightOffset = 0f` 让目标页
  标题在首帧直接就位；「画像 / 记录」分段控件仍随统计页横移滑入。
- **统计页「记录」子页回弹**：空态只有一张卡片，内容不足一屏导致 `verticalScroll` 没有滚动区间，
  主题层 `NexioOverscrollFactory` 进不了越界分支。按 `BoxWithConstraints.maxHeight` 给记录页
  补足底部滚动余量，空态下拉弹簧回弹恢复，仍由全局单一来源驱动、不叠第二套回弹引擎。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器逐帧核对首页→统计页无空顶栏帧，记录页下拉抓到回弹中间帧并弹簧回落原位，
  无 shader / Fatal 错误。签名包 `dist/abstain-from-anything-beta-2.23.apk`
  （13,124,008 字节，sha256 `87fe430f1ca5bb3476489f9f5557a0d09e67554e7471741276b27c5355d77465`）。

## beta-2.22（本机测试线：收窄顶栏折叠过渡，恢复全局翻页动画，暂不推送）

`versionCode 23` / `versionName beta-2.22`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **全局翻页动画恢复 gallery 纯横移**：beta-2.21 把「顶栏先折叠再弹簧展开」挂到了所有非首页切页上，
  导致每次切页顶栏先空一帧、内容跟着上下抽动。现只在「首页 → 统计页」这条确实存在 52dp → 大标题
  高度差的路径上保留平滑过渡，其余切页一律 `heightOffset = 0f`、不干预折叠状态，
  四页仍由 `Animatable + PageSwitchSpring` 驱动纯横移。
- **录制层裁切回到 gallery 位置**：横移出屏的页在录制层内 `clipToBounds()`，不进入 backdrop 采样。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器逐帧核对首页→统计、统计→日志、日志→设置、设置→首页四条切换路径，
  统计页顶部保持平滑、其余切页无顶栏空白或内容抽动，无 shader / Fatal 错误。
  签名包 `dist/abstain-from-anything-beta-2.22.apk`（13,124,008 字节，
  sha256 `ae91729cbb931cb9acd6564a14ce4a4c33775dcead45f25a9fc9984da8dd662a`）。

## beta-2.21（本机测试线：档案按钮下缘与视觉平衡、首页→统计页顶栏闪烁，暂不推送）

`versionCode 22` / `versionName beta-2.21`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **档案弹层「开始新的」按钮**：此前把 `TextButton` 压到 `IconButtonDefaults.ButtonHeight(42dp)`，
  低于库内 `TextButtonDefaults.MinHeight(48dp)` 与 `12dp×2` 纵向 padding，导致按钮下缘与阴影被裁；
  现恢复库内默认 48dp 高（左侧 `IconButton` 同步用 `buttonHeight = TextButtonDefaults.MinHeight`
  等高），宽度由 152dp 收到 132dp，四字完整不折行、与左侧圆形按钮视觉平衡。
- **首页→统计页顶栏闪烁**：统计页「画像 / 记录」分段控件改为常驻组合、与主 tab 共用 `shift`
  横移，不再切页瞬间在顶部凭空弹出；顶栏切到带大标题页时先预置折叠态 offset，
  等 `CollapsibleTopAppBar` 测量期写入真实 `heightOffsetLimit` 后按 `PageSwitchSpring`
  平滑展开，首帧与首页 52dp 顶栏无缝衔接，不再跳高一截。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器逐帧抓取首页→统计页切换与重复切换，确认顶栏高度连续、分段控件随页面滑入、
  无 shader / Fatal 错误。签名包 `dist/abstain-from-anything-beta-2.21.apk`
  （13,124,008 字节，sha256 `80ece387054dd9bc213899547299f857280a1c0c0d0d64611ddeb5861ac837d5`）。

## beta-2.20（本机测试线：修复档案弹层「开始新的」按钮文字裁切，暂不推送）

`versionCode 21` / `versionName beta-2.20`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **档案弹层按钮文字完整显示**：`ProfileSheet` 的 `endAction` 仍用库内 `TextButton`
  （17sp 按钮字 + `TextButtonDefaults.HorizontalPadding` 左右各 24dp，四字最少需 116dp），
  外层定宽由 124dp 提到 152dp，给足字体加粗与系统字号放大的余量，避免 `NexioText`
  折行后第二行被按钮裁掉；标题「档案」仍居中，与左侧 `IconButton` 不冲突。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器实拍确认「开始新的」四字完整居中，无 shader / Fatal 错误。签名包
  `dist/abstain-from-anything-beta-2.20.apk`（13,124,008 字节，
  sha256 `15beceab87a95f569ca9d23145566ea7c9c29a52bb3b42d990cba19fd97143fb`）。

## beta-2.19（本机测试线：底栏回厚并上抬、档案弹层按库重排，暂不推送）

`versionCode 20` / `versionName beta-2.19`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **底栏只上抬不加厚**：`BottomBar(height = 58.dp)` 回到原厚度，外层在
  `.navigationBarsPadding()` 之上再加 `.padding(bottom = 8.dp)` 把胶囊整体上抬约 21px。
- **档案弹层严格按库重排**：`ProfileSheet` 标题栏左侧 `IconButton` 用库内
  `IconButtonDefaults.IconSize`，右侧按手册 §9.3 / §13.2 改用库内 `TextButton`
  （`minHeight = IconButtonDefaults.ButtonHeight`，外层定宽 124dp 约束内部 `fillMaxWidth`，
  与左侧图标按钮等高且不裁字）；内容照 gallery `SheetBody(topInset = 66.dp)` 改成
  「先 `verticalScroll`、再左右 16dp / 底部 65dp、顶部 `Spacer(66.dp)` 让位」，
  去掉重复 Spacer 与多余分割线上下留白。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器实测首页底栏与档案弹层排版，无 shader / Fatal 错误。签名包
  `dist/abstain-from-anything-beta-2.19.apk`（13,124,008 字节，
  sha256 `322202eab430841711eb61f390a693b389134071d0b00d73277d446a8f2a11ac`）。

## beta-2.18（本机测试线：底栏高度对齐、仅首页固定大标题、档案按钮严格按库实现，暂不推送）

`versionCode 19` / `versionName beta-2.18`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **底栏高度**：按参考图实测胶囊高度占屏宽 16.8%（本屏 411dp 宽对应 69dp），
  `BottomBar(height = 69.dp)`，实拍胶囊 181px / 1080px = 16.76%，与参考图 202px / 1200px = 16.83% 一致；
  图标 22dp、标签 14sp、左右 16dp 与手势条间距均不变。
- **仅首页大标题固定**：首页继续用 `CollapsibleTopAppBar(showLargeTitle = false, showSmallTitle = false)`
  + `startAction` 固定 32sp 大标题；统计 / 日志 / 设置三页恢复库内默认可折叠大标题，
  上滚时大标题淡出、折叠行居中显示小标题。
- **档案按钮严格按库实现**：用库内 `rememberTopBarMaterialState(visible = true)` 给首页顶栏常驻材质，
  `endAction` 原样透传 `backdropAlpha` / `shadowAlpha` 给库内 `IconButton`（默认 `IconButtonDefaults` 尺寸），
  不再硬编码 `1f`；其余页仍用标准 `rememberTopBarMaterialState(scrollBehavior)`。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器实测首页、统计页大标题展开与折叠、日志页、档案弹层与底栏比例，
  全场景无 shader / Fatal 错误。签名包
  `dist/abstain-from-anything-beta-2.18.apk`（13,124,008 字节，
  sha256 `d9eff93000f2a1d648ab759ca45fe717d303a4457050b3eeec81bb037c43d2d9`）。

## beta-2.17（本机测试线：首页大数字、主操作内联、回弹与档案按钮材质，暂不推送）

`versionCode 18` / `versionName beta-2.17`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **当前周期天数**：`HeroNumber` 改为 Times New Roman 粗体（`DeviceFontFamilyName("Times New Roman")`）、
  72sp，并用 `graphicsLayer(scaleX = 1.06f, scaleY = 0.88f)` 锚左下基线略压扁；
  其余文字一律保持系统默认字体。
- **主操作内联**：把「我有点想 / 破戒了，记录一次」从 `Scaffold.bottomBar` 的固定悬浮区
  移入 `HomeScreen` 滚动内容（紧接热力图卡片），锁高 `PrimaryActionHeight = 48dp`、等宽等高。
  录制层内的玻璃 `TextButton` 会递归采样 backdrop 触发 RenderThread 栈溢出，
  因此按 gallery 用法改用库内 G2 连续圆角 `Button`（`continuousSurface` + 语义色），材质仍由组件库提供。
- **首页回弹**：根因是 homepage 内容不足一屏、`verticalScroll` 没有滚动区间，
  全局 `NexioOverscrollFactory` 不会进入越界分支；底部留足滚动余量后，
  顶部下拉弹簧回弹恢复，仍由主题层单一来源驱动，不叠第二个回弹引擎。
- **档案按钮材质**：顶栏已固定不折叠，档案 `IconButton` 不再接收随滚动淡出的 alpha，
  直接传 `backdropAlpha = 1f, shadowAlpha = 1f`，玻璃材质常驻显示。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器实测首页下拉回弹中间帧、内联按钮排版、档案按钮材质与统计页切换，
  全场景无 shader / Fatal 错误。签名包
  `dist/abstain-from-anything-beta-2.17.apk`（13,124,004 字节，
  sha256 `dc0eddab44d2f99c7fe90a99708b468c441dd932030cb88d29ff49e2bfb2a212`）。

## beta-2.16（本机测试线：底栏尺寸与首页大标题对齐参考图，暂不推送）

`versionCode 17` / `versionName beta-2.16`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **底栏尺寸**：`BottomBar` 按参考图实测参数调整——`height = 58.dp`、
  `tabWidthFraction = 0.242f`（胶囊宽约屏宽 89%）、`iconSize = 22.dp`、`labelFontSize = 14.sp`，
  外层只留 `.navigationBarsPadding().padding(horizontal = 16.dp)`，胶囊底缘留出手势条间隙。
  全部走库内公开参数，不自造容器或背景。
- **首页大标题**：按 Glaze 顶栏样式，`CollapsibleTopAppBar` 关闭折叠大标题与小标题，
  用 `startAction` 槽把 `NexioTheme.textStyles.title1`（32sp）固定在顶栏那一行、与 `endAction`
  的右侧图标垂直居中平齐，标题不随滚动消失；`ProgressiveBlurTopBar` 模糊层仍叠在同一顶栏上。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器逐页验收首页与统计页顶栏、底栏尺寸及切换动画，无 shader / Fatal 错误。
  签名包 `dist/abstain-from-anything-beta-2.16.apk`（13,107,392 字节，
  sha256 `a92f4f25611d2188f6c1457ea1f22f9d34c77fd49adde13d64f4b8de68261df7`）。

## beta-2.15（本机测试线：全局回弹、按钮锁定、全卡片材质、统计页切换动画，暂不推送）

`versionCode 16` / `versionName beta-2.15`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **全局回弹**：`NexioTheme` 在根上注入 `LocalOverscrollFactory provides NexioOverscrollFactory`，
  全仓每一个 `verticalScroll` 自动获得同一套弹簧越界回弹。移除各页重复的 `overScrollVertical()`
  与 `scrollEdge` 自带引擎（`overscroll = false`，只上报位置驱动顶栏折叠），不再多重叠加。
  首页、统计、日志、设置、引导 / 救援 / 档案详情与弹层滚动内容统一受这一处控制。
- **按钮排版锁定**：`TextButton` 内部强制 `fillMaxWidth()`，给按钮直接传 `width()` 会被覆盖，
  实机上标题栏按钮会撑满并挤歪标题与关闭键。新增 `SlotTextButton`（外层定宽 Box + 定高按钮），
  五个弹层标题栏槽统一锁 96/144 × 40dp；主操作、弹层双按钮、引导页与救援页主按钮统一锁
  `PrimaryActionHeight = 48dp`，等宽等高，不随文案长短或字体缩放改变占位。
- **全卡片材质**：包括预警画像里的时段行（`WindowRow`）在内，所有功能性卡片一律走
  `NexioUI Card + CardDefaults`（SoftGlass G2 连续圆角 + 语义色），不另造背景块；
  热力格、图例点、呼吸圆属于数据可视化与装饰几何，保留 G2 形状与语义色。
- **统计页切换动画**：按 gallery `GalleryApp.kt` 的 `pageSpring + Animatable + offset`，
  「画像 / 记录」两页横向平铺、切页只做位移，与 `PageSwitchSpring` 共用同一条曲线；
  分段内各自保留独立滚动位置，非当前分段不接顶栏折叠嵌套滚动，录制层与 backdrop 不重建。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器逐页验收回弹中间帧、统计页横移中间帧、档案/破戒弹层标题栏按钮锁定、
  预警画像卡片材质，全场景无 `Shader compilation error` / `Fatal signal`。签名包
  `dist/abstain-from-anything-beta-2.15.apk`（13,107,396 字节，
  sha256 `256760a679cbe47901330ffb8e38514cac1bd6167ff5c0b9e4711e4478bad9b5`）。

## beta-2.14（本机测试线：弹簧回弹、融球渲染错误、gallery 切页动画，暂不推送）

`versionCode 15` / `versionName beta-2.14`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **页面上下回弹**：按 NexioUI 手册 §10.7，四页滚动容器统一挂
  `.verticalScroll(scrollState).scrollEdge(scrollState, scrollBehavior).overScrollVertical().scrollEndHaptic()`，
  引导页、救援页与档案详情页的滚动容器同样补齐；`scrollEdge` 必须挂在滚动容器本身，
  越界位移上报 `scrollBehavior.edge`，顶栏折叠由当前页的 `nestedScroll(scrollBehavior.nestedScrollConnection)`
  接住余量。实测顶部下拉越界 629px 后弹簧回落归零，无双重回弹。
- **融球渲染错误**：根因是 SoftGlass 0.1.11（及 0.1.12）融球 AGSL 在 `GlassLook` 结构体上用了
  三元表达式，Android Skia 编译失败（`ERROR: 0:812: '?:' : ternary operator is not allowed for structures or arrays`），
  表现为主操作按压、玻璃靠近时的黑块与撕裂。不改组件库文件，改用公开 API
  `GlassMeltGroup(config = GlassMeltConfig(enabled = false))` 封装 `NoMelt`，
  在主界面（含弹层）与 `NexioNavStack` 二级页内容 lambda 各包一层，覆盖库内自带融球组；
  柔光玻璃、按压高光、渐进模糊与折射全部保留，**融球邻接入链因库缺陷关闭**。
- **页面切换动画**：主 tab 改为 gallery `GalleryApp.kt` 的标准写法——四页横向平铺，
  `pageSpring`（`DampingRatioNoBouncy` / `StiffnessMediumLow` / `visibilityThreshold 0.0005f`）
  驱动 `Animatable` 与 `offset`，切页只做位移；非当前页不接折叠嵌套滚动，也不重建录制层，
  规避 `HorizontalPager` 在 `layerBackdrop` 内的 RenderNode 递归崩溃。二级页继续走
  `NexioNavStack` 默认转场（600/320ms、黑幕 42%、下层视差 24%）。
- **验证**：`:app:testDebugUnitTest`（87 项全绿）、`:app:assembleRelease` 通过；
  host GPU 模拟器逐页验收回弹中间帧、切页横移中间帧、主操作与弹层、二级页转场，
  全场景无 `Shader compilation error` / `Fatal signal`。签名包
  `dist/abstain-from-anything-beta-2.14.apk`（13,107,392 字节，
  sha256 `a7837c9451208e01e6b813fb3b19f313acfa2a1599ee7283087ec6c69ec13279`）。

## beta-2.13（本机测试线：页面栈转场、融球隔离、卡片与文字排版，暂不推送）

`versionCode 14` / `versionName beta-2.13`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **所有页面切换按组件库**：主界面包进 `MainLayerTransition` 常驻底座，引导页 / 档案详情 / 救援页
  统一由 `NexioNavStack` 推入弹出（`routeKey` 稳定，实测屏幕物理圆角传给 `screenCornerRadii`）；
  移除了二级页自接的 `NavigationBackHandlerFor`，返回手势由页面栈统一接管，救援页的「确认放弃」
  改成接收栈的返回请求后弹窗。主 tab 切换仍按 gallery 只改 `BottomBar.selectedIndex`，不重建底栏。
- **融球渲染错误**：`NexioNavStack` 每层自动包独立 `GlassMeltGroup`（§10.4），二级页与主界面不再
  共用进程级融球注册表，也不会把被盖住页面的隐藏按钮当成邻居；二级页 `layerBackdrop` 改为
  `alwaysRecord = LocalPageVisible.current && !LocalContentFrozen.current`，转场途中停录、归位补录。
- **卡片统一**：全仓卡片一律走 `Card` + `CardDefaults`（20dp G2 连续圆角、主题默认色），
  内边距统一 `AppCardPadding(18.dp)`、卡片间距 `AppCardSpacing(12.dp)`、页面水平留白 16dp。
- **文字排版**：按中文行高重排 `AppTextStyles`（小字 11→12sp、统一固定行高），业务页收敛到
  `footnote1` 13sp 起步，散落的 `letterSpacing` 收进 `KickerStyle`；大标题与卡片左边缘对齐。
- **验证**：`:app:assembleRelease` 与 87 项单测通过；host GPU 模拟器逐页走通主 tab、救援页转场
  与返回确认、档案弹层，顶栏渐进模糊与底栏透传正常，无融球黑块或崩溃。

## beta-2.12（本机测试线：顶栏渐进模糊与底栏玻璃透传，暂不推送）

`versionCode 13` / `versionName beta-2.12`。按约定仍**只在本机提交、构建、验收，不 push `main`、
不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版更新仍指向 `v1.6.0`。

- **顶栏模糊回来**：`CollapsibleTopAppBar` 本身只画标题与按钮，模糊由 `ProgressiveBlurTopBar`
  提供（§10.6，gallery `MaterialPhone` 配方）。`RootScreen`、`ProfileDetailScreen` 均把顶栏包进
  `ProgressiveBlurTopBar(backdrop = backdrop, height = topBarContentTopPadding(scrollBehavior))`，
  糊层与录制层是兄弟，滚动内容经过顶栏时会被渐进糊化。
- **底栏真正透过界面**：删掉内容 Box 的 `bottom = inner.calculateBottomPadding()` 与外层 top padding，
  录制层铺满整屏（含顶栏、底栏背后），让滚动内容从玻璃胶囊底下经过；顶栏与底栏各自需要的留白
  改由四页滚动内容首尾的 `topPadding` / `bottomPadding` 承担，`bottomPadding` 直接取 Scaffold 的
  `inner.calculateBottomPadding()`（已含首页常驻主操作与手势条）。采样层空隙仍保留不透明页面底，
  避免玻璃着色器在透明像素上糊成灰雾。
- **验证**：`:app:assembleRelease` 与 87 项单测通过；host GPU 模拟器上滚动设置页可见顶栏糊化卡片、
  底栏胶囊透出背后卡片与文字，统计 / 日志页无回归。

## beta-2.11（本机测试线：顶栏 / 底栏 / 按钮位置严格按手册收口，暂不推送）

在 beta-2.10 之上按 **NexioUI 0.1.13 + SoftGlass 0.1.11** 手册与 gallery 示例修正顶栏、底栏、
常驻按钮位置，`versionCode 12` / `versionName beta-2.11`。按约定**这几个测试版只在本机提交、构建、验收，
不 push `main`、不创建 GitHub pre-release**；远端 `main` 仍是 beta-2.08，正式版仍是 `v1.6.0`，
测试包不参与正式版更新。

- **折叠顶栏三件套补全**：`RootScreen` 补 `Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)`
  （`scrollEdge` 只上报边缘状态、不驱动折叠）、`rememberTopBarMaterialState(scrollBehavior)`、
  `titleStartAligned = isTabletWidth()`；`endAction` 透传 `backdropAlpha` / `shadowAlpha`，
  首页「换一段」按手册 §1 / §5.4 从 `startAction` 移到 `endAction`；内容顶部让位改走
  `topBarContentTopPadding(scrollBehavior)`，切页时重置 `heightOffset` 展开大标题（§10.5 / §13.1）。
- **底栏悬浮胶囊**：`BottomBar` 按 gallery 手机端样式留左右与手势条上方 16dp（`navigationBarsPadding()`
  + `padding(horizontal = 16.dp, vertical = 16.dp)`），不再贴底通栏（§10.1）；统计页分段控件跟随顶栏
  折叠同步移动，内容让位取 `SegmentedControlDefaults.ContainerHeight + 8.dp` 而非硬编码 68dp（§6.4）。
- **主操作回到常驻区**：首页两个主操作改为 `TextButton`（§5.2「底部主操作标准形态」）固定在 `bottomBar`
  槽上方，不再埋在滚动内容里被底栏裁切；5 个 `BlurBottomSheet` 的提交按钮移到 `endAction`、关闭移到
  `startAction`（§9.3 / §13.2），并按 gallery `SheetBody(topInset = 66.dp)` 给内容顶部留出让位，
  标题栏与关闭键不再压住内容第一行；`TextButton` 内部 `fillMaxWidth`，标题栏槽内显式限宽 96/112dp。
- **beta-2.10 已修**：5 个 `BlurBottomSheet` 与引导页、救援页补 `navigationBarsPadding()`；
  主题色板补齐消除蓝色禁用态与亮灰输入框；标签与模式切换选中态走 `FlatTextButton`；
  成就弹窗改 `onDismissFinished` 退场后再开档案面板。
- **主题色板补齐**：`Theme.kt` 原先只覆写了 `NexioDarkColorScheme` 的一部分令牌，残留的蓝色系
  `disabledPrimaryButton` / `disabledOnPrimaryButton` / `tertiaryContainer` / `sliderKeyPointForeground`
  与亮灰 `secondaryContainer` 让禁用按钮发蓝、`TextField` 底色突兀。现在按手册 §12.1 在主题层整体替换
  所有冲突令牌，派生色统一收在 `Color.kt`，控件上不逐处改色。
- **选中态与圆角**：`RelapseSheet` 标签改为 `FlatTextButton`（去掉自造的 `12.dp` 圆角与尺寸，走
  `ButtonDefaults`），日志页「写一句 / 读一条」与改时间弹层日期按钮同样改用 `FlatTextButton` +
  `textButtonColorsPrimary()`，选中主色实心、未选中淡底灰字。成就弹窗改为 `onDismissFinished`
  播完退场再开档案面板（§14.12）；统计页预警条半径取 `ButtonDefaults.CornerRadius`。
- **beta-2.09 已修**：日志页把录制层内的玻璃 `SegmentedControl` 改为库内 `Button` 切换，
  修复 RenderThread 崩溃（日志页打不开）；导入备份三个弹层改用 `show` + `onDismissFinished`；
  历史档案页补 `NavigationBackHandlerFor`；字号/行高与半透明派生色收敛到主题层；
  修正引导页与最近 3 天改期留痕冲突的过时文案；修复 `UpdateDialog.kt` 的 `\r\r\n` 损坏行尾。
- 全仓复核：无 `top.yukonga.miuix`、`androidx.compose.material3`、禁用圆角、裸 `BackHandler`、裸 `Text`
  或 `Color(0x…)` 硬编码（主题调色板 `Color.kt` 除外）；两个组件库目录未改动。
- 签名证书与 `v1.6.0` 相同（SHA-256 指纹 `b0737bffb01c0d78bcf31b6d703b996d7e06ddbfb32b1aeb6273f04b4b097653`），可直接盖装。
- 依赖全部走 JitPack，**不再需要先在本地 `publishToMavenLocal` 灌 miuix**；clone 下来即可构建。
- R8 只优化 `androidx.**`，放行 `kotlin.**` / `kotlinx.**`：Kotlin 2.5.0 stdlib 的内部类在 full mode 下
  会被降权，导致启动时 `IllegalAccessError`。

### beta-2.08（已发布的最近一个测试包）

首个全 UI 换到 NexioUI + SoftGlass 的 pre-release，**12.4 MB**（13,058,244 字节），
`versionCode 9` / `versionName beta-2.08`，87 个单元测试全绿；因 `HorizontalPager` 放在
`layerBackdrop` 录制层内会引发 HWUI 渲染树递归栈溢出，四个页签改为直接切换，滚动位置仍由 `RootScreen` 保存。

## 安装

| 装法 | 怎么做 | 代价 |
|---|---|---|
| 用 Releases 里的正式包 | 下载 `abstain-from-anything-re-0.1.12.apk`（`/releases/latest`） | 快；签名在我手上，新版能在应用内自查自装 |
| 用旧正式包 | 下载 `abstain-from-anything-1.6.0.apk` | miuix 版，体积大 75%，不含后续修正 |
| 自己构建并签名 | 见 [自己打包和签名](#自己打包和签名) | 麻烦一次；签名在你手上，更新不看任何人 |

### 这个包是什么

**当前正式包是 `re-0.1.12`（`versionCode 53`），5,375,876 字节（约 5.1 MiB）**，
sha256 `adbb6b6e8ed20621d0f727a52bb45373903b6748d9c9ea1e30c8c1deb15ca6f4`，
签名证书指纹与下面的 1.6.0 完全相同，可以直接盖装。它是 `/releases/latest` 指向的正式版，
应用内「检查更新」会显示「已经是最新」，不会再写成测试包或往旧版推。

**上一代正式版是 1.6.0**：

- **1.6.0**（`versionCode 8`），构建自 tag `v1.6.0`（代码即该 tag 指向的树），工作树干净，没有本地改动。
- **Android 13 及以上**（`minSdk 33`，`targetSdk 37`）。这一版把最低版本从 Android 8.0 抬到了 13，
  理由见[为什么门槛变成 Android 13](#为什么门槛变成-android-13)。**Android 12L 及以下的设备装不上**，
  数据仍然能带走：先在旧版里导出快照。
- **8.8 MB**（9,177,714 字节）。第三方依赖只有 miuix（Apache-2.0，玻璃与组件）
  和 AndroidX / Compose，没有统计 SDK、没有广告、没有崩溃上报。
  `re-0.1.9` 换到 NexioUI / SoftGlass 后多了四个 ABI 各约 8 KB 的 `libandroidx.graphics.path.so`，
  总计不到 35 KB，且已通过 R8 把整体压到 5.0 MB。
- 签名方案 v2，证书 `CN=NSMH, OU=Personal, O=Personal, L=Local, ST=Local, C=CN`。

**装之前核对两样东西**（别跳过，这是唯一能分辨"是不是这个包"的办法）：

```bash
sha256sum abstain-from-anything-1.6.0.apk
# 90e7891ec2891bce28e99a500ce0dd01d26f9fce155a53ab423718f28f53461b

apksigner verify --print-certs abstain-from-anything-1.6.0.apk
# 证书 SHA-256 指纹：b0737bffb01c0d78bcf31b6d703b996d7e06ddbfb32b1aeb6273f04b4b097653
```

`apksigner` 在 Android SDK 的 `build-tools/<版本>/` 里。**指纹对不上就别装**——
任何人都能改这个包再重签一次，指纹是唯一能分辨的办法。

**如果你自己构建，上面那个 sha256 一定对不上，这是正常的。** APK 的签名块里带着构建时刻的时间戳，
同一份源码构建两次，字节也不会一样（我实测过：同一个 commit，两次构建大小都是 9,177,714 字节，
sha256 却不同）。能跨构建对比的是**签名证书指纹**和下面那些钉死的依赖版本，不是文件摘要。
sha256 只用来核对"你手上这个文件是不是我传上去的那个"。

### 三句声明

1. **它只在你动手的时候联网。** 默认零请求。两处例外，都要你自己点：设置里的「检查更新」
   （GET 一次 GitHub 的最新 release 信息，点确认后才下载 APK），以及打开「允许联网下载文案」后的一个 JSON。
   两者都不带设备信息、不带账号、不带统计。没有崩溃上报，没有分析 SDK，没有广告。
2. **它治不了任何病。** 这是一个记录工具，不是医疗建议、不是治疗方案、不替代就医。
   它只做一件事：让"如实记录"变得难以自欺。别的都不是它能负责的范围。
3. **它拦不住你自己，但改过的会留下笔迹。** 用户表在 DAO 层没有 `UPDATE` / `DELETE`，
   改一条破戒记录也是往哈希链尾追加一条 amend，不是覆盖。它挡不住 root、卸载重装、
   或者直接重写数据库。那些已经不是作弊，是另建一个库了。

### 更新

同一个签名的新版本可以直接盖装，数据保留：`adb install -r`，或者点开 APK 装。

**beta-2.05 起可以在应用里更新**：设置 →「检查更新」，弹窗会告诉你四种结论之一——有新版本 /
已是最新 / 版本线不同（能查到远端版本，但不引导跨线切换）/ 没查成（断网、被墙、匿名额度用完）。
有新版本时点「下载更新」，进度条在弹窗里走；收起弹窗，进度留在设置那一行上继续，
再点开还是同一条进度。下完点「安装」，交给系统安装器。

下载走缓存目录、支持断点续传：断在 30% 再点一次，从 30% 接着要（HTTP `Range`，服务器不认就从 0 重来）。
下完先按 release 里的 `sha256` 对账，对不上直接丢弃、不给你装——这条比签名更重要，
签名只能证明"和已装的是同一个人签的"，挡不住下载路上被换包。

**从 v1.5.0 升到 1.6.0 没有额外条件**：`minSdk` 没变，签名没变，能直接盖装。

**从 v1.6.0 升到 re-0.1.9 得手动装这一次。** `re-0.1.9` 不是 `x.y.z`，没法跟 `1.6.0` 排先后，
应用内只告诉你"版本线不同"、不给自动切换按钮——跨线换版该你自己决定，不该是弹窗里一个手滑就点的按钮。
下载 APK 盖上就行（`versionCode` 31 > 8，签名没变）；从 `re-0.1.9` 往后（包括 `re-0.1.10`），
同为 `re-` 线，应用内更新照常。

**从 v1.1.2 升到 v1.5.0 多一道条件：设备得是 Android 13 及以上。** 包本身能盖装（签名没变），
但系统会以 `INSTALL_FAILED_OLDER_SDK` 拒绝——这不是签名的问题，是这一版抬了最低版本。
先装回 v1.1.2 导出快照，再换机或者等系统升级。

**换了签名就盖不上。** 那时只能卸载重装，而本地数据随卸载一起消失——所以**换签名之前先导出快照**，
装完再用「从备份恢复」导回来。设置页里「记录链」那一行会明确告诉你恢复之后链是否完整。

### 两句丑话

- **只在模拟器上跑通过完整流程，没有 7×24 真机记录。** 1.6.0 是正式版，但这个"正式"只说明
  版本号不再带 beta：四条真机验收（连用 7 天 / 断电不丢 / 预警 ±2 分钟 / 改动留痕）
  还没有人对它做过。
- **签名丢了就散了。** 这把密钥只在我这儿，丢了以后任何更新都装不上去，只能卸载重装，
  本地数据跟着一起没。所以我更建议你自己签一份：密钥在你手里，这条风险就不存在了。

---

## 为什么做这个

打卡类应用最经典的死法是：连续坚持到第 23 天，第 24 天破戒，然后因为不想看到那个数字归零，
就再也不打开它了。

所以这个应用不是从"激励"出发的，而是从另一个问题出发：**人会在什么情况下骗自己？**

三条看起来反直觉的设计，都是这个问题的答案。

### 1. 破戒不清零，用两套数字

| 数字 | 会归零吗 | 作用 |
|---|:--:|---|
| 当前周期 | 会 | 保留紧张感 |
| 最长纪录 / 近 30 天次数 / 累计 | 不会 | 保留真实进度 |

只保留前者，一次失误就抹掉 40 天的全部成果，成本高到人本能在归零面前作弊——改日期、干脆不记。
只保留后者，又没有那种"正在连着"的紧绷感。两套并排放，破戒仍然难受，但不会让人觉得自己白干了一场。
后者才是导致卸载的真凶。

### 2. 记录能改，但改一次留一道痕

原来这一节的标题是「记录不能改」，理由是 DAO 层没有 `UPDATE` 和 `DELETE`。beta-2.04 之前确实如此：
破戒时刻记错了没有出口，只能看着它错下去。后来发现代价算反了——把「记的时候按错分钟」变成
不可挽回，人会干脆不记，那比改一个数字更伤数据。

所以现在的规则是：**能改，但只能在最近 3 天内改，而且每次改动都要自己留下证据。**

- 破戒记录可以改发生时刻，也可以改日期：今天 / 昨天 / 前天。下沿是装上那天（再往前那段根本不在本机）。
- 界面上选的是**日历时刻**：12 月 12 日凌晨 1 点，就是选 12 日、滚到 01，存下去写的是 12 日 01:00。
  （beta-2.06 那张面板按「哪一夜」编日期，凌晨 1 点被算进 11 日那一夜，选「今天」滚轮里根本没有 01 点。）
- 表盘时刻和计数归属分开显示：那一刻算进哪一夜，面板里当场写明；时间线上 00:00–03:59 的记录标「算前夜」，
  否则「12 日 01:00」和热力图标在 11 日会对不上号。
- 跨过凌晨 04:00 的切日线才算「改期」；把同一天的 22:32 改成 23:10，记的是「改时刻」。两件事分开标。
- 每次改动都在哈希链尾**追加**一条 amend（原值、新值、改的时刻），统计页时间线上把那天标成
  「改期」/「改时刻」，设置页的「记录链」照旧逐条重算。
- 三天之外入口还在，点了会明说「只能改最近 3 天」——不是藏起来不给点，是让你看见边界在哪儿。

用户数据表在 DAO 层**仍然没有** `UPDATE` 和 `DELETE`：amend 也是 INSERT，「改」不是覆盖，
是留下一条「我改过」。改一个字或删中间一条照样断链。

在这之上还有两层：每条不可变记录写入时与上一条串成哈希链，启动时逐条重算；
同时留存"见过的最大时间"，系统时间被回拨超过 5 分钟会标记出来。

这套东西拦得住"半夜想把开始日期改到昨天"（开档日期和目标天数仍然完全不可改），
拦不住"你自己重写一遍数据库"——但那已经不是作弊，是自建数据库了。
它的目的是**让改数据这件事从"点一下"变成"做一件工程"**，而冲动通常撑不过这个转换。

### 3. 破戒标记是暗灰，不是红色

红色 = 失败，会强化羞耻感。而羞耻感正是隐瞒的动机：你越怕看到那片红，越倾向于干脆不记。
所以热力图里破戒是中性暗灰——"发生过"，不是"你完了"。

同一条逻辑贯穿到文案：内置的 160 条没有一句"肾精""损福报"这类恐吓叙事。那类话短期刺激更强，
但会把一次失误变成"遭报应"，喂大羞耻，反而提高复发率。

---

## 界面

| 首页 | 统计 | 日志 | 救援 |
|:--:|:--:|:--:|:--:|
| <img src="docs/screenshots/home.png" width="180"> | <img src="docs/screenshots/stats.png" width="180"> | <img src="docs/screenshots/journal.png" width="180"> | <img src="docs/screenshots/rescue.png" width="180"> |

v1.5.0 把整套界面换成了 miuix（MIUI / HyperOS 那套组件库）：顶栏是能折叠的玻璃条，
底栏是一颗浮起来的胶囊，四页横着排成一条带，手指左右一划就换页。统计页的「画像 / 记录」
不是浮在内容上的控件，它塞在顶栏自己的槽位里——内容从它下面穿过去，磨砂带跟着滚动手感一起收放。

这一版**只换了皮和内骨架，没加功能**：计数、哈希链、预警、导入导出、文案一条都没动。
换皮的目的很实际——原来那套界面读起来像「一个表单」，而这一屏真正该给人的是「今天的状态」。
数字还是那些数字，但现在是先看到状态，再去看表格。

v1.5.0 之后跑了几轮 beta（beta-2.01 到 2.07），动的都是“入口在哪、改一个字要几步”。这批改动在 **1.6.0** 一次性转正，下面这些都已经在那个正式包里：

- **破戒记录可改**：先能改时刻（beta-2.01），再能改日期（beta-2.04），限最近 3 天，改动进链留痕。
  改时间的面板在 beta-2.07 里重做过一次：日期按**日历日**选、滚轮是 00–23，凌晨 1 点才选得到
  （之前按 04:00 切日编日期，凌晨那几小时在「今天」里根本不存在）。
- **应用内更新**（beta-2.05 / 2.06）：设置页多一行「检查更新」，点开是弹窗，四种结论说清楚；
  下载进度用进度条画在弹窗里，收起弹窗后进度留在那一行上接着走。所有控件都用 miuix 那套，没有自绘。
  之前那版把结果摊在设置行里，用户得盯着一行字判断"它到底在干嘛"——弹窗才装得下"查到了什么、要不要装"。
- 统计页的吸顶顶栏和「回到顶部」对上了滚动位置（beta-2.02）。

**救援页**是整个项目唯一真正起作用的地方。它不试图说服你，只做一件事：把那几分钟拖过去。

- **中段动作跟着类目走**，因为冲动的形状不一样：
  戒色 / 戒酒 / 自定义是 60 秒呼吸，**同时**可以打字（不是串行，空等 60 秒本身就是折磨）；
  戒手机是十分钟倒计时，按墙上时钟算，锁屏切出去也照走；戒赌要先算一笔账——
  这次的额度、以及真输干净之后这一周会怎样，两个框都填清楚才放行。那一类的冲动里混着数字，光呼吸没用。
- 没有跳过键。中途按返回会记一次"我放弃"，不会算成"忍住了"
- 结束后才给出口：忍住了 / 看看替代清单 / 我要记录破戒

**预警**不是"每天几点提醒你打卡"，而是从数据里算出来的：破戒记 3 分、欲望事件记 1 分，
铺成 7×24 权重矩阵，±1 小时平滑后取 Top2 时段，在峰值**前 30 分钟**推送——等到了那个小时再提醒，
人可能已经在床上了。如果某个峰值有 ≥60% 集中在一个星期几，就只在那天预警。

样本不足 5 次时不用数据，退回手动设定的两个兜底时间，并在设置页标明"置信度：低"。
宁可少推，也不要让它变成背景噪音。

---

## 从「戒一个」到「戒任何」

类目是参数，不是分支。戒手机（短视频 / 游戏 / 社交 / 资讯）、戒酒、戒赌、戒色、自定义，
共用同一套计数、同一条哈希链、同一个救援页骨架，只有文案池和中段动作按类目替换。

- **一次只戒一类。** 并行会摊薄成功率，也让人分不清是哪件事在驱动复发。
- **换类目 = 结束一段、开始一段。** 旧档案封存可查，不参与当前统计，也留着它自己的链。
- **目标天数开档时定，之后不可改。** 能改就等于能把 90 天改成 30 天通关。
- **记录粒度跟着类目走。** 事件级（一次行为记一次）或日结级（一天最多记一条，`(profileId, dayKey)` 唯一索引）。
  日结记录的是结算时刻，不是发生时刻，所以统计按星期分布，不按小时。
- **首页标题对敏感的类目隐去名字**，只写「这一段」；档案面板和详情页仍写全名——那两处是自己在看。

## 备份与导入

数据不出本机，所以给了 JSON 快照导出（SAF 选目录，明文，界面里明说别放在会被云同步的地方）。

导入只有两条路，判据唯一：库是空的 → **恢复成当前档案**（id 原样、链续上、设置一起回来）；
库里已有东西 → **作为只读历史导入**（id 重映射、按导出时间封存、永远不可编辑）。

**没有"覆盖"这条路。** 否则一份干净的备份就能洗掉难看的现状。

导入前先审后收：重算每一条链记录的摘要，再检查每条数据是否都有链记录兜着，任何一处不对就一个字节都不写。

这里有一条必须说清的边界：只读导入的明细**不在本机的链上**。id 重映射之后算出来的摘要必然与源文件不同，
硬塞进链只能证明"我照抄了这份文件"，证明不了内容本来是对的。所以链上只钉一条 `import:<源链头>`，
详情页写「这一段的明细不在本机记录链上：本机能对账的只有导入时那个链头」。宁可承认边界，也不假装它被验证过。

---

## 它怎么工作

```
app/src/main/java/com/sunff/nosemorehealth/
├── data/          Room 实体与 DAO（用户数据只有 INSERT 和 SELECT）
│   ├── Integrity.kt    哈希链：payload 规范化 + sha256 串联（含 amend 记录）
│   ├── Exporter.kt     明文快照导出（SAF）
│   ├── Snapshot.kt     快照的内存形态 + ChainAudit（导入前的审计）
│   ├── Importer.kt     读回 JSON：先审后收，审不过一个字都不写
│   ├── Updates.kt      应用内更新：查最新 release、Range 续传、sha256 对账
│   ├── UpdateCenter.kt 更新的进程级状态（切页不丢进度）
│   └── QuotePack.kt    文案包更新，只 GET，不带任何请求头
├── domain/        纯 Kotlin，不依赖 Android，因此可以被单元测试
│   ├── Category        类目 = 参数（粒度、文案包、是否隐去名字都在这里）
│   ├── TrackCalc       双轨计数
│   ├── AmendWindow     「能改到哪一刻」：日历日 × 分钟偏移，和 Repo 的裁剪同一份算术
│   ├── RiskCalc        7×24 权重矩阵与置信度
│   ├── ReminderPlanner 时段 → 7 天排程
│   ├── QuoteLibrary    160 条内置文案，逐条带 source 与出处
│   └── DayCut          切日：凌晨 04:00 之前算前一天；可改期的窗口也定在这里
├── alarm/         AlarmManager 精确闹钟 + 开机/改时间后重排
├── ui/            Compose + NexioUI / SoftGlass：四页直接切换 + 玻璃顶栏/底栏 + 全屏救援页
│   ├── MainShell|RootScreen  主界面壳层与根路由：四页独立折叠状态、顶栏底栏随页平移
│   ├── theme/          NexioTheme 语义 token + 整页 GlassBackdrop 下发
│   ├── home|stats|journal|settings   四页
│   ├── settings/UpdateScreen  独立检查更新页：四种结论 + 底部全宽下载/安装按钮
│   └── rescue/         救援页：中段动作按类目换（呼吸 / 十分钟 / 算账）
```

| | |
|---|---|
| 语言 / UI | Kotlin 2.5.0、Jetpack Compose、NexioUI 0.1.13 + SoftGlass 0.1.11（柔光玻璃与 G2 圆角） |
| 最低版本 | Android 13（API 33），targetSdk 37 |
| 存储 | Room 2.8.5 + KSP，六张表 |
| 定时 | `AlarmManager.setExactAndAllowWhileIdle`，不用 WorkManager（Doze 下会延迟几十分钟） |
| 网络 | 默认零请求；两处都要手动触发：检查更新（GET 最新 release）、文案包（GET 一个 JSON），都不带任何标识 |
| 第三方依赖 | NexioUI + SoftGlass（JitPack）。没别的了，没有统计 SDK、没有广告 |

一个刻意的取舍：**切日时间是凌晨 04:00**，不是零点。熬夜到 1 点的那次破戒算前一个夜晚，
而不是割裂成"第二天一开始就失败了"。

---

## 自己打包和签名

Releases 里那个包能装，为什么还值得自己签一份？三个理由：

- **密钥必须掌握在使用者手里。** 我的 `release.jks` 不会交出去，而拿别人签的包长期用是死路：
  签名在谁手上，更新就由谁决定。哪天这边停更了，你连自己续都续不上。
  自己生成一个密钥，升级链才在自己手里。
- **"改动留痕"要靠 `debuggable=false`。** 这一条没法跳：debug 包里一条 `adb run-as`
  就能把六张表改干净，链也可以整条重写，留痕当场作废。所以仓库里也不发 debug 包凑数。
- **纯本地应用，源码比 APK 更值得信。** 依赖全部钉死到具体版本，同一份源码构建出的内容一致
  （字节不会完全一致——签名块里有构建时间戳，见上面「这个包是什么」）。你可以先把 `data/`
  那一层读完再装。

### 构建环境

| 项 | 版本 |
|---|---|
| JDK | **21**（Gradle 与 Kotlin 工具链都用它；实测 21.0.13 可以，不需要 17） |
| Gradle | 9.6.0（wrapper 自带，无需预装） |
| Android Gradle Plugin | 9.5.1 |
| Kotlin / KSP | 2.5.0 / 2.3.15（NexioUI 的 klib 就是 2.5.0 编的，低一档直接报 `compiled with a newer Kotlin`） |
| compileSdk | **37.2**（`release(37) { minorApiLevel = 2 }`；NexioUI 的 AAR 要求 `minCompileSdk=37`） |
| minSdk / targetSdk | **33** / 37 |
| Compose BOM | 2026.12.00（Material3 1.5.0） |
| NexioUI / SoftGlass | `0.1.13` / `0.1.11`（JitPack：`com.github.HaoZai000.NexioUI`、`com.github.HaoZai000.SoftGlass`） |
| Room | 2.8.5（KSP） |
| versionCode / versionName | 53 / re-0.1.12（`origin/main` 已推送；`v1.6.0` tag 是 8 / 1.6.0） |
| R8 优化范围 | `androidx.**, kotlinx.**, com.haooz.**, com.sunff.**`（`kotlin.**` 放行，见 Kotlin 2.5 stdlib 说明） |

SDK 组件用 `sdkmanager "platforms;android-37.2"` 装。`compileSdk` 必须是 37.2：Compose 1.13 起在 37.0 上
会被 AGP 直接拒绝；报错信息不会告诉你缺的是 minor 版本。

### 步骤 0：依赖来源（当前 `main` 已不需要这一步）

**当前 `main`（re-0.1.12）直接走 JitPack，clone 下来就能编。**
下面这段是 `v1.6.0` 及更早版本的历史构建步骤：那时界面建在 miuix 上，它没进库，
要先在本机 `publishToMavenLocal` 灌快照，`patches/` 里放的是对它唯一的一处改动：

```bash
git clone https://github.com/compose-miuix-ui/miuix.git
cd miuix
git checkout 16612b4c
git apply /path/to/abstain-from-anything/patches/miuix-glass-topappbar-band.patch
./gradlew publishToMavenLocal    # 版本串仍是 0.9.5-16612b4c-SNAPSHOT，和 libs.versions.toml 对得上
```

**补丁不要 `git commit`。** 提交会改掉 `HEAD`，版本串变成 `0.9.5-<新哈希>-SNAPSHOT`，
依赖就解析不到了。改工作树、不提交、直接发布，正好对上。

那处补丁改的是顶栏那条磨砂带的渐变：上游是「从顶就开始淡」，实色只在最顶一小条，
大标题展开时副标题底下会透出内容；补丁改成「实色压到底边内侧 12dp，再平滑收干净」。
没有它也能编（把补丁跳过就是上游行为），但发出去的包和编出来的观感会差一层。

### 步骤 1–3：签名与构建

**1. 生成密钥（只做一次）**

```bash
keytool -genkeypair -v -keystore release.jks -alias nsmh \
  -keyalg RSA -keysize 2048 -validity 10000
```

**2. 在项目根目录写 `keystore.properties`**（已在 `.gitignore` 里，不会进版本库）

```properties
storeFile=release.jks
storePassword=你的库口令
keyAlias=nsmh
keyPassword=你的密钥口令
```

这个文件缺失时构建**仍然会成功**，但产出的是未签名包，装不上真机。
故意不做静默回退到 debug 签名——那种"能跑起来"的假成功，代价是整条防作弊承诺。

**3. 构建并验签**

```bash
./gradlew :app:assembleRelease
# apksigner 在 build-tools 里，Android Studio 的终端里通常已在 PATH 上
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

产物在 `app/build/outputs/apk/release/app-release.apk`，当前 `re-0.1.12` 约 **5.1 MB**（5,375,876 字节）。
同版本的 debug 包是 42.6 MB——差的是 R8 优化，不是功能。v1.6.0 是 8.8 MB（9,177,714 字节），
beta-2.29 是 12.6 MB（13,205,948 字节）：`re-0.1.9` 把 R8 `packageScope` 扩到组件库、kotlinx 与自身代码，
未使用的组件类不再整包打进 dex，体积压掉 60.4%。`kotlin.**` 必须留在优化范围外——
Kotlin 2.5 stdlib 的内部类在 full mode 下会被降权，启动时 `IllegalAccessError`。

```bash
./gradlew :app:testDebugUnitTest    # 90 个单元测试
```

**`release.jks` 丢了没有补救。** 同一个 `applicationId` 换了密钥就只能卸载重装，
本地数据一起没。把它和 `keystore.properties` 一起离线备份两份，分开放。

---

## 边界

- **还没有经过长期真机验证。** 完整流程在模拟器与真机上都跑通了，加上 91 个单元测试覆盖算法层与哈希链。
  Releases 里的 re-0.1.12 就是这个状态——版本号是正式版，但它还是个自用工具，没有遥测，也没有别人的使用数据。
- **没有云同步。** 数据只在本机，系统备份也被关掉了（`allowBackup=false`），
  所以卸载、刷机、丢手机都等于数据永久消失。这是隐私的代价，所以提供了 JSON 快照导出——
  以及导回来的两条路（空库恢复 / 已有档案只读历史），换机不用从零开始，但也换不回一份被洗过的现状。
- **国产 ROM（MIUI / ColorOS / 鸿蒙 / OriginOS）需要手动开自启动和忽略电池优化**，
  否则精确闹钟会被系统杀掉。设置页能看到三项权限的真实状态，但自启动只能去系统设置里开。
- **配色是固定深色，不跟壁纸走。** 底色恒为纯黑（`#000000`，OLED 上这些像素不发光）；
  强调色在「外观与玻璃材质」页从四档低饱和中性色预设中选（墨绿 / 雾蓝 / 石墨 / 灰紫），
  默认墨绿，不联网、不取壁纸色，也不开放自由调色。
- **玻璃在拿不到 GPU 的地方会退回纯色。** 顶栏、底栏胶囊、浮层的模糊走的是 Android 的
  `RenderEffect` / `RuntimeShader`；模拟器用软件渲染（`-gpu swiftshader`）、或者设备本身不支持时，
  组件会静默退回「纯色 + 描边」。看起来仍然是一块面板，只是不透明了——不是崩，也不是白屏。

### 为什么门槛变成 Android 13

v1.1.2 是 Android 8.0 起，v1.5.0 是 Android 13 起。这不是随手抬的：miuix 的 `miuix-blur`
（玻璃材质的地基）在 AAR 里把 `minSdkVersion` 写死成 **33**，它的实现直接调 `RenderEffect`（API 31）
和 `createRuntimeShaderEffect`（API 33），没有低版本分支。`miuix-glass` 又 api 依赖它，
所以只要用玻璃，这个门槛就没法绕。

代价说清楚：Android 8.0–12L 的设备装不上这一版，覆盖范围会少一截。可选的做法是给低版本另做一套
不带玻璃的界面（相当于维护两条 UI），或者换掉模糊实现。我选了先要观感——这是个人项目，
数据本来也只在自己手上。如果你要自己编一份跑在老设备上，把 `minSdk` 降回去、把 `Glass` 那一层
换成纯色组件是可行的，`ui/theme/` 里的色板是现成的。

---

## 许可

暂未指定许可证。这是个人自用项目，如果你想用其中的想法或代码，开个 issue 说一声就行。

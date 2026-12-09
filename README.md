# NSMH

**一个只存在本机的习惯记录器。它唯一不可妥协的规则是：记录不能改。**

> A local-only Android habit tracker built around one rule: **the record must not be editable.**

用来处理一个不想跟任何人讨论的习惯。不联账号、不上传、不打卡、不排名，也不打算做成产品。

> **不提供预编译安装包。** 仓库只有源码，装到手机上需要自己构建并用自己的密钥签名，
> 原因和具体版本号见 [自己打包和签名](#自己打包和签名)。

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

### 2. 记录不能改，不是"藏起来不给点"

用户数据表在 DAO 层就没有 `UPDATE` 和 `DELETE`——不是界面上没做入口，是根本没有这条通道。

在此之上还有两层：每条不可变记录写入时与上一条串成哈希链，启动时逐条重算，改一个字段或删中间一条都会断链；
同时留存"见过的最大时间"，系统时间被回拨超过 5 分钟会标记出来。

这套东西拦得住"半夜想把开始日期改到昨天"，拦不住"你自己重写一遍数据库"——但那已经不是作弊，是自建数据库了。
它的目的是**让改数据这件事从"点一下"变成"做一件工程"**，而冲动通常撑不过这个转换。

### 3. 破戒标记是暗灰，不是红色

红色 = 失败，会强化羞耻感。而羞耻感正是隐瞒的动机：你越怕看到那片红，越倾向于干脆不记。
所以热力图里破戒是中性暗灰——"发生过"，不是"你完了"。

同一条逻辑贯穿到文案：内置的 90 条没有一句"肾精""损福报"这类恐吓叙事。那类话短期刺激更强，
但会把一次失误变成"遭报应"，喂大羞耻，反而提高复发率。

---

## 界面

| 首页 | 统计 | 日志 | 救援 |
|:--:|:--:|:--:|:--:|
| <img src="docs/screenshots/home.png" width="180"> | <img src="docs/screenshots/stats.png" width="180"> | <img src="docs/screenshots/journal.png" width="180"> | <img src="docs/screenshots/rescue.png" width="180"> |

**救援页**是整个项目唯一真正起作用的地方。它不试图说服你，只做一件事：把那几分钟拖过去。

- 60 秒呼吸引导，**同时**可以打字（不是串行，空等 60 秒本身就是折磨）
- 没有跳过键。中途按返回会记一次"我放弃"，不会算成"忍住了"
- 结束后才给出口：忍住了 / 看看替代清单 / 我要记录破戒

**预警**不是"每天几点提醒你打卡"，而是从数据里算出来的：破戒记 3 分、欲望事件记 1 分，
铺成 7×24 权重矩阵，±1 小时平滑后取 Top2 时段，在峰值**前 30 分钟**推送——等到了那个小时再提醒，
人可能已经在床上了。如果某个峰值有 ≥60% 集中在一个星期几，就只在那天预警。

样本不足 5 次时不用数据，退回手动设定的两个兜底时间，并在设置页标明"置信度：低"。
宁可少推，也不要让它变成背景噪音。

---

## 它怎么工作

```
app/src/main/java/com/sunff/nosemorehealth/
├── data/          Room 实体与 DAO（用户数据只有 INSERT 和 SELECT）
│   ├── Integrity.kt    哈希链：payload 规范化 + sha256 串联
│   ├── Exporter.kt     明文快照导出（SAF）
│   └── QuotePack.kt    文案包更新，只 GET，不带任何请求头
├── domain/        纯 Kotlin，不依赖 Android，因此可以被单元测试
│   ├── TrackCalc       双轨计数
│   ├── RiskCalc        7×24 权重矩阵与置信度
│   ├── ReminderPlanner 时段 → 7 天排程
│   └── DayCut          切日：凌晨 04:00 之前算前一天
├── alarm/         AlarmManager 精确闹钟 + 开机/改时间后重排
└── ui/            Compose，四个 tab + 全屏救援页
```

| | |
|---|---|
| 语言 / UI | Kotlin、Jetpack Compose、Material3 1.5.0 |
| 最低版本 | Android 17（API 37） |
| 存储 | Room 2.8.5 + KSP，五张表 |
| 定时 | `AlarmManager.setExactAndAllowWhileIdle`，不用 WorkManager（Doze 下会延迟几十分钟） |
| 网络 | 默认零请求；只有开启文案包时 GET 一个 JSON，不携带任何标识 |
| 第三方依赖 | 除 AndroidX 与 Compose 外没有 |

一个刻意的取舍：**切日时间是凌晨 04:00**，不是零点。熬夜到 1 点的那次破戒算前一个夜晚，
而不是割裂成"第二天一开始就失败了"。

---

## 自己打包和签名

**仓库里只有源码，没有预编译的 APK，也没有 Release。** 想装到自己手机上，得自己构建、自己签名。
这不是没来得及打包，是四条具体的理由：

- **密钥必须是你自己的。** 我手上的 `release.jks` 不会交出去，而拿别人签的包安装是死路：
  以后任何一次更新，签名对不上就只能卸载重装，数据库跟着一起消失。
  自己生成一个密钥，才有完整的升级链。
- **"记录不能改"要求 `debuggable=false`。** 这没法跳。debug 包里一条 `adb run-as` 就能把五张表改干净，
  前提当场作废。所以也不会发个 debug 包凑数。
- **`minSdk` 是 37。** 对应 Android 17，现在能装的设备本来就没几台，发二进制意义不大。
- **纯本地应用，源码比 APK 更值得信。** 版本全部钉死，构建可复现，你可以先把 `data/` 那一层读完再装。

### 构建环境

| 项 | 版本 |
|---|---|
| JDK | 21（下表版本即实测通过的组合） |
| Gradle | 9.6.0（wrapper 自带，无需预装） |
| Android Gradle Plugin | 9.5.1 |
| Kotlin / KSP | 2.2.10 / 2.2.10-2.0.2 |
| compileSdk | **37.1**（`release(37) { minorApiLevel = 1 }`） |
| minSdk / targetSdk | 37 / 37 |
| Compose BOM | 2026.12.00（Material3 1.5.0） |
| Room | 2.8.5（KSP） |
| versionCode / versionName | 1 / 1.0 |

SDK 组件用 `sdkmanager "platforms;android-37.1"` 装。`compileSdk` 必须是 37.1，不是 37.0——
Compose 1.13 起在 37.0 上会被 AGP 直接拒绝，报错信息不会告诉你缺的是 minor 版本。

### 步骤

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

产物在 `app/build/outputs/apk/release/app-release.apk`，约 **3.2 MB**。
同版本的 debug 包是 34 MB——差的是 R8 优化，不是功能。

```bash
./gradlew :app:testDebugUnitTest    # 22 个单元测试
```

**`release.jks` 丢了没有补救。** 同一个 `applicationId` 换了密钥就只能卸载重装，
本地数据一起没。把它和 `keystore.properties` 一起离线备份两份，分开放。

---

## 边界

- **还没有经过长期真机验证。** 目前是在模拟器上跑通完整流程，加上 22 个单元测试覆盖算法层。
  不是产品，没有遥测，也没有别人的使用数据。
- **没有云同步。** 数据只在本机，系统备份也被关掉了（`allowBackup=false`），
  所以卸载、刷机、丢手机都等于数据永久消失。这是隐私的代价，所以提供了 JSON 快照导出。
- **国产 ROM（MIUI / ColorOS / 鸿蒙 / OriginOS）需要手动开自启动和忽略电池优化**，
  否则精确闹钟会被系统杀掉。设置页能看到三项权限的真实状态，但自启动只能去系统设置里开。
- **minSdk 37** 是因为没有向下兼容的负担。想跑在更低的版本上，改 `minSdk` 并重新验证即可。

---

## 许可

暂未指定许可证。这是个人自用项目，如果你想用其中的想法或代码，开个 issue 说一声就行。

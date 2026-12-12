import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// 签名凭据放在根目录 keystore.properties（不进版本库）。
// 缺失时 release 仍可构建，但产出的是未签名包，装不上真机 —— 故意不静默回退到 debug 签名。
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.sunff.nosemorehealth"
    compileSdk {
        // Compose 1.13 起要求至少编译在 API 37.1 上，只是 37.0 会被 AGP 直接拒绝。
        // 37.2 是因为 miuix 0.9.5 的 AAR 就编在 37.2，消费方低于它会直接被 AGP 拒绝。
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.sunff.nosemorehealth"
        // 26 → 33：miuix-blur 的 AAR 里写死 minSdkVersion=33（它的 Android 实现直接调
        // RenderEffect API 31 与 createRuntimeShaderEffect API 33，没有任何低版本分支），
        // miuix-glass api 依赖 blur，所以引 Glass 就必须放弃 Android 8.0–12L。
        minSdk = 33
        targetSdk = 37
        // 5 → 6/7：1.5.0 之后那两轮 beta 测试包（beta-2.06 / 2.07）必须能盖在 1.5.0 上，
        // 所以 5 之后先借了 6、7 两个号。beta 包发出去就会被装，号就占了。
        // 7 → 8：1.6.0 正式版。不沿用 7：beta-2.07 已经在外面，同一个 versionCode
        // 装着不同内容，系统分辨不出谁新，盖上会得到「未安装」或装回旧包。
        versionCode = 8
        // 1.6.0：beta 线收尾，功能一次性转正。这一版相比 1.5.0 加的东西：
        // - 破戒记录可改时刻、再改日期（窗口最近 3 天，跨 04:00 切日算「改期」，改动进哈希链）。
        // - 时间按**日历日**选：日期行是今天/昨天/前天，滚轮 00–23。之前按 04:00 切日编号，
        //   凌晨 1 点在「今天」里根本不存在（beta-2.07 修的就是这个）。
        // - 设置里能查 GitHub 最新 release、下载、校验 sha256、交给系统安装器（弹窗 + 进度条）。
        versionName = "1.6.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            if (keystoreProps.getProperty("storeFile") != null) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        // 设置页要把版本号显示出来，让用户能跟 Release 标签对上。
        // 写死在 UI 里迟早会跟 versionName 走散，所以直接读 BuildConfig。
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    // miuix：本地 mavenLocal 的 0.9.5-SNAPSHOT，坐标与来源见 gradle/libs.versions.toml 的注释。
    // P0 阶段只把它挂上依赖、不写一行 UI —— 目的是让「工具链 + 依赖解析」先单独过一遍，
    // 出问题时可确定是工具链的问题，不是某屏迁移写坏了。
    implementation(libs.miuix.ui)
    // miuix-glass：浮层与底部导航的玻璃材质。带上 blur + material，minSdk 因此是 33。
    // 同样只挂依赖不写 UI —— 先证明「玻璃这条链能不能编过」，再动界面。
    implementation(libs.miuix.glass)
    // miuix 自带的那套系统图标（MiuixIcons.Symbol.*，MIUI 的字形）。glass 只在 runtime
    // 作用域带它进来，编译期得自己声明一次 —— 否则顶栏返回箭头那种地方编不过。
    implementation(libs.miuix.icons.symbol)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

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
        // 37.2 是 Compose 1.13 / NexioUI 依赖的编译下限，消费方低于它会直接被 AGP 拒绝。
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.sunff.nosemorehealth"
        // 33 是上一轮 miuix-blur 顶上去的下限，这一轮只换 UI 库、暂不动设备门槛；
        // SoftGlass 本身更低也能跑，但收窄变量，先让新组件在原有门槛上跑通。
        minSdk = 33
        targetSdk = 37
        // 8 → 9 → 10 → 11 → 12 → 13 → 14 → 15 → 16 → 17 → 18 → 19 → 20 → 21 → 22 → 23 → 24 → 25 → 26 → 27 → 28 → 29 → 30 → 31 → 32 → 33 → 34 → 35 → 36 → 37 → 38 → 39 → 40 → 41 → 42 → 43 → 44 → 45 → 46 → 47 → 48 → 49 → 50 → 51 → 52：beta / re 线从 1.6.0 之后独立递增，不沿用正式版号。
        versionCode = 53
        // re-0.1.12：NexioUI/SoftGlass 全量重构转正，主界面壳层重写消除切页跳动，
        // 切页改临界阻尼去回弹，更新/关于拆分，图标按 Glaze/Heaven 风格重绘。
        versionName = "re-0.1.12"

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
                // Kotlin 2.5 stdlib 的内部类在 R8 full mode 下会被降权，导致运行时 IllegalAccessError，
                // 所以 kotlin.** 仍放行不收缩；其余 androidx、kotlinx、NexioUI / SoftGlass 与自身代码
                // 全部纳入 R8 收缩与混淆，避免未使用的组件类（下拉、平板导航、滑块等）整包打进 dex。
                packageScope = setOf("androidx.**", "kotlinx.**", "com.haooz.**", "com.sunff.**")
            }
            isShrinkResources = true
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
    // NexioUI（控件）+ SoftGlass（G2 圆角与柔光玻璃），JitPack 公开坐标。
    // CMP 1.13.0 通过 NexioUI 以 api 带进 material3 / foundation / ui，
    // 所以这里不再单独声明 androidx.compose.material3，避免同包类重复。
    implementation(libs.nexio.ui)
    implementation(libs.soft.glass)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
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
    debugImplementation(libs.androidx.compose.ui.tooling.preview)
}

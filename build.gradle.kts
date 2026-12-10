// Top-level build file where you can add configuration options common to all sub-projects/modules.
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // AGP 9.5 的「内建 Kotlin」默认把 KGP 定在 2.2.10（AGP 9.6 才提到 2.4.20）。
        // 而 miuix 0.9.5 的 AAR 带着 kotlin-stdlib:2.5.0 的元数据，2.2.10 的编译器读不了，
        // 报错会是令人困惑的 "class file was compiled by a newer version of Kotlin"。
        // 所以显式把 KGP 抬到 2.5.0 —— 不是「想用新版」，是「不然连编译都进不去」。
        // 注意：Kotlin 官方只背书到 AGP 9.4.1，这条组合属于矩阵之外，能跑但不受保。
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

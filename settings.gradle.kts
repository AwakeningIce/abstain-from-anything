pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // miuix 0.9.5 是本地源码用 publishToMavenLocal 灌进来的 SNAPSHOT，
        // Maven Central 上没有 0.9.5（只有 0.9.4），所以必须先查本地仓库。
        // 代价：别人 clone 这个库之后编不出来，得自己先跑一遍 miuix 的 publishToMavenLocal。
        // 这件事写在 README 的「构建」一节，不许假装不存在。
        mavenLocal()
        google()
        mavenCentral()
    }
}

rootProject.name = "no se more health"
include(":app")

/*
 * settings.gradle.kts —— Gradle 工程的"总目录"
 * 作用：告诉 Gradle 这个工程叫什么、包含哪些模块（module）、去哪找依赖仓库。
 * 教学注释：Gradle 先读 settings，再读根 build.gradle.kts，最后读各模块的 build.gradle.kts。
 */

pluginManagement {
    // pluginManagement 块：声明"插件"从哪里下载（插件和依赖是两套仓库）
    repositories {
        google()      // Google Maven：Android Gradle Plugin、AndroidX 都在这里
        mavenCentral() // Maven 中央仓库：Kotlin 插件、tyme4j 在这里
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // 统一声明依赖仓库：所有模块都用这里定义的仓库，避免每个模块重复写
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ShiLiCalendar"   // 工程名（Android Studio 左侧显示的名字）
include(":app")                       // 包含 app 模块（真正的 App 代码都在这里）

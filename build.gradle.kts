/*
 * 根目录 build.gradle.kts —— 工程级构建脚本
 * 作用：声明"在整个工程范围内可用的插件"，各模块用 apply false 声明但不立即应用。
 * 教学注释：把插件版本集中在这里，子模块只写插件 id，不写版本，避免版本散落。
 */
plugins {
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    // Compose Compiler 插件：把 @Composable 函数编译成高效代码，Kotlin 2.x 必须显式声明
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    // Room 数据库的代码生成插件（KSP）
    id("com.google.devtools.ksp") version "2.2.21-2.0.5" apply false
}

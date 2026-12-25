/*
 * app 模块的 build.gradle.kts —— App 真正的构建配置
 * 作用：声明包名、SDK 版本、编译选项、依赖清单。
 */
plugins {
    alias(libs.plugins.android.application)   // Android 应用插件
    alias(libs.plugins.kotlin.android)        // Kotlin Android 插件
    alias(libs.plugins.kotlin.compose)        // Compose 编译器插件（K2）
    alias(libs.plugins.ksp)                   // Room 代码生成
}

android {
    namespace = "com.shili.calendar"          // 命名空间（= 代码包名）
    compileSdk = 36                            // 编译用的 Android SDK 版本

    defaultConfig {
        applicationId = "com.shili.calendar"  // 应用唯一 ID（上架标识）
        minSdk = 26                            // 最低 Android 8.0（用 java.time）
        targetSdk = 36
        versionCode = 14
        versionName = "2.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false            // 首版不混淆，便于教学与排查
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true                         // 开启 Jetpack Compose
    }
}

// Kotlin 2.2 起 kotlinOptions.jvmTarget 被提升为错误，改用顶层 kotlin 扩展的 compilerOptions DSL
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // —— Compose（BOM 统一版本）——
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)

    // —— 导航 / 生命周期 / 协程 ——
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // 注意：版本目录里的别名是 kotlinx-coroutines-android，生成访问器为 libs.kotlinx.coroutines.android
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)

    // —— Room（数据库）——
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // —— DataStore（配置持久化）——
    implementation(libs.androidx.datastore.preferences)

    // —— 桌面小部件（V2.2 需求5：Glance Compose 风格 AppWidget）——
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    debugImplementation(libs.androidx.glance.appwidget.preview)

    // —— 历法内核 ——
    implementation(libs.tyme4j)

    // —— 测试 ——
    testImplementation(libs.junit)
}

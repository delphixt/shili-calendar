/*
 * ShiLiApp.kt —— Application 入口
 * 作用：App 进程启动时初始化全局容器（数据库、配置、历法网关）。
 * 教学注释：继承 Application，在 onCreate 里创建一次 AppContainer，全 App 共享，避免重复创建数据库。
 */
package com.shili.calendar

import android.app.Application
import com.shili.calendar.data.di.AppContainer

class ShiLiApp : Application() {
    // lateinit：延迟初始化，在 onCreate 中赋值（Kotlin 非空类型必须初始化）
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // 进程级单例容器：Room 数据库和 DataStore 都是重量级对象，只创建一次
        container = AppContainer(this)
    }
}

/*
 * AppContainer.kt —— 手工依赖注入容器
 * 作用：集中创建并保存所有单例对象（数据库、仓库、网关、配置）。
 * 教学注释：不用 Hilt/Dagger 是为了让初学者看清"对象从哪来"；App 只有一个实例，全页面共享。
 */
package com.shili.calendar.data.di

import android.content.Context
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.AppDatabase
import com.shili.calendar.data.repository.EventRepository
import com.shili.calendar.data.settings.SettingsDataStore

class AppContainer(context: Context) {
    // 历法网关：无状态，单例
    val calendarGateway = CalendarGateway()

    // 数据库：单例（内部已做单例，这里持有引用）
    private val database = AppDatabase.get(context.applicationContext)

    // 配置存储：用 applicationContext，避免内存泄漏
    val settingsDataStore = SettingsDataStore(context.applicationContext)

    // 仓库：注入 dao 与网关
    val eventRepository = EventRepository(database.eventDao(), calendarGateway, context.applicationContext)
}

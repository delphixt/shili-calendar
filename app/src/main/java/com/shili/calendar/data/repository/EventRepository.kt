/*
 * EventRepository.kt —— 事件仓库
 * 作用：统一提供事件数据（本地 Room + 预设），ViewModel 只跟它打交道。
 * 教学注释：Repository 模式隔离"数据从哪来"，将来加云同步只改这里。
 */
package com.shili.calendar.data.repository

import android.content.Context
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import com.shili.calendar.data.db.EventDao
import com.shili.calendar.widget.forceUpdateAllWidgets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * V2.3 需求8：仓库持有 applicationContext，所有写操作完成后立即请求桌面小部件重绘。
 * 这样即使 Android / 国产 ROM 冻结了定时刷新，只要 App 在前台改了数据，桌面立刻同步。
 */
class EventRepository(
    private val dao: EventDao,
    private val gateway: CalendarGateway,
    private val context: Context
) {
    /** 所有事件流（含预设） */
    fun allEvents(): Flow<List<CountdownEvent>> = dao.allEvents()

    /** 仅自定义事件 */
    fun customEvents(): Flow<List<CountdownEvent>> =
        dao.allEvents().map { list -> list.filter { !it.isPreset } }

    suspend fun add(event: CountdownEvent) {
        dao.insert(event)
        forceUpdateAllWidgets(context)
    }

    suspend fun update(event: CountdownEvent) {
        dao.update(event)
        forceUpdateAllWidgets(context)
    }

    suspend fun remove(event: CountdownEvent) {
        dao.delete(event)
        forceUpdateAllWidgets(context)
    }

    /**
     * 首次启动时初始化预设事件：清空旧预设，写入今年和明年的预设。
     * @param force 是否强制刷新（保留参数兼容旧调用）
     */
    suspend fun ensurePresets(force: Boolean = false) {
        // 简化：每次调用都刷新预设（数据量小，可接受）
        dao.clearPresets()
        val year = gateway.today().year
        val presets = PresetEvents.generate(year, gateway) + PresetEvents.generate(year + 1, gateway)
        presets.forEach { dao.insert(it) }
        forceUpdateAllWidgets(context)
    }
}

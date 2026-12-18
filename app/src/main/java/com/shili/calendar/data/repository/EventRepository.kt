/*
 * EventRepository.kt —— 事件仓库
 * 作用：统一提供事件数据（本地 Room + 预设），ViewModel 只跟它打交道。
 * 教学注释：Repository 模式隔离"数据从哪来"，将来加云同步只改这里。
 */
package com.shili.calendar.data.repository

import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import com.shili.calendar.data.db.EventDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class EventRepository(
    private val dao: EventDao,
    private val gateway: CalendarGateway
) {
    /** 所有事件流（含预设） */
    fun allEvents(): Flow<List<CountdownEvent>> = dao.allEvents()

    /** 仅自定义事件 */
    fun customEvents(): Flow<List<CountdownEvent>> =
        dao.allEvents().map { list -> list.filter { !it.isPreset } }

    suspend fun add(event: CountdownEvent) = dao.insert(event)
    suspend fun update(event: CountdownEvent) = dao.update(event)
    suspend fun remove(event: CountdownEvent) = dao.delete(event)

    /**
     * 首次启动时初始化预设事件：清空旧预设，写入今年和明年的预设。
     * @param force 是否强制刷新
     */
    suspend fun ensurePresets(force: Boolean = false) {
        // 简化：每次调用都刷新预设（数据量小，可接受）
        dao.clearPresets()
        val year = gateway.today().year
        val presets = PresetEvents.generate(year, gateway) + PresetEvents.generate(year + 1, gateway)
        presets.forEach { dao.insert(it) }
    }
}

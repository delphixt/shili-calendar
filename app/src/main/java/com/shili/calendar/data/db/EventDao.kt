/*
 * EventDao.kt —— Room 数据访问对象
 * 作用：定义对 countdown_events 表的增删改查，Room 在编译期生成实现。
 * 教学注释：返回 Flow<List<...>> 时，表数据变化会自动推送新列表给订阅者（响应式）。
 */
package com.shili.calendar.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    /** 查询全部事件，按目标日期升序（最近的排前面）；Flow 自动响应数据变化 */
    @Query("SELECT * FROM countdown_events ORDER BY targetDate ASC")
    fun allEvents(): Flow<List<CountdownEvent>>

    /** 插入（冲突时替换） */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: CountdownEvent): Long

    /** 更新 */
    @Update
    suspend fun update(event: CountdownEvent)

    /** 删除 */
    @Delete
    suspend fun delete(event: CountdownEvent)

    /** 按 id 删除单个 */
    @Query("DELETE FROM countdown_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 清空预设事件（用于每年刷新预设数据） */
    @Query("DELETE FROM countdown_events WHERE isPreset = 1")
    suspend fun clearPresets()
}

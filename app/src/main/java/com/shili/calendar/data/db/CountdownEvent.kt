/*
 * CountdownEvent.kt —— Room 数据库实体
 * 作用：定义"倒计时事件"的数据结构，一张表对应一个 data class。
 * 教学注释：@Entity 表示这是一张表，@PrimaryKey 主键自增；Room 会自动生成 SQL。
 */
package com.shili.calendar.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 倒计时事件表
 * @param id 主键（自增）
 * @param title 事件标题（如"高考""春节"）
 * @param targetDate 目标日期（公历，格式 yyyy-MM-dd，用字符串存便于 Room 处理）
 * @param targetTime 目标时刻（默认 "00:00:00"，本项目以 0 点为分隔点）
 * @param isLunar 目标日期是否为农历（true 时 year/month/day 按农历解释）
 * @param lunarYear/lunarMonth/lunarDay 农历日期三要素（isLunar=true 时有效）
 * @param colorHex 卡片强调色（ARGB 十六进制字符串）
 * @param isPreset 是否为内置预设事件（预设不可编辑删除）
 * @param note 备注
 */
@Entity(tableName = "countdown_events")
data class CountdownEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetDate: String,          // yyyy-MM-dd（公历）
    val targetTime: String = "00:00:00",
    val isLunar: Boolean = false,
    val lunarYear: Int = 0,
    val lunarMonth: Int = 0,
    val lunarDay: Int = 0,
    val colorHex: String = "#D32F2F",
    val isPreset: Boolean = false,
    val note: String = ""
)

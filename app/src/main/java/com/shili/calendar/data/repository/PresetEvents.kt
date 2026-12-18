/*
 * PresetEvents.kt —— 内置预设特殊日期
 * 作用：生成"高考、春节、元旦"等固定/农历特殊日的倒计时事件。
 * 教学注释：
 *   - 公历固定日（高考 6/7、元旦 1/1）直接拼日期字符串。
 *   - 农历固定日（春节=正月初一、中秋=八月十五）用 tyme4j 转公历，自动处理闰月与年份差异。
 *   - 法定假日名称由 CalendarGateway.legalHolidayOf() 动态查，数据来自 tyme4j（已含 2027 年）。
 */
package com.shili.calendar.data.repository

import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import java.time.LocalDate

object PresetEvents {

    /**
     * 生成指定年份的预设事件列表。
     * @param year 目标年份
     * @param gateway 历法网关（用于农历转公历）
     */
    fun generate(year: Int, gateway: CalendarGateway): List<CountdownEvent> {
        val list = mutableListOf<CountdownEvent>()

        // 配色原则（需求12）：舒适中性色系，避开粉色/高饱和红，按节日气质分配
        // 1) 普通高考：每年 6 月 7 日（公历固定）—— 靛蓝（理性、沉稳）
        list += preset("普通高考", LocalDate.of(year, 6, 7), "#3D6FB4", "全国普通高等学校招生考试")

        // 2) 元旦（公历固定）—— 青蓝
        list += preset("元旦", LocalDate.of(year, 1, 1), "#1565C0", "公历新年")

        // 3) 春节：农历正月初一 —— 赭红（喜庆但不粉）
        runCatching { gateway.lunarToSolar(year, 1, 1) }
            .onSuccess { list += preset("春节", it, "#B4543A", "农历新年") }

        // 4) 元宵节：农历正月十五 —— 暖金
        runCatching { gateway.lunarToSolar(year, 1, 15) }
            .onSuccess { list += preset("元宵节", it, "#E08A1E", "农历正月十五") }

        // 5) 端午节：农历五月初五 —— 青绿
        runCatching { gateway.lunarToSolar(year, 5, 5) }
            .onSuccess { list += preset("端午节", it, "#2E7D5B", "农历五月初五") }

        // 6) 中秋节：农历八月十五 —— 深青
        runCatching { gateway.lunarToSolar(year, 8, 15) }
            .onSuccess { list += preset("中秋节", it, "#00695C", "农历八月十五") }

        return list
    }

    /** 构造一个预设事件（isPreset=true 表示不可编辑删除） */
    private fun preset(title: String, date: LocalDate, color: String, note: String) = CountdownEvent(
        title = title,
        targetDate = date.toString(),
        colorHex = color,
        isPreset = true,
        note = note
    )
}

/*
 * FestivalTemplates.kt —— 固定节日/节气快捷模板与冲突校验（需求6）
 * 作用：
 *   1) 新建倒计时时提供"元旦/高考/劳动节/春节/节气…"快捷模板，自动生成下一次正确日期；
 *   2) 用户手输的名称与日期明显冲突时（如"劳动节"配 3 月 3 日）给出友好提示与一键纠正。
 * 教学注释：
 *   - 模板分三类：SOLAR（公历固定日）、LUNAR（农历固定日）、TERM（节气交接日）。
 *   - 农历/节气日期每年不同，必须通过 CalendarGateway 动态推算，绝不能硬编码。
 *   - "下一次"统一以 gateway.today() 为基准，已过去的自动跳到下一年。
 */
package com.shili.calendar.util

import com.shili.calendar.core.CalendarGateway
import java.time.LocalDate

/** 模板日期来源类型 */
enum class TemplateKind { SOLAR, LUNAR, TERM }

/**
 * 一个固定日期模板。
 * @param keywords 名称中包含任一关键词即命中该模板
 */
data class FestivalTemplate(
    val name: String,
    val keywords: List<String>,
    val kind: TemplateKind,
    val solarMonth: Int = 0,
    val solarDay: Int = 0,
    val lunarMonth: Int = 0,
    val lunarDay: Int = 0,
    val termName: String = ""
)

object FestivalTemplates {

    /** 内置模板：公历固定节日 + 农历传统节日 + 常见节气 */
    val ALL: List<FestivalTemplate> = listOf(
        FestivalTemplate("元旦", listOf("元旦", "新年"), TemplateKind.SOLAR, 1, 1),
        FestivalTemplate("高考", listOf("高考"), TemplateKind.SOLAR, 6, 7),
        FestivalTemplate("劳动节", listOf("劳动节", "五一"), TemplateKind.SOLAR, 5, 1),
        FestivalTemplate("国庆节", listOf("国庆", "十一"), TemplateKind.SOLAR, 10, 1),
        FestivalTemplate("儿童节", listOf("儿童节", "六一"), TemplateKind.SOLAR, 6, 1),
        FestivalTemplate("春节", listOf("春节", "新年"), TemplateKind.LUNAR, lunarMonth = 1, lunarDay = 1),
        FestivalTemplate("元宵节", listOf("元宵", "上元"), TemplateKind.LUNAR, lunarMonth = 1, lunarDay = 15),
        FestivalTemplate("端午节", listOf("端午"), TemplateKind.LUNAR, lunarMonth = 5, lunarDay = 5),
        FestivalTemplate("中秋节", listOf("中秋"), TemplateKind.LUNAR, lunarMonth = 8, lunarDay = 15),
        FestivalTemplate("重阳节", listOf("重阳"), TemplateKind.LUNAR, lunarMonth = 9, lunarDay = 9),
        FestivalTemplate("立春", listOf("立春"), TemplateKind.TERM, termName = "立春"),
        FestivalTemplate("清明", listOf("清明"), TemplateKind.TERM, termName = "清明"),
        FestivalTemplate("夏至", listOf("夏至"), TemplateKind.TERM, termName = "夏至"),
        FestivalTemplate("冬至", listOf("冬至"), TemplateKind.TERM, termName = "冬至")
    )

    /** 计算模板的下一次发生日期（不早于今天）；失败返回 null */
    fun nextDate(template: FestivalTemplate, gateway: CalendarGateway): LocalDate? {
        val today = gateway.today()
        return when (template.kind) {
            TemplateKind.SOLAR -> {
                var year = today.year
                var date = LocalDate.of(year, template.solarMonth, template.solarDay)
                if (date.isBefore(today)) {
                    year++
                    date = LocalDate.of(year, template.solarMonth, template.solarDay)
                }
                date
            }
            TemplateKind.LUNAR -> (today.year..(today.year + 1)).firstNotNullOfOrNull { year ->
                runCatching { gateway.lunarToSolar(year, template.lunarMonth, template.lunarDay) }
                    .getOrNull()?.takeIf { !it.isBefore(today) }
            }
            TemplateKind.TERM -> (today.year..(today.year + 1)).firstNotNullOfOrNull { year ->
                gateway.termList(year).firstOrNull { it.name == template.termName && !it.solarDate.isBefore(today) }
                    ?.solarDate
            }
        }
    }

    /**
     * 根据事件名称推断模板与标准日期。
     * 返回 null 表示名称不含已知固定节日/节气关键词，属于普通自定义事件。
     */
    fun suggest(title: String, gateway: CalendarGateway): Pair<FestivalTemplate, LocalDate>? {
        if (title.isBlank()) return null
        for (template in ALL) {
            if (template.keywords.any { title.contains(it) }) {
                val date = nextDate(template, gateway) ?: continue
                return template to date
            }
        }
        return null
    }
}

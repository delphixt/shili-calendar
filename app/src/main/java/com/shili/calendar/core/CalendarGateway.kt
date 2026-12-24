/*
 * CalendarGateway.kt —— 历法网关（本项目最核心的类）
 * ============================================================================
 * 作用：把 tyme4j 的全部历法能力封装成干净的 Kotlin 接口，App 其它代码只依赖本类，
 *       绝不直接 import com.tyme.*。这样将来换历法库只改这一个文件。
 *
 * 为什么这样设计：
 *   1. 隔离第三方库：tyme4j 的 API 是 Java 风格（fromYmd / getJulianDay），
 *      在这里转成 Kotlin 惯用风格，UI 层调用更自然。
 *   2. 统一口径：0点分隔、儒略日差、生肖正月分界等规则集中在这里实现，避免各处不一致。
 *   3. 可测试：纯函数为主，便于 JVM 单测对照 verify/ 目录的实测数值。
 *
 * 实测依据（2026-12-18 在 tyme4j 1.5.5 上真实运行 verify/ApiProbe.java 得到）：
 *   - SolarDay.fromYmd(2026,12,18).getJulianDay().getDay() == 2461392.5
 *   - 立春交接 = 2026-02-04 04:02:08（经 SolarTerm.getJulianDay().getSolarTime()）
 *   - 2027-06-07 距 2026-12-18 = 171 天
 *   - 农历丙午年 -> 生肖马
 *   - 2026-10-01 -> 国庆节
 * ============================================================================
 */
package com.shili.calendar.core

import com.tyme.holiday.LegalHoliday
import com.tyme.lunar.LunarDay
import com.tyme.lunar.LunarYear
import com.tyme.solar.SolarDay
import com.tyme.solar.SolarTerm
import com.tyme.solar.SolarTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 节气信息数据类
 * @param name 节气名（如"立春"）
 * @param solarDate 交接所在公历日
 * @param exactTime 精确交接时刻（年月日时分秒）
 * @param isJie 是否为"节"（12节之一），false 表示"气"
 */
data class TermInfo(
    val name: String,
    val solarDate: LocalDate,
    val exactTime: LocalDateTime,
    val isJie: Boolean
)

/**
 * 日期推算结果数据类（V1.3：去掉等效标准日数，改为权威历元日数）
 * @param solarDate 推算后的公历日期
 * @param lunarText 推算后的农历文字（如"农历丙午年十一月初十"）
 * @param lunarNumeric 农历数字纪年（如"农历 2026年11月10日"）
 * @param ganzhiYear 干支纪年（如"丙午"）
 * @param weekName 星期（如"五"）
 * @param gregorianDays 公历日数：该日距公元 1 年 1 月 1 日的整日数（起点当日=0），
 *                      由 java.time 的前置格里高利历 EpochDay 计算，权威且无累积误差
 * @param julianDay 儒略日数（JD）：tyme4j JulianDay.getDay()，历元为公元前 4713 年 1 月 1 日 12:00；
 *                  0:00 对应小数部分 .5（因 JD 以正午为起点）
 * @param extras 常用日期信息（星座/节日/节气倒计时/月相等）
 */
data class ComputeResult(
    val solarDate: LocalDate,
    val lunarText: String,
    val lunarNumeric: String,
    val ganzhiYear: String,
    val weekName: String,
    val gregorianDays: Long,
    val julianDay: Double,
    val extras: DayExtras
)

/**
 * 常用日期信息（V1.3 需求4）：所有推算/互查/间隔结果共用的增强字段。
 * 全部由 tyme4j 1.5.5 / java.time 提供，不自行推算历法，避免累积误差。
 */
data class DayExtras(
    val constellation: String,          // 星座（如"射手"，UI 追加"座"）
    val solarFestival: String?,         // 公历节日（如"国庆节"），无则 null
    val lunarFestival: String?,         // 农历节日（如"春节"），无则 null
    val legalHoliday: String?,          // 法定假日（含"（休）/（班）"），无则 null
    val dayOfYear: Int,                 // 年内第几天（1 起算）
    val daysLeftInYear: Int,            // 距年末还剩几天（含当日之后的整天数）
    val phase: String,                  // 月相（如"盈凸月"）
    val phenology: String,              // 七十二候（如"荔挺出"）
    val seasonalNote: String?,          // 数九/三伏描述，无则 null
    val ganzhiDay: String,              // 日干支（如"丙寅"）
    val twentyEightStar: String,        // 二十八宿（如"牛"）
    val duty: String,                   // 建除十二值（如"满"）
    val nextTerm: TermInfo?,            // 下一节气（含精确交接时刻）
    val daysToNextTerm: Long,           // 距下一节气还有几天（按公历日差）
    val lunarMonthGanzhi: String,       // 农历月干支（如"庚子"）
    val lunarDayGanzhi: String          // 农历日干支（如"丙寅"）
)

/**
 * 间隔计算结果（V1.3）：除了年月日/月日/总天数，补充周数、期间节气数与起止日增强信息。
 */
data class IntervalResult(
    val yearsMonthsDays: String,
    val monthsDays: String,
    val totalDays: Long,
    val wholeWeeks: Long,
    val remainderDays: Long,
    val termCount: Int,
    val fromExtras: DayExtras,
    val toExtras: DayExtras
)

/**
 * 生肖查询结果
 * @param zodiac 生肖名（如"马"）
 * @param ganzhiYear 干支年（如"丙午"）
 * @param nominalAge 虚岁（农历年差 +1）
 * @param exactAge 周岁（阳历年差，生日未到减1）
 * @param birthSolar 对应的阳历出生日期文本（V1.4 需求2：农历查生肖也给出阳历）
 * @param birthLunarText 对应的农历出生日期文本（V1.4 需求2：阳历查生肖也给出农历）
 */
data class ZodiacResult(
    val zodiac: String,
    val ganzhiYear: String,
    val nominalAge: Int,
    val exactAge: Int,
    val birthSolar: String,
    val birthLunarText: String
)

/**
 * 日期详情：公历↔农历互查结果卡片所需的全部字段（V2 增强）。
 * @param solarDate 公历日期
 * @param lunarText 农历文字（如"农历丙午年十一月初十"）
 * @param weekName 星期中文名（如"五"）
 * @param lunarMonthName 农历月名（如"闰六月"，已含"闰"字）
 * @param lunarMonthDays 本农历月总天数（29 或 30）
 * @param isLeapMonth 本农历月是否为闰月
 * @param ganzhiYear 干支纪年（如"丙午"）
 * @param zodiac 生肖（如"马"）
 * @param todayTerm 当日所处节气（如"大雪"）
 * @param monthTerms 本农历月内的节气交接列表（含精确时刻）
 */
data class DateDetail(
    val solarDate: LocalDate,
    val lunarText: String,
    val weekName: String,
    val lunarMonthName: String,
    val lunarMonthDays: Int,
    val isLeapMonth: Boolean,
    val ganzhiYear: String,
    val zodiac: String,
    val todayTerm: String,
    val monthTerms: List<TermInfo>,
    val extras: DayExtras
)

/**
 * 历法网关：所有日期/节气/农历运算的唯一入口。
 * 无状态、线程安全，可安全在协程 Dispatchers.Default 中调用。
 */
class CalendarGateway {

    // V1.3：移除自定义"等效标准日数"折算因子。所有日数口径改由权威库直接给出：
    //   公历日数 -> java.time 前置格里高利历 EpochDay
    //   儒略日数 -> tyme4j JulianDay.getDay()

    // ------------------------------------------------------------------
    // 一、倒计时相关（0 点分隔）
    // ------------------------------------------------------------------

    /**
     * 取"今天"的 LocalDate（按系统时区的自然日，0 点起算）。
     * 注意：这里刻意用 LocalDate 而非 Instant，保证以本地 0:00 为唯一分隔点。
     */
    fun today(): LocalDate = LocalDate.now(ZoneId.systemDefault())

    /**
     * 计算从今天 0 点到目标日 0 点还剩几天。
     * 用 java.time 的 ChronoUnit.DAYS（本质是公历日差，与 tyme4j 儒略日差一致），
     * 不受时分秒和夏令时影响，严格以 0 点为界。
     * @return 正数=还剩N天；0=今天；负数=已过去N天
     */
    fun daysUntil(target: LocalDate): Long =
        java.time.temporal.ChronoUnit.DAYS.between(today(), target)

    /**
     * 用 tyme4j 儒略日差做倒计时（教学对照：验证与 java.time 结果一致）。
     * 儒略日是连续日序号，两个儒略日直接相减天然无累积误差。
     */
    fun daysUntilByJulian(target: LocalDate): Long {
        val startJd = SolarDay.fromYmd(today().year, today().monthValue, today().dayOfMonth)
            .getJulianDay().getDay()
        val endJd = SolarDay.fromYmd(target.year, target.monthValue, target.dayOfMonth)
            .getJulianDay().getDay()
        return Math.round(endJd - startJd)
    }

    // ------------------------------------------------------------------
    // 二、节气相关
    // ------------------------------------------------------------------

    /**
     * 取某公历年内的 24 个节气（含精确交接时刻）。
     *
     * 【关键踩坑】不能用 fromName(year,"冬至") 简单取，因为 tyme4j 的节气 year 是"节气岁"，
     * 实测 SolarTerm.fromName(2026,"冬至") 返回的其实是 2025-12-21 的冬至。
     * 正确做法：从该年"小寒"起，连续 next(1) 遍历 24 次（实测 2026 年：小寒 1/5 → 冬至 12/22）。
     *
     * @param year 公历年
     * @return 24 个节气的列表，按时间先后排列
     */
    fun termList(year: Int): List<TermInfo> {
        val first = SolarTerm.fromName(year, "小寒")
        val result = mutableListOf<TermInfo>()
        var term = first
        repeat(24) {
            // 儒略日 -> 精确时刻：这是 tyme4j 提供交接时刻的正确路径
            val exact: SolarTime = term.getJulianDay().getSolarTime()
            val solarDay = term.getSolarDay()
            result += TermInfo(
                name = term.getName(),
                solarDate = LocalDate.of(
                    solarDay.getYear(), solarDay.getMonth(), solarDay.getDay()
                ),
                exactTime = LocalDateTime.of(
                    exact.getYear(), exact.getMonth(), exact.getDay(),
                    exact.getHour(), exact.getMinute(), exact.getSecond()
                ),
                isJie = term.isJie()
            )
            term = term.next(1)
        }
        return result
    }

    /**
     * 查询某个公历日所属的节气（不含交接时刻的简化版，用于倒计时卡片小标签）。
     */
    fun termOf(date: LocalDate): String =
        SolarDay.fromYmd(date.year, date.monthValue, date.dayOfMonth).getTerm().getName()

    // ------------------------------------------------------------------
    // 三、农历/公历互转
    // ------------------------------------------------------------------

    /** 公历 -> 农历文字（如"农历丙午年十一月初十"） */
    fun solarToLunar(date: LocalDate): String =
        SolarDay.fromYmd(date.year, date.monthValue, date.dayOfMonth).getLunarDay().toString()

    /**
     * 农历 -> 公历（支持闰月：month 为负数表示闰月，这是 tyme4j 的约定）
     * @param lunarYear 农历年
     * @param lunarMonth 农历月，闰月传负数（如 -6 表示闰六月）
     * @param lunarDay 农历日
     */
    fun lunarToSolar(lunarYear: Int, lunarMonth: Int, lunarDay: Int): LocalDate {
        val lunar = LunarDay.fromYmd(lunarYear, lunarMonth, lunarDay)
        val solar = lunar.getSolarDay()
        return LocalDate.of(solar.getYear(), solar.getMonth(), solar.getDay())
    }

    // ------------------------------------------------------------------
    // 四、生肖 / 年龄（按农历正月初一分界，已与你确认）
    // ------------------------------------------------------------------

    /**
     * 按出生日期查生肖与年龄。
     * 生肖分界：农历正月初一（民俗标准）——用出生日对应的农历年干支取生肖。
     */
    fun zodiacOf(birth: LocalDate, today: LocalDate = today()): ZodiacResult {
        // 出生那天的农历年（正月分界）；tyme4j 的农历年天然以正月初一为界
        val lunarBirth = SolarDay.fromYmd(birth.year, birth.monthValue, birth.dayOfMonth).getLunarDay()
        val ganzhi = lunarBirth.getYearSixtyCycle()
        val zodiac = ganzhi.getEarthBranch().getZodiac().getName()

        // 虚岁：当前农历年 - 出生农历年 + 1
        val lunarToday = SolarDay.fromYmd(today.year, today.monthValue, today.dayOfMonth).getLunarDay()
        val nominal = lunarToday.getYear() - lunarBirth.getYear() + 1

        // 周岁：阳历年差，今年生日未到则减 1
        var exact = today.year - birth.year
        if (today.monthValue < birth.monthValue ||
            (today.monthValue == birth.monthValue && today.dayOfMonth < birth.dayOfMonth)) {
            exact--
        }
        // V1.4 需求2：无论按农历还是阳历出生查询，都同时给出对应的阳历与农历日期
        val solarText = "${birth.year}年${birth.monthValue}月${birth.dayOfMonth}日"
        val lunarText = lunarBirth.toString()
        return ZodiacResult(zodiac, ganzhi.getName(), nominal, exact, solarText, lunarText)
    }

    /**
     * 反向：已知生肖名 + 出生年份区间，返回匹配的公历年份列表（生肖互查的另一半）。
     * 因生肖按农历分界，一年的 1 月/12 月可能跨生肖，这里按该年农历年归属判断。
     */
    fun yearsOfZodiac(zodiacName: String, fromYear: Int, toYear: Int): List<Int> =
        (fromYear..toYear).filter { year ->
            // 取该年农历正月初一对应的生肖，作为这一农历年的生肖
            val lunarNewYear = LunarDay.fromYmd(year, 1, 1).getSolarDay()
            val sd = SolarDay.fromYmd(
                lunarNewYear.getYear(), lunarNewYear.getMonth(), lunarNewYear.getDay()
            )
            sd.getLunarDay().getYearSixtyCycle().getEarthBranch().getZodiac().getName() == zodiacName
        }

    // ------------------------------------------------------------------
    // 五、法定假日 / 特殊日
    // ------------------------------------------------------------------

    /**
     * 生成某公历日的完整详情（互查页增强结果）。
     *
     * 教学注释：
     *   - 农历月天数/闰月：LunarDay.getLunarMonth() 得到 LunarMonth，
     *     getDayCount() 返回 29/30，isLeap() 标记闰月（实测 2025 闰六月返回 true）。
     *   - 本月节气：先求农历月初一与月末的公历区间，再从相邻年份的节气序列中
     *     筛出交接日落在该区间的项。必须遍历 year-1..year+1，因为跨年节气
     *     （如冬至/小寒）会落在相邻公历年（实测 2026-12 的农历十一月含 2027 小寒）。
     */
    fun detailOf(date: LocalDate): DateDetail {
        val solar = SolarDay.fromYmd(date.year, date.monthValue, date.dayOfMonth)
        val lunar = solar.getLunarDay()
        val lunarMonth = lunar.getLunarMonth()
        // 月初公历日 = 今日往前退 (农历日-1) 天。
        // 用 SolarDay.next(n) 而非 LunarMonth.getFirstDay()，避免 Java bridge 方法在 Kotlin 侧产生重载歧义。
        val firstSolar = solar.next(1 - lunar.getDay())
        val monthStart: LocalDate = LocalDate.of(
            firstSolar.getYear(), firstSolar.getMonth(), firstSolar.getDay()
        )
        val monthEnd = monthStart.plusDays((lunarMonth.getDayCount() - 1).toLong())

        val terms = mutableListOf<TermInfo>()
        for (year in (date.year - 1)..(date.year + 1)) {
            var term = SolarTerm.fromName(year, "小寒")
            repeat(24) {
                val d = term.getSolarDay().let {
                    LocalDate.of(it.getYear(), it.getMonth(), it.getDay())
                }
                if (!d.isBefore(monthStart) && !d.isAfter(monthEnd)) {
                    val exact = term.getJulianDay().getSolarTime()
                    terms += TermInfo(
                        name = term.getName(),
                        solarDate = d,
                        exactTime = LocalDateTime.of(
                            exact.getYear(), exact.getMonth(), exact.getDay(),
                            exact.getHour(), exact.getMinute(), exact.getSecond()
                        ),
                        isJie = term.isJie()
                    )
                }
                term = term.next(1)
            }
        }

        return DateDetail(
            solarDate = date,
            lunarText = lunar.toString(),
            weekName = solar.getWeek().getName(),
            lunarMonthName = lunarMonth.getName(),
            lunarMonthDays = lunarMonth.getDayCount(),
            isLeapMonth = lunarMonth.isLeap(),
            ganzhiYear = lunar.getYearSixtyCycle().getName(),
            zodiac = lunar.getYearSixtyCycle().getEarthBranch().getZodiac().getName(),
            todayTerm = solar.getTerm().getName(),
            monthTerms = terms,
            extras = extrasOf(date)
        )
    }

    /** 查某日的星期中文名（如"五"表示星期五） */
    fun weekOf(date: LocalDate): String =
        SolarDay.fromYmd(date.year, date.monthValue, date.dayOfMonth).getWeek().getName()

    /**
     * 判断某农历年是否存在指定的闰月（需求11）。
     * @return true=存在该闰月；false=不存在（此时 UI 应给出友好提示，不要抛异常）
     * 实测：2025 年 getLeapMonth()=6（闰六月）；2026 年 =0（无闰月）。
     */
    fun hasLeapMonth(lunarYear: Int, lunarMonth: Int): Boolean =
        runCatching { LunarYear.fromYear(lunarYear).getLeapMonth() == lunarMonth }
            .getOrDefault(false)

    /** 查某日的中国法定假日名称；非假日返回 null */
    fun legalHolidayOf(date: LocalDate): String? {
        val h = LegalHoliday.fromYmd(date.year, date.monthValue, date.dayOfMonth)
        return h?.getName()
    }

    // ------------------------------------------------------------------
    // 六、日期推算 / 间隔（V1.3：权威历元口径 + 常用信息增强）
    // ------------------------------------------------------------------

    /**
     * 儒略日数（JD）：tyme4j 的权威结果。
     * 历元验证（verify/EpochProbe.java 实测）：
     *   JulianDay.fromYmdHms(-4712, 1, 1, 12, 0, 0).getDay() == 0.0
     *   即"公元前 4713 年 1 月 1 日 12:00"为 0 点，用户口径正确。
     *   0:00 的结果为 x.5（因为 JD 从正午起算），例如 2026-12-18 为 2461392.5。
     */
    fun julianDayOf(date: LocalDate): Double =
        SolarDay.fromYmd(date.year, date.monthValue, date.dayOfMonth).getJulianDay().getDay()

    /**
     * 公历日数：以公元 1 年 1 月 1 日为起点（起点当日 = 0）。
     * 【重要验证】不能用 tyme4j 的 JD 差来算这个口径：tyme4j 在 1582 年前采用儒略历，
     * 实测 SolarDay.fromYmd(1,1,1).getJulianDay().getDay() == 1721423.5，
     * 而前置格里高利历（ISO）的公元 1 年 1 月 1 日 JD = 1721425.5，两者相差 2 天。
     * 因此改用 java.time 的 EpochDay（ISO 前置格里高利历，权威且无累积误差）：
     *   LocalDate.of(1,1,1).toEpochDay() = -719162
     *   公历日数 = date.toEpochDay() - (-719162)
     */
    fun gregorianDaysSinceYearOne(date: LocalDate): Long =
        date.toEpochDay() - LocalDate.of(1, 1, 1).toEpochDay()

    /** 两个公历日之间的整日差（前置格里高利历口径） */
    fun gregorianDaysBetween(from: LocalDate, to: LocalDate): Long =
        to.toEpochDay() - from.toEpochDay()

    /**
     * 下一节气（含精确交接时刻）。从本年"小寒"顺推 24 次；跨年时继续查下一年。
     */
    fun nextTermAfter(date: LocalDate): TermInfo? {
        for (year in date.year..(date.year + 1)) {
            val hit = termList(year).firstOrNull { it.exactTime.isAfter(date.atStartOfDay()) }
            if (hit != null) return hit
        }
        return null
    }

    /** 区间内（含端点）的节气条目数，用于间隔计算增强信息 */
    fun termsBetween(from: LocalDate, to: LocalDate): Int {
        if (to.isBefore(from)) return 0
        return (from.year..to.year).sumOf { year ->
            termList(year).count { !it.solarDate.isBefore(from) && !it.solarDate.isAfter(to) }
        }
    }

    /** 生成某日的常用信息（全部来自 tyme4j，不自行推算历法） */
    fun extrasOf(date: LocalDate): DayExtras {
        val sd = SolarDay.fromYmd(date.year, date.monthValue, date.dayOfMonth)
        val ld = sd.getLunarDay()
        fun safe(block: () -> String?): String? = runCatching(block).getOrNull()

        val solarFestival = safe { sd.getFestival()?.getName() }
        val legalHoliday = safe {
            sd.getLegalHoliday()?.let { h ->
                h.getName() + if (h.isWork()) "（班）" else "（休）"
            }
        }
        // tyme4j 的 getIndexInYear() 实测为 0 起算（2026-12-18 返回 351），故 +1
        val dayOfYear = runCatching { sd.getIndexInYear() + 1 }.getOrDefault(
            java.time.temporal.ChronoUnit.DAYS.between(date.withDayOfYear(1), date).toInt() + 1
        )
        val yearDays = if (date.isLeapYear) 366 else 365
        val next = nextTermAfter(date)

        return DayExtras(
            constellation = safe { sd.getConstellation().getName() } ?: "—",
            solarFestival = solarFestival,
            lunarFestival = safe { ld.getFestival()?.getName() },
            legalHoliday = legalHoliday,
            dayOfYear = dayOfYear,
            daysLeftInYear = yearDays - dayOfYear,
            phase = safe { sd.getPhase()?.getName() } ?: "—",
            phenology = safe { sd.getPhenology()?.getName() } ?: "—",
            seasonalNote = safe { sd.getNineDay()?.toString() ?: sd.getDogDay()?.toString() },
            ganzhiDay = safe { sd.getSixtyCycleDay().getSixtyCycle().getName() } ?: "—",
            twentyEightStar = safe { ld.getTwentyEightStar().getName() } ?: "—",
            duty = safe { ld.getDuty().toString() } ?: "—",
            nextTerm = next,
            daysToNextTerm = next?.let {
                java.time.temporal.ChronoUnit.DAYS.between(date, it.solarDate)
            } ?: -1,
            lunarMonthGanzhi = safe { ld.getMonthSixtyCycle().getName() } ?: "—",
            lunarDayGanzhi = safe { ld.getSixtyCycle().getName() } ?: "—"
        )
    }

    /**
     * 倒计时卡片用的精简信息：周几 · 农历 · 节气 · 星座。
     * V2.2 需求1：农历一律用传统中文月日名（如"正月初一"、"闰六月初一"），
     * 不再用阿拉伯数字拼成"1月1"——tyme4j 实测 getLunarMonth().getName()="正月"、
     * getName()="初一"，直接拼接即可，且闰月名自带"闰"字。
     */
    fun briefOf(date: LocalDate): String {
        val sd = SolarDay.fromYmd(date.year, date.monthValue, date.dayOfMonth)
        val ld = sd.getLunarDay()
        val lunar = runCatching {
            "${ld.getLunarMonth().getName()}${ld.getName()}"
        }.getOrDefault("${ld.getMonth()}月${ld.getDay()}")
        val constellation = runCatching { sd.getConstellation().getName() }.getOrDefault("")
        return "周${sd.getWeek().getName()} · 农历$lunar · ${sd.getTerm().getName()} · ${constellation}座"
    }

    // ------------------------------------------------------------------
    // 农历选择控件的数据源（V2.2 需求4：月/日改为下拉选择）
    // 教学注释：选项全部由 tyme4j 实测生成，不手写"正月~十二月"表，也不硬编码 29/30 天；
    // 闰月以负数表示（如 -6 = 闰六月），与 lunarToSolar 的口径完全一致。
    // ------------------------------------------------------------------

    /** 某农历年可选的月份（1..12；若该年有闰月，再追加 -leapMonth） */
    fun lunarMonthOptions(year: Int): List<Int> = runCatching {
        val leap = LunarYear.fromYear(year).getLeapMonth()
        (1..12).let { if (leap in 1..12) it + listOf(-leap) else it.toList() }
    }.getOrDefault((1..12).toList())

    /** 某农历年某月的中文名（如"正月"/"闰六月"）；非法输入返回"?" */
    fun lunarMonthName(year: Int, month: Int): String = runCatching {
        LunarDay.fromYmd(year, month, 1).getLunarMonth().getName()
    }.getOrDefault(if (month < 0) "闰${-month}月" else "${month}月")

    /** 某农历年某月的实际天数（29 或 30）：由 tyme4j 实测，避免"三十"不存在的日期 */
    fun lunarDayCount(year: Int, month: Int): Int = runCatching {
        LunarDay.fromYmd(year, month, 1).getLunarMonth().getDayCount()
    }.getOrDefault(30)

    /** 某农历日的中文名（如"初一"/"十五"/"三十"） */
    fun lunarDayName(year: Int, month: Int, day: Int): String = runCatching {
        LunarDay.fromYmd(year, month, day).getName()
    }.getOrDefault("${day}日")

    /**
     * 日期推算：起始日 + 天数偏移 -> 完整结果。
     * 偏移默认 0 时，起始日与结果日相同（公历日数仍显示自公元 1 年 1 月 1 日起的绝对值）。
     */
    fun computeFrom(start: LocalDate, offsetDays: Long): ComputeResult {
        val target = start.plusDays(offsetDays)
        val sd = SolarDay.fromYmd(target.year, target.monthValue, target.dayOfMonth)
        val ld = sd.getLunarDay()
        // 农历数字纪年：tyme4j 的闰月用负数表示（如 -6 = 闰六月）
        val numeric = if (ld.getMonth() < 0) {
            "农历 ${ld.getYear()}年闰${-ld.getMonth()}月${ld.getDay()}日"
        } else {
            "农历 ${ld.getYear()}年${ld.getMonth()}月${ld.getDay()}日"
        }
        return ComputeResult(
            solarDate = target,
            lunarText = ld.toString(),
            lunarNumeric = numeric,
            ganzhiYear = ld.getYearSixtyCycle().getName(),
            weekName = sd.getWeek().getName(),
            gregorianDays = gregorianDaysSinceYearOne(target),
            julianDay = julianDayOf(target),
            extras = extrasOf(target)
        )
    }

    /**
     * 间隔拆分：把两个日期的差，拆成"X年Y月Z天 / Y月Z天 / Z天"，并补充周数、节气数。
     * 算法：逐整年后退、逐整月后退，剩余为天；比单纯除以 365 更符合人类直觉。
     */
    fun intervalBreakdown(from: LocalDate, to: LocalDate): IntervalResult {
        var y = from.year
        var m = from.monthValue
        var d = from.dayOfMonth
        val totalDays = gregorianDaysBetween(from, to)

        var years = 0
        while (true) {
            val next = safePlus(y + 1, m, d) ?: break
            if (next.isAfter(to)) break
            y += 1
            years++
        }
        var months = 0
        while (true) {
            val next = safePlus(y, m + 1, d) ?: break
            if (next.isAfter(to)) break
            if (m == 12) { m = 1; y++ } else m++
            months++
        }
        val anchor = safePlus(y, m, d) ?: from
        val days = Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(anchor, to))

        return IntervalResult(
            yearsMonthsDays = "${years}年${months}月${days}天",
            monthsDays = "${years * 12 + months}月${days}天",
            totalDays = totalDays,
            wholeWeeks = Math.floorDiv(totalDays, 7L),
            remainderDays = Math.floorMod(totalDays, 7L),
            termCount = termsBetween(from, to),
            fromExtras = extrasOf(from),
            toExtras = extrasOf(to)
        )
    }

    /** 工具：安全地构造 LocalDate，月份溢出返回 null（避免 1月32日异常） */
    private fun safePlus(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (e: Exception) {
        null
    }
}

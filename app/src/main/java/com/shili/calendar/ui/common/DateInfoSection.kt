/*
 * DateInfoSection.kt —— 常用日期信息卡片（V1.3 需求4）
 * ============================================================================
 * 作用：把 CalendarGateway.DayExtras 里的权威历法字段统一渲染成可复制的结果行，
 *       供「日期推算 / 间隔计算 / 农历阳历互查」三处复用，避免各页重复实现。
 *
 * 教学注释：
 *   - 所有字段来自 tyme4j 1.5.5 与 java.time，本文件只负责展示，不参与历法计算。
 *   - 时区/历元说明固定展示在卡片底部，方便用户核对口径。
 * ============================================================================
 */
package com.shili.calendar.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.core.DayExtras
import com.shili.calendar.ui.theme.ShiLiTheme

/**
 * @param extras 常用信息数据（由 CalendarGateway.extrasOf 生成）
 * @param copy 点击行后的复制回调
 * @param gregorianDays 阳历日数绝对值（自公元 1 年 1 月 1 日起）；null 则不显示该行
 * @param julianDay 儒略日数；null 则不显示该行
 */
@Composable
fun DateInfoSection(
    extras: DayExtras,
    copy: (String, String) -> Unit,
    gregorianDays: Long? = null,
    julianDay: Double? = null
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            "常用历法信息",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
        )

        InfoRow("星座", "${extras.constellation}座", copy)
        extras.solarFestival?.let { InfoRow("阳历节日", it, copy) }
        extras.lunarFestival?.let { InfoRow("农历节日", it, copy) }
        extras.legalHoliday?.let { InfoRow("法定假日", it, copy) }
        InfoRow("年内位置", "第 ${extras.dayOfYear} 天 · 距年末 ${extras.daysLeftInYear} 天", copy)
        InfoRow("月相", extras.phase, copy)
        InfoRow("物候", extras.phenology, copy)
        extras.seasonalNote?.let { InfoRow("数九/三伏", it, copy) }
        InfoRow("干支日", "${extras.ganzhiDay}（月干支 ${extras.lunarMonthGanzhi}）", copy)
        InfoRow("二十八宿 · 建除", "${extras.twentyEightStar} · ${extras.duty}", copy)

        extras.nextTerm?.let { t ->
            val hh = t.exactTime.hour.toString().padStart(2, '0')
            val mm = t.exactTime.minute.toString().padStart(2, '0')
            val days = if (extras.daysToNextTerm < 0) "已过" else "还有 ${extras.daysToNextTerm} 天"
            InfoRow(
                "下一节气",
                "${t.name} · ${t.solarDate} $hh:$mm · $days",
                copy
            )
        }

        if (gregorianDays != null) {
            InfoRow("阳历日数（起点：公元1年1月1日）", "$gregorianDays 天", copy)
        }
        if (julianDay != null) {
            InfoRow("儒略日数（起点：公元前4713年1月1日12:00）", "$julianDay", copy)
        }

        Text(
            "口径说明：阳历日数由 java.time 前置格里高利历 EpochDay 给出；儒略日数由 tyme4j JulianDay.getDay() 给出（0:00 为 .5）。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/** 统一结果行：点击即复制 */
@Composable
fun InfoRow(label: String, value: String, copy: (String, String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { copy(label, value) }.padding(vertical = 4.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.4f))
    }
}

/**
 * 设计期预览：常用日期信息区（纯 UI，用真实网关生成的样例数据）。
 * 修改行文字/间距/颜色请改本文件 InfoRow 与列表面板。
 */
@Preview(name = "常用日期信息区", showBackground = true)
@Composable
private fun DateInfoSectionPreview() {
    val gateway = CalendarGateway()
    val extras: DayExtras = gateway.extrasOf(gateway.today())
    ShiLiTheme {
        Column(Modifier.padding(16.dp)) {
            DateInfoSection(extras, copy = { _, _ -> }, gregorianDays = 739967, julianDay = 2461392.5)
        }
    }
}

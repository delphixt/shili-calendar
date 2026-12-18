/*
 * CountdownViewModel.kt —— 倒计时页状态管理
 * 作用：把事件列表 + 剩余天数交给 UI，并处理"0点自动刷新"。
 * 教学注释：
 *   - UiState 用不可变 data class：UI 只读状态，所有变化经 ViewModel，单向数据流。
 *   - 0点刷新不用每秒轮询：算出到"下一个 0 点"还有多少毫秒，delay 到点后刷新，省电。
 */
package com.shili.calendar.ui.countdown

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.db.CountdownEvent
import com.shili.calendar.data.repository.EventRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.max

/** 单条事件的展示模型（含算好的剩余天数） */
data class EventUiModel(
    val event: CountdownEvent,
    val daysLeft: Long,
    val resolvedDate: LocalDate
)

/** 页面状态 */
data class CountdownUiState(
    val events: List<EventUiModel> = emptyList(),
    val todayText: String = "",
    val isLoading: Boolean = true
)

class CountdownViewModel(
    private val repo: EventRepository,
    private val gateway: CalendarGateway
) : ViewModel() {

    private val _uiState = MutableStateFlow(CountdownUiState())
    val uiState: StateFlow<CountdownUiState> = _uiState.asStateFlow()

    // 日滚动信号：每次到 0 点自增一次，驱动"今天"和剩余天数重算
    private val dayTick = MutableStateFlow(0)

    init {
        viewModelScope.launch { repo.ensurePresets() }
        observeEvents()
        scheduleMidnightRefresh()
    }

    /**
     * 监听事件表变化 + 日滚动信号，重算剩余天数。
     * combine：两个 Flow 任一发射新值都会触发计算，保证 0 点后自动刷新。
     */
    private fun observeEvents() {
        viewModelScope.launch {
            combine(repo.allEvents(), dayTick) { list, _ -> list to gateway.today() }
                .collect { (list, today) ->
                    val models = list.mapNotNull { event ->
                        val date = runCatching {
                            if (event.isLunar && event.lunarYear > 0) {
                                gateway.lunarToSolar(event.lunarYear, event.lunarMonth, event.lunarDay)
                            } else {
                                LocalDate.parse(event.targetDate)
                            }
                        }.getOrNull() ?: return@mapNotNull null
                        EventUiModel(event, gateway.daysUntil(date), date)
                    }
                    _uiState.value = CountdownUiState(
                        events = models,
                        todayText = "$today 周${gateway.weekOf(today)}",
                        isLoading = false
                    )
                }
        }
    }

    /**
     * 0 点刷新协程：计算到明天 00:00 的毫秒数，delay 到点后自增 dayTick 并重算，然后循环。
     * viewModelScope 在 ViewModel 销毁时自动取消，无泄漏。
     */
    private fun scheduleMidnightRefresh() {
        viewModelScope.launch {
            while (true) {
                val now = LocalDateTime.now()
                val tomorrowStart = now.toLocalDate().plusDays(1).atTime(LocalTime.MIDNIGHT)
                val waitMs = max(1L, java.time.Duration.between(now, tomorrowStart).toMillis())
                delay(waitMs)
                dayTick.value += 1   // 触发 observeEvents 重算
            }
        }
    }

    /** 添加/更新/删除事件（供 UI 调用） */
    fun add(event: CountdownEvent) = viewModelScope.launch { repo.add(event) }
    fun update(event: CountdownEvent) = viewModelScope.launch { repo.update(event) }
    fun remove(event: CountdownEvent) = viewModelScope.launch { repo.remove(event) }

    /** 格式化剩余天数文案：显示"剩余 N 天 / 就是今天 / 已过去 N 天" */
    fun formatDays(days: Long): String = when {
        days > 0 -> "剩余 $days 天"
        days == 0L -> "就是今天"
        else -> "已过去 ${-days} 天"
    }
}

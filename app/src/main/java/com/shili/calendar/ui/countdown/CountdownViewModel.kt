/*
 * CountdownViewModel.kt —— 倒计时页状态管理
 * 作用：把事件列表 + 剩余天数 + 排序方式交给 UI，并处理"0点自动刷新"。
 * 教学注释：
 *   - UiState 用不可变 data class：UI 只读状态，所有变化经 ViewModel，单向数据流。
 *   - 0点刷新不用每秒轮询：算出到"下一个 0 点"还有多少毫秒，delay 到点后刷新，省电。
 *   - 排序用 enum + compareBy：把"按什么排"抽象成策略，UI 只需切换枚举。
 */
package com.shili.calendar.ui.countdown

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.repository.EventRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.max

/** 倒计时排序方式（需求1：多种排序） */
enum class CountdownSort {
    DATE_ASC,      // 目标日期由近到远（默认）
    DATE_DESC,     // 目标日期由远到近
    DAYS_LEFT_ASC, // 剩余天数由少到多（含已过期）
    DAYS_LEFT_DESC,// 剩余天数由多到少
    TITLE_ASC,     // 按名称升序
    ID_ASC         // 按创建顺序
}

/** 单条事件的展示模型（含算好的剩余天数） */
data class EventUiModel(
    val event: com.shili.calendar.data.db.CountdownEvent,
    val daysLeft: Long,
    val resolvedDate: LocalDate
)

/** 倒计时页面 UI 状态 */
data class CountdownUiState(
    val events: List<EventUiModel> = emptyList(),
    val todayText: String = "",
    val sort: CountdownSort = CountdownSort.DATE_ASC
)

class CountdownViewModel(
    private val repo: EventRepository,
    private val gateway: CalendarGateway
) : ViewModel() {

    private val _uiState = MutableStateFlow(CountdownUiState())
    val uiState: StateFlow<CountdownUiState> = _uiState.asStateFlow()

    // 事件表快照：数据库 Flow 常驻收集，0 点 tick 只触发"重算"而非重新订阅
    private var eventsCache: List<com.shili.calendar.data.db.CountdownEvent> = emptyList()
    private val dayTick = MutableStateFlow(0L)

    init {
        viewModelScope.launch { repo.ensurePresets() }
        // 常驻收集事件表
        viewModelScope.launch {
            repo.allEvents().collect { list ->
                eventsCache = list
                recompute()
            }
        }
        // 0 点自动刷新：只改 tick，触发重算（不会重复收集数据库）
        viewModelScope.launch {
            while (true) {
                val now = LocalDateTime.now()
                val tomorrowStart = now.toLocalDate().plusDays(1).atTime(LocalTime.MIDNIGHT)
                delay(max(1L, java.time.Duration.between(now, tomorrowStart).toMillis()))
                dayTick.value += 1
                recompute()
            }
        }
    }

    /** 切换排序方式并立即重算 */
    fun setSort(sort: CountdownSort) {
        _uiState.value = _uiState.value.copy(sort = sort)
        recompute()
    }

    /** 当前可用排序项（供 UI 生成选择器） */
    fun sortOptions(): List<CountdownSort> = CountdownSort.entries

    /** 排序方式中文标签 */
    fun sortLabel(sort: CountdownSort): String = when (sort) {
        CountdownSort.DATE_ASC -> "日期↑"
        CountdownSort.DATE_DESC -> "日期↓"
        CountdownSort.DAYS_LEFT_ASC -> "剩余↑"
        CountdownSort.DAYS_LEFT_DESC -> "剩余↓"
        CountdownSort.TITLE_ASC -> "名称"
        CountdownSort.ID_ASC -> "创建序"
    }

    /** 依据当前排序策略对缓存事件做映射 + 排序 */
    private fun recompute() {
        val today = gateway.today()
        val sort = _uiState.value.sort
        val models = eventsCache.mapNotNull { event ->
            val date = runCatching {
                if (event.isLunar && event.lunarYear > 0) {
                    gateway.lunarToSolar(event.lunarYear, event.lunarMonth, event.lunarDay)
                } else {
                    LocalDate.parse(event.targetDate)
                }
            }.getOrNull() ?: return@mapNotNull null
            EventUiModel(event, gateway.daysUntil(date), date)
        }
        val sorted = when (sort) {
            CountdownSort.DATE_ASC -> models.sortedBy { it.resolvedDate }
            CountdownSort.DATE_DESC -> models.sortedByDescending { it.resolvedDate }
            CountdownSort.DAYS_LEFT_ASC -> models.sortedBy { it.daysLeft }
            CountdownSort.DAYS_LEFT_DESC -> models.sortedByDescending { it.daysLeft }
            CountdownSort.TITLE_ASC -> models.sortedBy { it.event.title }
            CountdownSort.ID_ASC -> models.sortedBy { it.event.id }
        }
        _uiState.value = CountdownUiState(
            events = sorted,
            todayText = "今天 $today 周${gateway.weekOf(today)} · ${gateway.solarToLunar(today)}",
            sort = sort
        )
    }

    fun add(event: com.shili.calendar.data.db.CountdownEvent) {
        viewModelScope.launch { repo.add(event) }
    }

    fun update(event: com.shili.calendar.data.db.CountdownEvent) {
        viewModelScope.launch { repo.update(event) }
    }

    fun remove(event: com.shili.calendar.data.db.CountdownEvent) {
        viewModelScope.launch { repo.remove(event) }
    }

    /** 格式化剩余天数文案：显示"剩余 N 天 / 就是今天 / 已过去 N 天" */
    fun formatDays(days: Long): String = when {
        days > 0 -> "剩余 $days 天"
        days == 0L -> "就是今天"
        else -> "已过去 ${-days} 天"
    }
}

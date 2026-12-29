/*
 * CountdownViewModel.kt —— 倒计时页状态管理（V1.2 排序逻辑重写）
 * 作用：把事件列表 + 剩余天数 + 排序方式交给 UI，并处理"0 点自动刷新"。
 *
 * V1.2 修复要点（需求1/2/4）：
 *   - 旧版把 6 个方向拆成 6 个按钮，文字重复且容易误解；现在 4 个按钮（日期/剩余/名称/创建），
 *     每个按钮代表一个排序"组"，点击一次升序、再点一次降序。
 *   - 排序语义明确：未来事件按所选规则排，已过期事件始终置底（并按日期由近到远），
 *     避免"按剩余天数升序"时最久远的过期事件排在最前面的反直觉结果。
 *   - 中文名称用 java.text.Collator(Locale.CHINA) 按拼音排序，而不是 Unicode 码点。
 */
package com.shili.calendar.ui.countdown

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shili.calendar.core.CalendarGateway
import com.shili.calendar.data.repository.EventRepository
import com.shili.calendar.data.settings.AppSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Collator
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import kotlin.math.max

/** 排序组：UI 只显示这四个按钮，每个按钮自带升/降切换 */
enum class SortGroup { DATE, DAYS, TITLE, CREATE }

/** 具体排序策略（组 + 方向） */
enum class CountdownSort {
    DATE_ASC, DATE_DESC,
    DAYS_LEFT_ASC, DAYS_LEFT_DESC,
    TITLE_ASC, TITLE_DESC,
    ID_ASC, ID_DESC
}

/** 由策略得到所属组 */
fun sortGroupOf(sort: CountdownSort): SortGroup = when (sort) {
    CountdownSort.DATE_ASC, CountdownSort.DATE_DESC -> SortGroup.DATE
    CountdownSort.DAYS_LEFT_ASC, CountdownSort.DAYS_LEFT_DESC -> SortGroup.DAYS
    CountdownSort.TITLE_ASC, CountdownSort.TITLE_DESC -> SortGroup.TITLE
    CountdownSort.ID_ASC, CountdownSort.ID_DESC -> SortGroup.CREATE
}

/** 点击某个组：已是该组则切换方向，否则切到该组默认升序 */
fun toggleSort(current: CountdownSort, group: SortGroup): CountdownSort {
    if (sortGroupOf(current) != group) {
        return when (group) {
            SortGroup.DATE -> CountdownSort.DATE_ASC
            SortGroup.DAYS -> CountdownSort.DAYS_LEFT_ASC
            SortGroup.TITLE -> CountdownSort.TITLE_ASC
            SortGroup.CREATE -> CountdownSort.ID_ASC
        }
    }
    return when (current) {
        CountdownSort.DATE_ASC -> CountdownSort.DATE_DESC
        CountdownSort.DATE_DESC -> CountdownSort.DATE_ASC
        CountdownSort.DAYS_LEFT_ASC -> CountdownSort.DAYS_LEFT_DESC
        CountdownSort.DAYS_LEFT_DESC -> CountdownSort.DAYS_LEFT_ASC
        CountdownSort.TITLE_ASC -> CountdownSort.TITLE_DESC
        CountdownSort.TITLE_DESC -> CountdownSort.TITLE_ASC
        CountdownSort.ID_ASC -> CountdownSort.ID_DESC
        CountdownSort.ID_DESC -> CountdownSort.ID_ASC
    }
}

/** 排序方向：true=升序 */
fun isAscending(sort: CountdownSort): Boolean = when (sort) {
    CountdownSort.DATE_ASC, CountdownSort.DAYS_LEFT_ASC,
    CountdownSort.TITLE_ASC, CountdownSort.ID_ASC -> true
    else -> false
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
    /** V3.2：日期星期单独一行（去掉冗余的「今天」二字） */
    val todayDateText: String = "",
    /** V3.2：农历单独一行 */
    val todayLunarText: String = "",
    val sort: CountdownSort = CountdownSort.DATE_ASC,
    val showExpired: Boolean = true
)

/**
 * 纯函数排序器：未来事件按所选规则，过期事件置底。
 * 单独抽出来便于 JVM 探针直接验证顺序（"基于测试推进"）。
 */
internal fun sortEventModels(
    models: List<EventUiModel>,
    sort: CountdownSort,
    today: LocalDate,
    showExpired: Boolean
): List<EventUiModel> {
    val collator = Collator.getInstance(Locale.CHINA).apply { strength = Collator.SECONDARY }
    val upcoming = models.filter { !it.resolvedDate.isBefore(today) }
    val expired = if (showExpired) models.filter { it.resolvedDate.isBefore(today) } else emptyList()

    val comparator = when (sort) {
        CountdownSort.DATE_ASC -> compareBy<EventUiModel> { it.resolvedDate }
        CountdownSort.DATE_DESC -> compareByDescending<EventUiModel> { it.resolvedDate }
        CountdownSort.DAYS_LEFT_ASC -> compareBy<EventUiModel> { it.daysLeft }
        CountdownSort.DAYS_LEFT_DESC -> compareByDescending<EventUiModel> { it.daysLeft }
        CountdownSort.TITLE_ASC -> Comparator { a, b -> collator.compare(a.event.title, b.event.title) }
        CountdownSort.TITLE_DESC -> Comparator { a, b -> collator.compare(b.event.title, a.event.title) }
        CountdownSort.ID_ASC -> compareBy<EventUiModel> { it.event.id }
        CountdownSort.ID_DESC -> compareByDescending<EventUiModel> { it.event.id }
    }
    // 过期事件按日期由近到远（最近过去的排最前），始终在列表尾部
    return upcoming.sortedWith(comparator) + expired.sortedByDescending { it.resolvedDate }
}

class CountdownViewModel(
    private val repo: EventRepository,
    private val gateway: CalendarGateway,
    settingsFlow: Flow<AppSettings>
) : ViewModel() {

    private val _uiState = MutableStateFlow(CountdownUiState())
    val uiState: StateFlow<CountdownUiState> = _uiState.asStateFlow()

    // 事件表快照：数据库 Flow 常驻收集，0 点 tick 只触发"重算"而非重新订阅
    private var eventsCache: List<com.shili.calendar.data.db.CountdownEvent> = emptyList()

    init {
        viewModelScope.launch { repo.ensurePresets() }

        // 配置流：应用默认排序与"显示过期"开关（需求16）
        viewModelScope.launch {
            var lastDefaultSort: String? = null
            settingsFlow.collect { settings ->
                val changed = lastDefaultSort != null && lastDefaultSort != settings.defaultSort
                lastDefaultSort = settings.defaultSort
                val sort = if (changed || lastDefaultSort == settings.defaultSort && _uiState.value.events.isEmpty()) {
                    when (settings.defaultSort) {
                        "DAYS" -> CountdownSort.DAYS_LEFT_ASC
                        "TITLE" -> CountdownSort.TITLE_ASC
                        "CREATE" -> CountdownSort.ID_ASC
                        else -> CountdownSort.DATE_ASC
                    }
                } else _uiState.value.sort
                _uiState.value = _uiState.value.copy(sort = sort, showExpired = settings.showExpired)
                recompute()
            }
        }

        // 常驻收集事件表
        viewModelScope.launch {
            repo.allEvents().collect { list ->
                eventsCache = list
                recompute()
            }
        }

        // 0 点自动刷新：只触发重算，不重复收集数据库
        viewModelScope.launch {
            while (true) {
                val now = LocalDateTime.now()
                val tomorrowStart = now.toLocalDate().plusDays(1).atTime(LocalTime.MIDNIGHT)
                delay(max(1L, java.time.Duration.between(now, tomorrowStart).toMillis()))
                recompute()
            }
        }
    }

    /** 切换排序并立即重算 */
    fun setSort(sort: CountdownSort) {
        _uiState.value = _uiState.value.copy(sort = sort)
        recompute()
    }

    /** 四个排序按钮的标签（方向由当前状态决定，UI 自行加箭头） */
    fun sortGroupLabel(group: SortGroup): String = when (group) {
        SortGroup.DATE -> "日期"
        SortGroup.DAYS -> "剩余"
        SortGroup.TITLE -> "名称"
        SortGroup.CREATE -> "创建"
    }

    /** 依据当前排序策略对缓存事件做映射 + 排序 */
    private fun recompute() {
        val today = gateway.today()
        val state = _uiState.value
        val models = eventsCache.mapNotNull { event ->
            val date = runCatching {
                if (event.isLunar && event.lunarYear > 0) {
                    // 闰月以负数存储，lunarToSolar 原生支持
                    gateway.lunarToSolar(event.lunarYear, event.lunarMonth, event.lunarDay)
                } else {
                    LocalDate.parse(event.targetDate)
                }
            }.getOrNull() ?: return@mapNotNull null
            EventUiModel(event, gateway.daysUntil(date), date)
        }
        _uiState.value = state.copy(
            events = sortEventModels(models, state.sort, today, state.showExpired),
            todayDateText = "$today 周${gateway.weekOf(today)}",
            todayLunarText = gateway.solarToLunar(today)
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

/*
 * ToolsResultViewModel.kt —— 工具页计算结果保留（V3.6 需求7）
 * ============================================================================
 * 问题背景：计算结果原来用 Screen 内的 remember 保存，导航离开小工具页再回来
 * （返回栈弹出又重建），结果就被清空了。
 * 解决：把结果状态提升到 Activity 级的 ToolsResultViewModel（经 AppNavHost 传入），
 *   只要 App 进程活着，结果就保留；仅当回到「工具首页」时统一清空（V3.6 需求7）。
 *
 * 设计说明：
 *   - ToolsResultsHolder 是普通状态类，Compose Preview 可直接构造；
 *   - ToolsResultViewModel 仅包一层 Holder，交给 viewModel() 管理生命周期。
 * ============================================================================
 */
package com.shili.calendar.ui.navigation

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import com.shili.calendar.core.ComputeResult
import com.shili.calendar.core.DateDetail
import com.shili.calendar.core.IntervalResult
import com.shili.calendar.core.ZodiacResult

/** 四个小工具页共享的结果容器（纯状态，无逻辑依赖） */
class ToolsResultsHolder {
    // 日期推算
    val computeResult: MutableState<ComputeResult?> = mutableStateOf(null)
    val computeError: MutableState<String> = mutableStateOf("")

    // 天数 / 间隔计算
    val intervalResult: MutableState<IntervalResult?> = mutableStateOf(null)

    // 农历阳历互查（两个方向各自保留）
    val solarDetail: MutableState<DateDetail?> = mutableStateOf(null)
    val lunarDetail: MutableState<DateDetail?> = mutableStateOf(null)
    val lunarError: MutableState<String> = mutableStateOf("")

    // 生肖年龄互查
    val zodiacResult: MutableState<ZodiacResult?> = mutableStateOf(null)
    val zodiacError: MutableState<String> = mutableStateOf("")
    val zodiacYears: MutableState<String> = mutableStateOf("")

    /** 回到工具首页时统一清空全部计算结果（输入条件保留在各自页面） */
    fun clearAll() {
        computeResult.value = null
        computeError.value = ""
        intervalResult.value = null
        solarDetail.value = null
        lunarDetail.value = null
        lunarError.value = ""
        zodiacResult.value = null
        zodiacError.value = ""
        zodiacYears.value = ""
    }
}

/** Activity 级持有 Holder，配置变更（旋转屏幕）也不丢结果 */
class ToolsResultViewModel : ViewModel() {
    val holder = ToolsResultsHolder()
}

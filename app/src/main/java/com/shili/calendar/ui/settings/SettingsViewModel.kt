/*
 * SettingsViewModel.kt —— 设置页状态管理
 * 作用：读写配置（主题、字幕、手势绑定），UI 修改后写回 DataStore。
 */
package com.shili.calendar.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shili.calendar.data.settings.AppSettings
import com.shili.calendar.data.settings.SettingsDataStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val store: SettingsDataStore) : ViewModel() {

    /** 配置流转 StateFlow，UI 直接 collectAsState 使用 */
    val settings: StateFlow<AppSettings> = store.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000), // 无订阅者 5 秒后停止，省资源
        initialValue = AppSettings()
    )

    fun setTheme(v: String) = viewModelScope.launch { store.setThemeMode(v) }
    fun setShowLunar(v: Boolean) = viewModelScope.launch { store.setShowLunar(v) }
    fun setMarqueeSpeed(v: Int) = viewModelScope.launch { store.setMarqueeSpeed(v) }
    fun setMarqueeColor(v: String) = viewModelScope.launch { store.setMarqueeColor(v) }
    fun setDoubleTap(v: String) = viewModelScope.launch { store.setShortcutDoubleTap(v) }
    fun setLongPress(v: String) = viewModelScope.launch { store.setShortcutLongPress(v) }
    fun setSwipeDown(v: String) = viewModelScope.launch { store.setShortcutSwipeDown(v) }
}

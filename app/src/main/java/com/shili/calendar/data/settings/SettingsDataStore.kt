/*
 * SettingsDataStore.kt —— 配置持久化（配置文件）
 * 作用：把主题、农历显示、流光字幕等参数存入 DataStore（二进制键值对文件）。
 * 教学注释：
 *   - DataStore 是 SharedPreferences 的官方替代：异步、类型安全、不会阻塞主线程。
 *   - 文件位置：/data/data/com.shili.calendar/files/datastore/app_config.pb
 *   - 用 Flow 读取：配置变化会自动推送给订阅者（主题切换即时生效的基础）。
 *   - 注意：旧版快捷键字段保留以兼容已有配置文件，但不再在 UI 暴露（需求9）。
 */
package com.shili.calendar.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.shili.calendar.util.MARQUEE_THEMES
import com.shili.calendar.util.MarqueeTheme
import com.shili.calendar.util.fontPathFor
import com.shili.calendar.widget.forceUpdateAllWidgets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "app_config")

object SettingsKeys {
    val THEME_MODE = stringPreferencesKey("theme_mode")            // SYSTEM / LIGHT / DARK
    val SHOW_LUNAR = booleanPreferencesKey("show_lunar")
    val DEFAULT_SORT = stringPreferencesKey("default_sort")         // 倒计时默认排序组
    val SHOW_EXPIRED = booleanPreferencesKey("show_expired")        // 是否显示已过期倒计时
    val MARQUEE_TEXT = stringPreferencesKey("marquee_text")         // 字幕文字内容
    val MARQUEE_SPEED = intPreferencesKey("marquee_speed")          // px/s
    val MARQUEE_COLOR = stringPreferencesKey("marquee_color")       // 文字颜色
    val MARQUEE_BG_COLOR = stringPreferencesKey("marquee_bg_color") // 背景颜色
    val MARQUEE_FONT_SIZE = intPreferencesKey("marquee_font_size")  // 字号 sp
    val MARQUEE_FONT_PATH = stringPreferencesKey("marquee_font_path") // 字体文件路径（空=系统默认）
    val MARQUEE_EFFECT = stringPreferencesKey("marquee_effect")     // NORMAL/GLOW/SHADOW/BLINK/BOLD
    val MARQUEE_FULLSCREEN = booleanPreferencesKey("marquee_fullscreen")
    val MARQUEE_GAP = intPreferencesKey("marquee_gap")              // 两遍文字间隔（全角空格数）
    // V1.3 新增：位置 / 主题 / 渐变色终点
    val MARQUEE_POSITION = stringPreferencesKey("marquee_position") // TOP / CENTER / BOTTOM
    val MARQUEE_THEME = stringPreferencesKey("marquee_theme")       // 预置主题 ID，空=自定义
    val MARQUEE_COLOR_END = stringPreferencesKey("marquee_color_end")
    val MARQUEE_BG_COLOR_END = stringPreferencesKey("marquee_bg_color_end")
    // V1.4 新增：多色渐变（"|"分隔）与自适应描边
    val MARQUEE_TEXT_GRADIENT = stringPreferencesKey("marquee_text_gradient")
    val MARQUEE_BG_GRADIENT = stringPreferencesKey("marquee_bg_gradient")
    val MARQUEE_CONTRAST_OUTLINE = booleanPreferencesKey("marquee_contrast_outline")
    // V1.6 新增：文字色相周期 与 背景色相周期彻底分离（默认不同值，避免同文字颜色变化过小）
    val MARQUEE_TEXT_HUE_PERIOD = intPreferencesKey("marquee_text_hue_period")
    val MARQUEE_BG_HUE_PERIOD = intPreferencesKey("marquee_bg_hue_period")
    // V2.3 需求7：字幕文字不滚动、一次性显示全部文字
    val MARQUEE_STATIC = booleanPreferencesKey("marquee_static")
    // V3.4 需求2：字幕页左右滑行为（true=切换预置主题，false=切换主页面）
    val MARQUEE_SWIPE_THEME = booleanPreferencesKey("marquee_swipe_theme")

    // 旧版快捷键键：保留以兼容历史配置，UI 已移除
    val SHORTCUT_DOUBLE_TAP = stringPreferencesKey("shortcut_double_tap")
    val SHORTCUT_LONG_PRESS = stringPreferencesKey("shortcut_long_press")
    val SHORTCUT_SWIPE_DOWN = stringPreferencesKey("shortcut_swipe_down")
}

/** 配置数据快照（不可变数据类，UI 层直接绑定） */
data class AppSettings(
    val themeMode: String = "SYSTEM",
    val showLunar: Boolean = true,
    val defaultSort: String = "DATE",       // DATE / DAYS / TITLE / CREATE
    val showExpired: Boolean = true,        // 已过期事件是否显示在列表中（始终置底）
    val marqueeText: String = "距 2027 高考还有 171 天 · 时历提醒你珍惜每一天",
    val marqueeSpeed: Int = 30,
    val marqueeColor: String = "#4FC3F7",
    val marqueeBgColor: String = "#0B1020",
    val marqueeFontSize: Int = 40,
    val marqueeFontPath: String = "",
    val marqueeEffect: String = "NORMAL",
    val marqueeFullscreen: Boolean = false,
    val marqueeGap: Int = 4,
    val marqueePosition: String = "CENTER",       // V1.3：文字垂直位置
    val marqueeTheme: String = "",                // V1.3：当前预置主题 ID
    val marqueeColorEnd: String = "",             // V1.3：文字渐变终点（空=纯色）
    val marqueeBgColorEnd: String = "",           // V1.3：背景渐变终点（空=纯色）
    val marqueeTextGradient: String = "",         // V1.4：文字多色渐变（"|"分隔，空=沿用终点色）
    val marqueeBgGradient: String = "",           // V1.4：背景多色渐变（"|"分隔，空=沿用终点色）
    val marqueeContrastOutline: Boolean = false,  // V1.4：自适应描边（保证任意底色下文字可读）
    val marqueeTextHuePeriod: Int = 5200,          // V1.6：文字色相渐变周期 ms（与背景不同）
    val marqueeBgHuePeriod: Int = 11300,           // V1.6：背景色相渐变周期 ms
    val marqueeStatic: Boolean = false,            // V2.3：不滚动，完整显示全部文字
    val marqueeSwipeTheme: Boolean = true,         // V3.4：字幕页左右滑默认切换预置主题
    // 兼容旧配置的保留字段（不参与 UI）
    val shortcutDoubleTap: String = "ADD_EVENT",
    val shortcutLongPress: String = "OPEN_MARQUEE",
    val shortcutSwipeDown: String = "REFRESH"
)

class SettingsDataStore(private val context: Context) {

    val settings: Flow<AppSettings> = context.appDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[SettingsKeys.THEME_MODE] ?: "SYSTEM",
            showLunar = prefs[SettingsKeys.SHOW_LUNAR] ?: true,
            defaultSort = prefs[SettingsKeys.DEFAULT_SORT] ?: "DATE",
            showExpired = prefs[SettingsKeys.SHOW_EXPIRED] ?: true,
            marqueeText = prefs[SettingsKeys.MARQUEE_TEXT]
                ?: "距 2027 高考还有 171 天 · 时历提醒你珍惜每一天",
            marqueeSpeed = prefs[SettingsKeys.MARQUEE_SPEED] ?: 30,
            marqueeColor = prefs[SettingsKeys.MARQUEE_COLOR] ?: "#4FC3F7",
            marqueeBgColor = prefs[SettingsKeys.MARQUEE_BG_COLOR] ?: "#0B1020",
            marqueeFontSize = prefs[SettingsKeys.MARQUEE_FONT_SIZE] ?: 40,
            marqueeFontPath = prefs[SettingsKeys.MARQUEE_FONT_PATH] ?: "",
            marqueeEffect = prefs[SettingsKeys.MARQUEE_EFFECT] ?: "NORMAL",
            marqueeFullscreen = prefs[SettingsKeys.MARQUEE_FULLSCREEN] ?: false,
            marqueeGap = prefs[SettingsKeys.MARQUEE_GAP] ?: 4,
            marqueePosition = prefs[SettingsKeys.MARQUEE_POSITION] ?: "CENTER",
            marqueeTheme = prefs[SettingsKeys.MARQUEE_THEME] ?: "",
            marqueeColorEnd = prefs[SettingsKeys.MARQUEE_COLOR_END] ?: "",
            marqueeBgColorEnd = prefs[SettingsKeys.MARQUEE_BG_COLOR_END] ?: "",
            marqueeTextGradient = prefs[SettingsKeys.MARQUEE_TEXT_GRADIENT] ?: "",
            marqueeBgGradient = prefs[SettingsKeys.MARQUEE_BG_GRADIENT] ?: "",
            marqueeContrastOutline = prefs[SettingsKeys.MARQUEE_CONTRAST_OUTLINE] ?: false,
            marqueeTextHuePeriod = prefs[SettingsKeys.MARQUEE_TEXT_HUE_PERIOD] ?: 5200,
            marqueeBgHuePeriod = prefs[SettingsKeys.MARQUEE_BG_HUE_PERIOD] ?: 11300,
            marqueeStatic = prefs[SettingsKeys.MARQUEE_STATIC] ?: false,
            marqueeSwipeTheme = prefs[SettingsKeys.MARQUEE_SWIPE_THEME] ?: true,
            shortcutDoubleTap = prefs[SettingsKeys.SHORTCUT_DOUBLE_TAP] ?: "ADD_EVENT",
            shortcutLongPress = prefs[SettingsKeys.SHORTCUT_LONG_PRESS] ?: "OPEN_MARQUEE",
            shortcutSwipeDown = prefs[SettingsKeys.SHORTCUT_SWIPE_DOWN] ?: "REFRESH"
        )
    }

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.appDataStore.edit { it[key] = value }
    }

    // V2.3 需求3/8：主题、排序、过期开关写入后立即通知桌面小部件重绘，
    // 避免国产 ROM 冻结后台闹钟时出现"App 改了、桌面没变"。
    suspend fun setThemeMode(v: String) {
        set(SettingsKeys.THEME_MODE, v)
        forceUpdateAllWidgets(context)
    }
    suspend fun setShowLunar(v: Boolean) = set(SettingsKeys.SHOW_LUNAR, v)
    suspend fun setDefaultSort(v: String) {
        set(SettingsKeys.DEFAULT_SORT, v)
        forceUpdateAllWidgets(context)
    }
    suspend fun setShowExpired(v: Boolean) {
        set(SettingsKeys.SHOW_EXPIRED, v)
        forceUpdateAllWidgets(context)
    }
    suspend fun setMarqueeText(v: String) = set(SettingsKeys.MARQUEE_TEXT, v)
    suspend fun setMarqueeSpeed(v: Int) = set(SettingsKeys.MARQUEE_SPEED, v)
    suspend fun setMarqueeColor(v: String) = set(SettingsKeys.MARQUEE_COLOR, v)
    suspend fun setMarqueeBgColor(v: String) = set(SettingsKeys.MARQUEE_BG_COLOR, v)
    suspend fun setMarqueeFontSize(v: Int) = set(SettingsKeys.MARQUEE_FONT_SIZE, v)
    suspend fun setMarqueeFontPath(v: String) = set(SettingsKeys.MARQUEE_FONT_PATH, v)
    suspend fun setMarqueeEffect(v: String) = set(SettingsKeys.MARQUEE_EFFECT, v)
    suspend fun setMarqueeFullscreen(v: Boolean) = set(SettingsKeys.MARQUEE_FULLSCREEN, v)
    suspend fun setMarqueeGap(v: Int) = set(SettingsKeys.MARQUEE_GAP, v)
    suspend fun setMarqueePosition(v: String) = set(SettingsKeys.MARQUEE_POSITION, v)
    suspend fun setMarqueeTheme(v: String) = set(SettingsKeys.MARQUEE_THEME, v)
    suspend fun setMarqueeColorEnd(v: String) = set(SettingsKeys.MARQUEE_COLOR_END, v)
    suspend fun setMarqueeBgColorEnd(v: String) = set(SettingsKeys.MARQUEE_BG_COLOR_END, v)
    suspend fun setMarqueeTextGradient(v: String) = set(SettingsKeys.MARQUEE_TEXT_GRADIENT, v)
    suspend fun setMarqueeBgGradient(v: String) = set(SettingsKeys.MARQUEE_BG_GRADIENT, v)
    suspend fun setMarqueeContrastOutline(v: Boolean) = set(SettingsKeys.MARQUEE_CONTRAST_OUTLINE, v)
    suspend fun setMarqueeTextHuePeriod(v: Int) = set(SettingsKeys.MARQUEE_TEXT_HUE_PERIOD, v)
    suspend fun setMarqueeBgHuePeriod(v: Int) = set(SettingsKeys.MARQUEE_BG_HUE_PERIOD, v)
    suspend fun setMarqueeStatic(v: Boolean) = set(SettingsKeys.MARQUEE_STATIC, v)
    suspend fun setMarqueeSwipeTheme(v: Boolean) = set(SettingsKeys.MARQUEE_SWIPE_THEME, v)

    /**
     * V3.4 需求2：字幕页左右滑切换预置主题（delta=+1 下一主题，-1 上一主题，首尾循环）。
     * 当前是自定义主题（无匹配 ID）时，左滑从首个主题开始、右滑从最后一个主题开始。
     * @return 已应用的主题名称，便于 UI 给出轻提示；无主题时返回 null。
     */
    suspend fun stepMarqueeTheme(delta: Int): String? {
        val current = settings.firstOrNull() ?: return null
        val idx = MARQUEE_THEMES.indexOfFirst { it.id == current.marqueeTheme }
        val next = if (idx < 0) {
            if (delta > 0) 0 else MARQUEE_THEMES.lastIndex
        } else {
            (idx + delta + MARQUEE_THEMES.size) % MARQUEE_THEMES.size
        }
        val theme = MARQUEE_THEMES[next]
        applyMarqueeTheme(theme, fontPathFor(theme.fontKeyword))
        return theme.label
    }

    /**
     * 一次事务写入整套主题，避免多次 edit 造成中间态闪烁。
     * @param fontPath 由 UI 层解析出的系统字体路径（空=系统默认），不在这里扫描磁盘。
     */
    suspend fun applyMarqueeTheme(theme: MarqueeTheme, fontPath: String) {
        context.appDataStore.edit { prefs ->
            prefs[SettingsKeys.MARQUEE_THEME] = theme.id
            prefs[SettingsKeys.MARQUEE_COLOR] = theme.textColor
            prefs[SettingsKeys.MARQUEE_COLOR_END] = theme.textColorEnd
            prefs[SettingsKeys.MARQUEE_BG_COLOR] = theme.bgColor
            prefs[SettingsKeys.MARQUEE_BG_COLOR_END] = theme.bgColorEnd
            prefs[SettingsKeys.MARQUEE_TEXT_GRADIENT] = theme.textGradient
            prefs[SettingsKeys.MARQUEE_BG_GRADIENT] = theme.bgGradient
            prefs[SettingsKeys.MARQUEE_CONTRAST_OUTLINE] = theme.contrastOutline
            // V1.6：文字/背景色相周期分别写入；主题未指定文字周期时取背景周期的约 0.46 倍，保证明显不同
            prefs[SettingsKeys.MARQUEE_BG_HUE_PERIOD] = theme.huePeriod
            prefs[SettingsKeys.MARQUEE_TEXT_HUE_PERIOD] =
                if (theme.textHuePeriod > 0) theme.textHuePeriod else (theme.huePeriod * 0.46f).toInt().coerceAtLeast(1200)
            prefs[SettingsKeys.MARQUEE_FONT_PATH] = fontPath
            prefs[SettingsKeys.MARQUEE_EFFECT] = theme.effect
            prefs[SettingsKeys.MARQUEE_POSITION] = theme.position
            prefs[SettingsKeys.MARQUEE_SPEED] = theme.speed
            prefs[SettingsKeys.MARQUEE_FONT_SIZE] = theme.fontSize
            prefs[SettingsKeys.MARQUEE_GAP] = theme.gap
        }
    }
}

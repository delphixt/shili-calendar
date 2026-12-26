/*
 * CountdownWidgetReceiver.kt —— 桌面小部件广播接收器族（V2.8：2×2 / 3×2 / 3×3 / 4×3）
 * ============================================================================
 * 为什么需要 4 个 Receiver 类？
 *   Android 桌面「添加小部件」时，每个 AppWidgetProvider（receiver + provider XML）
 *   在启动器选择器里占一个独立条目。单个 receiver 只能通过拉伸改尺寸，
 *   无法在添加时直接给出四种独立尺寸。V2.8 按用户真机要求提供：
 *   「倒计时 2×2」「倒计时 3×2」「倒计时 3×3」「倒计时 4×3」，
 *   V2.9 起设 resizeMode="horizontal|vertical" + minResizeWidth/Height，放置后可自由缩放。
 *
 * 与 FadCam（anonfaded/FadCam）参考实现保持一致：
 *   - 标准 Android 原生 AppWidget，不声明 miuiWidget 或小米专有 action；
 *   - receiver 只监听标准 APPWIDGET_UPDATE，provider 同时提供 initialLayout、
 *     按尺寸定制的 previewLayout 与 previewImage；
 *   - 应用内添加使用与 FadCam 逐字一致的 Activity 类型 successCallback（见 WidgetPinHelper.kt）。
 *
 * 教学注释：
 *   - 两个 receiver 共享同一个 CountdownGlanceWidget 实例类，布局/数据/刷新逻辑完全一致，
 *     只在 AndroidManifest 指向的 provider XML 上声明不同的默认单元格尺寸。
 *   - 保留原始 CountdownWidgetReceiver 类名，确保 V2.2~V2.6 已放到桌面的实例不失效。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** 四档尺寸共用的基类：统一 Glance 宿主、零点闹钟注册与刷新广播转发 */
abstract class BaseCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownGlanceWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // 用户把小部件加到桌面时立即注册每日零点刷新
        scheduleWidgetRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        // 自定义零点刷新广播 → 统一走标准 APPWIDGET_UPDATE 刷新全部尺寸
        if (intent.action == ACTION_WIDGET_REFRESH) {
            requestWidgetRefresh(context)
        }
    }
}

/** 2×2 正方形（原始组件名，兼容旧桌面实例） */
class CountdownWidgetReceiver : BaseCountdownWidgetReceiver()

/** 3×2 横向 */
class CountdownWidget3x2Receiver : BaseCountdownWidgetReceiver()

/** 3×3 正方形 */
class CountdownWidget3x3Receiver : BaseCountdownWidgetReceiver()

/** 4×3 横向大 */
class CountdownWidget4x3Receiver : BaseCountdownWidgetReceiver()

/** 刷新广播需要遍历的全部 Provider 组件 */
internal val WIDGET_RECEIVER_CLASSES: List<Class<*>> = listOf(
    CountdownWidgetReceiver::class.java,
    CountdownWidget3x2Receiver::class.java,
    CountdownWidget3x3Receiver::class.java,
    CountdownWidget4x3Receiver::class.java
)

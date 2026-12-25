/*
 * CountdownWidgetReceiver.kt —— 桌面小部件广播接收器族（V2.5：多尺寸 Provider + 小米聚合）
 * ============================================================================
 * 为什么需要 6 个 Receiver 类？
 *   Android 桌面「添加小部件」时，每个 AppWidgetProvider（receiver + provider XML）
 *   在启动器选择器里占一个独立条目。单个 receiver 只能通过拉伸改尺寸，
 *   无法在添加时直接给出「2×2 / 4×2 / 2×4 / 3×3 / 4×3 / 4×4」多种选择。
 *   小米官方《小部件技术规范》4.2 明确：Manifest 中 label 相同的多个 receiver
 *   会被识别为「同功能不同尺寸」，在小部件详情页聚合展示，用户可任选尺寸添加。
 *
 * 教学注释：
 *   - 6 个 receiver 共享同一个 CountdownGlanceWidget 实例类，布局/数据/刷新逻辑完全一致，
 *     只在 AndroidManifest 指向的 provider XML 上声明不同的默认单元格尺寸。
 *   - 保留原始 CountdownWidgetReceiver 类名，确保 V2.2~V2.4 已放到桌面的实例不失效。
 *   - miui.appwidget.action.APPWIDGET_UPDATE 是小米曝光刷新广播，收到后同样触发重绘。
 * ============================================================================
 */
package com.shili.calendar.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** 所有尺寸共用的基类：统一 Glance 宿主、零点闹钟注册与刷新广播转发 */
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
        // 自定义零点刷新广播 + 小米曝光刷新广播 → 统一走标准 APPWIDGET_UPDATE 刷新全部尺寸
        if (intent.action == ACTION_WIDGET_REFRESH ||
            intent.action == MIUI_APPWIDGET_UPDATE
        ) {
            requestWidgetRefresh(context)
        }
    }
}

/** 小米 / HyperOS 曝光刷新 Action（见小米小部件技术规范 2.2） */
const val MIUI_APPWIDGET_UPDATE = "miui.appwidget.action.APPWIDGET_UPDATE"

/** 2×2 正方形（原始组件名，兼容旧桌面实例） */
class CountdownWidgetReceiver : BaseCountdownWidgetReceiver()

/** 4×2 横向宽 */
class CountdownWidget4x2Receiver : BaseCountdownWidgetReceiver()

/** 2×4 竖向 */
class CountdownWidget2x4Receiver : BaseCountdownWidgetReceiver()

/** 3×3 正方形 */
class CountdownWidget3x3Receiver : BaseCountdownWidgetReceiver()

/** 4×3 横向中 */
class CountdownWidget4x3Receiver : BaseCountdownWidgetReceiver()

/** 4×4 大正方形 */
class CountdownWidget4x4Receiver : BaseCountdownWidgetReceiver()

/** 刷新广播需要遍历的全部 Provider 组件（避免只刷 2×2 一种尺寸） */
internal val WIDGET_RECEIVER_CLASSES: List<Class<*>> = listOf(
    CountdownWidgetReceiver::class.java,
    CountdownWidget4x2Receiver::class.java,
    CountdownWidget2x4Receiver::class.java,
    CountdownWidget3x3Receiver::class.java,
    CountdownWidget4x3Receiver::class.java,
    CountdownWidget4x4Receiver::class.java
)

/*
 * LedDotMatrix.kt —— V3.7 LED 点阵文字引擎（对标 I:\HTML\LED 点阵文字屏.html）
 *
 * 核心思路（参考 HTML 实测有效的算法）：
 *   1) 固定高分辨率离屏光栅化：OFF_SIZE=120px，任意系统字体都能按真实字形渲染，
 *      不再受「字号越小 → 点阵行数越少 → 笔画糊成团」的限制；
 *   2) STEP=3 区域采样 + 平均 alpha >= 46/255 硬阈值二值化，细笔画（宋体/楷体/仿宋/隶书）不丢；
 *   3) 描边加粗 THICKEN 补足细体字，裁掉四周空白后按「列 → 亮行列表」存储；
 *   4) 绘制时按屏幕可用高度 × 字号比例求灯珠 pitch，圆形灯珠 + 外发光 + 视口裁剪批量绘制。
 * 结果：字体、字号任意组合下点阵分辨率恒定约 34 行/字，笔画始终清晰。
 */
package com.shili.calendar.ui.marquee

import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.ceil
import kotlin.math.max

private const val OFF_SIZE = 120f      // 离屏渲染字号 px（决定约 34 行灯珠）
private const val STEP = 3             // 每 3×3 像素采样成一颗灯珠
private const val COV_T = 46f          // 平均覆盖率阈值（0-255），细笔画友好
private const val THICKEN = 1.2f       // 描边加粗半宽 px
private const val RAD_RATIO = 0.42f    // 圆形灯珠半径 / pitch

/** 列优先的二值点阵：colLits[c] 为该列所有点亮的行索引 */
data class LedMatrix(val cols: Int, val rows: Int, val colLits: Array<IntArray>)

/** 按指定系统字体把整行文字栅格化成高分辨率点阵 */
fun rasterizeLedText(line: String, typeface: Typeface): LedMatrix {
    val safe = line.ifEmpty { " " }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = OFF_SIZE
        this.typeface = typeface
        color = AndroidColor.WHITE
        textAlign = Paint.Align.LEFT
    }
    val fm = paint.fontMetrics
    val pad = ceil(OFF_SIZE * 0.26f).toInt()
    val w = max(16, ceil(paint.measureText(safe)).toInt() + pad * 2)
    val h = ceil(OFF_SIZE * 1.6f).toInt()
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
    canvas.drawText(safe, pad.toFloat(), baseline, paint)
    if (THICKEN > 0f) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = THICKEN * 2f
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawText(safe, pad.toFloat(), baseline, paint)
    }

    val cols = ceil(w / STEP.toFloat()).toInt()
    val rows = ceil(h / STEP.toFloat()).toInt()
    val lit = ByteArray(cols * rows)
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            var sum = 0
            var n = 0
            for (sy in 0 until STEP) {
                val py = r * STEP + sy
                if (py >= h) continue
                for (sx in 0 until STEP) {
                    val px = c * STEP + sx
                    if (px >= w) continue
                    sum += (bitmap.getPixel(px, py).ushr(24)) and 0xFF
                    n++
                }
            }
            if (n > 0 && sum / n >= COV_T) lit[r * cols + c] = 1
        }
    }
    bitmap.recycle()

    var minC = cols
    var maxC = -1
    var minR = rows
    var maxR = -1
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            if (lit[r * cols + c] == 1.toByte()) {
                if (c < minC) minC = c
                if (c > maxC) maxC = c
                if (r < minR) minR = r
                if (r > maxR) maxR = r
            }
        }
    }
    if (maxC < 0) return LedMatrix(1, 1, arrayOf(intArrayOf()))

    val nCols = maxC - minC + 1
    val nRows = maxR - minR + 1
    val colLits = Array(nCols) { c ->
        val list = mutableListOf<Int>()
        for (r in 0 until nRows) {
            if (lit[(r + minR) * cols + (c + minC)] == 1.toByte()) list.add(r)
        }
        list.toIntArray()
    }
    return LedMatrix(nCols, nRows, colLits)
}

/** 批量绘制圆形灯珠（外发光 + 实心核心），按视口裁剪列，避免逐格 drawCircle 开销 */
fun DrawScope.drawLedMatrix(
    matrix: LedMatrix,
    pitch: Float,
    color: Color,
    x0: Float,
    y0: Float,
    viewportWidth: Float
) {
    val c0 = max(0, (-x0 / pitch).toInt() - 1)
    val c1 = minOf(matrix.cols - 1, ((viewportWidth - x0) / pitch).toInt() + 1)
    if (c1 < c0) return
    val rad = max(1f, pitch * RAD_RATIO)
    val glowR = rad * 1.85f
    val glow = Path()
    val core = Path()
    for (c in c0..c1) {
        val cx = x0 + c * pitch + pitch * 0.5f
        val rows = matrix.colLits[c]
        for (r in rows) {
            val cy = y0 + r * pitch + pitch * 0.5f
            glow.addOval(Rect(cx - glowR, cy - glowR, cx + glowR, cy + glowR))
            core.addOval(Rect(cx - rad, cy - rad, cx + rad, cy + rad))
        }
    }
    drawPath(glow, color = color.copy(alpha = 0.20f))
    drawPath(core, color = color)
}

/** 字号 sp → 相对屏幕高度的显示比例（25%..100%），与参考 HTML 的 scale 滑块一致 */
fun ledScaleOf(fontSizeSp: Int, lineCount: Int = 1): Float =
    (fontSizeSp / 120f).coerceIn(0.25f, 1f) / sqrtLineCount(lineCount)

private fun sqrtLineCount(n: Int): Float {
    val c = n.coerceAtLeast(1)
    return if (c == 1) 1f else kotlin.math.sqrt(c.toFloat())
}

/** 计算灯珠间距：静态整句适配宽度，滚动保证视口约 3.5 字可见；字号只改变 pitch，不改变点阵分辨率 */
fun ledPitchOf(
    matrix: LedMatrix,
    scale: Float,
    charCount: Int,
    viewportW: Float,
    viewportH: Float,
    static: Boolean
): Float {
    val maxP = (viewportH * scale) / matrix.rows
    val fitW = (viewportW * 0.92f) / matrix.cols
    return if (static) {
        minOf(maxP, fitW)
    } else {
        val perChar = matrix.cols / charCount.coerceAtLeast(1).toFloat()
        // 至少保证视口约 3.5 字可见；字号越小可见字数越多，字号越大单字越大但不会只剩笔画
        val visibleChars = 3.5f + 3f * (1f - scale.coerceIn(0.25f, 1f))
        minOf(maxP, (viewportW * 0.9f) / (perChar * visibleChars))
    }.coerceAtLeast(1f)
}

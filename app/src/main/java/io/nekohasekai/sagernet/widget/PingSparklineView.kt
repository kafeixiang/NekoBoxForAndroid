package io.nekohasekai.sagernet.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.max

data class PingStats(
    val minMs: Double,
    val avgMs: Double,
    val maxMs: Double,
    val count: Int,
)

class PingSparklineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    companion object {
        const val MAX_SAMPLES = 30

        fun computeStats(samples: List<Double>): PingStats? {
            if (samples.isEmpty()) return null
            var minVal = Double.POSITIVE_INFINITY
            var maxVal = Double.NEGATIVE_INFINITY
            var sum = 0.0
            for (v in samples) {
                if (v < minVal) minVal = v
                if (v > maxVal) maxVal = v
                sum += v
            }
            return PingStats(
                minMs = minVal,
                avgMs = sum / samples.size,
                maxMs = maxVal,
                count = samples.size,
            )
        }
    }

    private val samples = ArrayDeque<Double>(MAX_SAMPLES)
    private val linePath = Path()
    private val fillPath = Path()

    private val accentColor: Int = run {
        val tv = TypedValue()
        if (context.theme.resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true)) {
            if (tv.resourceId != 0) ContextCompat.getColor(context, tv.resourceId) else tv.data
        } else {
            Color.parseColor("#2196F3")
        }
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = accentColor
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = accentColor
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * resources.displayMetrics.density
        color = Color.argb(40, 128, 128, 128)
    }

    fun addSample(latencyMs: Double): PingStats? {
        if (!latencyMs.isFinite() || latencyMs < 0.0) return computeStats(samples.toList())
        if (samples.size >= MAX_SAMPLES) {
            samples.removeFirst()
        }
        samples.addLast(latencyMs)
        invalidate()
        return computeStats(samples.toList())
    }

    fun clear() {
        samples.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val padX = 4f * resources.displayMetrics.density
        val padY = 6f * resources.displayMetrics.density
        val drawW = (w - padX * 2f).coerceAtLeast(1f)
        val drawH = (h - padY * 2f).coerceAtLeast(1f)

        // Subtle baseline & midpoint guides
        canvas.drawLine(padX, padY + drawH, w - padX, padY + drawH, gridPaint)
        canvas.drawLine(padX, padY + drawH / 2f, w - padX, padY + drawH / 2f, gridPaint)

        val count = samples.size
        if (count == 0) return

        var minVal = Double.POSITIVE_INFINITY
        var maxVal = Double.NEGATIVE_INFINITY
        for (v in samples) {
            if (v < minVal) minVal = v
            if (v > maxVal) maxVal = v
        }
        val span = max(maxVal - minVal, 5.0)
        val lower = (minVal - span * 0.15).coerceAtLeast(0.0)
        val upper = maxVal + span * 0.15
        val range = max(upper - lower, 1.0)

        val stepX = if (count > 1) drawW / (MAX_SAMPLES - 1).coerceAtLeast(count - 1) else 0f
        val startX = padX + (drawW - stepX * (count - 1))

        linePath.reset()
        fillPath.reset()

        var lastX = startX
        var lastY = padY + drawH / 2f
        samples.forEachIndexed { idx, value ->
            val x = if (count == 1) w - padX else startX + idx * stepX
            val ratio = ((value - lower) / range).toFloat().coerceIn(0f, 1f)
            val y = padY + drawH * (1f - ratio)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, padY + drawH)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
            lastY = y
        }

        if (count >= 2) {
            fillPath.lineTo(lastX, padY + drawH)
            fillPath.close()
            fillPaint.shader = LinearGradient(
                0f,
                padY,
                0f,
                padY + drawH,
                Color.argb(64, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                Color.argb(0, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                Shader.TileMode.CLAMP,
            )
            canvas.drawPath(fillPath, fillPaint)
            canvas.drawPath(linePath, linePaint)
        }

        canvas.drawCircle(lastX, lastY, 3.5f * resources.displayMetrics.density, dotPaint)
    }
}

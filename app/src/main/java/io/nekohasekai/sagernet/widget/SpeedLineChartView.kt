package io.nekohasekai.sagernet.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import io.nekohasekai.sagernet.ktx.dp2pxf

class SpeedLineChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val dataPoints = mutableListOf<Float>()
    private val linePath = Path()
    private val fillPath = Path()
    private var lastHeight = 0f

    var lineColor: Int = Color.parseColor("#EC407A")
        set(value) {
            field = value
            linePaint.color = value
            dotPaint.color = value
            haloPaint.color = ColorUtils.setAlphaComponent(value, 56)
            updateGradientShader()
            invalidate()
        }

    var baselineColor: Int = Color.parseColor("#16888888")
        set(value) {
            field = value
            baselinePaint.color = value
            invalidate()
        }

    private val baselinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp2pxf(1)
        color = baselineColor
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp2pxf(2)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = lineColor
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = lineColor
    }

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ColorUtils.setAlphaComponent(lineColor, 56)
    }

    private fun updateGradientShader() {
        if (lastHeight <= 0f) return
        fillPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            lastHeight,
            ColorUtils.setAlphaComponent(lineColor, 82),
            ColorUtils.setAlphaComponent(lineColor, 0),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        lastHeight = h.toFloat()
        updateGradientShader()
    }

    fun setData(points: List<Float>) {
        dataPoints.clear()
        dataPoints.addAll(points)
        invalidate()
    }

    fun addDataPoint(point: Float, maxPoints: Int = 30) {
        dataPoints.add(point)
        while (dataPoints.size > maxPoints) {
            dataPoints.removeAt(0)
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val padY = dp2pxf(4)
        val padRight = dp2pxf(5)
        val drawW = (w - padRight).coerceAtLeast(1f)
        val bottomY = h - padY
        val chartH = (bottomY - padY).coerceAtLeast(1f)

        // Subtle baseline
        canvas.drawLine(0f, bottomY, w, bottomY, baselinePaint)

        if (dataPoints.size < 2) return

        val rawMax = dataPoints.maxOrNull() ?: 0f
        if (rawMax <= 0.001f) {
            canvas.drawLine(0f, bottomY, drawW, bottomY, linePaint)
            return
        }

        val maxVal = rawMax * 1.18f
        val stepX = drawW / (dataPoints.size - 1).toFloat()

        val xs = FloatArray(dataPoints.size)
        val ys = FloatArray(dataPoints.size)
        for (i in dataPoints.indices) {
            xs[i] = i * stepX
            val norm = (dataPoints[i] / maxVal).coerceIn(0f, 1f)
            ys[i] = bottomY - chartH * norm
        }

        linePath.reset()
        fillPath.reset()
        linePath.moveTo(xs[0], ys[0])
        fillPath.moveTo(xs[0], ys[0])

        // Smooth cubic Bezier curve through midpoints
        for (i in 0 until dataPoints.size - 1) {
            val midX = (xs[i] + xs[i + 1]) / 2f
            linePath.cubicTo(midX, ys[i], midX, ys[i + 1], xs[i + 1], ys[i + 1])
            fillPath.cubicTo(midX, ys[i], midX, ys[i + 1], xs[i + 1], ys[i + 1])
        }

        fillPath.lineTo(xs.last(), bottomY)
        fillPath.lineTo(xs[0], bottomY)
        fillPath.close()

        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)

        // Live endpoint dot with soft halo when last point is active
        val lastX = xs.last()
        val lastY = ys.last()
        canvas.drawCircle(lastX, lastY, dp2pxf(5), haloPaint)
        canvas.drawCircle(lastX, lastY, dp2pxf(3), dotPaint)
    }
}

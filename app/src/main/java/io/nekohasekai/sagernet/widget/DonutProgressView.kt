package io.nekohasekai.sagernet.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import io.nekohasekai.sagernet.ktx.dp2pxf

class DonutProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private fun spToPx(sp: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, resources.displayMetrics)

    private val strokeWidth = dp2pxf(12)
    private val oval = RectF()

    private var uploadBytes: Long = 0L
    private var downloadBytes: Long = 0L
    private var centerLabel: String = "合计"
    private var centerValue: String = "0 B"

    var uploadColor: Int = Color.parseColor("#EC407A")
        set(value) {
            field = value
            uploadPaint.color = value
            invalidate()
        }

    var downloadColor: Int = Color.parseColor("#8E24AA")
        set(value) {
            field = value
            downloadPaint.color = value
            invalidate()
        }

    var trackColor: Int = Color.parseColor("#FCE4EC")
        set(value) {
            field = value
            trackPaint.color = value
            invalidate()
        }

    var labelColor: Int = Color.parseColor("#757575")
        set(value) {
            field = value
            labelPaint.color = value
            invalidate()
        }

    var valueColor: Int = Color.parseColor("#212121")
        set(value) {
            field = value
            valuePaint.color = value
            invalidate()
        }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@DonutProgressView.strokeWidth
        color = trackColor
        strokeCap = Paint.Cap.ROUND
    }

    private val uploadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@DonutProgressView.strokeWidth
        color = uploadColor
        strokeCap = Paint.Cap.ROUND
    }

    private val downloadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@DonutProgressView.strokeWidth
        color = downloadColor
        strokeCap = Paint.Cap.ROUND
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = spToPx(10f)
        color = labelColor
    }

    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = spToPx(11.5f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = valueColor
    }

    fun setTraffic(upload: Long, download: Long, totalFormatted: String? = null, label: String = "合计") {
        val up = maxOf(0L, upload)
        val down = maxOf(0L, download)
        val nextValue = totalFormatted ?: centerValue
        if (up != uploadBytes || down != downloadBytes || nextValue != centerValue || label != centerLabel) {
            uploadBytes = up
            downloadBytes = down
            centerLabel = label
            centerValue = nextValue
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val inset = strokeWidth / 2f + dp2pxf(2)
        val w = width.toFloat()
        val h = height.toFloat()
        val size = minOf(w - paddingLeft - paddingRight, h - paddingTop - paddingBottom)
        val left = (w - size) / 2f + inset
        val top = (h - size) / 2f + inset
        val right = left + size - inset * 2f
        val bottom = top + size - inset * 2f
        oval.set(left, top, right, bottom)

        // Track ring
        canvas.drawArc(oval, 0f, 360f, false, trackPaint)

        val total = uploadBytes.toDouble() + downloadBytes.toDouble()
        if (total > 0) {
            val rawUp = (uploadBytes.toDouble() / total * 360.0).toFloat()
            val rawDown = 360f - rawUp
            if (uploadBytes > 0 && downloadBytes > 0) {
                val gap = 14f
                val upSweep = (rawUp - gap).coerceAtLeast(8f)
                val downSweep = (rawDown - gap).coerceAtLeast(8f)
                canvas.drawArc(oval, -90f + gap / 2f, upSweep, false, uploadPaint)
                canvas.drawArc(oval, -90f + rawUp + gap / 2f, downSweep, false, downloadPaint)
            } else if (uploadBytes > 0) {
                canvas.drawArc(oval, -90f, 359.5f, false, uploadPaint)
            } else {
                canvas.drawArc(oval, -90f, 359.5f, false, downloadPaint)
            }
        }

        // Centered total text
        val cx = w / 2f
        val cy = h / 2f
        canvas.drawText(centerLabel, cx, cy - dp2pxf(3), labelPaint)
        canvas.drawText(centerValue, cx, cy + dp2pxf(11), valuePaint)
    }
}

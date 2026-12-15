package com.hasib.guide.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.hasib.guide.R

/** Decorative bottom wave footer with light/dark theme colors. */
class WaveFooterView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val light = ContextCompat.getColor(context, R.color.wave_light)
        val start = ContextCompat.getColor(context, R.color.wave_start)
        val end = ContextCompat.getColor(context, R.color.wave_end)

        paint.shader = null
        paint.color = light
        canvas.drawPath(
            Path().apply {
                moveTo(0f, h * 0.25f)
                cubicTo(w * 0.25f, 0f, w * 0.45f, h, w, h * 0.15f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            },
            paint
        )
        paint.shader = LinearGradient(0f, 0f, w, h, start, end, Shader.TileMode.CLAMP)
        canvas.drawPath(
            Path().apply {
                moveTo(0f, h * 0.5f)
                cubicTo(w * 0.3f, h * 0.25f, w * 0.55f, h * 1.15f, w, h * 0.45f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            },
            paint
        )
        paint.shader = null
    }
}

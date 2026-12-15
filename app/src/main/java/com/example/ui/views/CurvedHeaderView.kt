package com.hasib.guide.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.hasib.guide.R

/**
 * Purple-indigo curved top banner with subtle layered waves and dot matrix accent.
 */
class CurvedHeaderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val startColor = ContextCompat.getColor(context, R.color.home_header_start)
        val endColor = ContextCompat.getColor(context, R.color.home_header_end)

        paint.shader = LinearGradient(0f, 0f, w, h, startColor, endColor, Shader.TileMode.CLAMP)
        paint.style = Paint.Style.FILL
        path.reset()
        path.moveTo(0f, 0f)
        path.lineTo(w, 0f)
        path.lineTo(w, h * 0.80f)
        path.cubicTo(
            w * 0.72f,
            h * 0.68f,
            w * 0.34f,
            h * 1.06f,
            0f,
            h * 0.86f
        )
        path.close()
        canvas.drawPath(path, paint)

        // Soft glossy overlay wave
        paint.shader = null
        paint.color = Color.argb(26, 255, 255, 255)
        path.reset()
        path.moveTo(w * 0.35f, 0f)
        path.lineTo(w, 0f)
        path.lineTo(w, h * 0.78f)
        path.cubicTo(
            w * 0.76f,
            h * 0.62f,
            w * 0.52f,
            h * 0.35f,
            w * 0.35f,
            0f
        )
        path.close()
        canvas.drawPath(path, paint)

        // Subtle decorative dots on top-right
        paint.color = Color.argb(40, 255, 255, 255)
        val dotSpacing = h * 0.11f
        val startX = w - dotSpacing * 5.2f
        val startY = h * 0.16f
        val radius = dotSpacing * 0.18f
        for (row in 0 until 5) {
            for (col in 0 until 5) {
                canvas.drawCircle(
                    startX + col * dotSpacing,
                    startY + row * dotSpacing,
                    radius,
                    paint
                )
            }
        }
    }
}

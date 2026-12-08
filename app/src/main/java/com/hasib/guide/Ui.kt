package com.hasib.guide

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources

val INK = 0xFF0F172A.toInt()
val MUTED = 0xFF64748B.toInt()
val BG = 0xFFF8FAFC.toInt()
val LINE = 0xFFE2E8F0.toInt()
val GREEN = 0xFF10B981.toInt()
val AMBER = 0xFFD97706.toInt()
val RED = 0xFFEF4444.toInt()
val BLUE = 0xFF0B5ED7.toInt()

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.shape(color: Int, radius: Int, stroke: Int = 0, strokeWidth: Int = 1) = GradientDrawable().apply {
    setColor(color); cornerRadius = dp(radius).toFloat(); if (stroke != 0) setStroke(dp(strokeWidth), stroke)
}

fun Context.label(text: String, size: Float, color: Int, bold: Boolean) = TextView(this).also {
    it.text = text; it.textSize = size; it.setTextColor(color); if (bold) it.setTypeface(Typeface.DEFAULT_BOLD)
}

fun Context.icon(res: Int, color: Int) = ImageView(this).also { it.setImageResource(res); it.setColorFilter(color) }

fun Context.iconButton(res: Int, color: Int, description: String, onClick: () -> Unit) = icon(res, color).also {
    it.contentDescription = description
    it.setPadding(dp(9), dp(9), dp(9), dp(9))
    it.layoutParams = android.widget.LinearLayout.LayoutParams(dp(42), dp(42))
    it.setOnClickListener { onClick() }
}

/** Home page-এর বিষয় কার্ড। ডিজাইন 490 x 270 এককে আঁকা, স্ক্রিন অনুযায়ী স্কেল হয়। */
class SubjectCard(context: Context, private val name: String, private val sub: String,
                  iconRes: Int, private val light: Int, private val dark: Int) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyph = AppCompatResources.getDrawable(context, iconRes)!!.mutate().apply { setTint(Color.WHITE) }
    private val arrow = AppCompatResources.getDrawable(context, R.drawable.ic_arrow)!!.mutate().apply { setTint(Color.WHITE) }

    init { contentDescription = "$name, $sub"; isClickable = true; isFocusable = true }

    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w); setMeasuredDimension(width, width * 285 / 490)
    }

    override fun drawableStateChanged() { super.drawableStateChanged(); alpha = if (isPressed) 0.75f else 1f }

    private fun grad(x0: Float, y0: Float, x1: Float, y1: Float, a: Int, b: Int) {
        p.shader = LinearGradient(x0, y0, x1, y1, a, b, Shader.TileMode.CLAMP)
    }

    override fun onDraw(c: Canvas) {
        val k = width / 490f
        c.save(); c.scale(k, k)
        val card = RectF(2f, 2f, 488f, 272f)
        // ছায়া
        p.shader = null; p.style = Paint.Style.FILL
        for (i in 1..5) { p.color = Color.argb(10, 30, 64, 120); c.drawRoundRect(RectF(2f, 4f + i * 2, 488f, 272f + i * 2), 42f, 42f, p) }
        val clip = Path().apply { addRoundRect(card, 42f, 42f, Path.Direction.CW) }
        c.save(); c.clipPath(clip)
        p.color = Color.WHITE; c.drawRect(card, p)
        grad(120f, 0f, 490f, 270f, Color.WHITE, (light and 0x00FFFFFF) or 0x16000000); c.drawRect(card, p)
        // উপরের-বাম বাঁকা রঙিন অংশ
        p.shader = null; p.color = (light and 0x00FFFFFF) or 0x55000000
        c.drawPath(Path().apply { moveTo(0f, 0f); lineTo(260f, 0f); cubicTo(130f, 10f, 48f, 60f, 34f, 270f); lineTo(0f, 270f); close() }, p)
        grad(0f, 0f, 90f, 230f, dark, light)
        c.drawPath(Path().apply { moveTo(0f, 0f); lineTo(190f, 0f); cubicTo(80f, 10f, 18f, 70f, 16f, 250f); lineTo(0f, 270f); close() }, p)
        // নিচের ঢেউ
        p.shader = null; p.color = (light and 0x00FFFFFF) or 0x55000000
        c.drawPath(Path().apply { moveTo(40f, 272f); cubicTo(170f, 215f, 260f, 285f, 370f, 220f); cubicTo(420f, 192f, 455f, 215f, 490f, 170f); lineTo(490f, 272f); close() }, p)
        grad(120f, 270f, 490f, 200f, light, dark)
        c.drawPath(Path().apply { moveTo(90f, 272f); cubicTo(220f, 240f, 280f, 295f, 390f, 242f); cubicTo(430f, 224f, 462f, 238f, 490f, 205f); lineTo(490f, 272f); close() }, p)
        c.restore()
        // আইকন বৃত্ত
        p.shader = null; p.color = Color.argb(35, 0, 0, 0); c.drawCircle(95f, 143f, 70f, p)
        grad(40f, 80f, 150f, 200f, light, dark); c.drawCircle(92f, 137f, 69f, p)
        glyph.setBounds(52, 97, 132, 177); glyph.draw(c)
        p.shader = null; p.color = (dark and 0x00FFFFFF) or 0x66000000; c.drawRect(180f, 72f, 183f, 212f, p)
        // লেখা
        text(c, name, 202f, 124f, 50f, 274f, dark)
        text(c, sub, 202f, 188f, 33f, 192f, 0xFF0B1B4D.toInt())
        // তীর বাটন
        grad(405f, 135f, 475f, 205f, light, dark); c.drawCircle(440f, 173f, 36f, p)
        arrow.setBounds(416, 149, 464, 197); arrow.draw(c)
        c.restore()
    }

    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, max: Float, color: Int) {
        p.shader = null; p.color = color; p.typeface = Typeface.DEFAULT_BOLD; p.textSize = size
        val w = p.measureText(s); if (w > max) p.textSize = size * max / w
        c.drawText(s, x, y, p)
    }
}

/** ফাঁকা ঘরের বই + টুপি অলংকরণ */
class BooksArt(context: Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onMeasure(w: Int, h: Int) {
        val width = MeasureSpec.getSize(w); setMeasuredDimension(width, width * 285 / 490)
    }
    override fun onDraw(c: Canvas) {
        val k = width / 490f
        c.save(); c.scale(k, k)
        for (i in 0..2) {
            val top = 150f + i * 40
            p.color = 0xFF9CC3F5.toInt(); c.drawRoundRect(RectF(145f - i * 8, top, 385f + i * 8, top + 34), 10f, 10f, p)
            p.color = Color.WHITE; c.drawRect(170f, top + 9, 385f + i * 8, top + 25, p)
        }
        p.color = 0xFF6FA8EE.toInt()
        c.drawRoundRect(RectF(212f, 80f, 318f, 142f), 18f, 18f, p)
        c.drawPath(Path().apply { moveTo(265f, 25f); lineTo(390f, 70f); lineTo(265f, 115f); lineTo(140f, 70f); close() }, p)
        c.drawRect(368f, 72f, 376f, 132f, p); c.drawCircle(372f, 135f, 10f, p)
        p.color = 0xFFC4DCF9.toInt()
        c.drawOval(RectF(62f, 150f, 108f, 250f), p); c.drawOval(RectF(98f, 195f, 138f, 270f), p)
        c.restore()
    }
}

/** নিচের নীল ঢেউ */
class WaveFooter(context: Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        p.color = 0xFFBBD8FB.toInt()
        c.drawPath(Path().apply { moveTo(0f, h * .25f); cubicTo(w * .25f, 0f, w * .45f, h, w, h * .15f); lineTo(w, h); lineTo(0f, h); close() }, p)
        p.shader = LinearGradient(0f, 0f, w, h, 0xFF2F8CF0.toInt(), 0xFF0847B8.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(Path().apply { moveTo(0f, h * .5f); cubicTo(w * .3f, h * .25f, w * .55f, h * 1.15f, w, h * .45f); lineTo(w, h); lineTo(0f, h); close() }, p)
        p.shader = null
    }
}

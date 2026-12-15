package com.hasib.guide.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.view.View
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.res.ResourcesCompat
import com.hasib.guide.R

/**
 * 3D elevated jewel-tone card exclusively for Main Page categories.
 * Each card renders a distinct vibrant 3D gradient face, extruded bottom depth lip,
 * glossy top specular rim, floating 3D icon podium, frosted pill tag, multi-line
 * StaticLayout title, and 3D glossy arrow button.
 */
class CategoryCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    data class Palette3D(
        val topColor: Int,
        val bottomColor: Int,
        val depthColor: Int,
        val glowColor: Int
    )

    companion object {
        val PALETTES: List<Palette3D> = listOf(
            // 0: Electric Royal Blue
            Palette3D(0xFF3B82F6.toInt(), 0xFF1D4ED8.toInt(), 0xFF1E3A8A.toInt(), 0xFF93C5FD.toInt()),
            // 1: Emerald Teal
            Palette3D(0xFF10B981.toInt(), 0xFF047857.toInt(), 0xFF064E3B.toInt(), 0xFF6EE7B7.toInt()),
            // 2: Sunset Amber Tangerine
            Palette3D(0xFFFF9F0A.toInt(), 0xFFEA580C.toInt(), 0xFF9A3412.toInt(), 0xFFFDE68A.toInt()),
            // 3: Vivid Orchid Violet
            Palette3D(0xFFA855F7.toInt(), 0xFF6D28D9.toInt(), 0xFF4C1D95.toInt(), 0xFFDDD6FE.toInt()),
            // 4: Deep Ocean Cyan
            Palette3D(0xFF06B6D4.toInt(), 0xFF0E7490.toInt(), 0xFF164E63.toInt(), 0xFFA5F3FC.toInt()),
            // 5: Cobalt Sky Azure
            Palette3D(0xFF0EA5E9.toInt(), 0xFF0369A1.toInt(), 0xFF0C4A6E.toInt(), 0xFFBAE6FD.toInt()),
            // 6: Rose Ruby Magenta
            Palette3D(0xFFF43F5E.toInt(), 0xFFBE123C.toInt(), 0xFF881337.toInt(), 0xFFFECDD3.toInt()),
            // 7: Fresh Jade Leaf
            Palette3D(0xFF22C55E.toInt(), 0xFF15803D.toInt(), 0xFF14532D.toInt(), 0xFFBBF7D0.toInt()),
            // 8: Cosmic Indigo
            Palette3D(0xFF6366F1.toInt(), 0xFF3730A3.toInt(), 0xFF1E1B4B.toInt(), 0xFFC7D2FE.toInt()),
            // 9: Coral Flame
            Palette3D(0xFFFB7185.toInt(), 0xFFE11D48.toInt(), 0xFF9F1239.toInt(), 0xFFFECDD3.toInt()),
            // 10: Golden Honey
            Palette3D(0xFFF59E0B.toInt(), 0xFFB45309.toInt(), 0xFF78350F.toInt(), 0xFFFDE68A.toInt()),
            // 11: Turquoise Mint
            Palette3D(0xFF14B8A6.toInt(), 0xFF0F766E.toInt(), 0xFF134E4A.toInt(), 0xFF99F6E4.toInt())
        )

        fun paletteFor(index: Int): Palette3D =
            PALETTES[((index % PALETTES.size) + PALETTES.size) % PALETTES.size]
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val customTypeface: Typeface =
        ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.DEFAULT_BOLD
    private val titleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = customTypeface
        isFakeBoldText = true
        color = Color.WHITE
        setShadowLayer(4f, 0f, 2f, Color.argb(70, 0, 0, 0))
    }

    private var tagText: String = ""
    private var title: String = ""
    private var subtitle: String = ""
    private var palette: Palette3D = PALETTES[0]
    private var glyph: Drawable? = null
    private val arrow: Drawable =
        AppCompatResources.getDrawable(context, R.drawable.ic_arrow)!!.mutate().apply {
            setTint(Color.WHITE)
        }

    init {
        isClickable = true
        isFocusable = true
    }

    fun bind(
        tag: String,
        name: String,
        sub: String,
        @DrawableRes iconRes: Int,
        paletteIndex: Int
    ) {
        tagText = tag
        title = name
        subtitle = sub
        palette = paletteFor(paletteIndex)
        glyph = AppCompatResources.getDrawable(context, iconRes)?.mutate()?.apply {
            setTint(Color.WHITE)
        }
        contentDescription = "$tag, $name, $sub"
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, w * 316 / 490)
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        scaleX = if (isPressed) 0.97f else 1f
        scaleY = if (isPressed) 0.97f else 1f
        alpha = if (isPressed) 0.92f else 1f
    }

    private fun grad(x0: Float, y0: Float, x1: Float, y1: Float, a: Int, b: Int) {
        paint.color = Color.WHITE
        paint.shader = LinearGradient(x0, y0, x1, y1, a, b, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0) return
        val k = width / 490f
        canvas.save()
        canvas.scale(k, k)

        val pressOffset = if (isPressed) 4f else 0f

        // 1. Soft Ambient Shadow
        paint.shader = null
        paint.style = Paint.Style.FILL
        for (i in 1..3) {
            paint.color = Color.argb(14, 15, 23, 42)
            canvas.drawRoundRect(
                RectF(10f, 18f + i * 3f, 480f, 294f + i * 3.5f),
                38f,
                38f,
                paint
            )
        }

        // 2. 3D Extruded Bottom Lip / Depth Slab
        paint.shader = null
        paint.color = palette.depthColor
        canvas.drawRoundRect(RectF(6f, 16f, 484f, 296f), 38f, 38f, paint)

        // Highlight side edge of depth lip for subtle metallic 3D bevel
        paint.color = Color.argb(38, 255, 255, 255)
        canvas.drawRoundRect(RectF(6f, 16f, 484f, 293f), 38f, 38f, paint)
        paint.color = palette.depthColor
        canvas.drawRoundRect(RectF(6f, 16f, 484f, 291f), 38f, 38f, paint)

        // 3. Elevated Card Face
        val card = RectF(6f, 4f + pressOffset, 484f, 282f + pressOffset)
        val clip = Path().apply { addRoundRect(card, 38f, 38f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        // Vibrant 3D Diagonal Base Gradient
        grad(card.left, card.top, card.right, card.bottom, palette.topColor, palette.bottomColor)
        canvas.drawRect(card, paint)

        // Decorative 3D Translucent Orbs / Glass Geometry
        paint.color = Color.WHITE
        paint.shader = RadialGradient(
            420f, 30f + pressOffset, 180f,
            Color.argb(72, 255, 255, 255),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(420f, 30f + pressOffset, 180f, paint)

        paint.shader = null
        paint.color = Color.argb(36, 255, 255, 255)
        canvas.drawCircle(448f, 260f + pressOffset, 96f, paint)
        paint.color = Color.argb(22, 0, 0, 0)
        canvas.drawCircle(76f, 285f + pressOffset, 110f, paint)

        // Glossy Diagonal Sheen Overlay
        val sheen = Path().apply {
            moveTo(0f, 0f)
            lineTo(285f, 0f)
            lineTo(155f, 290f)
            lineTo(0f, 290f)
            close()
        }
        paint.color = Color.WHITE
        paint.shader = LinearGradient(
            0f, 0f, 220f, 240f,
            Color.argb(56, 255, 255, 255),
            Color.argb(0, 255, 255, 255),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(sheen, paint)

        // Inner Top & Left 3D Specular Bevel Rim
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.argb(95, 255, 255, 255)
        canvas.drawRoundRect(
            RectF(card.left + 1.5f, card.top + 1.5f, card.right - 1.5f, card.bottom - 1.5f),
            37f,
            37f,
            paint
        )
        paint.style = Paint.Style.FILL
        canvas.restore()

        // 4. Floating 3D Icon Podium (Left)
        val cx = 84f
        val cy = 143f + pressOffset
        // Drop shadow under 3D icon orb
        paint.shader = null
        paint.color = Color.argb(70, 0, 0, 0)
        canvas.drawCircle(cx + 2f, cy + 8f, 54f, paint)

        // Outer translucent 3D frosted ring
        paint.color = Color.argb(60, 255, 255, 255)
        canvas.drawCircle(cx, cy, 56f, paint)

        // Inner 3D Sphere Gradient (alpha cleanly 255)
        grad(cx - 42f, cy - 46f, cx + 46f, cy + 48f, palette.glowColor, palette.depthColor)
        canvas.drawCircle(cx, cy, 48f, paint)

        // Top specular rim on icon orb
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f
        paint.color = Color.argb(140, 255, 255, 255)
        canvas.drawCircle(cx, cy, 47f, paint)
        paint.style = Paint.Style.FILL

        // Gloss crescent highlight top-left of icon orb
        paint.color = Color.argb(72, 255, 255, 255)
        canvas.drawOval(RectF(cx - 28f, cy - 41f, cx + 18f, cy - 17f), paint)

        val gLeft = (cx - 26f).toInt()
        val gTop = (cy - 26f).toInt()
        val gRight = (cx + 26f).toInt()
        val gBottom = (cy + 26f).toInt()
        glyph?.setBounds(gLeft, gTop, gRight, gBottom)
        glyph?.draw(canvas)

        // 5. Right-Side Text Stack
        val textLeft = 156f
        val topTagY = 30f + pressOffset

        // Frosted Pill Tag
        if (tagText.isNotBlank()) {
            paint.shader = null
            paint.typeface = customTypeface
            paint.isFakeBoldText = true
            paint.textSize = 23f
            val tagW = minOf(paint.measureText(tagText) + 28f, 290f)
            val pillRect = RectF(textLeft, topTagY, textLeft + tagW, topTagY + 38f)
            paint.color = Color.argb(56, 255, 255, 255)
            canvas.drawRoundRect(pillRect, 19f, 19f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.4f
            paint.color = Color.argb(100, 255, 255, 255)
            canvas.drawRoundRect(pillRect, 19f, 19f, paint)
            paint.style = Paint.Style.FILL

            paint.color = Color.WHITE
            val textWidth = paint.measureText(tagText)
            if (textWidth > tagW - 22f && textWidth > 0f) {
                paint.textSize = 23f * (tagW - 22f) / textWidth
            }
            val fm = paint.fontMetrics
            val baseline = pillRect.centerY() - (fm.ascent + fm.descent) / 2f
            canvas.drawText(tagText, textLeft + 14f, baseline, paint)
        }

        // Multi-line StaticLayout Title (zero overlap with left orb or bottom arrow)
        val availWidth = (466f - textLeft).toInt().coerceAtLeast(120)
        val titleSize = when {
            title.length > 26 -> 30f
            title.length > 18 -> 33f
            else -> 36f
        }
        titleTextPaint.textSize = titleSize
        val staticLayout = StaticLayout.Builder.obtain(
            title, 0, title.length, titleTextPaint, availWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .setLineSpacing(2f, 1.0f)
            .build()

        canvas.save()
        val titleTop = 82f + pressOffset + ((96f - staticLayout.height).coerceAtLeast(0f) / 2f)
        canvas.translate(textLeft, titleTop)
        staticLayout.draw(canvas)
        canvas.restore()

        // Bottom Subtitle
        paint.shader = null
        paint.color = Color.argb(230, 255, 255, 255)
        paint.typeface = customTypeface
        paint.isFakeBoldText = false
        paint.textSize = 25f
        val maxSubW = 240f
        val subMeasured = paint.measureText(subtitle)
        if (subMeasured > maxSubW && subMeasured > 0f) {
            paint.textSize = 25f * maxSubW / subMeasured
        }
        canvas.drawText(subtitle, textLeft, 240f + pressOffset, paint)

        // 6. 3D Glossy Arrow Sphere (Bottom-Right)
        val ax = 434f
        val ay = 232f + pressOffset
        paint.shader = null
        paint.color = Color.argb(65, 0, 0, 0)
        canvas.drawCircle(ax + 1f, ay + 4f, 29f, paint)
        paint.color = Color.argb(72, 255, 255, 255)
        canvas.drawCircle(ax, ay, 29f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.argb(145, 255, 255, 255)
        canvas.drawCircle(ax, ay, 28f, paint)
        paint.style = Paint.Style.FILL

        arrow.setBounds((ax - 14).toInt(), (ay - 14).toInt(), (ax + 14).toInt(), (ay + 14).toInt())
        arrow.draw(canvas)

        canvas.restore()
    }
}

package com.hasib.guide.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.View
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.withTranslation
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter

/**
 * Clean minimal subject card matching the white rounded square-badge layout:
 * top-left vivid rounded icon badge, bold Bangla subject title, and bottom doc icon + PDF count.
 */
class SubjectCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val customTypeface = ResourcesCompat.getFont(context, R.font.hind_siliguri)

    private val surfaceColor = ContextCompat.getColor(context, R.color.md_theme_surface)
    private val strokeColor = ContextCompat.getColor(context, R.color.md_theme_outline)
    private val titleColor = ContextCompat.getColor(context, R.color.md_theme_onSurface)
    private val metaColor = ContextCompat.getColor(context, R.color.md_theme_onSurfaceVariant)

    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = titleColor
        typeface = customTypeface ?: Typeface.DEFAULT_BOLD
        isFakeBoldText = true
    }

    private var title: String = ""
    private var subtitle: String = ""
    private var pdfCount: Int = 0
    private var badgeColor: Int = ContextCompat.getColor(context, R.color.subject_box_royal)
    private var bookIcon: Drawable? = AppCompatResources.getDrawable(context, R.drawable.ic_book_outline)?.mutate()
    private var docIcon: Drawable? = AppCompatResources.getDrawable(context, R.drawable.ic_doc_outline)?.mutate()?.apply {
        setTint(metaColor)
    }

    init {
        isClickable = true
        isFocusable = true
    }

    fun bind(
        subjectKey: String,
        name: String,
        sub: String,
        pdfCount: Int,
        @DrawableRes iconRes: Int,
        @ColorRes lightRes: Int,
        @ColorRes darkRes: Int,
        variant: Int = 0
    ) {
        title = name
        subtitle = sub
        this.pdfCount = pdfCount
        badgeColor = ContextCompat.getColor(context, badgeColorResFor(subjectKey, variant))
        if (bookIcon == null) {
            bookIcon = AppCompatResources.getDrawable(context, iconRes)?.mutate()?.apply {
                setTint(Color.WHITE)
            }
        }
        val countText = context.getString(
            R.string.subject_pdf_count_format,
            BengaliFormatter.digits(pdfCount)
        )
        contentDescription = "$name, $countText"
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, w * 376 / 480)
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        alpha = if (isPressed) 0.85f else 1f
    }

    override fun onDraw(canvas: Canvas) {
        if (width <= 0) return
        val k = width / 480f
        canvas.save()
        canvas.scale(k, k)

        val card = RectF(8f, 6f, 472f, 362f)

        // Subtle soft neutral drop shadow
        paint.shader = null
        paint.style = Paint.Style.FILL
        for (i in 1..3) {
            paint.color = Color.argb(11 - i * 3, 15, 23, 42)
            canvas.drawRoundRect(
                RectF(8f, 8f + i * 3f, 472f, 362f + i * 3f),
                40f,
                40f,
                paint
            )
        }

        // Clean white surface card with subtle border
        paint.color = surfaceColor
        canvas.drawRoundRect(card, 40f, 40f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = strokeColor
        canvas.drawRoundRect(card, 40f, 40f, paint)

        // Top-left solid colored rounded square + crisp white open book icon
        paint.style = Paint.Style.FILL
        paint.color = badgeColor
        val badgeRect = RectF(42f, 38f, 158f, 154f)
        canvas.drawRoundRect(badgeRect, 34f, 34f, paint)
        bookIcon?.setBounds(70, 66, 130, 126)
        bookIcon?.draw(canvas)

        // Bold Bangla subject title in the middle
        drawMultilineTitle(canvas, title, x = 42f, topY = 182f, boxHeight = 96f, maxWidth = 398)

        // Bottom metadata row: small doc outline icon + dynamic PDF count
        docIcon?.setBounds(42, 286, 74, 318)
        docIcon?.draw(canvas)

        paint.style = Paint.Style.FILL
        paint.color = metaColor
        paint.typeface = customTypeface ?: Typeface.DEFAULT
        paint.isFakeBoldText = false
        paint.textSize = 31f
        val countLabel = context.getString(
            R.string.subject_pdf_count_format,
            BengaliFormatter.digits(pdfCount)
        )
        val textBaseline = 302f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(countLabel, 84f, textBaseline, paint)

        canvas.restore()
    }

    private fun drawMultilineTitle(
        canvas: Canvas,
        text: String,
        x: Float,
        topY: Float,
        boxHeight: Float,
        maxWidth: Int
    ) {
        if (text.isBlank()) return
        var size = 41f
        var layout = buildStaticLayout(text, size, maxWidth)
        if (layout.lineCount > 1) {
            size = 36f
            layout = buildStaticLayout(text, size, maxWidth)
        }
        val yOffset = topY + ((boxHeight - layout.height) / 2f).coerceAtLeast(0f)
        canvas.withTranslation(x, yOffset) {
            layout.draw(this)
        }
    }

    private fun buildStaticLayout(text: String, textSizePx: Float, widthPx: Int): StaticLayout {
        titlePaint.textSize = textSizePx
        return StaticLayout.Builder.obtain(text, 0, text.length, titlePaint, widthPx)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.05f)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    companion object {
        private val ORDERED_BADGE_COLORS = listOf(
            R.color.subject_box_pink,
            R.color.subject_box_royal,
            R.color.subject_box_teal,
            R.color.subject_box_coral,
            R.color.subject_box_azure,
            R.color.subject_box_violet,
            R.color.subject_box_emerald,
            R.color.subject_box_amber,
            R.color.subject_box_crimson,
            R.color.subject_box_indigo,
            R.color.subject_box_sky,
            R.color.subject_box_lime,
            R.color.subject_box_orange
        )

        private val KEYED_BADGE_COLORS = mapOf(
            "বাংলা ১ম পত্র" to R.color.subject_box_crimson,
            "বাংলা ২য় পত্র" to R.color.subject_box_indigo,
            "ইংরেজি ১ম পত্র" to R.color.subject_box_sky,
            "ইংরেজি ২য় পত্র" to R.color.subject_box_lime,
            "আইসিটি" to R.color.subject_box_orange,
            "পদার্থবিজ্ঞান ১ম পত্র" to R.color.subject_box_emerald,
            "পদার্থবিজ্ঞান ২য় পত্র" to R.color.subject_box_amber,
            "রসায়ন ১ম পত্র" to R.color.subject_box_azure,
            "রসায়ন ২য় পত্র" to R.color.subject_box_violet,
            "জীববিজ্ঞান ১ম পত্র" to R.color.subject_box_teal,
            "জীববিজ্ঞান ২য় পত্র" to R.color.subject_box_coral,
            "উচ্চতর গণিত ১ম পত্র" to R.color.subject_box_pink,
            "উচ্চতর গণিত ২য় পত্র" to R.color.subject_box_royal
        )

        fun badgeColorResFor(subjectKey: String, variant: Int): Int =
            KEYED_BADGE_COLORS[subjectKey]
                ?: ORDERED_BADGE_COLORS[((variant % ORDERED_BADGE_COLORS.size) + ORDERED_BADGE_COLORS.size) % ORDERED_BADGE_COLORS.size]
    }
}

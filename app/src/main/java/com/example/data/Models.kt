package com.hasib.guide.data

import android.graphics.Bitmap
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AppCompatDelegate
import com.hasib.guide.R

enum class MainTab {
    HOME,
    OFFLINE,
    NOTES,
    SETTINGS
}

enum class ThemeMode(val key: String, val nightMode: Int) {
    SYSTEM("system", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    LIGHT("light", AppCompatDelegate.MODE_NIGHT_NO),
    DARK("dark", AppCompatDelegate.MODE_NIGHT_YES);

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class PdfItem(
    val index: Int,
    val title: String,
    val link: String,
    val done: Boolean,
    val fav: Boolean,
    val sizeBytes: Long = 0L
)

data class SubjectData(
    val name: String,
    val notes: String,
    val pdfs: List<PdfItem>
)

data class CategoryMeta(
    val key: String,
    val tag: String,
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val iconKey: String,
    val paletteIndex: Int,
    val custom: Boolean = false
)

data class SubjectCardMeta(
    val key: String,
    val name: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val iconKey: String,
    @ColorRes val lightColorRes: Int,
    @ColorRes val darkColorRes: Int,
    val paletteIndex: Int,
    val custom: Boolean = false
)

object CardVisualCatalog {
    private val iconMap = mapOf(
        "book" to R.drawable.ic_book,
        "doc_check" to R.drawable.ic_doc_check,
        "books_stack" to R.drawable.ic_books_stack,
        "crown_doc" to R.drawable.ic_crown_doc,
        "edit_note" to R.drawable.ic_edit_note,
        "presentation" to R.drawable.ic_presentation,
        "group" to R.drawable.ic_group,
        "refresh" to R.drawable.ic_refresh,
        "globe" to R.drawable.ic_globe,
        "chart" to R.drawable.ic_chart,
        "flask" to R.drawable.ic_flask,
        "dna" to R.drawable.ic_dna,
        "math" to R.drawable.ic_math
    )

    val subjectColorPairs: List<Pair<Int, Int>> = listOf(
        R.color.subject_bangla_light to R.color.subject_bangla_dark,
        R.color.subject_english_light to R.color.subject_english_dark,
        R.color.subject_ict_light to R.color.subject_ict_dark,
        R.color.subject_physics_light to R.color.subject_physics_dark,
        R.color.subject_chemistry_light to R.color.subject_chemistry_dark,
        R.color.subject_biology_light to R.color.subject_biology_dark,
        R.color.subject_math_light to R.color.subject_math_dark
    )

    fun iconResFor(iconKey: String): Int = iconMap[iconKey] ?: R.drawable.ic_book

    fun subjectColorPair(paletteIndex: Int): Pair<Int, Int> =
        subjectColorPairs[((paletteIndex % subjectColorPairs.size) + subjectColorPairs.size) % subjectColorPairs.size]
}

data class OfflinePdfEntry(
    val categoryKey: String,
    val categoryTitle: String,
    val subjectKey: String,
    val subjectTitle: String,
    val pdf: PdfItem,
    val fileSizeBytes: Long,
    val lastModifiedMs: Long,
    val pageCount: Int? = null
)

data class PdfThumbnailResult(
    val bitmap: Bitmap?,
    val pageCount: Int?
)

data class RemotePdfMeta(
    val title: String?,
    val sizeBytes: Long
)

data class DownloadProgressInfo(
    val link: String,
    val title: String,
    val percent: Int,
    val downloadedBytes: Long,
    val totalBytes: Long
)

data class DownloadEvent(
    val link: String,
    val title: String,
    val success: Boolean,
    val cancelled: Boolean = false,
    val noInternet: Boolean = false
)

object BengaliFormatter {
    fun digits(n: Int): String = digits(n.toString())

    fun digits(text: String): String = text.map {
        if (it in '0'..'9') ('০' + (it - '0')) else it
    }.joinToString("")

    fun formatMb(bytes: Long, decimals: Int = 1): String {
        val mb = bytes / 1_048_576.0
        return digits(String.format(java.util.Locale.US, "%.${decimals}f", mb))
    }
}

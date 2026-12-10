package com.hasib.guide.ui.adapters

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.data.DownloadProgressInfo
import com.hasib.guide.data.PdfItem
import com.hasib.guide.data.PdfThumbnailResult
import com.hasib.guide.databinding.ItemPdfCardBinding

data class PdfCardUi(
    val pdf: PdfItem,
    val isOffline: Boolean,
    val isValidLink: Boolean,
    val downloadInfo: DownloadProgressInfo?,
    val fileSizeBytes: Long,
    val lastModifiedMs: Long,
    val breadcrumb: String?,
    val thumbnail: PdfThumbnailResult?,
    val showMoreButton: Boolean = false
)

class PdfAdapter(
    private val onReadClick: (PdfCardUi) -> Unit,
    private val onBookmarkClick: (PdfCardUi) -> Unit,
    private val onMoreClick: (View, PdfCardUi) -> Unit,
    private val onNeedThumbnail: (String) -> Unit
) : ListAdapter<PdfCardUi, PdfAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemPdfCardBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val b = holder.binding
        val ctx = holder.itemView.context

        b.pdfTitle.text = item.pdf.title

        // Thumbnail: never apply imageTintList on the ImageView itself so PDF cover bitmaps stay crisp and untinted
        ImageViewCompat.setImageTintList(b.pdfThumb, null)
        b.pdfThumb.clearColorFilter()

        val thumbBitmap = item.thumbnail?.bitmap
        if (thumbBitmap != null) {
            b.pdfThumb.setPadding(0, 0, 0, 0)
            b.pdfThumb.scaleType = ImageView.ScaleType.CENTER_CROP
            b.pdfThumb.setImageBitmap(thumbBitmap)
            if (item.isOffline && item.thumbnail.pageCount == null) {
                onNeedThumbnail(item.pdf.link)
            }
        } else {
            val pad = (11 * ctx.resources.displayMetrics.density).toInt()
            b.pdfThumb.setPadding(pad, pad, pad, pad)
            b.pdfThumb.scaleType = ImageView.ScaleType.CENTER_INSIDE
            val placeholder = ContextCompat.getDrawable(ctx, R.drawable.ic_doc)?.mutate()
            if (placeholder != null) {
                DrawableCompat.setTint(
                    placeholder,
                    ContextCompat.getColor(ctx, R.color.pdf_thumb_tint)
                )
                b.pdfThumb.setImageDrawable(placeholder)
            } else {
                b.pdfThumb.setImageResource(R.drawable.ic_doc)
            }
            if (item.isOffline || item.isValidLink) {
                onNeedThumbnail(item.pdf.link)
            }
        }

        // Info text (e.g. ২৭৯.৭ MB)
        val knownSize = when {
            item.isOffline && item.fileSizeBytes > 0L -> item.fileSizeBytes
            item.pdf.sizeBytes > 0L -> item.pdf.sizeBytes
            else -> 0L
        }
        when {
            knownSize > 0L -> {
                val mbText = ctx.getString(R.string.file_size_mb, BengaliFormatter.formatMb(knownSize))
                b.pdfInfo.text = mbText
                b.pdfInfoIcon.visibility = View.VISIBLE
            }
            !item.isValidLink -> {
                b.pdfInfo.setText(R.string.link_not_set)
                b.pdfInfoIcon.visibility = View.GONE
            }
            else -> {
                b.pdfInfo.setText(R.string.online_pdf_label)
                b.pdfInfoIcon.visibility = View.VISIBLE
            }
        }

        b.iconDoneBadge.visibility = if (item.pdf.done) View.VISIBLE else View.GONE

        if (!item.breadcrumb.isNullOrBlank()) {
            b.pdfBreadcrumb.visibility = View.VISIBLE
            b.pdfBreadcrumb.text = item.breadcrumb
        } else {
            b.pdfBreadcrumb.visibility = View.GONE
        }

        // Read action button: Vivid Purple before download, Green after download
        when {
            item.isOffline -> {
                val green = ContextCompat.getColor(ctx, R.color.brand_green)
                b.btnReadAction.backgroundTintList = ColorStateList.valueOf(green)
                b.btnReadAction.setIconResource(R.drawable.ic_book)
                b.btnReadAction.setText(R.string.btn_read_pdf)
            }
            item.downloadInfo != null -> {
                val purple = ContextCompat.getColor(ctx, R.color.brand_purple)
                b.btnReadAction.backgroundTintList = ColorStateList.valueOf(purple)
                b.btnReadAction.setIconResource(R.drawable.ic_download)
                b.btnReadAction.text = if (item.downloadInfo.percent >= 0) {
                    ctx.getString(
                        R.string.btn_downloading_pdf,
                        BengaliFormatter.digits(item.downloadInfo.percent)
                    )
                } else {
                    ctx.getString(R.string.btn_read_pdf)
                }
            }
            else -> {
                val purple = ContextCompat.getColor(ctx, R.color.brand_purple)
                b.btnReadAction.backgroundTintList = ColorStateList.valueOf(purple)
                b.btnReadAction.setIconResource(R.drawable.ic_lock)
                b.btnReadAction.setText(R.string.btn_read_pdf)
            }
        }

        // Bookmark button
        if (item.pdf.fav) {
            b.iconBookmark.setImageResource(R.drawable.ic_bookmark)
            b.iconBookmark.setColorFilter(ContextCompat.getColor(ctx, R.color.bookmark_icon_active))
        } else {
            b.iconBookmark.setImageResource(R.drawable.ic_bookmark_border)
            b.iconBookmark.setColorFilter(ContextCompat.getColor(ctx, R.color.bookmark_icon_inactive))
        }

        b.btnMore.visibility = if (item.showMoreButton) View.VISIBLE else View.GONE
        b.btnReadAction.setOnClickListener { onReadClick(item) }
        b.pdfCard.setOnClickListener { onReadClick(item) }
        b.pdfCard.setOnLongClickListener {
            onMoreClick(b.pdfCard, item)
            true
        }
        b.btnBookmark.setOnClickListener { onBookmarkClick(item) }
        b.btnMore.setOnClickListener { onMoreClick(it, item) }
    }

    class Holder(val binding: ItemPdfCardBinding) : RecyclerView.ViewHolder(binding.root)

    private object Diff : DiffUtil.ItemCallback<PdfCardUi>() {
        override fun areItemsTheSame(oldItem: PdfCardUi, newItem: PdfCardUi): Boolean =
            oldItem.pdf.index == newItem.pdf.index &&
                oldItem.pdf.link == newItem.pdf.link &&
                oldItem.breadcrumb == newItem.breadcrumb

        override fun areContentsTheSame(oldItem: PdfCardUi, newItem: PdfCardUi): Boolean =
            oldItem == newItem
    }
}

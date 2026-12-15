package com.hasib.guide.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.hasib.guide.R
import com.hasib.guide.data.BengaliFormatter
import com.hasib.guide.data.OfflinePdfEntry
import com.hasib.guide.databinding.ItemOfflinePdfCardBinding

data class OfflineCardUi(
    val entry: OfflinePdfEntry,
    val pageCount: Int?,
    val paletteIndex: Int
)

class OfflinePdfAdapter(
    private val onOpenClick: (OfflineCardUi) -> Unit,
    private val onPinClick: (OfflineCardUi) -> Unit,
    private val onDeleteClick: (OfflineCardUi) -> Unit,
    private val onNeedPageCount: (String) -> Unit
) : ListAdapter<OfflineCardUi, OfflinePdfAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemOfflinePdfCardBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val entry = item.entry
        val b = holder.binding
        val ctx = holder.itemView.context

        val badgeColorRes = BADGE_COLORS[item.paletteIndex % BADGE_COLORS.size]
        b.offlineBadgeCard.setCardBackgroundColor(ContextCompat.getColor(ctx, badgeColorRes))

        b.offlinePdfTitle.text = entry.pdf.title

        val sizeBytes = entry.fileSizeBytes.takeIf { it > 0L } ?: entry.pdf.sizeBytes
        val decimals = if (sizeBytes >= 50 * 1_048_576L) 0 else 1
        b.offlinePdfSize.text = ctx.getString(
            R.string.file_size_mb,
            BengaliFormatter.formatMb(sizeBytes, decimals)
        )

        val pages = item.pageCount ?: entry.pageCount
        if (pages != null && pages > 0) {
            b.offlinePdfPages.text = ctx.getString(
                R.string.offline_page_label,
                BengaliFormatter.digits(pages)
            )
        } else {
            b.offlinePdfPages.setText(R.string.offline_page_unknown)
            onNeedPageCount(entry.pdf.link)
        }

        val pinTint = if (entry.pdf.fav) {
            R.color.bookmark_icon_active
        } else {
            R.color.bookmark_icon_inactive
        }
        b.iconOfflinePin.setColorFilter(ContextCompat.getColor(ctx, pinTint))

        b.offlineCard.setOnClickListener { onOpenClick(item) }
        b.btnOfflinePin.setOnClickListener { onPinClick(item) }
        b.btnOfflineDelete.setOnClickListener { onDeleteClick(item) }
    }

    class Holder(val binding: ItemOfflinePdfCardBinding) : RecyclerView.ViewHolder(binding.root)

    private object Diff : DiffUtil.ItemCallback<OfflineCardUi>() {
        override fun areItemsTheSame(oldItem: OfflineCardUi, newItem: OfflineCardUi): Boolean =
            oldItem.entry.pdf.link == newItem.entry.pdf.link

        override fun areContentsTheSame(oldItem: OfflineCardUi, newItem: OfflineCardUi): Boolean =
            oldItem == newItem
    }

    companion object {
        private val BADGE_COLORS = listOf(
            R.color.offline_badge_magenta,
            R.color.offline_badge_green,
            R.color.offline_badge_teal,
            R.color.offline_badge_amber,
            R.color.offline_badge_purple
        )
    }
}

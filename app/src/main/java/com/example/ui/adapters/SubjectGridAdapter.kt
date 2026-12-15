package com.hasib.guide.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.hasib.guide.data.SubjectCardMeta
import com.hasib.guide.databinding.ItemSubjectCardBinding

data class SubjectGridItem(
    val meta: SubjectCardMeta,
    val pdfCount: Int
)

class SubjectGridAdapter(
    private val onSubjectClick: (SubjectCardMeta) -> Unit,
    private val onSubjectLongClick: ((SubjectCardMeta) -> Unit)? = null
) : ListAdapter<SubjectGridItem, SubjectGridAdapter.SubjectHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SubjectHolder {
        val binding = ItemSubjectCardBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return SubjectHolder(binding)
    }

    override fun onBindViewHolder(holder: SubjectHolder, position: Int) {
        val item = getItem(position)
        val meta = item.meta
        holder.binding.subjectCard.bind(
            subjectKey = meta.key,
            name = meta.name,
            sub = meta.subtitle,
            pdfCount = item.pdfCount,
            iconRes = meta.iconRes,
            lightRes = meta.lightColorRes,
            darkRes = meta.darkColorRes,
            variant = position
        )
        holder.binding.subjectCard.setOnClickListener { onSubjectClick(meta) }
        holder.binding.subjectCard.setOnLongClickListener {
            onSubjectLongClick?.invoke(meta)
            onSubjectLongClick != null
        }
    }

    class SubjectHolder(val binding: ItemSubjectCardBinding) :
        RecyclerView.ViewHolder(binding.root)

    private object Diff : DiffUtil.ItemCallback<SubjectGridItem>() {
        override fun areItemsTheSame(oldItem: SubjectGridItem, newItem: SubjectGridItem): Boolean =
            oldItem.meta.key == newItem.meta.key

        override fun areContentsTheSame(oldItem: SubjectGridItem, newItem: SubjectGridItem): Boolean =
            oldItem == newItem
    }
}

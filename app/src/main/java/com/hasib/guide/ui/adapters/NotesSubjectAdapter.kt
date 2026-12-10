package com.hasib.guide.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.hasib.guide.R
import com.hasib.guide.data.SubjectCardMeta
import com.hasib.guide.databinding.ItemNoteSubjectBinding

data class NoteSubjectUi(
    val meta: SubjectCardMeta,
    val notes: String
)

class NotesSubjectAdapter(
    private val onClick: (NoteSubjectUi) -> Unit
) : ListAdapter<NoteSubjectUi, NotesSubjectAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemNoteSubjectBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val b = holder.binding
        val ctx = holder.itemView.context

        b.noteSubjectName.text = item.meta.name
        b.noteSubjectIcon.setImageResource(item.meta.iconRes)
        b.noteSubjectIcon.setColorFilter(ContextCompat.getColor(ctx, item.meta.darkColorRes))

        if (item.notes.isBlank()) {
            b.notePreview.setText(R.string.notes_empty_preview)
            b.notePreview.alpha = 0.7f
        } else {
            b.notePreview.text = item.notes
            b.notePreview.alpha = 1f
        }

        b.noteCard.setOnClickListener { onClick(item) }
    }

    class Holder(val binding: ItemNoteSubjectBinding) : RecyclerView.ViewHolder(binding.root)

    private object Diff : DiffUtil.ItemCallback<NoteSubjectUi>() {
        override fun areItemsTheSame(oldItem: NoteSubjectUi, newItem: NoteSubjectUi): Boolean =
            oldItem.meta.key == newItem.meta.key

        override fun areContentsTheSame(oldItem: NoteSubjectUi, newItem: NoteSubjectUi): Boolean =
            oldItem == newItem
    }
}

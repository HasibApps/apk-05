package com.hasib.guide.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.hasib.guide.data.CategoryMeta
import com.hasib.guide.databinding.ItemCategoryCardBinding

class CategoryGridAdapter(
    private val onCategoryClick: (CategoryMeta) -> Unit,
    private val onCategoryLongClick: ((CategoryMeta) -> Unit)? = null
) : ListAdapter<CategoryMeta, CategoryGridAdapter.CategoryHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryHolder {
        val binding = ItemCategoryCardBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return CategoryHolder(binding)
    }

    override fun onBindViewHolder(holder: CategoryHolder, position: Int) {
        val item = getItem(position)
        holder.binding.categoryCard.bind(
            tag = item.tag,
            name = item.title,
            sub = item.subtitle,
            iconRes = item.iconRes,
            paletteIndex = item.paletteIndex
        )
        holder.binding.categoryCard.setOnClickListener { onCategoryClick(item) }
        holder.binding.categoryCard.setOnLongClickListener {
            onCategoryLongClick?.invoke(item)
            onCategoryLongClick != null
        }
    }

    class CategoryHolder(val binding: ItemCategoryCardBinding) :
        RecyclerView.ViewHolder(binding.root)

    private object Diff : DiffUtil.ItemCallback<CategoryMeta>() {
        override fun areItemsTheSame(oldItem: CategoryMeta, newItem: CategoryMeta): Boolean =
            oldItem.key == newItem.key

        override fun areContentsTheSame(oldItem: CategoryMeta, newItem: CategoryMeta): Boolean =
            oldItem == newItem
    }
}

package com.callerlens.app.ui.adapters

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.callerlens.app.databinding.ItemDirectoryBinding
import com.callerlens.app.model.DirectoryEntry
import com.callerlens.app.model.SpamLevel
import com.callerlens.app.util.FormatUtil

class DirectoryAdapter(
    private val onClick: (DirectoryEntry) -> Unit,
    private val onDelete: (DirectoryEntry) -> Unit
) : RecyclerView.Adapter<DirectoryAdapter.VH>() {

    private var items: List<DirectoryEntry> = emptyList()

    fun submit(newItems: List<DirectoryEntry>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemDirectoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemDirectoryBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: DirectoryEntry) {
            val spamLevel = if (item.isSpam) SpamLevel.HIGH else SpamLevel.SAFE
            b.dirAvatar.text = FormatUtil.initials(item.name, item.phoneNumber)
            b.dirAvatar.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(FormatUtil.avatarColor(item.phoneNumber, spamLevel))
            }
            b.dirName.text = item.name
            val tag = if (item.isSpam) "SPAM • ${item.category}" else item.category
            b.dirMeta.text = "${item.phoneNumber} • $tag"
            b.dirMeta.setTextColor(
                if (item.isSpam) Color.parseColor("#FCA5A5") else Color.parseColor("#94A3B8")
            )
            b.root.setOnClickListener { onClick(item) }
            b.dirDeleteBtn.setOnClickListener { onDelete(item) }
        }
    }
}

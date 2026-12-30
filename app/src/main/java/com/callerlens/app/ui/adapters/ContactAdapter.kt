package com.callerlens.app.ui.adapters

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.callerlens.app.databinding.ItemContactBinding
import com.callerlens.app.model.SpamLevel
import com.callerlens.app.model.SyncedContact
import com.callerlens.app.util.FormatUtil

class ContactAdapter(
    private val onCall: (SyncedContact) -> Unit,
    private val onSelect: (SyncedContact) -> Unit
) : RecyclerView.Adapter<ContactAdapter.VH>() {

    private var items: List<SyncedContact> = emptyList()

    fun submit(newItems: List<SyncedContact>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemContactBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemContactBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: SyncedContact) {
            com.callerlens.app.util.ThemeManager.styleCard(b.contactCard)
            b.contactAvatar.text = FormatUtil.initials(item.name, item.phoneNumber)
            b.contactAvatar.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(FormatUtil.avatarColor(item.name, SpamLevel.NORMAL))
            }
            b.contactName.text = item.name
            b.contactPhone.text = "${item.phoneNumber} • ${item.label}"
            b.contactCallBtn.setOnClickListener { onCall(item) }
            b.root.setOnClickListener { onSelect(item) }
        }
    }
}

package com.callerlens.app.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.callerlens.app.databinding.ItemContactBinding
import com.callerlens.app.model.SyncedContact
import com.callerlens.app.util.CuteIcons
import com.callerlens.app.util.ThemeManager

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
            ThemeManager.styleCard(b.contactCard)
            CuteIcons.applyToImageView(b.contactAvatar, item.iconKey)
            b.contactName.text = item.name
            b.contactPhone.text = "${item.phoneNumber} • ${item.label}"
            b.contactCallBtn.setOnClickListener { onCall(item) }
            b.root.setOnClickListener { onSelect(item) }
        }
    }
}

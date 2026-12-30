package com.callerlens.app.ui.adapters

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.callerlens.app.databinding.ItemCallLogBinding
import com.callerlens.app.model.ScreenedCall
import com.callerlens.app.util.FormatUtil

class CallAdapter(
    private val onClick: (ScreenedCall) -> Unit,
    private val onCallBack: (ScreenedCall) -> Unit
) : RecyclerView.Adapter<CallAdapter.VH>() {

    private var items: List<ScreenedCall> = emptyList()

    fun submit(newItems: List<ScreenedCall>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemCallLogBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemCallLogBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ScreenedCall) {
            val spamLevel = FormatUtil.parseSpamLevel(item.spamLevel)
            val color = if (item.actionTaken == "OUTGOING") Color.parseColor("#0E7490") else FormatUtil.spamBadgeColor(spamLevel)
            val bg = if (item.actionTaken == "OUTGOING") Color.parseColor("#CFFAFE") else FormatUtil.spamBadgeBgColor(spamLevel)

            b.callAvatar.text = FormatUtil.initials(item.displayName, item.rawNumber)
            b.callAvatar.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(FormatUtil.avatarColor(item.rawNumber, spamLevel))
            }

            b.callName.text = item.displayName
            b.callNumber.text = item.rawNumber
            b.callTime.text = FormatUtil.formatRelativeTime(item.timestamp)

            val badgeText = when (item.actionTaken) {
                "REJECTED" -> "BLOCKED"
                "SILENCED" -> "SILENCED"
                "OUTGOING" -> "DIALED"
                else -> spamLevel.label.uppercase()
            }
            b.callBadge.text = badgeText
            b.callBadge.setTextColor(color)
            b.callBadge.background = GradientDrawable().apply {
                setColor(bg)
                cornerRadius = 8f * b.root.resources.displayMetrics.density
            }

            val meta = listOfNotNull(
                item.location.takeIf { it.isNotBlank() },
                item.carrier.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            b.callMeta.text = meta.ifEmpty { item.category }

            b.callQuickBtn.setOnClickListener { onCallBack(item) }
            b.root.setOnClickListener { onClick(item) }
        }
    }
}

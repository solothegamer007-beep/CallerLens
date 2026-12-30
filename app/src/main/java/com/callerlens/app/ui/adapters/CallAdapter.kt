package com.callerlens.app.ui.adapters

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.callerlens.app.databinding.ItemCallLogBinding
import com.callerlens.app.model.ScreenedCall
import com.callerlens.app.util.FormatUtil
import com.callerlens.app.util.ThemeManager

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
            val theme = ThemeManager.current()
            ThemeManager.styleCard(b.callCard, theme)
            val spamLevel = FormatUtil.parseSpamLevel(item.spamLevel)

            val (badgeText, badgeColor, badgeBg) = when (item.actionTaken) {
                "REJECTED" -> Triple("⊘ BLOCKED", Color.parseColor("#B91C1C"), Color.parseColor("#FEE2E2"))
                "SILENCED" -> Triple("SILENCED", Color.parseColor("#B45309"), Color.parseColor("#FEF3C7"))
                "MISSED" -> Triple("✕ MISSED", Color.parseColor("#DC2626"), Color.parseColor("#FEE2E2"))
                "DIALED" -> Triple("↗ DIALED", theme.dark, theme.soft)
                "OUTGOING" -> Triple("↗ OUTGOING", Color.parseColor("#0369A1"), Color.parseColor("#E0F2FE"))
                "INCOMING" -> Triple("↙ INCOMING", Color.parseColor("#047857"), Color.parseColor("#D1FAE5"))
                else -> Triple(
                    if (spamLevel.score >= 55) "⚠ ${spamLevel.label.uppercase()}" else "↙ ${spamLevel.label.uppercase()}",
                    FormatUtil.spamBadgeColor(spamLevel),
                    FormatUtil.spamBadgeBgColor(spamLevel)
                )
            }

            b.callAvatar.text = FormatUtil.initials(item.displayName, item.rawNumber)
            b.callAvatar.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(
                    when (item.actionTaken) {
                        "MISSED" -> Color.parseColor("#DC2626")
                        "DIALED" -> theme.primary
                        "OUTGOING" -> Color.parseColor("#0284C7")
                        else -> FormatUtil.avatarColor(item.rawNumber, spamLevel)
                    }
                )
            }

            b.callName.text = item.displayName
            b.callName.setTextColor(
                if (item.actionTaken == "MISSED") Color.parseColor("#B91C1C") else theme.textPrimary
            )
            b.callNumber.text = item.rawNumber

            // Always display clear exact date & time!
            b.callTime.text = FormatUtil.formatDateAndTime(item.timestamp)
            b.callTime.setTextColor(theme.textSecondary)

            b.callBadge.text = badgeText
            b.callBadge.setTextColor(badgeColor)
            b.callBadge.background = GradientDrawable().apply {
                setColor(badgeBg)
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

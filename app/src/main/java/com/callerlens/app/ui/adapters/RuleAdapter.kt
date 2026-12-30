package com.callerlens.app.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.callerlens.app.databinding.ItemRuleBinding
import com.callerlens.app.model.BlockedRule

class RuleAdapter(
    private val onToggle: (BlockedRule, Boolean) -> Unit,
    private val onDelete: (BlockedRule) -> Unit
) : RecyclerView.Adapter<RuleAdapter.VH>() {

    private var items: List<BlockedRule> = emptyList()

    fun submit(newItems: List<BlockedRule>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemRuleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class VH(private val b: ItemRuleBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: BlockedRule) {
            b.ruleLabel.text = item.label
            val kind = if (item.isPrefix) "Prefix ${item.pattern}*" else "Exact ${item.pattern}"
            b.ruleMeta.text = "$kind • ${item.action}"
            b.ruleSwitch.setOnCheckedChangeListener(null)
            b.ruleSwitch.isChecked = item.enabled
            b.ruleSwitch.setOnCheckedChangeListener { _, checked -> onToggle(item, checked) }
            b.ruleDeleteBtn.setOnClickListener { onDelete(item) }
        }
    }
}

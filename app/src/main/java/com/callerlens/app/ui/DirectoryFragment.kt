package com.callerlens.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.databinding.FragmentDirectoryBinding
import com.callerlens.app.model.BlockedRule
import com.callerlens.app.ui.adapters.DirectoryAdapter
import com.callerlens.app.ui.adapters.RuleAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class DirectoryFragment : Fragment() {

    private var _binding: FragmentDirectoryBinding? = null
    private val binding get() = _binding!!

    private lateinit var ruleAdapter: RuleAdapter
    private lateinit var dirAdapter: DirectoryAdapter
    private var showingRules = true

    private val importCsvLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val csv = requireContext().contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val count = CallerLensApp.get().database.importDirectoryFromCsv(csv)
            Toast.makeText(requireContext(), "Imported $count caller entries", Toast.LENGTH_SHORT).show()
            showingRules = false
            binding.dirToggleGroup.check(R.id.btnTabDirectory)
            reload()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Import failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private val exportCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val csv = CallerLensApp.get().database.exportDirectoryToCsv()
            requireContext().contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                it.write(csv)
            }
            Toast.makeText(requireContext(), "Exported directory CSV", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDirectoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val db = CallerLensApp.get().database

        ruleAdapter = RuleAdapter(
            onToggle = { rule, enabled -> db.setBlockRuleEnabled(rule.id, enabled) },
            onDelete = { rule ->
                db.deleteBlockRule(rule.id)
                reload()
            }
        )
        dirAdapter = DirectoryAdapter(
            onClick = { entry ->
                Toast.makeText(
                    requireContext(),
                    "${entry.name} (${entry.phoneNumber})${if (entry.notes.isNotBlank()) "\n${entry.notes}" else ""}",
                    Toast.LENGTH_LONG
                ).show()
            },
            onDelete = { entry ->
                db.deleteDirectoryEntry(entry.id)
                reload()
            }
        )

        binding.dirRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.dirRecycler.adapter = ruleAdapter

        binding.dirToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            showingRules = checkedId == R.id.btnTabRules
            binding.dirRecycler.adapter = if (showingRules) ruleAdapter else dirAdapter
            binding.btnAddEntry.text = if (showingRules) "+ Add Block Rule" else "+ Add Directory Caller"
            reload()
        }

        binding.btnAddEntry.setOnClickListener {
            if (showingRules) showAddRuleDialog() else showAddDirectoryDialog()
        }

        binding.btnImportCsv.setOnClickListener {
            importCsvLauncher.launch(arrayOf("text/*", "application/csv", "application/octet-stream"))
        }

        binding.btnExportCsv.setOnClickListener {
            exportCsvLauncher.launch("callerlens_directory.csv")
        }

        applyTheme()
    }

    private fun applyTheme() {
        val b = _binding ?: return
        val ctx = context ?: return
        val theme = com.callerlens.app.util.ThemeManager.current()
        b.dirRoot.setBackgroundColor(theme.bg)
        b.dirHeader.background = com.callerlens.app.util.ThemeManager.headerDrawable(ctx, theme)
        b.btnImportCsv.background = com.callerlens.app.util.ThemeManager.outlinedPillDrawable(ctx, theme, 16f)
        b.btnImportCsv.setTextColor(theme.dark)
        b.btnExportCsv.background = com.callerlens.app.util.ThemeManager.outlinedPillDrawable(ctx, theme, 16f)
        b.btnExportCsv.setTextColor(theme.dark)
        com.callerlens.app.util.ThemeManager.stylePrimaryButton(b.btnAddEntry, theme)
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        reload()
    }

    private fun reload() {
        val db = CallerLensApp.get().database
        if (showingRules) {
            ruleAdapter.submit(db.getAllBlockRules())
        } else {
            dirAdapter.submit(db.getAllDirectoryEntries())
        }
    }

    private fun showAddRuleDialog() {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val patternInput = EditText(ctx).apply {
            hint = "Number or prefix (e.g., 140 or +919876543210)"
        }
        val labelInput = EditText(ctx).apply {
            hint = "Label (e.g., Credit Card Spam)"
        }
        val prefixCheck = CheckBox(ctx).apply {
            text = "Match as prefix (blocks all numbers starting with this)"
        }
        val silenceCheck = CheckBox(ctx).apply {
            text = "Silence instead of rejecting call"
        }
        container.addView(patternInput)
        container.addView(labelInput)
        container.addView(prefixCheck)
        container.addView(silenceCheck)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Add Block Rule")
            .setView(container)
            .setPositiveButton("Add") { _, _ ->
                val p = patternInput.text.toString().trim()
                if (p.isNotEmpty()) {
                    CallerLensApp.get().database.upsertBlockRule(
                        pattern = p,
                        label = labelInput.text.toString().trim(),
                        isPrefix = prefixCheck.isChecked,
                        action = if (silenceCheck.isChecked) BlockedRule.ACTION_SILENCE else BlockedRule.ACTION_REJECT,
                        enabled = true
                    )
                    reload()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddDirectoryDialog() {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val numInput = EditText(ctx).apply {
            hint = "Phone number (e.g., +919876543210)"
        }
        val nameInput = EditText(ctx).apply {
            hint = "Caller / Business name"
        }
        val catInput = EditText(ctx).apply {
            hint = "Category (Banking / Delivery / Office / Spam)"
        }
        val spamCheck = CheckBox(ctx).apply {
            text = "Mark as spammer / telemarketer"
        }
        container.addView(numInput)
        container.addView(nameInput)
        container.addView(catInput)
        container.addView(spamCheck)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Add Caller to Directory")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val num = numInput.text.toString().trim()
                val name = nameInput.text.toString().trim()
                if (num.isNotEmpty() && name.isNotEmpty()) {
                    CallerLensApp.get().database.upsertDirectoryEntry(
                        phoneNumber = num,
                        name = name,
                        category = catInput.text.toString().trim(),
                        isSpam = spamCheck.isChecked
                    )
                    reload()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}

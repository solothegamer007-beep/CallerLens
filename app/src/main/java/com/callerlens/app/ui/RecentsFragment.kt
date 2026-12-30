package com.callerlens.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.CallLog
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.IndianNumberIntel
import com.callerlens.app.data.LookupEngine
import com.callerlens.app.databinding.FragmentRecentsBinding
import com.callerlens.app.model.BlockedRule
import com.callerlens.app.model.ScreenedCall
import com.callerlens.app.ui.adapters.CallAdapter
import com.callerlens.app.util.CallHelper
import com.callerlens.app.util.PermissionHelper
import com.callerlens.app.util.ThemeManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RecentsFragment : Fragment() {

    private var _binding: FragmentRecentsBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: CallAdapter
    private var currentFilter = "ALL"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRecentsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        applyTheme()

        adapter = CallAdapter(
            onClick = { call -> showCallActionsDialog(call) },
            onCallBack = { call ->
                CallHelper.dialAndIdentify(requireContext(), call.rawNumber, viewLifecycleOwner.lifecycleScope)
            }
        )
        binding.recentsRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recentsRecycler.adapter = adapter

        binding.recentsFilterGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            currentFilter = when (checkedIds.firstOrNull()) {
                R.id.chipOutgoing -> "OUTGOING"
                R.id.chipMissed -> "MISSED"
                R.id.chipDialed -> "DIALED"
                R.id.chipIncoming -> "INCOMING"
                R.id.chipSpam -> "SPAM"
                R.id.chipBlocked -> "BLOCKED"
                R.id.chipUnknown -> "UNKNOWN"
                else -> "ALL"
            }
            reload()
        }

        binding.recentsSearchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                reload()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnSyncCallLog.setOnClickListener { importDeviceCallLog() }
    }

    private fun applyTheme() {
        val b = _binding ?: return
        val ctx = context ?: return
        val theme = ThemeManager.current()
        b.recentsRoot.setBackgroundColor(theme.bg)
        b.recentsHeader.background = ThemeManager.headerDrawable(ctx, theme)
        b.btnSyncCallLog.setTextColor(theme.dark)
        b.recentsSearchInput.background = ThemeManager.outlinedPillDrawable(ctx, theme, 20f)
        b.recentsSearchInput.setTextColor(theme.textPrimary)
        listOf(
            b.chipAll, b.chipOutgoing, b.chipMissed, b.chipDialed,
            b.chipIncoming, b.chipSpam, b.chipBlocked, b.chipUnknown
        ).forEach {
            ThemeManager.styleChip(it, theme)
        }
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        reload()
        if (PermissionHelper.hasCallLogPermission(requireContext()) &&
            CallerLensApp.get().database.getScreenedCalls("ALL", "", 1).isEmpty()
        ) {
            importDeviceCallLog()
        }
    }

    private fun reload() {
        val q = _binding?.recentsSearchInput?.text?.toString().orEmpty()
        val list = CallerLensApp.get().database.getScreenedCalls(currentFilter, q)
        adapter.submit(list)
        binding.recentsEmptyText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun importDeviceCallLog() {
        val ctx = requireContext()
        if (!PermissionHelper.hasCallLogPermission(ctx)) {
            Toast.makeText(ctx, "Grant Phone & Call Log permission in Settings first", Toast.LENGTH_SHORT).show()
            return
        }
        binding.btnSyncCallLog.text = "..."
        binding.btnSyncCallLog.isEnabled = false
        val app = CallerLensApp.get()

        viewLifecycleOwner.lifecycleScope.launch {
            val count = withContext(Dispatchers.IO) {
                var imported = 0
                try {
                    val engine = LookupEngine(ctx, app.database, app.prefs)
                    ctx.contentResolver.query(
                        CallLog.Calls.CONTENT_URI,
                        arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE),
                        null,
                        null,
                        "${CallLog.Calls.DATE} DESC"
                    )?.use { c ->
                        while (c.moveToNext() && imported < 100) {
                            val num = c.getString(0)?.trim().orEmpty()
                            val date = c.getLong(1)
                            val type = c.getInt(2)
                            if (num.isEmpty()) continue
                            val info = engine.identifyLocal(num).copy(lookedUpAt = date)
                            val action = when (type) {
                                CallLog.Calls.BLOCKED_TYPE -> "REJECTED"
                                CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE -> "MISSED"
                                CallLog.Calls.OUTGOING_TYPE -> "OUTGOING"
                                CallLog.Calls.INCOMING_TYPE -> "INCOMING"
                                else -> "INCOMING"
                            }
                            app.database.logScreenedCall(info, action)
                            imported++
                        }
                    }
                } catch (_: Exception) {
                }
                imported
            }
            if (_binding == null) return@launch
            binding.btnSyncCallLog.text = "Import Log"
            binding.btnSyncCallLog.isEnabled = true
            Toast.makeText(ctx, "Imported $count recent calls", Toast.LENGTH_SHORT).show()
            reload()
        }
    }

    private fun showCallActionsDialog(call: ScreenedCall) {
        val ctx = requireContext()
        val actions = arrayOf(
            "Call back",
            "Find name online now",
            "Copy number",
            "Save / Rename in Directory",
            "Mark as Spam & Block",
            "Mark as Safe / Unblock",
            "Search on Google"
        )
        MaterialAlertDialogBuilder(ctx)
            .setTitle(call.displayName)
            .setItems(actions) { _, which ->
                val app = CallerLensApp.get()
                when (which) {
                    0 -> CallHelper.dialAndIdentify(ctx, call.rawNumber, viewLifecycleOwner.lifecycleScope)
                    1 -> {
                        Toast.makeText(ctx, "Searching online for ${call.rawNumber}...", Toast.LENGTH_SHORT).show()
                        viewLifecycleOwner.lifecycleScope.launch {
                            val found = withContext(Dispatchers.IO) {
                                LookupEngine(ctx, app.database, app.prefs).identifyFastAsync(call.rawNumber, true)
                            }
                            app.database.logScreenedCall(found, call.actionTaken)
                            Toast.makeText(ctx, "Result: ${found.displayName} (${found.source.label})", Toast.LENGTH_LONG).show()
                            reload()
                        }
                    }
                    2 -> {
                        val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Phone", call.rawNumber))
                        Toast.makeText(ctx, "Copied ${call.rawNumber}", Toast.LENGTH_SHORT).show()
                    }
                    3 -> showSaveNameDialog(call)
                    4 -> {
                        val norm = IndianNumberIntel.normalizeNumber(call.rawNumber).ifEmpty { call.rawNumber }
                        app.database.upsertBlockRule(norm, "Spam (${call.displayName})", false, BlockedRule.ACTION_REJECT, true)
                        app.database.upsertDirectoryEntry(call.rawNumber, call.displayName, "Spam", true, "Flagged from call log")
                        Toast.makeText(ctx, "Blocked ${call.rawNumber}", Toast.LENGTH_SHORT).show()
                        reload()
                    }
                    5 -> {
                        app.database.deleteBlockRuleByPattern(call.rawNumber)
                        app.database.upsertDirectoryEntry(call.rawNumber, call.displayName, "Verified Safe", false, "Marked safe")
                        Toast.makeText(ctx, "Marked safe", Toast.LENGTH_SHORT).show()
                        reload()
                    }
                    6 -> {
                        val q = Uri.encode("${call.rawNumber} caller name India")
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$q")))
                    }
                }
            }
            .show()
    }

    private fun showSaveNameDialog(call: ScreenedCall) {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val nameInput = EditText(ctx).apply {
            hint = "Caller name"
            setText(if (call.displayName.startsWith("Unknown")) "" else call.displayName)
        }
        val catInput = EditText(ctx).apply {
            hint = "Category (Personal / Business / Spam)"
            setText("Personal")
        }
        container.addView(nameInput)
        container.addView(catInput)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Label ${call.rawNumber}")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val name = nameInput.text.toString().trim()
                val cat = catInput.text.toString().trim().ifEmpty { "Personal" }
                if (name.isNotEmpty()) {
                    CallerLensApp.get().database.upsertDirectoryEntry(
                        phoneNumber = call.rawNumber,
                        name = name,
                        category = cat,
                        isSpam = cat.equals("spam", ignoreCase = true)
                    )
                    Toast.makeText(ctx, "Saved to directory", Toast.LENGTH_SHORT).show()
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

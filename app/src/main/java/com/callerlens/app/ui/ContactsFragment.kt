package com.callerlens.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.callerlens.app.CallerLensApp
import com.callerlens.app.data.ContactsSyncManager
import com.callerlens.app.databinding.FragmentContactsBinding
import com.callerlens.app.model.SyncedContact
import com.callerlens.app.ui.adapters.ContactAdapter
import com.callerlens.app.util.CallHelper
import com.callerlens.app.util.FormatUtil
import com.callerlens.app.util.PermissionHelper
import com.callerlens.app.util.SaveContactDialog
import com.callerlens.app.util.ThemeManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ContactsFragment : Fragment() {

    private var _binding: FragmentContactsBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: ContactAdapter

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (PermissionHelper.hasContactsPermission(requireContext())) {
            syncContactsNow()
        } else {
            Toast.makeText(requireContext(), "Contacts permission is needed to sync", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentContactsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        applyTheme()

        adapter = ContactAdapter(
            onCall = { contact ->
                CallHelper.dialAndIdentify(requireContext(), contact.phoneNumber, viewLifecycleOwner.lifecycleScope)
            },
            onSelect = { contact -> showContactActions(contact) }
        )
        binding.contactsRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.contactsRecycler.adapter = adapter

        binding.contactsRecycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 16 && binding.contactsSearchInput.visibility == View.VISIBLE &&
                    binding.contactsSearchInput.text.isNullOrEmpty()
                ) {
                    binding.contactsSearchInput.visibility = View.GONE
                } else if (dy < -16 && binding.contactsSearchInput.visibility == View.GONE &&
                    !recyclerView.canScrollVertically(-1)
                ) {
                    binding.contactsSearchInput.visibility = View.VISIBLE
                }
            }
        })

        binding.btnSaveContact.setOnClickListener {
            SaveContactDialog.show(requireContext()) { reloadContacts() }
        }

        binding.btnSyncContacts.setOnClickListener {
            if (!PermissionHelper.hasContactsPermission(requireContext())) {
                permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions())
            } else {
                syncContactsNow()
            }
        }

        binding.contactsSearchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                reloadContacts()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun applyTheme() {
        val b = _binding ?: return
        val ctx = context ?: return
        val theme = ThemeManager.current()
        b.contactsRoot.setBackgroundColor(theme.bg)
        b.contactsHeader.background = ThemeManager.headerDrawable(ctx, theme)
        b.contactsSyncMeta.setTextColor(theme.onHeaderSub)
        b.btnSaveContact.setTextColor(theme.dark)
        b.btnSyncContacts.setTextColor(theme.dark)
        b.contactsSearchInput.background = ThemeManager.outlinedPillDrawable(ctx, theme, 20f)
        b.contactsSearchInput.setTextColor(theme.textPrimary)
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        reloadContacts()
        val app = CallerLensApp.get()
        if (PermissionHelper.hasContactsPermission(requireContext()) && app.database.getSyncedContactsCount() == 0) {
            syncContactsNow()
        }
    }

    private fun syncContactsNow() {
        val ctx = context ?: return
        binding.btnSyncContacts.text = "..."
        binding.btnSyncContacts.isEnabled = false
        val app = CallerLensApp.get()

        viewLifecycleOwner.lifecycleScope.launch {
            val count = withContext(Dispatchers.IO) {
                ContactsSyncManager.sync(ctx, app.database, app.prefs)
            }
            if (_binding == null) return@launch
            binding.btnSyncContacts.text = "Sync"
            binding.btnSyncContacts.isEnabled = true
            Toast.makeText(ctx, "Synced $count contacts", Toast.LENGTH_SHORT).show()
            reloadContacts()
        }
    }

    private fun reloadContacts() {
        val b = _binding ?: return
        val app = CallerLensApp.get()
        val query = b.contactsSearchInput.text?.toString().orEmpty()
        val list = app.database.searchSyncedContacts(query, limit = 500)
        adapter.submit(list)
        b.contactsEmptyText.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE

        val total = app.database.getSyncedContactsCount()
        val lastSync = app.prefs.lastContactsSyncAt
        b.contactsSyncMeta.text = when {
            total > 0 && lastSync > 0L -> "$total synced • ${FormatUtil.formatRelativeTime(lastSync)}"
            total > 0 -> "$total contacts"
            else -> "Tap Sync or + Save"
        }
    }

    private fun showContactActions(contact: SyncedContact) {
        val ctx = requireContext()
        MaterialAlertDialogBuilder(ctx)
            .setTitle(contact.name)
            .setItems(arrayOf("Call ${contact.phoneNumber}", "Edit / Change Cute Icon", "Copy Number")) { _, which ->
                when (which) {
                    0 -> CallHelper.dialAndIdentify(ctx, contact.phoneNumber, viewLifecycleOwner.lifecycleScope)
                    1 -> SaveContactDialog.show(ctx, contact.phoneNumber, contact.name, contact.iconKey) { reloadContacts() }
                    2 -> {
                        val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Phone", contact.phoneNumber))
                        Toast.makeText(ctx, "Copied ${contact.phoneNumber}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}

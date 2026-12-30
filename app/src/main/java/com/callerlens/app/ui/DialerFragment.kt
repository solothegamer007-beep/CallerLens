package com.callerlens.app.ui

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.LookupEngine
import com.callerlens.app.databinding.FragmentDialerBinding
import com.callerlens.app.model.CallerInfo
import com.callerlens.app.model.CallerSource
import com.callerlens.app.model.SpamLevel
import com.callerlens.app.service.OverlayService
import com.callerlens.app.ui.adapters.ContactAdapter
import com.callerlens.app.util.CallHelper
import com.callerlens.app.util.FormatUtil
import com.callerlens.app.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DialerFragment : Fragment() {

    private var _binding: FragmentDialerBinding? = null
    private val binding get() = _binding!!
    private val dialed = StringBuilder()
    private lateinit var suggestionAdapter: ContactAdapter
    private var lookupJob: Job? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDialerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        suggestionAdapter = ContactAdapter(
            onCall = { contact ->
                CallHelper.dialAndIdentify(requireContext(), contact.phoneNumber, viewLifecycleOwner.lifecycleScope)
            },
            onSelect = { contact ->
                dialed.clear()
                dialed.append(contact.phoneNumber)
                onNumberChanged(triggerOnline = false)
            }
        )
        binding.dialerSuggestionsRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.dialerSuggestionsRecycler.adapter = suggestionAdapter

        // Keypad digit buttons
        val keys = listOf(
            binding.key0 to "0",
            binding.key1 to "1",
            binding.key2 to "2",
            binding.key3 to "3",
            binding.key4 to "4",
            binding.key5 to "5",
            binding.key6 to "6",
            binding.key7 to "7",
            binding.key8 to "8",
            binding.key9 to "9",
            binding.keyStar to "*",
            binding.keyHash to "#"
        )
        keys.forEach { (btn, digit) ->
            btn.setOnClickListener {
                if (dialed.length < 18) {
                    dialed.append(digit)
                    onNumberChanged(triggerOnline = dialed.length >= 10)
                }
            }
        }
        // Long press 0 inserts '+'
        binding.key0.setOnLongClickListener {
            if (dialed.isEmpty()) {
                dialed.append("+")
                onNumberChanged(triggerOnline = false)
            }
            true
        }

        binding.btnBackspace.setOnClickListener {
            if (dialed.isNotEmpty()) {
                dialed.deleteCharAt(dialed.length - 1)
                onNumberChanged(triggerOnline = false)
            }
        }
        binding.btnBackspace.setOnLongClickListener {
            dialed.clear()
            onNumberChanged(triggerOnline = false)
            true
        }

        binding.btnDialCall.setOnClickListener {
            val number = dialed.toString().trim()
            if (number.isEmpty()) {
                // Redial last called/screened number if empty
                val last = CallerLensApp.get().database.getScreenedCalls("ALL", "", 1).firstOrNull()
                if (last != null) {
                    dialed.append(last.rawNumber)
                    onNumberChanged(triggerOnline = false)
                } else {
                    Toast.makeText(requireContext(), "Enter a phone number first", Toast.LENGTH_SHORT).show()
                }
                return@setOnClickListener
            }
            // Show instant caller name card AND place call + fast background search!
            runLookup(number, forceOnline = true)
            CallHelper.dialAndIdentify(requireContext(), number, viewLifecycleOwner.lifecycleScope)
        }

        binding.btnFindName.setOnClickListener {
            val number = dialed.toString().trim()
            if (number.isEmpty()) {
                Toast.makeText(requireContext(), "Type a number to find its name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            runLookup(number, forceOnline = true)
        }

        binding.btnQuickTest.setOnClickListener {
            if (!PermissionHelper.canDrawOverlays(requireContext())) {
                Toast.makeText(requireContext(), "Enable 'Display over other apps' in Settings first", Toast.LENGTH_LONG).show()
                (activity as? MainActivity)?.switchToTab(R.id.nav_settings)
                return@setOnClickListener
            }
            val demo = CallerInfo(
                rawNumber = "+91 98450 54321",
                normalizedNumber = "+919845054321",
                displayName = "Rohan Sharma",
                category = "Saved Contact",
                carrier = "Airtel",
                location = "Bengaluru, Karnataka",
                source = CallerSource.CONTACTS,
                spamLevel = SpamLevel.SAFE,
                spamScore = 0
            )
            OverlayService.show(requireContext(), demo, isPreview = true)
        }

        binding.dialerSetupPill.setOnClickListener {
            (activity as? MainActivity)?.switchToTab(R.id.nav_settings)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatusHeader()
        onNumberChanged(triggerOnline = false)
    }

    private fun refreshStatusHeader() {
        val ctx = context ?: return
        val b = _binding ?: return
        val (done, total) = PermissionHelper.countReadiness(ctx)
        val contacts = CallerLensApp.get().database.getSyncedContactsCount()
        b.dialerStatusText.text = if (done == total) {
            "Ready • $contacts contacts synced"
        } else {
            "$done/$total permissions ready • Tap Setup"
        }
        b.dialerSetupPill.text = if (done == total) "All OK" else "Setup"
        b.dialerSetupPill.setTextColor(
            Color.parseColor(if (done == total) "#047857" else "#0E7490")
        )
    }

    private fun onNumberChanged(triggerOnline: Boolean) {
        val b = _binding ?: return
        val num = dialed.toString()
        b.dialerNumberDisplay.text = num

        // Update live contact suggestions immediately from SQLite
        val matches = CallerLensApp.get().database.searchSyncedContacts(num, limit = 15)
        suggestionAdapter.submit(matches)

        if (num.length >= 3) {
            runLookup(num, forceOnline = triggerOnline)
        } else {
            lookupJob?.cancel()
            b.dialerMatchCard.visibility = View.GONE
        }
    }

    private fun runLookup(rawNumber: String, forceOnline: Boolean) {
        lookupJob?.cancel()
        val app = CallerLensApp.get()
        val ctx = context ?: return

        lookupJob = viewLifecycleOwner.lifecycleScope.launch {
            val engine = LookupEngine(ctx, app.database, app.prefs)
            val local = withContext(Dispatchers.IO) { engine.identifyLocal(rawNumber) }
            showMatchCard(local, searching = forceOnline && engine.needsOnlineSearch(local))

            if (forceOnline && engine.needsOnlineSearch(local)) {
                delay(180)
                val upgraded = withContext(Dispatchers.IO) { engine.searchOnlineParallel(rawNumber, local) }
                if (_binding != null && dialed.toString() == rawNumber) {
                    showMatchCard(upgraded ?: local, searching = false)
                }
            }
        }
    }

    private fun showMatchCard(info: CallerInfo, searching: Boolean) {
        val b = _binding ?: return
        b.dialerMatchCard.visibility = View.VISIBLE

        val accent = if (info.spamLevel == SpamLevel.NORMAL) {
            Color.parseColor("#0891B2")
        } else {
            FormatUtil.spamBadgeColor(info.spamLevel)
        }
        val bg = FormatUtil.spamBadgeBgColor(info.spamLevel)

        b.dialerMatchAvatar.text = FormatUtil.initials(info.displayName, info.rawNumber)
        b.dialerMatchAvatar.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(FormatUtil.avatarColor(info.rawNumber, info.spamLevel))
        }
        b.dialerMatchName.text = if (searching && info.displayName.startsWith("Unknown")) {
            "Searching online..."
        } else {
            info.displayName
        }

        val metaParts = listOfNotNull(
            info.source.label,
            info.location.takeIf { it.isNotBlank() },
            info.carrier.takeIf { it.isNotBlank() }
        )
        b.dialerMatchMeta.text = if (searching) "Searching internet & database fast..." else metaParts.joinToString(" • ")

        b.dialerMatchBadge.text = when (info.spamLevel) {
            SpamLevel.HIGH, SpamLevel.BLOCKED -> "SPAM"
            SpamLevel.CAUTION -> "CHECK"
            SpamLevel.SAFE -> "SAVED"
            SpamLevel.NORMAL -> if (searching) "..." else "INFO"
        }
        b.dialerMatchBadge.setTextColor(accent)
        b.dialerMatchBadge.background = GradientDrawable().apply {
            setColor(bg)
            cornerRadius = 10f * b.root.resources.displayMetrics.density
        }
    }

    override fun onDestroyView() {
        lookupJob?.cancel()
        _binding = null
        super.onDestroyView()
    }
}

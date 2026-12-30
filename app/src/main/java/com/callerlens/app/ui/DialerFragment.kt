package com.callerlens.app.ui

import android.content.res.ColorStateList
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
import androidx.recyclerview.widget.RecyclerView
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
import com.callerlens.app.util.ThemeManager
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
    private var keypadHidden = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDialerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        applyTheme()
        applyAdaptiveKeySizes()

        suggestionAdapter = ContactAdapter(
            onCall = { contact ->
                CallHelper.dialAndIdentify(requireContext(), contact.phoneNumber, viewLifecycleOwner.lifecycleScope)
            },
            onSelect = { contact ->
                dialed.clear()
                dialed.append(contact.phoneNumber)
                setKeypadVisible(true)
                onNumberChanged(triggerOnline = false)
            }
        )
        binding.dialerSuggestionsRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.dialerSuggestionsRecycler.adapter = suggestionAdapter

        // Hide number display & keypad when scrolling down through contact names!
        binding.dialerSuggestionsRecycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 14 && !keypadHidden) {
                    setKeypadVisible(false)
                } else if (dy < -18 && keypadHidden && !recyclerView.canScrollVertically(-1)) {
                    setKeypadVisible(true)
                }
            }
        })

        binding.fabShowKeypad.setOnClickListener {
            setKeypadVisible(true)
        }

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
                val last = CallerLensApp.get().database.getScreenedCalls("ALL", "", 1).firstOrNull()
                if (last != null) {
                    dialed.append(last.rawNumber)
                    onNumberChanged(triggerOnline = false)
                } else {
                    Toast.makeText(requireContext(), "Enter a number first", Toast.LENGTH_SHORT).show()
                }
                return@setOnClickListener
            }
            runLookup(number, forceOnline = true)
            CallHelper.dialAndIdentify(requireContext(), number, viewLifecycleOwner.lifecycleScope)
        }

        binding.btnFindName.setOnClickListener {
            val number = dialed.toString().trim()
            if (number.isEmpty()) {
                Toast.makeText(requireContext(), "Enter a number to search", Toast.LENGTH_SHORT).show()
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

        binding.dialerMatchCard.setOnClickListener {
            val num = dialed.toString().trim()
            if (num.length >= 3) {
                com.callerlens.app.util.SaveContactDialog.show(
                    context = requireContext(),
                    initialNumber = num,
                    initialName = binding.dialerMatchName.text.toString()
                        .takeUnless { it.startsWith("Unknown") || it.startsWith("Searching") }
                        .orEmpty()
                ) {
                    onNumberChanged(triggerOnline = false)
                }
            }
        }
    }

    private fun setKeypadVisible(visible: Boolean) {
        val b = _binding ?: return
        keypadHidden = !visible
        if (visible) {
            b.fabShowKeypad.visibility = View.GONE
            b.dialerInputContainer.visibility = View.VISIBLE
            b.dialerInputContainer.alpha = 0f
            b.dialerInputContainer.translationY = 40f
            b.dialerInputContainer.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(180)
                .start()
        } else {
            b.dialerInputContainer.animate()
                .alpha(0f)
                .translationY(40f)
                .setDuration(160)
                .withEndAction {
                    _binding?.let {
                        if (keypadHidden) {
                            it.dialerInputContainer.visibility = View.GONE
                            it.fabShowKeypad.visibility = View.VISIBLE
                        }
                    }
                }
                .start()
        }
    }

    private fun applyAdaptiveKeySizes() {
        val dm = resources.displayMetrics
        val heightDp = dm.heightPixels / dm.density
        // Scale keypad button height gently so nothing ever clips on small or split-screen windows
        val keyHeightDp = when {
            heightDp < 620 -> 42
            heightDp < 700 -> 48
            heightDp < 800 -> 52
            else -> 56
        }
        val px = (keyHeightDp * dm.density).toInt()
        val keyButtons = listOf(
            binding.key0, binding.key1, binding.key2, binding.key3,
            binding.key4, binding.key5, binding.key6, binding.key7,
            binding.key8, binding.key9, binding.keyStar, binding.keyHash
        )
        keyButtons.forEach { btn ->
            btn.layoutParams = btn.layoutParams.apply { height = px }
        }
    }

    private fun applyTheme() {
        val b = _binding ?: return
        val ctx = context ?: return
        val theme = ThemeManager.current()

        b.dialerRoot.setBackgroundColor(theme.bg)
        b.dialerHeader.background = ThemeManager.headerDrawable(ctx, theme)
        b.dialerStatusText.setTextColor(theme.onHeaderSub)
        b.dialerSetupPill.background = ThemeManager.outlinedPillDrawable(ctx, theme)
        b.dialerSetupPill.setTextColor(theme.dark)

        ThemeManager.styleCard(b.dialerMatchCard, theme)
        ThemeManager.styleCard(b.dialerDisplayCard, theme)
        b.dialerNumberDisplay.setTextColor(theme.textPrimary)
        b.btnBackspace.setColorFilter(theme.textPrimary)

        val keyButtons = listOf(
            b.key0, b.key1, b.key2, b.key3,
            b.key4, b.key5, b.key6, b.key7,
            b.key8, b.key9, b.keyStar, b.keyHash
        )
        keyButtons.forEach { btn ->
            btn.setTextColor(theme.textPrimary)
            btn.strokeColor = ColorStateList.valueOf(theme.stroke)
            btn.rippleColor = ColorStateList.valueOf(theme.soft)
        }

        ThemeManager.styleTonalButton(b.btnFindName, theme)
        ThemeManager.styleTonalButton(b.btnQuickTest, theme)
        b.fabShowKeypad.backgroundTintList = ColorStateList.valueOf(theme.primary)
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        refreshStatusHeader()
        onNumberChanged(triggerOnline = false)
    }

    private fun refreshStatusHeader() {
        val ctx = context ?: return
        val b = _binding ?: return
        val theme = ThemeManager.current()
        val (done, total) = PermissionHelper.countReadiness(ctx)
        if (done == total) {
            // Ultra-clean top bar when all permissions are granted!
            b.dialerSetupPill.visibility = View.GONE
            b.dialerStatusText.visibility = View.GONE
        } else {
            b.dialerSetupPill.visibility = View.VISIBLE
            b.dialerStatusText.visibility = View.VISIBLE
            b.dialerStatusText.text = "$done/$total ready • Tap Setup"
            b.dialerSetupPill.text = "Setup"
            b.dialerSetupPill.setTextColor(theme.dark)
        }
    }

    private fun onNumberChanged(triggerOnline: Boolean) {
        val b = _binding ?: return
        val num = dialed.toString()
        b.dialerNumberDisplay.text = num

        val matches = CallerLensApp.get().database.searchSyncedContacts(num, limit = 40)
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
                delay(160)
                val upgraded = withContext(Dispatchers.IO) { engine.searchOnlineParallel(rawNumber, local) }
                if (_binding != null && dialed.toString() == rawNumber) {
                    showMatchCard(upgraded ?: local, searching = false)
                }
            }
        }
    }

    private fun showMatchCard(info: CallerInfo, searching: Boolean) {
        val b = _binding ?: return
        val theme = ThemeManager.current()
        b.dialerMatchCard.visibility = View.VISIBLE

        val accent = if (info.spamLevel == SpamLevel.NORMAL) theme.primary else FormatUtil.spamBadgeColor(info.spamLevel)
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
        b.dialerMatchMeta.text = if (searching) "Searching internet & database..." else metaParts.joinToString(" • ")

        b.dialerMatchBadge.text = when (info.spamLevel) {
            SpamLevel.HIGH, SpamLevel.BLOCKED -> "SPAM"
            SpamLevel.CAUTION -> "CHECK"
            SpamLevel.SAFE -> "SAVED"
            SpamLevel.NORMAL -> if (searching) "..." else "INFO"
        }
        b.dialerMatchBadge.setTextColor(accent)
        b.dialerMatchBadge.background = GradientDrawable().apply {
            setColor(bg)
            cornerRadius = 8f * b.root.resources.displayMetrics.density
        }
    }

    override fun onDestroyView() {
        lookupJob?.cancel()
        _binding = null
        super.onDestroyView()
    }
}

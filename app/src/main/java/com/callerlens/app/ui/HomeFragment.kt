package com.callerlens.app.ui

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.LookupEngine
import com.callerlens.app.databinding.FragmentHomeBinding
import com.callerlens.app.databinding.ItemSetupRowBinding
import com.callerlens.app.model.CallerInfo
import com.callerlens.app.model.CallerSource
import com.callerlens.app.model.SpamLevel
import com.callerlens.app.service.OverlayService
import com.callerlens.app.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val roleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            Toast.makeText(requireContext(), "Caller ID & Spam role enabled!", Toast.LENGTH_SHORT).show()
        }
        refreshUI()
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshUI()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnSimulateCall.setOnClickListener {
            if (!PermissionHelper.canDrawOverlays(requireContext())) {
                Toast.makeText(requireContext(), "Enable 'Display over other apps' first", Toast.LENGTH_SHORT).show()
                startActivity(PermissionHelper.createOverlaySettingsIntent(requireContext()))
                return@setOnClickListener
            }
            val sample = CallerInfo(
                rawNumber = "+91 98450 54321",
                normalizedNumber = "+919845054321",
                displayName = "Rohan Sharma (Demo)",
                category = "Verified Business",
                carrier = "Airtel",
                location = "Bengaluru, Karnataka",
                source = CallerSource.LOCAL_DIRECTORY,
                spamLevel = SpamLevel.SAFE,
                spamScore = 5
            )
            OverlayService.show(requireContext(), sample, isPreview = true)
        }

        binding.btnSimulateSpam.setOnClickListener {
            if (!PermissionHelper.canDrawOverlays(requireContext())) {
                Toast.makeText(requireContext(), "Enable 'Display over other apps' first", Toast.LENGTH_SHORT).show()
                startActivity(PermissionHelper.createOverlaySettingsIntent(requireContext()))
                return@setOnClickListener
            }
            val spamSample = CallerInfo(
                rawNumber = "+91 14098 76543",
                normalizedNumber = "+911409876543",
                displayName = "Loan Promo Telemarketer",
                category = "Promotional / Spam",
                carrier = "TRAI 140 Series",
                location = "India",
                source = CallerSource.INDIA_INTEL,
                spamLevel = SpamLevel.HIGH,
                spamScore = 88,
                spamReason = "TRAI 140 series is reserved for promotional/telemarketing calls"
            )
            OverlayService.show(requireContext(), spamSample, isPreview = true)
        }

        binding.btnQuickLookup.setOnClickListener { performQuickLookup() }
        binding.quickLookupInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performQuickLookup()
                true
            } else false
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUI()
    }

    private fun performQuickLookup() {
        val raw = binding.quickLookupInput.text.toString().trim()
        if (raw.isEmpty()) {
            binding.quickLookupResult.visibility = View.GONE
            return
        }
        binding.quickLookupResult.visibility = View.VISIBLE
        binding.quickLookupResult.text = "Looking up $raw..."

        val app = CallerLensApp.get()
        viewLifecycleOwner.lifecycleScope.launch {
            val info = withContext(Dispatchers.IO) {
                LookupEngine(requireContext(), app.database, app.prefs).identify(raw, allowNetwork = true)
            }
            if (_binding == null) return@launch
            val reasonLine = if (info.spamReason.isNotBlank()) "\nNote: ${info.spamReason}" else ""
            binding.quickLookupResult.text =
                "${info.displayName}\n${info.normalizedNumber.ifEmpty { info.rawNumber }} • ${info.category}\n" +
                    "Location: ${info.location} | Carrier: ${info.carrier}\n" +
                    "Risk: ${info.spamLevel.label} (${info.spamScore}/100) • Source: ${info.source.label}$reasonLine"
        }
    }

    private fun refreshUI() {
        val ctx = context ?: return
        val b = _binding ?: return

        val (done, total) = PermissionHelper.countReadiness(ctx)
        b.homeReadinessBar.max = total
        b.homeReadinessBar.progress = done
        b.homeStatusBadge.text = if (done == total) "All Ready" else "$done/$total Ready"
        b.homeStatusBadge.setTextColor(
            ContextCompat.getColor(ctx, if (done == total) R.color.accent_green else R.color.accent_amber)
        )

        if (done == total) {
            b.homeHeroTitle.text = "CallerLens is active & protecting calls"
            b.homeHeroSubtitle.text = "All Realme GT 6T permissions are configured. Tap 'Test Overlay' to preview your incoming call card anytime."
        } else {
            b.homeHeroTitle.text = "Finish setup for live Caller ID ($done/$total)"
            b.homeHeroSubtitle.text = "Grant Caller ID & Spam role and overlay permission below so CallerLens pops up on incoming calls over Realme UI."
        }

        val stats = CallerLensApp.get().database.getStats()
        b.statScreened.text = stats.totalScreened.toString()
        b.statSpam.text = stats.spamDetected.toString()
        b.statRules.text = stats.activeRules.toString()

        buildChecklist()
    }

    private fun buildChecklist() {
        val ctx = requireContext()
        val container = binding.setupChecklistContainer
        container.removeAllViews()

        data class CheckItem(
            val title: String,
            val desc: String,
            val ready: Boolean,
            val action: () -> Unit
        )

        val items = listOf(
            CheckItem(
                title = "Caller ID & Spam Role",
                desc = "Official Android role for screening incoming calls",
                ready = PermissionHelper.isCallScreeningRoleHeld(ctx),
                action = {
                    val intent = PermissionHelper.createCallScreeningRoleIntent(ctx)
                    if (intent != null) roleLauncher.launch(intent)
                    else PermissionHelper.openDefaultAppsSettings(ctx)
                }
            ),
            CheckItem(
                title = "Display Over Other Apps",
                desc = "Shows floating caller ID card during ringing",
                ready = PermissionHelper.canDrawOverlays(ctx),
                action = { startActivity(PermissionHelper.createOverlaySettingsIntent(ctx)) }
            ),
            CheckItem(
                title = "Phone State & Call Log",
                desc = "Fallback detection on Realme UI & call history import",
                ready = PermissionHelper.hasPhoneStatePermission(ctx) && PermissionHelper.hasCallLogPermission(ctx),
                action = { permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions()) }
            ),
            CheckItem(
                title = "Contacts Access",
                desc = "Instantly recognizes saved friends & family locally",
                ready = PermissionHelper.hasContactsPermission(ctx),
                action = { permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions()) }
            ),
            CheckItem(
                title = "Notifications",
                desc = "Live caller alerts with Block / Safe quick actions",
                ready = PermissionHelper.hasNotificationPermission(ctx),
                action = { permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions()) }
            ),
            CheckItem(
                title = "Unrestricted Battery (Realme UI)",
                desc = "Stops Realme GT 6T from killing CallerLens in background",
                ready = PermissionHelper.isIgnoringBatteryOptimizations(ctx),
                action = {
                    try {
                        startActivity(PermissionHelper.createBatteryOptimizationIntent(ctx))
                    } catch (_: Exception) {
                        PermissionHelper.openRealmeAutoStartSettings(ctx)
                    }
                }
            )
        )

        val inflater = LayoutInflater.from(ctx)
        for (item in items) {
            val row = ItemSetupRowBinding.inflate(inflater, container, false)
            row.setupTitle.text = item.title
            row.setupDesc.text = item.desc
            val dotColor = ContextCompat.getColor(
                ctx, if (item.ready) R.color.accent_green else R.color.accent_amber
            )
            row.setupDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(dotColor)
            }
            if (item.ready) {
                row.setupActionBtn.text = "Done"
                row.setupActionBtn.setTextColor(ContextCompat.getColor(ctx, R.color.accent_green))
                row.setupActionBtn.isEnabled = false
            } else {
                row.setupActionBtn.text = "Enable"
                row.setupActionBtn.isEnabled = true
                row.setupActionBtn.setOnClickListener { item.action() }
            }
            container.addView(row.root)
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}

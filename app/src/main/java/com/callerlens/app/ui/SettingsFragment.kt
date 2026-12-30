package com.callerlens.app.ui

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.ContactsSyncManager
import com.callerlens.app.data.LookupEngine
import com.callerlens.app.data.PrefsManager
import com.callerlens.app.databinding.FragmentSettingsBinding
import com.callerlens.app.databinding.ItemSetupRowBinding
import com.callerlens.app.model.ApiConfig
import com.callerlens.app.model.CallerInfo
import com.callerlens.app.model.CallerSource
import com.callerlens.app.model.SpamLevel
import com.callerlens.app.service.OverlayService
import com.callerlens.app.util.PermissionHelper
import com.callerlens.app.util.ThemeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val roleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            Toast.makeText(requireContext(), "Caller ID & Spam role enabled!", Toast.LENGTH_SHORT).show()
        }
        buildChecklist()
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (PermissionHelper.hasContactsPermission(requireContext())) {
            val app = CallerLensApp.get()
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                ContactsSyncManager.sync(requireContext(), app.database, app.prefs)
            }
        }
        buildChecklist()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val prefs = CallerLensApp.get().prefs

        binding.btnSettingsTestPopup.setOnClickListener {
            if (!PermissionHelper.canDrawOverlays(requireContext())) {
                Toast.makeText(requireContext(), "Enable 'Display Over Other Apps' below first", Toast.LENGTH_SHORT).show()
                startActivity(PermissionHelper.createOverlaySettingsIntent(requireContext()))
                return@setOnClickListener
            }
            val demo = CallerInfo(
                rawNumber = "+91 98450 54321",
                normalizedNumber = "+919845054321",
                displayName = "Rohan Sharma (Demo)",
                category = "Verified Business",
                carrier = "Airtel",
                location = "Bengaluru, Karnataka",
                source = CallerSource.CONTACTS,
                spamLevel = SpamLevel.SAFE,
                spamScore = 0
            )
            OverlayService.show(requireContext(), demo, isPreview = true)
        }

        binding.btnOpenDirectory.setOnClickListener {
            (activity as? MainActivity)?.openDirectoryScreen()
        }

        binding.swOverlayEnabled.isChecked = prefs.overlayEnabled
        binding.swShowForContacts.isChecked = prefs.showForContacts
        binding.swDirectCall.isChecked = prefs.directCallEnabled
        binding.swInternetSearch.isChecked = prefs.internetSearchEnabled
        binding.swFallbackReceiver.isChecked = prefs.fallbackReceiverEnabled
        binding.swAutoBlockRules.isChecked = prefs.autoBlockSpamRules
        binding.swAutoBlock140.isChecked = prefs.autoBlock140
        binding.swSilenceHighRisk.isChecked = prefs.silenceHighRisk
        binding.swBlockHidden.isChecked = prefs.blockHiddenNumbers

        binding.swOverlayEnabled.setOnCheckedChangeListener { _, v -> prefs.overlayEnabled = v }
        binding.swShowForContacts.setOnCheckedChangeListener { _, v -> prefs.showForContacts = v }
        binding.swDirectCall.setOnCheckedChangeListener { _, v -> prefs.directCallEnabled = v }
        binding.swInternetSearch.setOnCheckedChangeListener { _, v -> prefs.internetSearchEnabled = v }
        binding.swFallbackReceiver.setOnCheckedChangeListener { _, v -> prefs.fallbackReceiverEnabled = v }
        binding.swAutoBlockRules.setOnCheckedChangeListener { _, v -> prefs.autoBlockSpamRules = v }
        binding.swAutoBlock140.setOnCheckedChangeListener { _, v -> prefs.autoBlock140 = v }
        binding.swSilenceHighRisk.setOnCheckedChangeListener { _, v -> prefs.silenceHighRisk = v }
        binding.swBlockHidden.setOnCheckedChangeListener { _, v -> prefs.blockHiddenNumbers = v }

        val posId = when (prefs.overlayPosition) {
            PrefsManager.POS_TOP -> R.id.btnPosTop
            PrefsManager.POS_BOTTOM -> R.id.btnPosBottom
            else -> R.id.btnPosCenter
        }
        binding.overlayPosGroup.check(posId)
        binding.overlayPosGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            prefs.overlayPosition = when (checkedId) {
                R.id.btnPosTop -> PrefsManager.POS_TOP
                R.id.btnPosBottom -> PrefsManager.POS_BOTTOM
                else -> PrefsManager.POS_CENTER
            }
            prefs.overlayOffsetY = 0
        }

        val dur = prefs.overlayDurationSec
        binding.seekDuration.progress = (dur - 5).coerceIn(0, 55)
        binding.tvDurationLabel.text = "Auto-close popup: $dur seconds"
        binding.seekDuration.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val sec = progress + 5
                binding.tvDurationLabel.text = "Auto-close popup: $sec seconds"
                if (fromUser) prefs.overlayDurationSec = sec
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val api = prefs.getApiConfig()
        binding.swApiEnabled.isChecked = api.enabled
        binding.etApiUrl.setText(api.endpointUrl)
        binding.etApiKey.setText(api.apiKey)
        binding.etNamePath.setText(api.namePath)
        binding.etCarrierPath.setText(api.carrierPath)
        binding.etLocationPath.setText(api.locationPath)

        binding.presetCustom.setOnClickListener {
            binding.etApiUrl.setText("https://your-server.example/api/lookup?phone={number}")
            binding.etNamePath.setText("name")
            binding.etCarrierPath.setText("carrier")
            binding.etLocationPath.setText("location")
        }
        binding.presetNumverify.setOnClickListener {
            binding.etApiUrl.setText("https://apilayer.net/api/validate?access_key=YOUR_KEY&number={digits}")
            binding.etNamePath.setText("line_type")
            binding.etCarrierPath.setText("carrier")
            binding.etLocationPath.setText("location")
        }
        binding.presetAbstract.setOnClickListener {
            binding.etApiUrl.setText("https://phonevalidation.abstractapi.com/v1/?api_key=YOUR_KEY&phone={digits}")
            binding.etNamePath.setText("type")
            binding.etCarrierPath.setText("carrier")
            binding.etLocationPath.setText("country.name")
        }

        binding.btnSaveApi.setOnClickListener {
            prefs.saveApiConfig(buildApiConfigFromUi())
            Toast.makeText(requireContext(), "API settings saved", Toast.LENGTH_SHORT).show()
        }

        binding.btnTestApi.setOnClickListener {
            val cfg = buildApiConfigFromUi()
            prefs.saveApiConfig(cfg)
            binding.tvApiTestStatus.visibility = View.VISIBLE
            binding.tvApiTestStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            binding.tvApiTestStatus.text = "Testing API..."

            val app = CallerLensApp.get()
            viewLifecycleOwner.lifecycleScope.launch {
                val (ok, message) = withContext(Dispatchers.IO) {
                    LookupEngine(requireContext(), app.database, prefs).testApi("+919845012345", cfg)
                }
                if (_binding == null) return@launch
                binding.tvApiTestStatus.text = message
                binding.tvApiTestStatus.setTextColor(
                    ContextCompat.getColor(requireContext(), if (ok) R.color.accent_green else R.color.accent_red)
                )
            }
        }

        binding.btnOpenAppInfo.setOnClickListener { PermissionHelper.openAppDetails(requireContext()) }
        binding.btnOpenBatteryUi.setOnClickListener { PermissionHelper.openRealmeAutoStartSettings(requireContext()) }
        binding.btnClearHistory.setOnClickListener {
            val db = CallerLensApp.get().database
            db.clearScreenedCalls()
            db.clearCache()
            Toast.makeText(requireContext(), "Cleared call history & cache", Toast.LENGTH_SHORT).show()
        }

        buildThemePicker()
        applyTheme()
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        buildChecklist()
    }

    private fun buildThemePicker() {
        val ctx = context ?: return
        val b = _binding ?: return
        val container = b.themePickerContainer
        container.removeAllViews()

        val activeId = CallerLensApp.get().prefs.selectedThemeId
        val density = resources.displayMetrics.density
        val rows = ThemeManager.themes.chunked(5)

        for (rowThemes in rows) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * density).toInt() }
            }

            for (t in rowThemes) {
                val isSelected = t.id == activeId
                val item = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = (3 * density).toInt()
                        marginEnd = (3 * density).toInt()
                    }
                    setPadding(0, (4 * density).toInt(), 0, (4 * density).toInt())
                }

                val dot = TextView(ctx).apply {
                    val size = (38 * density).toInt()
                    layoutParams = LinearLayout.LayoutParams(size, size)
                    gravity = Gravity.CENTER
                    text = if (isSelected) "✓" else ""
                    setTextColor(Color.WHITE)
                    textSize = 16f
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(t.primary)
                        if (isSelected) {
                            setStroke((3 * density).toInt(), Color.parseColor("#0F172A"))
                        }
                    }
                }

                val label = TextView(ctx).apply {
                    text = t.name.substringBefore(" ")
                    textSize = 10.5f
                    maxLines = 1
                    gravity = Gravity.CENTER
                    setTextColor(if (isSelected) t.dark else Color.parseColor("#475569"))
                    setPadding(0, (3 * density).toInt(), 0, 0)
                }

                item.addView(dot)
                item.addView(label)
                item.setOnClickListener {
                    CallerLensApp.get().prefs.selectedThemeId = t.id
                    (activity as? MainActivity)?.applyCurrentTheme()
                    buildThemePicker()
                    applyTheme()
                    buildChecklist()
                    Toast.makeText(ctx, "${t.name} theme applied", Toast.LENGTH_SHORT).show()
                }
                row.addView(item)
            }
            container.addView(row)
        }
    }

    private fun applyTheme() {
        val ctx = context ?: return
        val b = _binding ?: return
        val theme = ThemeManager.current()

        b.settingsRoot.setBackgroundColor(theme.bg)
        b.settingsHeader.background = ThemeManager.headerDrawable(ctx, theme)
        b.settingsReadySubtitle.setTextColor(theme.onHeaderSub)

        ThemeManager.stylePrimaryButton(b.btnSettingsTestPopup, theme)
        ThemeManager.styleTonalButton(b.btnOpenDirectory, theme)
        ThemeManager.stylePrimaryButton(b.btnSaveApi, theme)
        ThemeManager.styleTonalButton(b.btnTestApi, theme)

        listOf(b.themeCard, b.callerIdCard, b.spamCard, b.apiCard, b.tipsCard).forEach {
            ThemeManager.styleCard(it, theme)
        }
        listOf(
            b.swOverlayEnabled, b.swShowForContacts, b.swDirectCall, b.swInternetSearch,
            b.swFallbackReceiver, b.swAutoBlockRules, b.swAutoBlock140,
            b.swSilenceHighRisk, b.swBlockHidden, b.swApiEnabled
        ).forEach { ThemeManager.styleSwitch(it, theme) }

        listOf(b.presetCustom, b.presetNumverify, b.presetAbstract).forEach {
            it.background = ThemeManager.outlinedPillDrawable(ctx, theme, 14f)
            it.setTextColor(theme.dark)
        }
    }

    private fun buildChecklist() {
        val ctx = context ?: return
        val b = _binding ?: return
        val theme = ThemeManager.current()
        val (done, total) = PermissionHelper.countReadiness(ctx)
        b.settingsReadySubtitle.text = if (done == total) {
            "All $total permissions ready • ${theme.name}"
        } else {
            "$done of $total permissions ready • Tap Enable"
        }

        val container = b.settingsChecklistContainer
        container.removeAllViews()

        data class CheckItem(val title: String, val desc: String, val ready: Boolean, val action: () -> Unit)

        val items = listOf(
            CheckItem("Caller ID & Spam Role", "Detect incoming calls", PermissionHelper.isCallScreeningRoleHeld(ctx)) {
                val intent = PermissionHelper.createCallScreeningRoleIntent(ctx)
                if (intent != null) roleLauncher.launch(intent) else PermissionHelper.openDefaultAppsSettings(ctx)
            },
            CheckItem("Display Over Other Apps", "Show floating caller name card", PermissionHelper.canDrawOverlays(ctx)) {
                startActivity(PermissionHelper.createOverlaySettingsIntent(ctx))
            },
            CheckItem("Phone & 1-Tap Calling", "Direct calling & Realme fallback", PermissionHelper.hasPhoneStatePermission(ctx) && PermissionHelper.hasCallPhonePermission(ctx)) {
                permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions())
            },
            CheckItem("Contacts Sync Access", "Sync saved names instantly", PermissionHelper.hasContactsPermission(ctx)) {
                permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions())
            },
            CheckItem("Popup Notifications", "Show caller name at top of screen", PermissionHelper.hasNotificationPermission(ctx)) {
                permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions())
            },
            CheckItem("Unrestricted Battery", "Keep active on Realme UI", PermissionHelper.isIgnoringBatteryOptimizations(ctx)) {
                try {
                    startActivity(PermissionHelper.createBatteryOptimizationIntent(ctx))
                } catch (_: Exception) {
                    PermissionHelper.openRealmeAutoStartSettings(ctx)
                }
            }
        )

        val inflater = LayoutInflater.from(ctx)
        for (item in items) {
            val row = ItemSetupRowBinding.inflate(inflater, container, false)
            row.setupTitle.text = item.title
            row.setupDesc.text = item.desc
            val dotColor = ContextCompat.getColor(ctx, if (item.ready) R.color.accent_green else R.color.accent_amber)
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
                ThemeManager.styleTonalButton(row.setupActionBtn, theme)
                row.setupActionBtn.isEnabled = true
                row.setupActionBtn.setOnClickListener { item.action() }
            }
            container.addView(row.root)
        }
    }

    private fun buildApiConfigFromUi(): ApiConfig = ApiConfig(
        enabled = binding.swApiEnabled.isChecked,
        endpointUrl = binding.etApiUrl.text.toString().trim(),
        apiKey = binding.etApiKey.text.toString().trim(),
        namePath = binding.etNamePath.text.toString().trim().ifEmpty { "name" },
        carrierPath = binding.etCarrierPath.text.toString().trim().ifEmpty { "carrier" },
        locationPath = binding.etLocationPath.text.toString().trim().ifEmpty { "location" }
    )

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}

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
import com.callerlens.app.util.FormatUtil
import com.callerlens.app.util.GmailBackupHelper
import com.callerlens.app.util.PermissionHelper
import com.callerlens.app.util.ThemeManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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

    private val importVcfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val content = requireContext().contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val db = CallerLensApp.get().database
            val count = if (content.contains("BEGIN:VCARD", ignoreCase = true)) {
                db.importContactsFromVCard(content)
            } else {
                db.importDirectoryFromCsv(content)
            }
            Toast.makeText(requireContext(), "Imported $count contacts", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "Import failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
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

        binding.btnCallRecordings.setOnClickListener { showCallRecorderDialog() }
        binding.btnCheckSpamSms.setOnClickListener { showCheckSpamSmsDialog() }

        // Optional Gmail Connect & vCard Backup (NO forced login!)
        binding.btnConnectGmail.setOnClickListener { showOptionalGmailPicker() }
        binding.btnUploadBackup.setOnClickListener {
            GmailBackupHelper.shareVCardBackup(requireContext(), prefs.connectedGmail)
            refreshGmailCard()
        }
        binding.btnImportVcf.setOnClickListener {
            importVcfLauncher.launch(arrayOf("text/x-vcard", "text/vcard", "text/*", "application/octet-stream"))
        }

        // Toggles
        binding.swOverlayEnabled.isChecked = prefs.overlayEnabled
        binding.swSmsProtection.isChecked = prefs.smsProtectionEnabled
        binding.swShowForContacts.isChecked = prefs.showForContacts
        binding.swDirectCall.isChecked = prefs.directCallEnabled
        binding.swInternetSearch.isChecked = prefs.internetSearchEnabled
        binding.swFallbackReceiver.isChecked = prefs.fallbackReceiverEnabled
        binding.swAutoBlockRules.isChecked = prefs.autoBlockSpamRules
        binding.swAutoBlock140.isChecked = prefs.autoBlock140
        binding.swSilenceHighRisk.isChecked = prefs.silenceHighRisk
        binding.swBlockHidden.isChecked = prefs.blockHiddenNumbers

        binding.swOverlayEnabled.setOnCheckedChangeListener { _, v -> prefs.overlayEnabled = v }
        binding.swSmsProtection.setOnCheckedChangeListener { _, v -> prefs.smsProtectionEnabled = v }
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
        refreshGmailCard()
    }

    private fun showOptionalGmailPicker() {
        val ctx = requireContext()
        val app = CallerLensApp.get()
        if (!PermissionHelper.hasContactsPermission(ctx)) {
            permissionLauncher.launch(PermissionHelper.requiredRuntimePermissions())
            Toast.makeText(ctx, "Allow Contacts permission to see your Gmail accounts", Toast.LENGTH_SHORT).show()
            return
        }
        val accounts = ContactsSyncManager.listGoogleAccounts(ctx)
        val options = mutableListOf("All Phone Contacts (No Gmail Filter)")
        options.addAll(accounts)
        if (app.prefs.connectedGmail.isNotBlank()) {
            options.add("Disconnect Gmail")
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Optional Gmail Sync (No Sign-In)")
            .setItems(options.toTypedArray()) { _, idx ->
                val chosen = options[idx]
                when {
                    chosen.startsWith("All Phone") || chosen == "Disconnect Gmail" -> {
                        app.prefs.connectedGmail = ""
                        Toast.makeText(ctx, "Using all local phone contacts", Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        app.prefs.connectedGmail = chosen
                        Toast.makeText(ctx, "Syncing contacts from $chosen", Toast.LENGTH_SHORT).show()
                    }
                }
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    ContactsSyncManager.sync(ctx, app.database, app.prefs)
                }
                refreshGmailCard()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun refreshGmailCard() {
        val b = _binding ?: return
        val prefs = CallerLensApp.get().prefs
        val email = prefs.connectedGmail
        val lastBackup = prefs.lastGmailBackupAt
        b.tvGmailStatus.text = if (email.isNotBlank()) {
            "Connected: $email"
        } else {
            "No Gmail connected (sign-in not required)"
        }
        b.tvGmailSub.text = if (lastBackup > 0L) {
            "Last backup shared: ${FormatUtil.formatRelativeTime(lastBackup)} • Upload .vcf to Drive or Gmail anytime."
        } else {
            "Optional: choose an on-device Gmail account to sync or export a .vcf backup."
        }
        b.btnConnectGmail.text = if (email.isNotBlank()) "Change" else "Connect Gmail"
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        buildChecklist()
        refreshGmailCard()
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
                        if (isSelected) setStroke((3 * density).toInt(), Color.parseColor("#0F172A"))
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
        ThemeManager.styleTonalButton(b.btnConnectGmail, theme)
        ThemeManager.stylePrimaryButton(b.btnUploadBackup, theme)
        ThemeManager.stylePrimaryButton(b.btnSaveApi, theme)
        ThemeManager.styleTonalButton(b.btnTestApi, theme)

        listOf(b.themeCard, b.gmailCard, b.callerIdCard, b.spamCard, b.apiCard, b.tipsCard).forEach {
            ThemeManager.styleCard(it, theme)
        }
        listOf(
            b.swOverlayEnabled, b.swSmsProtection, b.swShowForContacts, b.swDirectCall,
            b.swInternetSearch, b.swFallbackReceiver, b.swAutoBlockRules, b.swAutoBlock140,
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

        // Clean UI when all permissions are granted: hide checklist completely!
        if (done == total) {
            b.settingsReadySubtitle.text = "Protected • ${theme.name}"
            b.setupSectionLabel.visibility = View.GONE
            b.settingsChecklistContainer.visibility = View.GONE
            b.settingsChecklistContainer.removeAllViews()
            return
        }

        b.settingsReadySubtitle.text = "$done of $total permissions enabled"
        b.setupSectionLabel.visibility = View.VISIBLE
        b.settingsChecklistContainer.visibility = View.VISIBLE

        val container = b.settingsChecklistContainer
        container.removeAllViews()

        data class CheckItem(val title: String, val desc: String, val ready: Boolean, val action: () -> Unit)

        val items = listOf(
            CheckItem("Caller ID & Spam Role", "Detect incoming calls", PermissionHelper.isCallScreeningRoleHeld(ctx)) {
                val intent = PermissionHelper.createCallScreeningRoleIntent(ctx)
                if (intent != null) roleLauncher.launch(intent) else PermissionHelper.openDefaultAppsSettings(ctx)
            },
            CheckItem("Display Over Other Apps", "Floating call & SMS warning card", PermissionHelper.canDrawOverlays(ctx)) {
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
        ).filter { !it.ready }

        val inflater = LayoutInflater.from(ctx)
        for (item in items) {
            val row = ItemSetupRowBinding.inflate(inflater, container, false)
            row.setupTitle.text = item.title
            row.setupDesc.text = item.desc
            val dotColor = ContextCompat.getColor(ctx, R.color.accent_amber)
            row.setupDot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(dotColor)
            }
            row.setupActionBtn.text = "Enable"
            ThemeManager.styleTonalButton(row.setupActionBtn, theme)
            row.setupActionBtn.isEnabled = true
            row.setupActionBtn.setOnClickListener { item.action() }
            container.addView(row.root)
        }
    }

    private fun showCallRecorderDialog() {
        val ctx = requireContext()
        val recording = com.callerlens.app.service.CallRecorderService.isRecording
        val files = com.callerlens.app.service.CallRecorderService.listRecordings(ctx)

        val options = mutableListOf<String>()
        options.add(if (recording) "■ Stop Current Recording" else "● Start Recording Now (Use Speakerphone)")
        files.take(15).forEach { f ->
            val kb = (f.length() / 1024).coerceAtLeast(1)
            options.add("▶ ${f.name.removePrefix("CallerLens_")} (${kb} KB)")
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Call Recorder (${files.size} saved)")
            .setItems(options.toTypedArray()) { _, idx ->
                if (idx == 0) {
                    if (recording) {
                        com.callerlens.app.service.CallRecorderService.stop(ctx)
                    } else if (!PermissionHelper.hasRecordAudioPermission(ctx)) {
                        permissionLauncher.launch(arrayOf(android.Manifest.permission.RECORD_AUDIO))
                        Toast.makeText(ctx, "Allow Microphone permission, then tap Start again", Toast.LENGTH_LONG).show()
                    } else {
                        com.callerlens.app.service.CallRecorderService.start(ctx, "Call")
                    }
                } else {
                    val file = files[idx - 1]
                    showRecordingActions(file)
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showRecordingActions(file: java.io.File) {
        val ctx = requireContext()
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        MaterialAlertDialogBuilder(ctx)
            .setTitle(file.name)
            .setItems(arrayOf("Play Recording", "Share / Upload", "Delete")) { _, which ->
                when (which) {
                    0 -> {
                        val play = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "audio/*")
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try { startActivity(play) } catch (_: Exception) {
                            Toast.makeText(ctx, "No audio player app found", Toast.LENGTH_SHORT).show()
                        }
                    }
                    1 -> {
                        val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "audio/mp4"
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        startActivity(android.content.Intent.createChooser(share, "Share Call Recording"))
                    }
                    2 -> {
                        if (file.delete()) Toast.makeText(ctx, "Deleted", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun showCheckSpamSmsDialog() {
        val ctx = requireContext()
        val input = android.widget.EditText(ctx).apply {
            hint = "Paste any suspicious SMS or WhatsApp message..."
            minLines = 3
            setPadding(36, 24, 36, 24)
        }
        MaterialAlertDialogBuilder(ctx)
            .setTitle("Check Spam / Scam Message")
            .setMessage("Tip: You can also tap Share on any message and pick CallerLens.")
            .setView(input)
            .setPositiveButton("Scan") { _, _ ->
                val text = input.text.toString().trim()
                if (text.isEmpty()) return@setPositiveButton
                val verdict = com.callerlens.app.data.SpamMessageAnalyzer.analyze("Manual Check", text, false, false)
                if (verdict.isSpam) {
                    CallerLensApp.get().database.logSpamMessage("Manual Check", text.take(240), verdict.reason, verdict.score)
                }
                MaterialAlertDialogBuilder(ctx)
                    .setTitle(if (verdict.isSpam) "⚠ SPAM / SCAM (${verdict.score}/100)" else "✓ Looks Safe (${verdict.score}/100)")
                    .setMessage(if (verdict.isSpam) verdict.reason else "No common scam or phishing patterns found.")
                    .setPositiveButton("OK", null)
                    .show()
            }
            .setNegativeButton("Cancel", null)
            .show()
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

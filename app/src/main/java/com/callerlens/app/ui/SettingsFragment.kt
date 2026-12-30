package com.callerlens.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.LookupEngine
import com.callerlens.app.data.PrefsManager
import com.callerlens.app.databinding.FragmentSettingsBinding
import com.callerlens.app.model.ApiConfig
import com.callerlens.app.util.PermissionHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val prefs = CallerLensApp.get().prefs

        // Load Overlay & Spam toggles
        binding.swOverlayEnabled.isChecked = prefs.overlayEnabled
        binding.swShowForContacts.isChecked = prefs.showForContacts
        binding.swFallbackReceiver.isChecked = prefs.fallbackReceiverEnabled
        binding.swAutoBlockRules.isChecked = prefs.autoBlockSpamRules
        binding.swAutoBlock140.isChecked = prefs.autoBlock140
        binding.swSilenceHighRisk.isChecked = prefs.silenceHighRisk
        binding.swBlockHidden.isChecked = prefs.blockHiddenNumbers

        binding.swOverlayEnabled.setOnCheckedChangeListener { _, v -> prefs.overlayEnabled = v }
        binding.swShowForContacts.setOnCheckedChangeListener { _, v -> prefs.showForContacts = v }
        binding.swFallbackReceiver.setOnCheckedChangeListener { _, v -> prefs.fallbackReceiverEnabled = v }
        binding.swAutoBlockRules.setOnCheckedChangeListener { _, v -> prefs.autoBlockSpamRules = v }
        binding.swAutoBlock140.setOnCheckedChangeListener { _, v -> prefs.autoBlock140 = v }
        binding.swSilenceHighRisk.setOnCheckedChangeListener { _, v -> prefs.silenceHighRisk = v }
        binding.swBlockHidden.setOnCheckedChangeListener { _, v -> prefs.blockHiddenNumbers = v }

        // Position selector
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

        // Duration seekbar (5s..60s)
        val dur = prefs.overlayDurationSec
        binding.seekDuration.progress = (dur - 5).coerceIn(0, 55)
        binding.tvDurationLabel.text = "Auto-dismiss timer: $dur seconds"
        binding.seekDuration.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val sec = progress + 5
                binding.tvDurationLabel.text = "Auto-dismiss timer: $sec seconds"
                if (fromUser) prefs.overlayDurationSec = sec
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Custom API config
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
            Toast.makeText(requireContext(), "API configuration saved", Toast.LENGTH_SHORT).show()
        }

        binding.btnTestApi.setOnClickListener {
            val cfg = buildApiConfigFromUi()
            prefs.saveApiConfig(cfg)
            binding.tvApiTestStatus.visibility = View.VISIBLE
            binding.tvApiTestStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary))
            binding.tvApiTestStatus.text = "Testing API endpoint..."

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

        // Realme UI shortcuts
        binding.btnOpenAppInfo.setOnClickListener {
            PermissionHelper.openAppDetails(requireContext())
        }
        binding.btnOpenBatteryUi.setOnClickListener {
            PermissionHelper.openRealmeAutoStartSettings(requireContext())
        }
        binding.btnClearHistory.setOnClickListener {
            val db = CallerLensApp.get().database
            db.clearScreenedCalls()
            db.clearCache()
            Toast.makeText(requireContext(), "Cleared call history & API cache", Toast.LENGTH_SHORT).show()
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

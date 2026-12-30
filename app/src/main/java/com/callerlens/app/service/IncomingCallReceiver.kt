package com.callerlens.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.callerlens.app.CallerLensApp
import com.callerlens.app.data.IndianNumberIntel
import com.callerlens.app.data.LookupEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class IncomingCallReceiver : BroadcastReceiver() {

    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val app = CallerLensApp.get()
        val prefs = app.prefs

        when (state) {
            TelephonyManager.EXTRA_STATE_OFFHOOK, TelephonyManager.EXTRA_STATE_IDLE -> {
                OverlayService.dismiss(context)
            }
            TelephonyManager.EXTRA_STATE_RINGING -> {
                if (!prefs.fallbackReceiverEnabled) return
                val rawNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER) ?: return
                val norm = IndianNumberIntel.normalizeNumber(rawNumber).ifEmpty { rawNumber }

                // Skip duplicate overlay if CallScreeningService already handled this ringing call within 12s
                val recentlyHandled =
                    prefs.lastOverlayShownNumber == norm &&
                        (System.currentTimeMillis() - prefs.lastOverlayShownAt) < 12_000L
                if (recentlyHandled) return

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val engine = LookupEngine(context, app.database, prefs)
                        val info = engine.identify(rawNumber, allowNetwork = true)
                        app.database.logScreenedCall(info, "ALLOWED")
                        if (prefs.overlayEnabled && (!info.isContact || prefs.showForContacts)) {
                            prefs.lastOverlayShownNumber = norm
                            prefs.lastOverlayShownAt = System.currentTimeMillis()
                            OverlayService.show(context, info)
                        }
                        CallerScreeningService.postCallerIdNotification(context, info)
                    } catch (_: Exception) {
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}

package com.callerlens.app.service

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.LookupEngine
import com.callerlens.app.model.CallerInfo
import com.callerlens.app.model.SpamLevel
import com.callerlens.app.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class CallerScreeningService : CallScreeningService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart?.trim().orEmpty()
        val app = CallerLensApp.get()
        val prefs = app.prefs
        val engine = LookupEngine(this, app.database, prefs)

        scope.launch {
            val info = try {
                engine.identify(rawNumber, allowNetwork = true)
            } catch (_: Exception) {
                engine.identify(rawNumber, allowNetwork = false)
            }

            val responseBuilder = CallResponse.Builder()
            val actionTaken: String

            when {
                info.isBlocked && prefs.autoBlockSpamRules -> {
                    responseBuilder
                        .setDisallowCall(true)
                        .setRejectCall(true)
                        .setSkipCallLog(false)
                        .setSkipNotification(true)
                    actionTaken = "REJECTED"
                }
                info.shouldBlock && prefs.silenceHighRisk -> {
                    responseBuilder
                        .setSilenceCall(true)
                    actionTaken = "SILENCED"
                }
                else -> {
                    actionTaken = "ALLOWED"
                }
            }

            // Respond to Android telecom immediately within the 5s window
            respondToCall(callDetails, responseBuilder.build())

            // Persist screening history
            app.database.logScreenedCall(info, actionTaken)

            // Post notification + floating overlay
            if (actionTaken == "REJECTED" || actionTaken == "SILENCED") {
                postBlockedNotification(this@CallerScreeningService, info, actionTaken)
            } else {
                postCallerIdNotification(this@CallerScreeningService, info)
                val shouldShowOverlay = prefs.overlayEnabled && (!info.isContact || prefs.showForContacts)
                if (shouldShowOverlay) {
                    prefs.lastOverlayShownNumber = info.normalizedNumber.ifEmpty { info.rawNumber }
                    prefs.lastOverlayShownAt = System.currentTimeMillis()
                    OverlayService.show(this@CallerScreeningService, info)
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun postCallerIdNotification(context: Context, info: CallerInfo) {
            if (!canNotify(context)) return

            val openIntent = PendingIntent.getActivity(
                context, info.rawNumber.hashCode(),
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val blockIntent = PendingIntent.getBroadcast(
                context, info.rawNumber.hashCode() + 1,
                Intent(context, ActionReceiver::class.java).apply {
                    action = ActionReceiver.ACTION_BLOCK
                    putExtra(ActionReceiver.EXTRA_NUMBER, info.rawNumber)
                    putExtra(ActionReceiver.EXTRA_NAME, info.displayName)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val safeIntent = PendingIntent.getBroadcast(
                context, info.rawNumber.hashCode() + 2,
                Intent(context, ActionReceiver::class.java).apply {
                    action = ActionReceiver.ACTION_MARK_SAFE
                    putExtra(ActionReceiver.EXTRA_NUMBER, info.rawNumber)
                    putExtra(ActionReceiver.EXTRA_NAME, info.displayName)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val subtitle = listOfNotNull(
                info.category.takeIf { it.isNotBlank() },
                info.location.takeIf { it.isNotBlank() },
                info.carrier.takeIf { it.isNotBlank() }
            ).joinToString(" • ")

            val titlePrefix = if (info.spamLevel == SpamLevel.HIGH || info.spamLevel == SpamLevel.BLOCKED) "⚠ " else ""
            val notification = NotificationCompat.Builder(context, CallerLensApp.CHANNEL_CALLER_ID)
                .setSmallIcon(R.drawable.ic_shield_phone)
                .setContentTitle("$titlePrefix${info.displayName}")
                .setContentText("${info.rawNumber} • ${info.spamLevel.label}")
                .setStyle(NotificationCompat.BigTextStyle().bigText("${info.rawNumber}\n$subtitle\nSource: ${info.source.label}"))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .addAction(0, "Block", blockIntent)
                .addAction(0, "Safe", safeIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(info.rawNumber.hashCode(), notification)
            } catch (_: SecurityException) {
            }
        }

        fun postBlockedNotification(context: Context, info: CallerInfo, actionTaken: String) {
            if (!canNotify(context)) return

            val openIntent = PendingIntent.getActivity(
                context, 9100,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val verb = if (actionTaken == "REJECTED") "Blocked" else "Silenced"
            val notification = NotificationCompat.Builder(context, CallerLensApp.CHANNEL_BLOCKED)
                .setSmallIcon(R.drawable.ic_shield_phone)
                .setContentTitle("$verb: ${info.displayName}")
                .setContentText("${info.rawNumber} • ${info.spamReason.ifEmpty { info.category }}")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(
                    (info.rawNumber + "_blk").hashCode(), notification
                )
            } catch (_: SecurityException) {
            }
        }

        private fun canNotify(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
}

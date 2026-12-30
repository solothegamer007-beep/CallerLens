package com.callerlens.app.service

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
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

        // 1. Instant local lookup (< 5ms) so Telecom responds AND popup name appears immediately
        val fastInfo = engine.identifyLocal(rawNumber)
        val responseBuilder = CallResponse.Builder()
        val actionTaken: String

        when {
            fastInfo.isBlocked && prefs.autoBlockSpamRules -> {
                responseBuilder
                    .setDisallowCall(true)
                    .setRejectCall(true)
                    .setSkipCallLog(false)
                    .setSkipNotification(true)
                actionTaken = "REJECTED"
            }
            fastInfo.shouldBlock && prefs.silenceHighRisk -> {
                responseBuilder.setSilenceCall(true)
                actionTaken = "SILENCED"
            }
            else -> actionTaken = "ALLOWED"
        }

        respondToCall(callDetails, responseBuilder.build())

        scope.launch {
            app.database.logScreenedCall(fastInfo, actionTaken)

            if (actionTaken == "REJECTED" || actionTaken == "SILENCED") {
                postBlockedNotification(this@CallerScreeningService, fastInfo, actionTaken)
                return@launch
            }

            // Immediately pop up heads-up notification & floating overlay card
            postCallerIdNotification(this@CallerScreeningService, fastInfo, isOutgoing = false)
            val shouldShowOverlay = prefs.overlayEnabled && (!fastInfo.isContact || prefs.showForContacts)
            if (shouldShowOverlay) {
                prefs.lastOverlayShownNumber = fastInfo.normalizedNumber.ifEmpty { fastInfo.rawNumber }
                prefs.lastOverlayShownAt = System.currentTimeMillis()
                OverlayService.show(this@CallerScreeningService, fastInfo)
            }

            // 2. If name is NOT saved locally, run fast parallel background internet search & update popup immediately!
            if (engine.needsOnlineSearch(fastInfo)) {
                val upgraded = engine.searchOnlineParallel(rawNumber, fastInfo)
                if (upgraded != null) {
                    app.database.logScreenedCall(upgraded, actionTaken)
                    postCallerIdNotification(this@CallerScreeningService, upgraded, isOutgoing = false)
                    if (shouldShowOverlay) {
                        OverlayService.show(this@CallerScreeningService, upgraded)
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun postCallerIdNotification(context: Context, info: CallerInfo, isOutgoing: Boolean = false) {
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
                info.rawNumber.takeIf { it.isNotBlank() },
                info.location.takeIf { it.isNotBlank() },
                info.carrier.takeIf { it.isNotBlank() }
            ).joinToString(" • ")

            val prefix = when {
                info.spamLevel == SpamLevel.HIGH || info.spamLevel == SpamLevel.BLOCKED -> "SPAM • "
                isOutgoing -> "Dialing: "
                else -> ""
            }

            val notification = NotificationCompat.Builder(context, CallerLensApp.CHANNEL_CALLER_ID)
                .setSmallIcon(R.drawable.ic_shield_phone)
                .setColor(com.callerlens.app.util.ThemeManager.current().primary)
                .setColorized(true)
                .setContentTitle("$prefix${info.displayName}")
                .setContentText(subtitle)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle("$prefix${info.displayName}")
                        .bigText("$subtitle\n${info.category} • ${info.source.label}")
                )
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setTimeoutAfter(25_000L)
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
                .setColor(Color.parseColor("#DC2626"))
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

        fun postSpamSmsNotification(context: Context, info: CallerInfo, snippet: String) {
            if (!canNotify(context)) return

            val openIntent = PendingIntent.getActivity(
                context, 9200,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val blockIntent = PendingIntent.getBroadcast(
                context, info.rawNumber.hashCode() + 5,
                Intent(context, ActionReceiver::class.java).apply {
                    action = ActionReceiver.ACTION_BLOCK
                    putExtra(ActionReceiver.EXTRA_NUMBER, info.rawNumber)
                    putExtra(ActionReceiver.EXTRA_NAME, info.displayName)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val notification = NotificationCompat.Builder(context, CallerLensApp.CHANNEL_CALLER_ID)
                .setSmallIcon(R.drawable.ic_shield_phone)
                .setColor(Color.parseColor("#DC2626"))
                .setColorized(true)
                .setContentTitle("SCAM SMS ALERT • ${info.rawNumber}")
                .setContentText(info.spamReason)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle("⚠ SPAM / SCAM MESSAGE")
                        .bigText("From: ${info.rawNumber}\nReason: ${info.spamReason}\n\"$snippet\"")
                )
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .addAction(0, "Block Sender", blockIntent)
                .build()

            try {
                NotificationManagerCompat.from(context).notify((info.rawNumber + "_sms").hashCode(), notification)
            } catch (_: SecurityException) {
            }
        }

        private fun canNotify(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
}

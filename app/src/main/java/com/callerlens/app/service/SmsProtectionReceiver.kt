package com.callerlens.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.callerlens.app.CallerLensApp
import com.callerlens.app.data.LookupEngine
import com.callerlens.app.data.SpamMessageAnalyzer
import com.callerlens.app.model.CallerInfo
import com.callerlens.app.model.CallerSource
import com.callerlens.app.model.SpamLevel
import com.callerlens.app.util.PermissionHelper

class SmsProtectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val app = CallerLensApp.get()
        if (!app.prefs.smsProtectionEnabled) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val sender = messages[0].originatingAddress?.trim().orEmpty()
        val body = messages.joinToString("") { it.messageBody.orEmpty() }
        if (sender.isEmpty() || body.isBlank()) return

        val engine = LookupEngine(context, app.database, app.prefs)
        val senderInfo = engine.identifyLocal(sender)
        val verdict = SpamMessageAnalyzer.analyze(
            sender = sender,
            body = body,
            isKnownContact = senderInfo.isContact,
            isBlockedSender = senderInfo.isBlocked
        )

        if (!verdict.isSpam) return

        app.database.logSpamMessage(sender, body.take(240), verdict.reason, verdict.score)

        val alertInfo = CallerInfo(
            rawNumber = sender,
            normalizedNumber = senderInfo.normalizedNumber.ifEmpty { sender },
            displayName = if (senderInfo.displayName.startsWith("Unknown")) "Spam SMS: $sender" else senderInfo.displayName,
            category = "Suspicious SMS",
            carrier = senderInfo.carrier,
            location = senderInfo.location,
            source = CallerSource.INDIA_INTEL,
            spamLevel = SpamLevel.HIGH,
            spamScore = verdict.score,
            spamReason = verdict.reason.ifEmpty { "Potential scam/spam message detected" },
            isBlocked = false
        )

        CallerScreeningService.postSpamSmsNotification(context, alertInfo, body.take(120))
        if (app.prefs.overlayEnabled && PermissionHelper.canDrawOverlays(context)) {
            OverlayService.show(context, alertInfo, isPreview = false, isOutgoing = false, isSmsSpam = true)
        }
    }
}

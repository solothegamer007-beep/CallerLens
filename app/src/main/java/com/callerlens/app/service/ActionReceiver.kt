package com.callerlens.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.callerlens.app.CallerLensApp
import com.callerlens.app.data.IndianNumberIntel
import com.callerlens.app.model.BlockedRule

class ActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val number = intent.getStringExtra(EXTRA_NUMBER) ?: return
        val name = intent.getStringExtra(EXTRA_NAME) ?: number
        val app = CallerLensApp.get()

        when (intent.action) {
            ACTION_BLOCK -> {
                val norm = IndianNumberIntel.normalizeNumber(number).ifEmpty { number }
                app.database.upsertBlockRule(
                    pattern = norm,
                    label = "Blocked ($name)",
                    isPrefix = false,
                    action = BlockedRule.ACTION_REJECT,
                    enabled = true
                )
                app.database.upsertDirectoryEntry(
                    phoneNumber = number,
                    name = if (name.startsWith("Unknown")) "Spam Caller" else name,
                    category = "Spam",
                    isSpam = true,
                    notes = "Blocked via notification"
                )
                OverlayService.dismiss(context)
                NotificationManagerCompat.from(context).cancel(number.hashCode())
                Toast.makeText(context, "Blocked $number", Toast.LENGTH_SHORT).show()
            }
            ACTION_MARK_SAFE -> {
                app.database.deleteBlockRuleByPattern(number)
                app.database.upsertDirectoryEntry(
                    phoneNumber = number,
                    name = if (name.startsWith("Unknown")) "Trusted Caller" else name,
                    category = "Verified Safe",
                    isSpam = false,
                    notes = "Marked safe via notification"
                )
                NotificationManagerCompat.from(context).cancel(number.hashCode())
                Toast.makeText(context, "Marked $number as safe", Toast.LENGTH_SHORT).show()
            }
            ACTION_DISMISS_OVERLAY -> {
                OverlayService.dismiss(context)
            }
            ACTION_STOP_RECORDING -> {
                CallRecorderService.stop(context)
            }
        }
    }

    companion object {
        const val ACTION_BLOCK = "com.callerlens.app.ACTION_BLOCK"
        const val ACTION_MARK_SAFE = "com.callerlens.app.ACTION_MARK_SAFE"
        const val ACTION_DISMISS_OVERLAY = "com.callerlens.app.ACTION_DISMISS_OVERLAY"
        const val ACTION_STOP_RECORDING = "com.callerlens.app.ACTION_STOP_RECORDING"
        const val EXTRA_NUMBER = "extra_number"
        const val EXTRA_NAME = "extra_name"
    }
}

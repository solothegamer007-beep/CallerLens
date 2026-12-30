package com.callerlens.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.callerlens.app.data.CallerDatabase
import com.callerlens.app.data.PrefsManager

class CallerLensApp : Application() {

    lateinit var database: CallerDatabase
        private set

    lateinit var prefs: PrefsManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = PrefsManager(this)
        database = CallerDatabase(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val callerIdChannel = NotificationChannel(
            CHANNEL_CALLER_ID,
            "Live Caller ID",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Displays identified caller details and spam alerts for incoming calls"
            enableVibration(false)
            setShowBadge(true)
        }

        val overlayChannel = NotificationChannel(
            CHANNEL_OVERLAY,
            "Overlay Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Temporary background notification while the floating caller card is visible"
            setShowBadge(false)
        }

        val blockedChannel = NotificationChannel(
            CHANNEL_BLOCKED,
            "Blocked Calls",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when spam or blocked numbers are automatically silenced or rejected"
        }

        manager.createNotificationChannels(listOf(callerIdChannel, overlayChannel, blockedChannel))
    }

    companion object {
        const val CHANNEL_CALLER_ID = "caller_id_live"
        const val CHANNEL_OVERLAY = "caller_overlay_fg"
        const val CHANNEL_BLOCKED = "caller_blocked"

        @Volatile
        private var instance: CallerLensApp? = null

        fun get(): CallerLensApp =
            instance ?: throw IllegalStateException("CallerLensApp not initialized")
    }
}

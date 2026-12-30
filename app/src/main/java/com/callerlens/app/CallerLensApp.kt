package com.callerlens.app

import android.app.Application
import android.app.Notification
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
            "Caller ID Name Popup",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Pops up the caller's name clearly during incoming and outgoing calls"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(false)
            setBypassDnd(true)
            setShowBadge(true)
        }

        val overlayChannel = NotificationChannel(
            CHANNEL_OVERLAY,
            "Floating Card Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Background service while the floating caller card is displayed"
            setShowBadge(false)
        }

        val blockedChannel = NotificationChannel(
            CHANNEL_BLOCKED,
            "Blocked Spam Calls",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when spam or blocked numbers are automatically stopped"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannels(listOf(callerIdChannel, overlayChannel, blockedChannel))
    }

    companion object {
        const val CHANNEL_CALLER_ID = "caller_id_popup_v2"
        const val CHANNEL_OVERLAY = "caller_overlay_fg"
        const val CHANNEL_BLOCKED = "caller_blocked"

        @Volatile
        private var instance: CallerLensApp? = null

        fun get(): CallerLensApp =
            instance ?: throw IllegalStateException("CallerLensApp not initialized")
    }
}

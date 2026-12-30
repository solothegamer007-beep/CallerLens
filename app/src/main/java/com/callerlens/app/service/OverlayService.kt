package com.callerlens.app.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.data.PrefsManager
import com.callerlens.app.model.BlockedRule
import com.callerlens.app.model.CallerInfo
import com.callerlens.app.model.CallerSource
import com.callerlens.app.model.SpamLevel
import com.callerlens.app.ui.MainActivity
import com.callerlens.app.util.FormatUtil
import kotlin.math.abs

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val autoDismissRunnable = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS -> {
                removeOverlay()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW, ACTION_PREVIEW -> {
                val info = extractCallerInfo(intent)
                val isPreview = intent.action == ACTION_PREVIEW
                val isOutgoing = intent.getBooleanExtra(EXTRA_IS_OUTGOING, false)
                val isSmsSpam = intent.getBooleanExtra(EXTRA_IS_SMS_SPAM, false)
                startForegroundSafely(info)
                if (Settings.canDrawOverlays(this)) {
                    showOverlay(info, isPreview, isOutgoing, isSmsSpam)
                } else {
                    stopSelf()
                }
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundSafely(info: CallerInfo) {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CallerLensApp.CHANNEL_OVERLAY)
            .setSmallIcon(R.drawable.ic_shield_phone)
            .setContentTitle(info.displayName)
            .setContentText(info.rawNumber)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (_: Exception) {
        }
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun showOverlay(info: CallerInfo, isPreview: Boolean, isOutgoing: Boolean, isSmsSpam: Boolean) {
        removeOverlay()

        val prefs = CallerLensApp.get().prefs
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val view = LayoutInflater.from(this).inflate(R.layout.overlay_caller_id, null)
        overlayView = view

        val cardRoot = view.findViewById<LinearLayout>(R.id.overlayCardRoot)
        val accentBar = view.findViewById<View>(R.id.overlayAccentBar)
        val statusDot = view.findViewById<View>(R.id.overlayStatusDot)
        val badgeText = view.findViewById<TextView>(R.id.overlayBadgeText)
        val sourceChip = view.findViewById<TextView>(R.id.overlaySourceChip)
        val closeBtn = view.findViewById<ImageButton>(R.id.overlayCloseBtn)
        val avatarText = view.findViewById<TextView>(R.id.overlayAvatar)
        val callerName = view.findViewById<TextView>(R.id.overlayCallerName)
        val callerNumber = view.findViewById<TextView>(R.id.overlayCallerNumber)
        val locationText = view.findViewById<TextView>(R.id.overlayLocation)
        val spamReasonBox = view.findViewById<LinearLayout>(R.id.overlaySpamReasonBox)
        val spamReasonText = view.findViewById<TextView>(R.id.overlaySpamReason)
        val btnRecord = view.findViewById<TextView>(R.id.overlayBtnRecord)
        val btnCopy = view.findViewById<TextView>(R.id.overlayBtnCopy)
        val btnSpam = view.findViewById<TextView>(R.id.overlayBtnSpam)
        val btnDismiss = view.findViewById<TextView>(R.id.overlayBtnDismiss)

        fun updateRecButton() {
            val rec = CallRecorderService.isRecording
            btnRecord.text = if (rec) "■ Stop" else "● Rec"
            btnRecord.setTextColor(if (rec) Color.WHITE else Color.parseColor("#DC2626"))
            btnRecord.setBackgroundResource(if (rec) R.drawable.bg_pill_blue else R.drawable.bg_pill_neutral)
        }
        updateRecButton()
        btnRecord.setOnClickListener {
            if (isPreview) {
                Toast.makeText(this, "Preview: taps start/stop call recording", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!com.callerlens.app.util.PermissionHelper.hasRecordAudioPermission(this)) {
                Toast.makeText(this, "Open CallerLens → Settings → Allow Microphone to record", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            CallRecorderService.toggle(this, info.displayName.ifBlank { info.rawNumber })
            updateRecButton()
        }

        val accentColor = if (info.spamLevel == SpamLevel.NORMAL) {
            com.callerlens.app.util.ThemeManager.current().primary
        } else {
            FormatUtil.spamBadgeColor(info.spamLevel)
        }
        val badgeBg = FormatUtil.spamBadgeBgColor(info.spamLevel)

        accentBar.setBackgroundColor(accentColor)
        cardRoot.background = GradientDrawable().apply {
            setColor(Color.parseColor("#FFFFFF"))
            cornerRadius = dp(28).toFloat()
            setStroke(dp(2), accentColor)
        }
        statusDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(accentColor)
        }

        val callType = when {
            isPreview -> "TEST POPUP"
            isSmsSpam -> "SPAM SMS WARNING"
            isOutgoing -> "OUTGOING CALL"
            else -> "INCOMING CALL"
        }
        badgeText.text = "$callType • ${info.spamLevel.label.uppercase()}"
        badgeText.setTextColor(accentColor)

        sourceChip.text = info.source.label
        sourceChip.background = GradientDrawable().apply {
            setColor(badgeBg)
            cornerRadius = dp(12).toFloat()
        }
        sourceChip.setTextColor(accentColor)

        avatarText.text = FormatUtil.initials(info.displayName, info.rawNumber)
        avatarText.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(FormatUtil.avatarColor(info.rawNumber, info.spamLevel))
        }

        callerName.text = info.displayName
        callerNumber.text = info.rawNumber

        val metaParts = listOfNotNull(
            info.category.takeIf { it.isNotBlank() },
            info.location.takeIf { it.isNotBlank() },
            info.carrier.takeIf { it.isNotBlank() }
        )
        locationText.text = metaParts.joinToString(" • ")

        if (info.spamReason.isNotBlank() && info.spamLevel != SpamLevel.SAFE) {
            spamReasonBox.visibility = View.VISIBLE
            spamReasonBox.background = GradientDrawable().apply {
                setColor(badgeBg)
                cornerRadius = dp(14).toFloat()
            }
            spamReasonText.text = info.spamReason
            spamReasonText.setTextColor(accentColor)
        } else {
            spamReasonBox.visibility = View.GONE
        }

        closeBtn.setOnClickListener {
            removeOverlay()
            stopSelf()
        }
        btnDismiss.setOnClickListener {
            removeOverlay()
            stopSelf()
        }
        btnCopy.setOnClickListener {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText("Caller Number", info.rawNumber))
            Toast.makeText(this, "Copied ${info.rawNumber}", Toast.LENGTH_SHORT).show()
        }
        btnSpam.setOnClickListener {
            val app = CallerLensApp.get()
            if (info.normalizedNumber.isNotEmpty() && !isPreview) {
                app.database.upsertBlockRule(
                    pattern = info.normalizedNumber,
                    label = "Blocked Spam (${info.displayName})",
                    isPrefix = false,
                    action = BlockedRule.ACTION_REJECT,
                    enabled = true
                )
                app.database.upsertDirectoryEntry(
                    phoneNumber = info.rawNumber,
                    name = if (info.displayName.startsWith("Unknown")) "Spam Caller" else info.displayName,
                    category = "Spam",
                    isSpam = true,
                    notes = "Blocked from caller popup"
                )
            }
            Toast.makeText(
                this,
                if (isPreview) "Demo: would block ${info.rawNumber}" else "Blocked ${info.rawNumber}",
                Toast.LENGTH_SHORT
            ).show()
            removeOverlay()
            stopSelf()
        }

        val gravity = when (prefs.overlayPosition) {
            PrefsManager.POS_TOP -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
            PrefsManager.POS_BOTTOM -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            else -> Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL
        }

        val defaultY = when (prefs.overlayPosition) {
            PrefsManager.POS_TOP -> dp(52)
            PrefsManager.POS_BOTTOM -> dp(88)
            else -> prefs.overlayOffsetY
        }

        val displayWidth = resources.displayMetrics.widthPixels
        val cardWidth = (displayWidth * 0.94f).toInt().coerceAtMost(dp(460))

        val params = WindowManager.LayoutParams(
            cardWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            this.gravity = gravity
            y = defaultY
        }
        layoutParams = params

        var initialY = 0
        var initialTouchY = 0f
        var dragging = false
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchY = event.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val delta = (event.rawY - initialTouchY).toInt()
                    if (abs(delta) > dp(6)) dragging = true
                    if (dragging) {
                        params.y = if (prefs.overlayPosition == PrefsManager.POS_BOTTOM) {
                            initialY - delta
                        } else {
                            initialY + delta
                        }
                        try {
                            wm.updateViewLayout(view, params)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging && prefs.overlayPosition == PrefsManager.POS_CENTER) {
                        prefs.overlayOffsetY = params.y
                    }
                    dragging
                }
                else -> false
            }
        }

        try {
            wm.addView(view, params)
        } catch (_: Exception) {
            stopSelf()
            return
        }

        view.alpha = 0f
        view.translationY = -dp(20).toFloat()
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(220)
            .start()

        mainHandler.removeCallbacks(autoDismissRunnable)
        val durationMs = (if (isPreview) 8 else prefs.overlayDurationSec) * 1000L
        mainHandler.postDelayed(autoDismissRunnable, durationMs)
    }

    private fun removeOverlay() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        val v = overlayView
        if (v != null) {
            try {
                windowManager?.removeView(v)
            } catch (_: Exception) {
            }
            overlayView = null
        }
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    private fun extractCallerInfo(intent: Intent): CallerInfo {
        val spamName = intent.getStringExtra(EXTRA_SPAM_LEVEL) ?: SpamLevel.NORMAL.name
        val sourceName = intent.getStringExtra(EXTRA_SOURCE) ?: CallerSource.INDIA_INTEL.name
        return CallerInfo(
            rawNumber = intent.getStringExtra(EXTRA_NUMBER) ?: "Unknown",
            normalizedNumber = intent.getStringExtra(EXTRA_NORMALIZED) ?: "",
            displayName = intent.getStringExtra(EXTRA_NAME) ?: "Unknown Caller",
            category = intent.getStringExtra(EXTRA_CATEGORY) ?: "",
            carrier = intent.getStringExtra(EXTRA_CARRIER) ?: "",
            location = intent.getStringExtra(EXTRA_LOCATION) ?: "",
            source = try { CallerSource.valueOf(sourceName) } catch (_: Exception) { CallerSource.UNKNOWN },
            spamLevel = FormatUtil.parseSpamLevel(spamName),
            spamScore = intent.getIntExtra(EXTRA_SPAM_SCORE, 10),
            spamReason = intent.getStringExtra(EXTRA_SPAM_REASON) ?: ""
        )
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val ACTION_SHOW = "com.callerlens.app.OVERLAY_SHOW"
        const val ACTION_PREVIEW = "com.callerlens.app.OVERLAY_PREVIEW"
        const val ACTION_DISMISS = "com.callerlens.app.OVERLAY_DISMISS"
        private const val NOTIF_ID = 4101

        const val EXTRA_NUMBER = "number"
        const val EXTRA_NORMALIZED = "normalized"
        const val EXTRA_NAME = "name"
        const val EXTRA_CATEGORY = "category"
        const val EXTRA_CARRIER = "carrier"
        const val EXTRA_LOCATION = "location"
        const val EXTRA_SOURCE = "source"
        const val EXTRA_SPAM_LEVEL = "spam_level"
        const val EXTRA_SPAM_SCORE = "spam_score"
        const val EXTRA_SPAM_REASON = "spam_reason"
        const val EXTRA_IS_OUTGOING = "is_outgoing"
        const val EXTRA_IS_SMS_SPAM = "is_sms_spam"

        fun show(
            context: Context,
            info: CallerInfo,
            isPreview: Boolean = false,
            isOutgoing: Boolean = false,
            isSmsSpam: Boolean = false
        ) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = if (isPreview) ACTION_PREVIEW else ACTION_SHOW
                putExtra(EXTRA_NUMBER, info.rawNumber)
                putExtra(EXTRA_NORMALIZED, info.normalizedNumber)
                putExtra(EXTRA_NAME, info.displayName)
                putExtra(EXTRA_CATEGORY, info.category)
                putExtra(EXTRA_CARRIER, info.carrier)
                putExtra(EXTRA_LOCATION, info.location)
                putExtra(EXTRA_SOURCE, info.source.name)
                putExtra(EXTRA_SPAM_LEVEL, info.spamLevel.name)
                putExtra(EXTRA_SPAM_SCORE, info.spamScore)
                putExtra(EXTRA_SPAM_REASON, info.spamReason)
                putExtra(EXTRA_IS_OUTGOING, isOutgoing)
                putExtra(EXTRA_IS_SMS_SPAM, isSmsSpam)
            }
            try {
                context.startForegroundService(intent)
            } catch (_: Exception) {
                try {
                    context.startService(intent)
                } catch (_: Exception) {
                }
            }
        }

        fun dismiss(context: Context) {
            val intent = Intent(context, OverlayService::class.java).apply {
                action = ACTION_DISMISS
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}

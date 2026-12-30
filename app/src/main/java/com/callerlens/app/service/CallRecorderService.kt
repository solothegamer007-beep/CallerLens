package com.callerlens.app.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.callerlens.app.CallerLensApp
import com.callerlens.app.R
import com.callerlens.app.ui.MainActivity
import com.callerlens.app.util.PermissionHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CallRecorderService : Service() {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val label = intent.getStringExtra(EXTRA_LABEL) ?: "Call"
                startRecording(label)
            }
            ACTION_STOP -> {
                stopRecording(showToast = true)
                stopSelf()
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startRecording(rawLabel: String) {
        if (!PermissionHelper.hasRecordAudioPermission(this)) {
            Toast.makeText(this, "Grant Microphone permission in Settings to record calls", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        if (isRecording) return

        val dir = recordingsDir(this).apply { mkdirs() }
        val safeLabel = rawLabel.replace(Regex("[^a-zA-Z0-9+]"), "_").take(24).ifEmpty { "Call" }
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "CallerLens_${safeLabel}_$ts.m4a")
        currentFile = outFile

        // Start foreground microphone service (required on Android 14+)
        val stopIntent = PendingIntent.getBroadcast(
            this, 7101,
            Intent(this, ActionReceiver::class.java).apply { action = ActionReceiver.ACTION_STOP_RECORDING },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openIntent = PendingIntent.getActivity(
            this, 7102,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CallerLensApp.CHANNEL_CALLER_ID)
            .setSmallIcon(R.drawable.ic_shield_phone)
            .setColor(Color.parseColor("#DC2626"))
            .setContentTitle("Recording Call • $rawLabel")
            .setContentText("Tip: turn on Speakerphone for clearest two-way audio")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (_: Exception) {
        }

        // Try VOICE_COMMUNICATION first, then MIC fallback
        val sources = listOf(MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.MIC)
        var started = false
        for (src in sources) {
            try {
                val r = MediaRecorder(this)
                r.setAudioSource(src)
                r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setAudioEncodingBitRate(96_000)
                r.setAudioSamplingRate(44_100)
                r.setOutputFile(outFile.absolutePath)
                r.prepare()
                r.start()
                recorder = r
                isRecording = true
                started = true
                break
            } catch (_: Exception) {
                try { outFile.delete() } catch (_: Exception) {}
            }
        }

        if (started) {
            Toast.makeText(this, "Recording started (use Speakerphone for best audio)", Toast.LENGTH_SHORT).show()
        } else {
            isRecording = false
            currentFile = null
            Toast.makeText(this, "Could not start recording — mic may be busy", Toast.LENGTH_LONG).show()
            stopSelf()
        }
    }

    private fun stopRecording(showToast: Boolean) {
        val r = recorder
        recorder = null
        isRecording = false
        try {
            r?.stop()
        } catch (_: Exception) {
            try { currentFile?.delete() } catch (_: Exception) {}
            currentFile = null
        } finally {
            try { r?.release() } catch (_: Exception) {}
        }
        if (showToast && currentFile?.exists() == true) {
            Toast.makeText(this, "Saved: ${currentFile?.name}", Toast.LENGTH_LONG).show()
        }
        currentFile = null
    }

    override fun onDestroy() {
        if (isRecording) stopRecording(showToast = false)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.callerlens.app.REC_START"
        const val ACTION_STOP = "com.callerlens.app.REC_STOP"
        const val EXTRA_LABEL = "rec_label"
        private const val NOTIF_ID = 4201

        @Volatile
        var isRecording: Boolean = false
            private set

        fun recordingsDir(context: Context): File {
            val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
            return File(base, "CallRecordings")
        }

        fun listRecordings(context: Context): List<File> {
            val dir = recordingsDir(context)
            if (!dir.exists()) return emptyList()
            return dir.listFiles { f -> f.isFile && f.extension.equals("m4a", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
        }

        fun toggle(context: Context, label: String): Boolean {
            return if (isRecording) {
                stop(context)
                false
            } else {
                start(context, label)
                true
            }
        }

        fun start(context: Context, label: String) {
            val intent = Intent(context, CallRecorderService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LABEL, label)
            }
            try {
                context.startForegroundService(intent)
            } catch (_: Exception) {
                try { context.startService(intent) } catch (_: Exception) {}
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, CallRecorderService::class.java).apply {
                action = ACTION_STOP
            }
            try { context.startService(intent) } catch (_: Exception) {}
        }
    }
}

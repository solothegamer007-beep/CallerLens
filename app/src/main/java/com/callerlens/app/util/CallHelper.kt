package com.callerlens.app.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.callerlens.app.CallerLensApp
import com.callerlens.app.data.LookupEngine
import com.callerlens.app.service.CallerScreeningService
import com.callerlens.app.service.OverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object CallHelper {

    /**
     * Places a call (direct ACTION_CALL if permitted, otherwise ACTION_DIAL),
     * immediately resolves and logs the outgoing caller name, pops up a notification/overlay
     * with the name, and runs a fast background internet lookup if unsaved.
     */
    fun dialAndIdentify(context: Context, rawNumber: String, scope: CoroutineScope) {
        val number = rawNumber.trim()
        if (number.isEmpty()) return

        val app = CallerLensApp.get()
        val engine = LookupEngine(context, app.database, app.prefs)

        // 1. Instant local lookup
        val fastInfo = engine.identifyLocal(number)
        app.database.logScreenedCall(fastInfo, "OUTGOING")
        CallerScreeningService.postCallerIdNotification(context, fastInfo, isOutgoing = true)
        if (app.prefs.overlayEnabled && PermissionHelper.canDrawOverlays(context)) {
            OverlayService.show(context, fastInfo, isOutgoing = true)
        }

        // 2. Place call right away (never block the user waiting for internet!)
        val hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val intent = Intent(
            if (hasCallPerm && app.prefs.directCallEnabled) Intent.ACTION_CALL else Intent.ACTION_DIAL,
            Uri.parse("tel:${Uri.encode(number)}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open phone dialer", Toast.LENGTH_SHORT).show()
        }

        // 3. Fast background internet search if name is not saved locally
        if (engine.needsOnlineSearch(fastInfo)) {
            scope.launch(Dispatchers.IO) {
                val upgraded = engine.searchOnlineParallel(number, fastInfo)
                if (upgraded != null) {
                    app.database.logScreenedCall(upgraded, "OUTGOING")
                    CallerScreeningService.postCallerIdNotification(context, upgraded, isOutgoing = true)
                    if (app.prefs.overlayEnabled && PermissionHelper.canDrawOverlays(context)) {
                        OverlayService.show(context, upgraded, isOutgoing = true)
                    }
                }
            }
        }
    }
}

package com.callerlens.app.util

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.callerlens.app.CallerLensApp
import java.io.File

/**
 * Optional zero-login Gmail / Google Drive / Google Contacts backup helper.
 * Exports standard .vcf (vCard 3.0) files that Google Contacts and Gmail import directly.
 */
object GmailBackupHelper {

    fun shareVCardBackup(context: Context, targetGmail: String = "") {
        try {
            val app = CallerLensApp.get()
            val vcf = app.database.exportContactsToVCard()
            if (vcf.isBlank()) {
                Toast.makeText(context, "No contacts to back up yet — sync contacts first", Toast.LENGTH_SHORT).show()
                return
            }
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, "CallerLens_Contacts_Backup.vcf")
            file.writeText(vcf)

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/x-vcard"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "CallerLens Contacts Backup (.vcf)")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Attached is your CallerLens contact backup (.vcf). Open on Android or import at contacts.google.com."
                )
                if (targetGmail.isNotBlank()) {
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(targetGmail))
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            app.prefs.lastGmailBackupAt = System.currentTimeMillis()
            context.startActivity(Intent.createChooser(intent, "Upload / Send Contacts Backup"))
        } catch (e: Exception) {
            Toast.makeText(context, "Backup failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}

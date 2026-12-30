package com.callerlens.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.callerlens.app.model.SyncedContact

object ContactsSyncManager {

    fun sync(context: Context, db: CallerDatabase, prefs: PrefsManager): Int {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return 0

        val results = LinkedHashMap<String, SyncedContact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL,
            ContactsContract.CommonDataKinds.Phone.STARRED
        )

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.STARRED} DESC, ${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idxId = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val idxName = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val idxNum = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val idxType = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val idxLabel = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LABEL)
                val idxStar = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)

                while (cursor.moveToNext()) {
                    val rawNum = if (idxNum >= 0) cursor.getString(idxNum)?.trim().orEmpty() else ""
                    if (rawNum.isEmpty()) continue
                    val norm = IndianNumberIntel.normalizeNumber(rawNum)
                    if (norm.isEmpty()) continue
                    if (results.containsKey(norm)) continue

                    val name = (if (idxName >= 0) cursor.getString(idxName) else null)?.trim().orEmpty()
                    if (name.isEmpty()) continue

                    val contactId = if (idxId >= 0) cursor.getString(idxId).orEmpty() else ""
                    val typeInt = if (idxType >= 0) cursor.getInt(idxType) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    val customLabel = if (idxLabel >= 0) cursor.getString(idxLabel) else null
                    val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                        context.resources, typeInt, customLabel
                    ).toString()
                    val starred = idxStar >= 0 && cursor.getInt(idxStar) == 1

                    results[norm] = SyncedContact(
                        contactId = contactId,
                        name = name,
                        phoneNumber = rawNum,
                        normalizedNumber = norm,
                        last10 = IndianNumberIntel.last10Digits(rawNum),
                        label = label,
                        starred = starred
                    )
                }
            }
        } catch (_: Exception) {
            return 0
        }

        val list = results.values.toList()
        db.replaceSyncedContacts(list)
        prefs.lastContactsSyncAt = System.currentTimeMillis()
        return list.size
    }
}

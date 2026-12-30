package com.callerlens.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.callerlens.app.model.SyncedContact

object ContactsSyncManager {

    /**
     * Reads on-device Google / Gmail contact accounts WITHOUT forcing any login!
     */
    fun listGoogleAccounts(context: Context): List<String> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return emptyList()

        val accounts = LinkedHashSet<String>()
        try {
            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(
                    ContactsContract.RawContacts.ACCOUNT_NAME,
                    ContactsContract.RawContacts.ACCOUNT_TYPE
                ),
                "${ContactsContract.RawContacts.ACCOUNT_TYPE} = ?",
                arrayOf("com.google"),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    val email = c.getString(0)?.trim().orEmpty()
                    if (email.contains("@")) accounts.add(email)
                }
            }
        } catch (_: Exception) {
        }
        return accounts.toList()
    }

    fun sync(context: Context, db: CallerDatabase, prefs: PrefsManager, gmailFilter: String = prefs.connectedGmail): Int {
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

        // Optional filter by selected Gmail account contact IDs
        val allowedContactIds: Set<String>? = if (gmailFilter.isNotBlank()) {
            val set = mutableSetOf<String>()
            try {
                context.contentResolver.query(
                    ContactsContract.RawContacts.CONTENT_URI,
                    arrayOf(ContactsContract.RawContacts.CONTACT_ID),
                    "${ContactsContract.RawContacts.ACCOUNT_NAME} = ?",
                    arrayOf(gmailFilter),
                    null
                )?.use { rc ->
                    while (rc.moveToNext()) {
                        rc.getString(0)?.let { set.add(it) }
                    }
                }
            } catch (_: Exception) {
            }
            if (set.isEmpty()) null else set
        } else null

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
                    val contactId = if (idxId >= 0) cursor.getString(idxId).orEmpty() else ""
                    if (allowedContactIds != null && contactId !in allowedContactIds) continue

                    val rawNum = if (idxNum >= 0) cursor.getString(idxNum)?.trim().orEmpty() else ""
                    if (rawNum.isEmpty()) continue
                    val norm = IndianNumberIntel.normalizeNumber(rawNum)
                    if (norm.isEmpty() || results.containsKey(norm)) continue

                    val name = (if (idxName >= 0) cursor.getString(idxName) else null)?.trim().orEmpty()
                    if (name.isEmpty()) continue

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
                        starred = starred,
                        iconKey = if (starred) "star" else "person",
                        accountName = gmailFilter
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

package com.callerlens.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.callerlens.app.model.BlockedRule
import com.callerlens.app.model.CallerInfo
import com.callerlens.app.model.CallerSource
import com.callerlens.app.model.DirectoryEntry
import com.callerlens.app.model.ScreenedCall
import com.callerlens.app.model.SpamLevel
import com.callerlens.app.model.SpamMessageRecord
import com.callerlens.app.model.SyncedContact

class CallerDatabase(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        createTables(db)
        seedInitialData(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createSyncedContactsTable(db)
        }
        if (oldVersion < 3) {
            try { db.execSQL("ALTER TABLE synced_contacts ADD COLUMN icon_key TEXT NOT NULL DEFAULT 'person'") } catch (_: Exception) {}
            try { db.execSQL("ALTER TABLE synced_contacts ADD COLUMN account_name TEXT NOT NULL DEFAULT ''") } catch (_: Exception) {}
            try { db.execSQL("ALTER TABLE directory_entries ADD COLUMN icon_key TEXT NOT NULL DEFAULT 'person'") } catch (_: Exception) {}
            createSpamMessagesTable(db)
        }
    }

    private fun createTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS directory_entries (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                phone_number TEXT NOT NULL,
                normalized_number TEXT NOT NULL UNIQUE,
                name TEXT NOT NULL,
                category TEXT NOT NULL,
                is_spam INTEGER NOT NULL DEFAULT 0,
                notes TEXT NOT NULL DEFAULT '',
                icon_key TEXT NOT NULL DEFAULT 'person',
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_dir_norm ON directory_entries(normalized_number)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS blocked_rules (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                pattern TEXT NOT NULL UNIQUE,
                label TEXT NOT NULL,
                is_prefix INTEGER NOT NULL DEFAULT 0,
                action TEXT NOT NULL DEFAULT 'REJECT',
                enabled INTEGER NOT NULL DEFAULT 1,
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS screened_calls (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                raw_number TEXT NOT NULL,
                normalized_number TEXT NOT NULL,
                display_name TEXT NOT NULL,
                category TEXT NOT NULL,
                location TEXT NOT NULL,
                carrier TEXT NOT NULL,
                source TEXT NOT NULL,
                spam_level TEXT NOT NULL,
                spam_score INTEGER NOT NULL,
                spam_reason TEXT NOT NULL,
                action_taken TEXT NOT NULL,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_calls_ts ON screened_calls(timestamp DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS lookup_cache (
                normalized_number TEXT PRIMARY KEY,
                display_name TEXT NOT NULL,
                category TEXT NOT NULL,
                carrier TEXT NOT NULL,
                location TEXT NOT NULL,
                spam_score INTEGER NOT NULL,
                spam_reason TEXT NOT NULL,
                cached_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        createSyncedContactsTable(db)
        createSpamMessagesTable(db)
    }

    private fun createSyncedContactsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS synced_contacts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                contact_id TEXT NOT NULL,
                name TEXT NOT NULL,
                phone_number TEXT NOT NULL,
                normalized_number TEXT NOT NULL UNIQUE,
                last10 TEXT NOT NULL,
                label TEXT NOT NULL DEFAULT 'Mobile',
                starred INTEGER NOT NULL DEFAULT 0,
                icon_key TEXT NOT NULL DEFAULT 'person',
                account_name TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sc_last10 ON synced_contacts(last10)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sc_name ON synced_contacts(name)")
    }

    private fun createSpamMessagesTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS spam_messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sender TEXT NOT NULL,
                body TEXT NOT NULL,
                reason TEXT NOT NULL,
                score INTEGER NOT NULL,
                timestamp INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sms_ts ON spam_messages(timestamp DESC)")
    }

    private fun seedInitialData(db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        val defaultRules = listOf(
            BlockedRule(pattern = "140", label = "TRAI Telemarketers (140*)", isPrefix = true, action = BlockedRule.ACTION_SILENCE, enabled = false, createdAt = now),
            BlockedRule(pattern = "+91140", label = "India Promo (+91-140*)", isPrefix = true, action = BlockedRule.ACTION_SILENCE, enabled = false, createdAt = now)
        )
        for (r in defaultRules) {
            val cv = ContentValues().apply {
                put("pattern", r.pattern)
                put("label", r.label)
                put("is_prefix", if (r.isPrefix) 1 else 0)
                put("action", r.action)
                put("enabled", if (r.enabled) 1 else 0)
                put("created_at", r.createdAt)
            }
            db.insertWithOnConflict("blocked_rules", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }

        val seedEntries = listOf(
            DirectoryEntry(phoneNumber = "1930", normalizedNumber = "1930", name = "National Cyber Crime Helpline", category = "Government", isSpam = false, notes = "Report online financial fraud", iconKey = "medical", updatedAt = now),
            DirectoryEntry(phoneNumber = "1909", normalizedNumber = "1909", name = "TRAI DND Complaint", category = "Telecom", isSpam = false, notes = "Do Not Disturb spam reporting", iconKey = "work", updatedAt = now),
            DirectoryEntry(phoneNumber = "112", normalizedNumber = "112", name = "Emergency Response India", category = "Emergency", isSpam = false, notes = "Police, Fire & Ambulance", iconKey = "medical", updatedAt = now),
            DirectoryEntry(phoneNumber = "1800112211", normalizedNumber = "1800112211", name = "SBI Customer Care", category = "Banking", isSpam = false, notes = "Official toll-free support", iconKey = "work", updatedAt = now),
            DirectoryEntry(phoneNumber = "18001080", normalizedNumber = "18001080", name = "ICICI Bank Support", category = "Banking", isSpam = false, notes = "Official toll-free support", iconKey = "work", updatedAt = now),
            DirectoryEntry(phoneNumber = "18001600", normalizedNumber = "18001600", name = "HDFC Bank Support", category = "Banking", isSpam = false, notes = "Official toll-free support", iconKey = "work", updatedAt = now)
        )
        for (e in seedEntries) {
            val cv = ContentValues().apply {
                put("phone_number", e.phoneNumber)
                put("normalized_number", e.normalizedNumber)
                put("name", e.name)
                put("category", e.category)
                put("is_spam", if (e.isSpam) 1 else 0)
                put("notes", e.notes)
                put("icon_key", e.iconKey)
                put("updated_at", e.updatedAt)
            }
            db.insertWithOnConflict("directory_entries", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    // --- Synced Contacts with Cute Icons & Strong T9 Search ---

    fun getExistingIconMap(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        readableDatabase.rawQuery("SELECT normalized_number, icon_key FROM synced_contacts", null).use { c ->
            while (c.moveToNext()) {
                val key = c.getString(1)
                if (!key.isNullOrBlank()) map[c.getString(0)] = key
            }
        }
        return map
    }

    fun replaceSyncedContacts(contacts: List<SyncedContact>) {
        val existingIcons = getExistingIconMap()
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Keep locally added contacts (contact_id starting with "local_")
            db.delete("synced_contacts", "contact_id NOT LIKE 'local_%'", null)
            for (c in contacts) {
                val chosenIcon = existingIcons[c.normalizedNumber] ?: c.iconKey.ifEmpty { "person" }
                val cv = ContentValues().apply {
                    put("contact_id", c.contactId)
                    put("name", c.name)
                    put("phone_number", c.phoneNumber)
                    put("normalized_number", c.normalizedNumber)
                    put("last10", c.last10)
                    put("label", c.label)
                    put("starred", if (c.starred) 1 else 0)
                    put("icon_key", chosenIcon)
                    put("account_name", c.accountName)
                }
                db.insertWithOnConflict("synced_contacts", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertLocalContact(
        name: String,
        phoneNumber: String,
        label: String = "Mobile",
        iconKey: String = "person",
        starred: Boolean = false
    ): Long {
        val norm = IndianNumberIntel.normalizeNumber(phoneNumber)
        if (norm.isEmpty() || name.isBlank()) return -1L
        val cv = ContentValues().apply {
            put("contact_id", "local_${norm.hashCode()}")
            put("name", name.trim())
            put("phone_number", phoneNumber.trim())
            put("normalized_number", norm)
            put("last10", IndianNumberIntel.last10Digits(phoneNumber))
            put("label", label.trim().ifEmpty { "Mobile" })
            put("starred", if (starred) 1 else 0)
            put("icon_key", iconKey.ifEmpty { "person" })
            put("account_name", "")
        }
        return writableDatabase.insertWithOnConflict("synced_contacts", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateContactIcon(normalizedNumber: String, iconKey: String) {
        val cv = ContentValues().apply { put("icon_key", iconKey) }
        writableDatabase.update("synced_contacts", cv, "normalized_number = ?", arrayOf(normalizedNumber))
    }

    fun findSyncedContact(rawNumber: String): SyncedContact? {
        val norm = IndianNumberIntel.normalizeNumber(rawNumber)
        val last10 = IndianNumberIntel.last10Digits(rawNumber)
        val sql = if (last10.length >= 7) {
            "SELECT * FROM synced_contacts WHERE normalized_number = ? OR last10 = ? OR last10 LIKE ? LIMIT 1"
        } else {
            "SELECT * FROM synced_contacts WHERE normalized_number = ? OR phone_number = ? LIMIT 1"
        }
        val args = if (last10.length >= 7) arrayOf(norm, last10, "%${last10.takeLast(8)}") else arrayOf(norm, rawNumber.trim())
        readableDatabase.rawQuery(sql, args).use { c ->
            if (c.moveToFirst()) return readSyncedContact(c)
        }
        return null
    }

    /**
     * Strong search engine: matches exact digits, partial normalized/last10, multi-word fuzzy name,
     * label/category, AND classic T9 dialpad digits (e.g. 7642 -> Rohan)!
     */
    fun searchSyncedContacts(query: String, limit: Int = 300): List<SyncedContact> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            val list = mutableListOf<SyncedContact>()
            readableDatabase.rawQuery(
                "SELECT * FROM synced_contacts ORDER BY starred DESC, name COLLATE NOCASE ASC LIMIT ?",
                arrayOf(limit.toString())
            ).use { c -> while (c.moveToNext()) list.add(readSyncedContact(c)) }
            return list
        }

        val all = mutableListOf<SyncedContact>()
        readableDatabase.rawQuery(
            "SELECT * FROM synced_contacts ORDER BY starred DESC, name COLLATE NOCASE ASC",
            null
        ).use { c -> while (c.moveToNext()) all.add(readSyncedContact(c)) }

        val qLower = trimmed.lowercase()
        val qDigits = IndianNumberIntel.digitsOnly(trimmed)
        val isPureDigits = qDigits.isNotEmpty() && trimmed.all { it.isDigit() || it == '+' || it == ' ' || it == '-' }
        val tokens = qLower.split(Regex("\\s+")).filter { it.isNotBlank() }

        val scored = mutableListOf<Pair<Int, SyncedContact>>()
        for (c in all) {
            val nameLower = c.name.lowercase()
            val labelLower = c.label.lowercase()
            val phoneDigits = IndianNumberIntel.digitsOnly(c.phoneNumber)
            val normDigits = IndianNumberIntel.digitsOnly(c.normalizedNumber)

            var score = 0
            if (nameLower.startsWith(qLower)) score += 100
            else if (nameLower.contains(qLower)) score += 75
            else if (tokens.size > 1 && tokens.all { nameLower.contains(it) }) score += 65
            else if (labelLower.contains(qLower)) score += 40

            if (qDigits.isNotEmpty()) {
                when {
                    c.last10.startsWith(qDigits) || phoneDigits.startsWith(qDigits) -> score += 95
                    c.last10.contains(qDigits) || normDigits.contains(qDigits) -> score += 80
                }
                if (isPureDigits && qDigits.length in 2..8) {
                    val t9 = toT9(nameLower)
                    if (t9.startsWith(qDigits)) score += 88
                    else if (t9.contains(qDigits)) score += 60
                }
            }

            if (score > 0) {
                if (c.starred) score += 5
                scored.add(score to c)
            }
        }

        return scored.sortedByDescending { it.first }.take(limit).map { it.second }
    }

    private fun toT9(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                'a', 'b', 'c' -> sb.append('2')
                'd', 'e', 'f' -> sb.append('3')
                'g', 'h', 'i' -> sb.append('4')
                'j', 'k', 'l' -> sb.append('5')
                'm', 'n', 'o' -> sb.append('6')
                'p', 'q', 'r', 's' -> sb.append('7')
                't', 'u', 'v' -> sb.append('8')
                'w', 'x', 'y', 'z' -> sb.append('9')
                in '0'..'9' -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun getSyncedContactsCount(): Int = scalarCount("SELECT COUNT(*) FROM synced_contacts")

    fun getAllSyncedContacts(): List<SyncedContact> {
        val list = mutableListOf<SyncedContact>()
        readableDatabase.rawQuery("SELECT * FROM synced_contacts ORDER BY name COLLATE NOCASE ASC", null).use { c ->
            while (c.moveToNext()) list.add(readSyncedContact(c))
        }
        return list
    }

    private fun readSyncedContact(c: android.database.Cursor) = SyncedContact(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        contactId = c.getString(c.getColumnIndexOrThrow("contact_id")),
        name = c.getString(c.getColumnIndexOrThrow("name")),
        phoneNumber = c.getString(c.getColumnIndexOrThrow("phone_number")),
        normalizedNumber = c.getString(c.getColumnIndexOrThrow("normalized_number")),
        last10 = c.getString(c.getColumnIndexOrThrow("last10")),
        label = c.getString(c.getColumnIndexOrThrow("label")),
        starred = c.getInt(c.getColumnIndexOrThrow("starred")) == 1,
        iconKey = c.getString(c.getColumnIndexOrThrow("icon_key")).ifEmpty { "person" },
        accountName = c.getString(c.getColumnIndexOrThrow("account_name")).orEmpty()
    )

    // --- Spam SMS Log ---

    fun logSpamMessage(sender: String, body: String, reason: String, score: Int): Long {
        val cv = ContentValues().apply {
            put("sender", sender)
            put("body", body)
            put("reason", reason)
            put("score", score)
            put("timestamp", System.currentTimeMillis())
        }
        return writableDatabase.insert("spam_messages", null, cv)
    }

    fun getSpamMessages(limit: Int = 50): List<SpamMessageRecord> {
        val list = mutableListOf<SpamMessageRecord>()
        readableDatabase.rawQuery("SELECT * FROM spam_messages ORDER BY timestamp DESC LIMIT ?", arrayOf(limit.toString())).use { c ->
            while (c.moveToNext()) {
                list.add(
                    SpamMessageRecord(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        sender = c.getString(c.getColumnIndexOrThrow("sender")),
                        body = c.getString(c.getColumnIndexOrThrow("body")),
                        reason = c.getString(c.getColumnIndexOrThrow("reason")),
                        score = c.getInt(c.getColumnIndexOrThrow("score")),
                        timestamp = c.getLong(c.getColumnIndexOrThrow("timestamp"))
                    )
                )
            }
        }
        return list
    }

    // --- Directory CRUD ---

    fun upsertDirectoryEntry(
        phoneNumber: String,
        name: String,
        category: String,
        isSpam: Boolean,
        notes: String = "",
        iconKey: String = "person"
    ): Long {
        val norm = IndianNumberIntel.normalizeNumber(phoneNumber)
        if (norm.isEmpty()) return -1L
        val cv = ContentValues().apply {
            put("phone_number", phoneNumber.trim())
            put("normalized_number", norm)
            put("name", name.trim())
            put("category", category.trim().ifEmpty { if (isSpam) "Spam" else "Personal" })
            put("is_spam", if (isSpam) 1 else 0)
            put("notes", notes.trim())
            put("icon_key", iconKey.ifEmpty { "person" })
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.insertWithOnConflict(
            "directory_entries", null, cv, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun findDirectoryEntry(rawNumber: String): DirectoryEntry? {
        val norm = IndianNumberIntel.normalizeNumber(rawNumber)
        val last10 = IndianNumberIntel.last10Digits(rawNumber)
        val sql = if (last10.length == 10) {
            "SELECT * FROM directory_entries WHERE normalized_number = ? OR normalized_number LIKE ? OR phone_number = ? LIMIT 1"
        } else {
            "SELECT * FROM directory_entries WHERE normalized_number = ? OR phone_number = ? LIMIT 1"
        }
        val args = if (last10.length == 10) arrayOf(norm, "%$last10", rawNumber.trim()) else arrayOf(norm, rawNumber.trim())
        readableDatabase.rawQuery(sql, args).use { c ->
            if (c.moveToFirst()) return readDirectory(c)
        }
        return null
    }

    fun getAllDirectoryEntries(query: String = ""): List<DirectoryEntry> {
        val list = mutableListOf<DirectoryEntry>()
        val trimmed = query.trim()
        val cursor = if (trimmed.isEmpty()) {
            readableDatabase.rawQuery("SELECT * FROM directory_entries ORDER BY updated_at DESC", null)
        } else {
            val like = "%$trimmed%"
            readableDatabase.rawQuery(
                "SELECT * FROM directory_entries WHERE name LIKE ? OR phone_number LIKE ? OR category LIKE ? ORDER BY updated_at DESC",
                arrayOf(like, like, like)
            )
        }
        cursor.use { c -> while (c.moveToNext()) list.add(readDirectory(c)) }
        return list
    }

    fun deleteDirectoryEntry(id: Long) {
        writableDatabase.delete("directory_entries", "id = ?", arrayOf(id.toString()))
    }

    private fun readDirectory(c: android.database.Cursor) = DirectoryEntry(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        phoneNumber = c.getString(c.getColumnIndexOrThrow("phone_number")),
        normalizedNumber = c.getString(c.getColumnIndexOrThrow("normalized_number")),
        name = c.getString(c.getColumnIndexOrThrow("name")),
        category = c.getString(c.getColumnIndexOrThrow("category")),
        isSpam = c.getInt(c.getColumnIndexOrThrow("is_spam")) == 1,
        notes = c.getString(c.getColumnIndexOrThrow("notes")),
        iconKey = c.getString(c.getColumnIndexOrThrow("icon_key")).ifEmpty { "person" },
        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"))
    )

    // --- Block Rules CRUD ---

    fun upsertBlockRule(
        pattern: String,
        label: String,
        isPrefix: Boolean,
        action: String = BlockedRule.ACTION_REJECT,
        enabled: Boolean = true
    ): Long {
        val cleaned = pattern.trim().replace(" ", "").replace("-", "")
        if (cleaned.isEmpty()) return -1L
        val cv = ContentValues().apply {
            put("pattern", cleaned)
            put("label", label.trim().ifEmpty { if (isPrefix) "Prefix $cleaned*" else "Blocked $cleaned" })
            put("is_prefix", if (isPrefix) 1 else 0)
            put("action", action)
            put("enabled", if (enabled) 1 else 0)
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertWithOnConflict("blocked_rules", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun setBlockRuleEnabled(id: Long, enabled: Boolean) {
        val cv = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
        writableDatabase.update("blocked_rules", cv, "id = ?", arrayOf(id.toString()))
    }

    fun deleteBlockRule(id: Long) {
        writableDatabase.delete("blocked_rules", "id = ?", arrayOf(id.toString()))
    }

    fun deleteBlockRuleByPattern(pattern: String) {
        val norm = IndianNumberIntel.normalizeNumber(pattern)
        val clean = pattern.trim().replace(" ", "").replace("-", "")
        writableDatabase.delete("blocked_rules", "pattern = ? OR pattern = ?", arrayOf(clean, norm))
    }

    fun getAllBlockRules(): List<BlockedRule> {
        val list = mutableListOf<BlockedRule>()
        readableDatabase.rawQuery("SELECT * FROM blocked_rules ORDER BY enabled DESC, created_at DESC", null).use { c ->
            while (c.moveToNext()) {
                list.add(
                    BlockedRule(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        pattern = c.getString(c.getColumnIndexOrThrow("pattern")),
                        label = c.getString(c.getColumnIndexOrThrow("label")),
                        isPrefix = c.getInt(c.getColumnIndexOrThrow("is_prefix")) == 1,
                        action = c.getString(c.getColumnIndexOrThrow("action")),
                        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                        createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun matchBlockRule(rawNumber: String): BlockedRule? {
        val norm = IndianNumberIntel.normalizeNumber(rawNumber)
        val digits = IndianNumberIntel.digitsOnly(rawNumber)
        val indiaBody = norm.removePrefix("+91")
        val last10 = IndianNumberIntel.last10Digits(rawNumber)

        val rules = getAllBlockRules().filter { it.enabled }
        for (rule in rules) {
            val p = rule.pattern.trim().replace("*", "")
            if (p.isEmpty()) continue
            val pDigits = IndianNumberIntel.digitsOnly(p)

            val matched = if (rule.isPrefix) {
                rawNumber.startsWith(p) ||
                    norm.startsWith(p) ||
                    (digits.startsWith(pDigits) && pDigits.isNotEmpty()) ||
                    (indiaBody.startsWith(pDigits) && pDigits.isNotEmpty())
            } else {
                val pNorm = IndianNumberIntel.normalizeNumber(p)
                val pLast10 = IndianNumberIntel.last10Digits(p)
                norm == pNorm || rawNumber.trim() == p || (last10.length == 10 && pLast10 == last10)
            }
            if (matched) return rule
        }
        return null
    }

    // --- Screened Call Logs ---

    fun logScreenedCall(info: CallerInfo, actionTaken: String): Long {
        val key = info.normalizedNumber.ifEmpty { info.rawNumber }
        val tenSecAgo = System.currentTimeMillis() - 10_000L
        readableDatabase.rawQuery(
            "SELECT id FROM screened_calls WHERE normalized_number = ? AND timestamp > ? LIMIT 1",
            arrayOf(key, tenSecAgo.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                val id = c.getLong(0)
                if (!info.displayName.startsWith("Unknown") && info.source != CallerSource.INDIA_INTEL) {
                    val upd = ContentValues().apply {
                        put("display_name", info.displayName)
                        put("category", info.category)
                        put("source", info.source.name)
                        put("spam_level", info.spamLevel.name)
                        put("spam_score", info.spamScore)
                        put("spam_reason", info.spamReason)
                    }
                    writableDatabase.update("screened_calls", upd, "id = ?", arrayOf(id.toString()))
                }
                return id
            }
        }

        val cv = ContentValues().apply {
            put("raw_number", info.rawNumber)
            put("normalized_number", key)
            put("display_name", info.displayName)
            put("category", info.category)
            put("location", info.location)
            put("carrier", info.carrier)
            put("source", info.source.name)
            put("spam_level", info.spamLevel.name)
            put("spam_score", info.spamScore)
            put("spam_reason", info.spamReason)
            put("action_taken", actionTaken)
            put("timestamp", info.lookedUpAt)
        }
        return writableDatabase.insert("screened_calls", null, cv)
    }

    fun getScreenedCalls(filter: String = "ALL", query: String = "", limit: Int = 200): List<ScreenedCall> {
        val whereClauses = mutableListOf<String>()
        val args = mutableListOf<String>()

        when (filter) {
            "SPAM" -> whereClauses.add("(spam_score >= 55 OR action_taken IN ('REJECTED','SILENCED'))")
            "BLOCKED" -> whereClauses.add("action_taken IN ('REJECTED','SILENCED')")
            "OUTGOING" -> whereClauses.add("action_taken IN ('OUTGOING','DIALED')")
            "DIALED" -> whereClauses.add("action_taken = 'DIALED'")
            "MISSED" -> whereClauses.add("action_taken = 'MISSED'")
            "INCOMING" -> whereClauses.add("action_taken IN ('INCOMING','ALLOWED')")
            "UNKNOWN" -> whereClauses.add("source NOT IN ('CONTACTS','LOCAL_DIRECTORY')")
        }

        val q = query.trim()
        if (q.isNotEmpty()) {
            whereClauses.add("(display_name LIKE ? OR raw_number LIKE ? OR location LIKE ?)")
            val like = "%$q%"
            args.add(like); args.add(like); args.add(like)
        }

        val where = if (whereClauses.isEmpty()) "" else "WHERE ${whereClauses.joinToString(" AND ")}"
        val sql = "SELECT * FROM screened_calls $where ORDER BY timestamp DESC LIMIT $limit"

        val list = mutableListOf<ScreenedCall>()
        readableDatabase.rawQuery(sql, args.toTypedArray()).use { c ->
            while (c.moveToNext()) {
                list.add(
                    ScreenedCall(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        rawNumber = c.getString(c.getColumnIndexOrThrow("raw_number")),
                        normalizedNumber = c.getString(c.getColumnIndexOrThrow("normalized_number")),
                        displayName = c.getString(c.getColumnIndexOrThrow("display_name")),
                        category = c.getString(c.getColumnIndexOrThrow("category")),
                        location = c.getString(c.getColumnIndexOrThrow("location")),
                        carrier = c.getString(c.getColumnIndexOrThrow("carrier")),
                        source = c.getString(c.getColumnIndexOrThrow("source")),
                        spamLevel = c.getString(c.getColumnIndexOrThrow("spam_level")),
                        spamScore = c.getInt(c.getColumnIndexOrThrow("spam_score")),
                        spamReason = c.getString(c.getColumnIndexOrThrow("spam_reason")),
                        actionTaken = c.getString(c.getColumnIndexOrThrow("action_taken")),
                        timestamp = c.getLong(c.getColumnIndexOrThrow("timestamp"))
                    )
                )
            }
        }
        return list
    }

    fun clearScreenedCalls() {
        writableDatabase.delete("screened_calls", null, null)
        writableDatabase.delete("spam_messages", null, null)
    }

    // --- Cache ---

    fun cacheApiResult(info: CallerInfo) {
        if (info.normalizedNumber.isEmpty()) return
        val cv = ContentValues().apply {
            put("normalized_number", info.normalizedNumber)
            put("display_name", info.displayName)
            put("category", info.category)
            put("carrier", info.carrier)
            put("location", info.location)
            put("spam_score", info.spamScore)
            put("spam_reason", info.spamReason)
            put("cached_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("lookup_cache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getCachedApiResult(normalizedNumber: String, maxAgeMs: Long = 14L * 24 * 60 * 60 * 1000): CallerInfo? {
        if (normalizedNumber.isEmpty()) return null
        val minTime = System.currentTimeMillis() - maxAgeMs
        readableDatabase.rawQuery(
            "SELECT * FROM lookup_cache WHERE normalized_number = ? AND cached_at >= ? LIMIT 1",
            arrayOf(normalizedNumber, minTime.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                val score = c.getInt(c.getColumnIndexOrThrow("spam_score"))
                return CallerInfo(
                    rawNumber = normalizedNumber,
                    normalizedNumber = normalizedNumber,
                    displayName = c.getString(c.getColumnIndexOrThrow("display_name")),
                    category = c.getString(c.getColumnIndexOrThrow("category")),
                    carrier = c.getString(c.getColumnIndexOrThrow("carrier")),
                    location = c.getString(c.getColumnIndexOrThrow("location")),
                    source = CallerSource.CACHE,
                    spamLevel = when {
                        score >= 75 -> SpamLevel.HIGH
                        score >= 40 -> SpamLevel.CAUTION
                        else -> SpamLevel.NORMAL
                    },
                    spamScore = score,
                    spamReason = c.getString(c.getColumnIndexOrThrow("spam_reason")),
                    lookedUpAt = c.getLong(c.getColumnIndexOrThrow("cached_at"))
                )
            }
        }
        return null
    }

    fun clearCache() {
        writableDatabase.delete("lookup_cache", null, null)
    }

    fun getStats(): Stats {
        return Stats(
            totalScreened = scalarCount("SELECT COUNT(*) FROM screened_calls"),
            spamDetected = scalarCount("SELECT COUNT(*) FROM screened_calls WHERE spam_score >= 55 OR action_taken IN ('REJECTED','SILENCED')") +
                scalarCount("SELECT COUNT(*) FROM spam_messages"),
            activeRules = scalarCount("SELECT COUNT(*) FROM blocked_rules WHERE enabled = 1"),
            directoryCount = scalarCount("SELECT COUNT(*) FROM directory_entries"),
            syncedContacts = getSyncedContactsCount()
        )
    }

    private fun scalarCount(sql: String): Int {
        readableDatabase.rawQuery(sql, null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    // --- Export / Import for Gmail & Google Contacts (vCard .vcf & CSV) ---

    fun exportContactsToVCard(): String {
        val sb = StringBuilder()
        val contacts = getAllSyncedContacts()
        val entries = getAllDirectoryEntries().filter { !it.isSpam }

        val seen = mutableSetOf<String>()
        for (c in contacts) {
            if (!seen.add(c.normalizedNumber)) continue
            sb.appendLine("BEGIN:VCARD")
            sb.appendLine("VERSION:3.0")
            sb.appendLine("FN:${c.name}")
            sb.appendLine("TEL;TYPE=CELL:${c.phoneNumber}")
            sb.appendLine("NOTE:CallerLens icon=${c.iconKey}")
            sb.appendLine("END:VCARD")
        }
        for (e in entries) {
            if (!seen.add(e.normalizedNumber)) continue
            sb.appendLine("BEGIN:VCARD")
            sb.appendLine("VERSION:3.0")
            sb.appendLine("FN:${e.name}")
            sb.appendLine("TEL;TYPE=WORK:${e.phoneNumber}")
            sb.appendLine("NOTE:${e.category} (CallerLens icon=${e.iconKey})")
            sb.appendLine("END:VCARD")
        }
        return sb.toString()
    }

    fun importContactsFromVCard(vcf: String): Int {
        var count = 0
        var fn = ""
        var tel = ""
        var icon = "person"
        for (raw in vcf.lineSequence()) {
            val line = raw.trim()
            when {
                line.equals("BEGIN:VCARD", ignoreCase = true) -> {
                    fn = ""; tel = ""; icon = "person"
                }
                line.startsWith("FN:", ignoreCase = true) -> fn = line.substringAfter(":").trim()
                line.startsWith("TEL", ignoreCase = true) && line.contains(":") -> {
                    if (tel.isEmpty()) tel = line.substringAfter(":").trim()
                }
                line.contains("icon=", ignoreCase = true) -> {
                    icon = line.substringAfter("icon=").substringBefore(")").substringBefore(" ").trim().ifEmpty { "person" }
                }
                line.equals("END:VCARD", ignoreCase = true) -> {
                    if (fn.isNotEmpty() && tel.isNotEmpty()) {
                        upsertLocalContact(fn, tel, "Gmail", icon)
                        count++
                    }
                }
            }
        }
        return count
    }

    fun exportDirectoryToCsv(): String {
        val sb = StringBuilder()
        sb.appendLine("phone_number,name,category,is_spam,notes,icon_key")
        for (e in getAllDirectoryEntries()) {
            sb.appendLine(
                listOf(
                    csvEscape(e.phoneNumber),
                    csvEscape(e.name),
                    csvEscape(e.category),
                    if (e.isSpam) "1" else "0",
                    csvEscape(e.notes),
                    csvEscape(e.iconKey)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun importDirectoryFromCsv(csv: String): Int {
        var count = 0
        val lines = csv.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }
        for ((index, line) in lines.withIndex()) {
            if (index == 0 && line.lowercase().contains("phone")) continue
            val cols = parseCsvLine(line)
            if (cols.size >= 2) {
                val phone = cols[0].trim()
                val name = cols[1].trim()
                val category = cols.getOrNull(2)?.trim().orEmpty().ifEmpty { "Imported" }
                val isSpam = cols.getOrNull(3)?.trim()?.lowercase() in setOf("1", "true", "yes", "spam")
                val notes = cols.getOrNull(4)?.trim().orEmpty()
                val icon = cols.getOrNull(5)?.trim().orEmpty().ifEmpty { "person" }
                if (phone.isNotEmpty() && name.isNotEmpty()) {
                    upsertDirectoryEntry(phone, name, category, isSpam, notes, icon)
                    count++
                }
            }
        }
        return count
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) "\"$escaped\"" else escaped
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> { out.add(cur.toString()); cur.clear() }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }

    data class Stats(
        val totalScreened: Int,
        val spamDetected: Int,
        val activeRules: Int,
        val directoryCount: Int,
        val syncedContacts: Int
    )

    companion object {
        private const val DB_NAME = "callerlens.db"
        private const val DB_VERSION = 3
    }
}

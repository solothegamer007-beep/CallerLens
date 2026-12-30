package com.callerlens.app.model

enum class CallerSource(val label: String) {
    CONTACTS("Saved Contact"),
    LOCAL_DIRECTORY("My Directory"),
    BLOCK_RULE("Block Rule"),
    CACHE("Saved Search"),
    EXTERNAL_API("Live API"),
    INTERNET_SEARCH("Web Search"),
    INDIA_INTEL("Telecom Info"),
    UNKNOWN("Unknown")
}

enum class SpamLevel(val label: String, val score: Int) {
    SAFE("Verified Safe", 0),
    NORMAL("Normal", 10),
    CAUTION("Caution / Promo", 55),
    HIGH("Likely Spam", 85),
    BLOCKED("Blocked", 100)
}

data class CallerInfo(
    val rawNumber: String,
    val normalizedNumber: String,
    val displayName: String,
    val category: String,
    val carrier: String,
    val location: String,
    val source: CallerSource,
    val spamLevel: SpamLevel,
    val spamScore: Int,
    val spamReason: String = "",
    val shouldBlock: Boolean = false,
    val isContact: Boolean = false,
    val isBlocked: Boolean = false,
    val notes: String = "",
    val iconKey: String = "",
    val lookedUpAt: Long = System.currentTimeMillis()
)

data class SyncedContact(
    val id: Long = 0,
    val contactId: String,
    val name: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val last10: String,
    val label: String = "Mobile",
    val starred: Boolean = false,
    val iconKey: String = "person",
    val accountName: String = ""
)

data class DirectoryEntry(
    val id: Long = 0,
    val phoneNumber: String,
    val normalizedNumber: String,
    val name: String,
    val category: String = "Business",
    val isSpam: Boolean = false,
    val notes: String = "",
    val iconKey: String = "person",
    val updatedAt: Long = System.currentTimeMillis()
)

data class BlockedRule(
    val id: Long = 0,
    val pattern: String,
    val label: String,
    val isPrefix: Boolean,
    val action: String = ACTION_REJECT,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val ACTION_REJECT = "REJECT"
        const val ACTION_SILENCE = "SILENCE"
    }
}

data class ScreenedCall(
    val id: Long = 0,
    val rawNumber: String,
    val normalizedNumber: String,
    val displayName: String,
    val category: String,
    val location: String,
    val carrier: String,
    val source: String,
    val spamLevel: String,
    val spamScore: Int,
    val spamReason: String,
    val actionTaken: String,
    val timestamp: Long
)

data class SpamMessageRecord(
    val id: Long = 0,
    val sender: String,
    val body: String,
    val reason: String,
    val score: Int,
    val timestamp: Long
)

data class ApiConfig(
    val enabled: Boolean = false,
    val endpointUrl: String = "",
    val apiKey: String = "",
    val apiKeyHeader: String = "Authorization",
    val apiKeyPrefix: String = "Bearer ",
    val namePath: String = "name",
    val categoryPath: String = "category",
    val carrierPath: String = "carrier",
    val locationPath: String = "location",
    val spamPath: String = "spam",
    val timeoutMs: Int = 2800
)

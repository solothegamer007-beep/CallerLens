package com.callerlens.app.data

import android.content.Context
import android.content.SharedPreferences
import com.callerlens.app.model.ApiConfig

class PrefsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, value).apply()

    var showForContacts: Boolean
        get() = prefs.getBoolean(KEY_SHOW_FOR_CONTACTS, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_FOR_CONTACTS, value).apply()

    var overlayDurationSec: Int
        get() = prefs.getInt(KEY_OVERLAY_DURATION_SEC, 20)
        set(value) = prefs.edit().putInt(KEY_OVERLAY_DURATION_SEC, value.coerceIn(5, 60)).apply()

    var overlayPosition: String
        get() = prefs.getString(KEY_OVERLAY_POSITION, POS_TOP) ?: POS_TOP
        set(value) = prefs.edit().putString(KEY_OVERLAY_POSITION, value).apply()

    var overlayOffsetY: Int
        get() = prefs.getInt(KEY_OVERLAY_OFFSET_Y, 0)
        set(value) = prefs.edit().putInt(KEY_OVERLAY_OFFSET_Y, value).apply()

    var autoBlockSpamRules: Boolean
        get() = prefs.getBoolean(KEY_AUTO_BLOCK_RULES, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_BLOCK_RULES, value).apply()

    var autoBlock140: Boolean
        get() = prefs.getBoolean(KEY_AUTO_BLOCK_140, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_BLOCK_140, value).apply()

    var silenceHighRisk: Boolean
        get() = prefs.getBoolean(KEY_SILENCE_HIGH_RISK, false)
        set(value) = prefs.edit().putBoolean(KEY_SILENCE_HIGH_RISK, value).apply()

    var blockHiddenNumbers: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_HIDDEN, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_HIDDEN, value).apply()

    var fallbackReceiverEnabled: Boolean
        get() = prefs.getBoolean(KEY_FALLBACK_RECEIVER, true)
        set(value) = prefs.edit().putBoolean(KEY_FALLBACK_RECEIVER, value).apply()

    var internetSearchEnabled: Boolean
        get() = prefs.getBoolean(KEY_INTERNET_SEARCH, true)
        set(value) = prefs.edit().putBoolean(KEY_INTERNET_SEARCH, value).apply()

    var smsProtectionEnabled: Boolean
        get() = prefs.getBoolean(KEY_SMS_PROTECTION, true)
        set(value) = prefs.edit().putBoolean(KEY_SMS_PROTECTION, value).apply()

    var directCallEnabled: Boolean
        get() = prefs.getBoolean(KEY_DIRECT_CALL, true)
        set(value) = prefs.edit().putBoolean(KEY_DIRECT_CALL, value).apply()

    var lastContactsSyncAt: Long
        get() = prefs.getLong(KEY_LAST_CONTACTS_SYNC, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_CONTACTS_SYNC, value).apply()

    var selectedThemeId: String
        get() = prefs.getString(KEY_THEME_ID, "cyan") ?: "cyan"
        set(value) = prefs.edit().putString(KEY_THEME_ID, value).apply()

    // Strictly optional — NO forced sign-in ever!
    var connectedGmail: String
        get() = prefs.getString(KEY_CONNECTED_GMAIL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_CONNECTED_GMAIL, value.trim()).apply()

    var lastGmailBackupAt: Long
        get() = prefs.getLong(KEY_LAST_GMAIL_BACKUP, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_GMAIL_BACKUP, value).apply()

    var lastOverlayShownNumber: String
        get() = prefs.getString(KEY_LAST_OVERLAY_NUM, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_OVERLAY_NUM, value).apply()

    var lastOverlayShownAt: Long
        get() = prefs.getLong(KEY_LAST_OVERLAY_TIME, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_OVERLAY_TIME, value).apply()

    fun getApiConfig(): ApiConfig = ApiConfig(
        enabled = prefs.getBoolean(KEY_API_ENABLED, false),
        endpointUrl = prefs.getString(KEY_API_URL, "") ?: "",
        apiKey = prefs.getString(KEY_API_KEY, "") ?: "",
        apiKeyHeader = prefs.getString(KEY_API_HEADER, "Authorization") ?: "Authorization",
        apiKeyPrefix = prefs.getString(KEY_API_PREFIX, "Bearer ") ?: "Bearer ",
        namePath = prefs.getString(KEY_API_NAME_PATH, "name") ?: "name",
        categoryPath = prefs.getString(KEY_API_CATEGORY_PATH, "category") ?: "category",
        carrierPath = prefs.getString(KEY_API_CARRIER_PATH, "carrier") ?: "carrier",
        locationPath = prefs.getString(KEY_API_LOCATION_PATH, "location") ?: "location",
        spamPath = prefs.getString(KEY_API_SPAM_PATH, "spam") ?: "spam",
        timeoutMs = prefs.getInt(KEY_API_TIMEOUT, 2800)
    )

    fun saveApiConfig(config: ApiConfig) {
        prefs.edit()
            .putBoolean(KEY_API_ENABLED, config.enabled)
            .putString(KEY_API_URL, config.endpointUrl.trim())
            .putString(KEY_API_KEY, config.apiKey.trim())
            .putString(KEY_API_HEADER, config.apiKeyHeader.trim().ifEmpty { "Authorization" })
            .putString(KEY_API_PREFIX, config.apiKeyPrefix)
            .putString(KEY_API_NAME_PATH, config.namePath.trim().ifEmpty { "name" })
            .putString(KEY_API_CATEGORY_PATH, config.categoryPath.trim().ifEmpty { "category" })
            .putString(KEY_API_CARRIER_PATH, config.carrierPath.trim().ifEmpty { "carrier" })
            .putString(KEY_API_LOCATION_PATH, config.locationPath.trim().ifEmpty { "location" })
            .putString(KEY_API_SPAM_PATH, config.spamPath.trim().ifEmpty { "spam" })
            .putInt(KEY_API_TIMEOUT, config.timeoutMs.coerceIn(1000, 6000))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "callerlens_prefs"

        const val POS_TOP = "TOP"
        const val POS_CENTER = "CENTER"
        const val POS_BOTTOM = "BOTTOM"

        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        private const val KEY_SHOW_FOR_CONTACTS = "show_for_contacts"
        private const val KEY_OVERLAY_DURATION_SEC = "overlay_duration_sec"
        private const val KEY_OVERLAY_POSITION = "overlay_position"
        private const val KEY_OVERLAY_OFFSET_Y = "overlay_offset_y"
        private const val KEY_AUTO_BLOCK_RULES = "auto_block_rules"
        private const val KEY_AUTO_BLOCK_140 = "auto_block_140"
        private const val KEY_SILENCE_HIGH_RISK = "silence_high_risk"
        private const val KEY_BLOCK_HIDDEN = "block_hidden"
        private const val KEY_FALLBACK_RECEIVER = "fallback_receiver"
        private const val KEY_INTERNET_SEARCH = "internet_search_enabled"
        private const val KEY_SMS_PROTECTION = "sms_protection_enabled"
        private const val KEY_DIRECT_CALL = "direct_call_enabled"
        private const val KEY_LAST_CONTACTS_SYNC = "last_contacts_sync"
        private const val KEY_THEME_ID = "selected_theme_id"
        private const val KEY_CONNECTED_GMAIL = "connected_gmail"
        private const val KEY_LAST_GMAIL_BACKUP = "last_gmail_backup"
        private const val KEY_LAST_OVERLAY_NUM = "last_overlay_num"
        private const val KEY_LAST_OVERLAY_TIME = "last_overlay_time"

        private const val KEY_API_ENABLED = "api_enabled"
        private const val KEY_API_URL = "api_url"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_API_HEADER = "api_header"
        private const val KEY_API_PREFIX = "api_prefix"
        private const val KEY_API_NAME_PATH = "api_name_path"
        private const val KEY_API_CATEGORY_PATH = "api_category_path"
        private const val KEY_API_CARRIER_PATH = "api_carrier_path"
        private const val KEY_API_LOCATION_PATH = "api_location_path"
        private const val KEY_API_SPAM_PATH = "api_spam_path"
        private const val KEY_API_TIMEOUT = "api_timeout"
    }
}

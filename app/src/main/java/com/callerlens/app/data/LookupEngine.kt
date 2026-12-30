package com.callerlens.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.callerlens.app.model.ApiConfig
import com.callerlens.app.model.CallerInfo
import com.callerlens.app.model.CallerSource
import com.callerlens.app.model.SpamLevel
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class LookupEngine(
    private val context: Context,
    private val db: CallerDatabase,
    private val prefs: PrefsManager
) {

    fun identify(rawNumber: String, allowNetwork: Boolean = true): CallerInfo {
        val intel = IndianNumberIntel.analyze(rawNumber)
        val norm = intel.normalizedNumber

        // 1. Hidden / Private caller
        if (intel.digitsOnly.isEmpty()) {
            return CallerInfo(
                rawNumber = "Hidden Number",
                normalizedNumber = "",
                displayName = "Private / Withheld Number",
                category = "Hidden Caller ID",
                carrier = "Unknown",
                location = "Withheld",
                source = CallerSource.INDIA_INTEL,
                spamLevel = SpamLevel.CAUTION,
                spamScore = 60,
                spamReason = "Caller hid their phone number",
                shouldBlock = prefs.blockHiddenNumbers,
                isBlocked = prefs.blockHiddenNumbers
            )
        }

        // 2. Check explicit block rules first
        val matchedRule = db.matchBlockRule(rawNumber)
        val ruleBlocks = matchedRule != null && prefs.autoBlockSpamRules

        // 3. Check saved phone Contacts (fast, private, highest trust)
        val contactName = lookupContactName(rawNumber)
        if (contactName != null) {
            return CallerInfo(
                rawNumber = rawNumber,
                normalizedNumber = norm,
                displayName = contactName,
                category = if (ruleBlocks) "Blocked Contact" else "Saved Contact",
                carrier = intel.carrier,
                location = intel.location,
                source = CallerSource.CONTACTS,
                spamLevel = if (ruleBlocks) SpamLevel.BLOCKED else SpamLevel.SAFE,
                spamScore = if (ruleBlocks) 100 else 0,
                spamReason = matchedRule?.label ?: "",
                shouldBlock = ruleBlocks,
                isContact = true,
                isBlocked = ruleBlocks
            )
        }

        // 4. Check Local Custom Directory
        val dirEntry = db.findDirectoryEntry(rawNumber)
        if (dirEntry != null) {
            val spamLevel = when {
                ruleBlocks -> SpamLevel.BLOCKED
                dirEntry.isSpam -> SpamLevel.HIGH
                else -> SpamLevel.SAFE
            }
            val score = when {
                ruleBlocks -> 100
                dirEntry.isSpam -> 90
                else -> 5
            }
            return CallerInfo(
                rawNumber = rawNumber,
                normalizedNumber = norm,
                displayName = dirEntry.name,
                category = dirEntry.category,
                carrier = intel.carrier,
                location = intel.location,
                source = CallerSource.LOCAL_DIRECTORY,
                spamLevel = spamLevel,
                spamScore = score,
                spamReason = if (dirEntry.isSpam) dirEntry.notes.ifEmpty { "Marked as spam in your directory" }
                else matchedRule?.label.orEmpty(),
                shouldBlock = ruleBlocks || (dirEntry.isSpam && prefs.autoBlockSpamRules),
                isBlocked = ruleBlocks || dirEntry.isSpam,
                notes = dirEntry.notes
            )
        }

        // 5. Block rule hit on unknown number
        if (ruleBlocks && matchedRule != null) {
            return CallerInfo(
                rawNumber = rawNumber,
                normalizedNumber = norm,
                displayName = matchedRule.label,
                category = "Blocked Rule",
                carrier = intel.carrier,
                location = intel.location,
                source = CallerSource.BLOCK_RULE,
                spamLevel = SpamLevel.BLOCKED,
                spamScore = 100,
                spamReason = "Matched rule: ${matchedRule.pattern}",
                shouldBlock = true,
                isBlocked = true
            )
        }

        // 6. Auto-block TRAI 140 telemarketers if toggled on
        val block140 = intel.isTelemarketer140 && prefs.autoBlock140

        // 7. Check cached external API response
        val cached = db.getCachedApiResult(norm)
        if (cached != null) {
            val blocked = block140 || (prefs.silenceHighRisk && cached.spamScore >= 75)
            return cached.copy(
                rawNumber = rawNumber,
                carrier = cached.carrier.ifEmpty { intel.carrier },
                location = cached.location.ifEmpty { intel.location },
                shouldBlock = blocked,
                isBlocked = block140
            )
        }

        // 8. Query configured custom external Caller ID API (if enabled)
        val apiConfig = prefs.getApiConfig()
        if (allowNetwork && apiConfig.enabled && apiConfig.endpointUrl.isNotBlank()) {
            val apiResult = queryCustomApi(rawNumber, norm, intel.digitsOnly, apiConfig)
            if (apiResult != null) {
                val merged = apiResult.copy(
                    carrier = apiResult.carrier.ifEmpty { intel.carrier },
                    location = apiResult.location.ifEmpty { intel.location },
                    shouldBlock = block140 || (prefs.silenceHighRisk && apiResult.spamScore >= 75),
                    isBlocked = block140
                )
                db.cacheApiResult(merged)
                return merged
            }
        }

        // 9. Offline Indian telecom intelligence fallback
        val shouldSilence = block140 || (prefs.silenceHighRisk && intel.spamScore >= 75)
        return CallerInfo(
            rawNumber = rawNumber,
            normalizedNumber = norm,
            displayName = intel.suggestedLabel,
            category = intel.category,
            carrier = intel.carrier,
            location = intel.location,
            source = CallerSource.INDIA_INTEL,
            spamLevel = if (block140) SpamLevel.BLOCKED else intel.spamLevel,
            spamScore = if (block140) 95 else intel.spamScore,
            spamReason = intel.spamReason,
            shouldBlock = shouldSilence,
            isBlocked = block140
        )
    }

    fun lookupContactName(rawNumber: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return null

        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(rawNumber)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun queryCustomApi(
        rawNumber: String,
        normalized: String,
        digits: String,
        config: ApiConfig
    ): CallerInfo? {
        var conn: HttpURLConnection? = null
        return try {
            val encodedNumber = URLEncoder.encode(normalized.ifEmpty { rawNumber }, "UTF-8")
            val encodedDigits = URLEncoder.encode(digits, "UTF-8")
            val encodedLast10 = URLEncoder.encode(IndianNumberIntel.last10Digits(rawNumber), "UTF-8")

            val urlString = config.endpointUrl
                .replace("{number}", encodedNumber)
                .replace("{digits}", encodedDigits)
                .replace("{last10}", encodedLast10)
                .let { u ->
                    if (config.endpointUrl.contains("{")) u
                    else if (u.contains("?")) "$u&number=$encodedNumber"
                    else "$u?number=$encodedNumber"
                }

            val url = URL(urlString)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = config.timeoutMs
                readTimeout = config.timeoutMs
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "CallerLens-Android/1.0")
                if (config.apiKey.isNotBlank()) {
                    setRequestProperty(config.apiKeyHeader, "${config.apiKeyPrefix}${config.apiKey}")
                }
            }

            val code = conn.responseCode
            if (code !in 200..299) return null

            val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            if (body.isBlank()) return null

            val json = JSONObject(body)
            val name = extractPath(json, config.namePath)
                .ifEmpty { extractPath(json, "data.name") }
                .ifEmpty { extractPath(json, "caller_name") }
            val category = extractPath(json, config.categoryPath)
                .ifEmpty { extractPath(json, "line_type") }
                .ifEmpty { "Verified Lookup" }
            val carrier = extractPath(json, config.carrierPath)
            val location = extractPath(json, config.locationPath)
                .ifEmpty { extractPath(json, "country_name") }
            val spamRaw = extractPath(json, config.spamPath)

            val spamScore = parseSpamScore(spamRaw)
            val isSpam = spamScore >= 60

            if (name.isEmpty() && carrier.isEmpty() && location.isEmpty()) return null

            CallerInfo(
                rawNumber = rawNumber,
                normalizedNumber = normalized,
                displayName = name.ifEmpty { "Caller (${location.ifEmpty { carrier }})" },
                category = if (isSpam) "Spam • $category" else category,
                carrier = carrier,
                location = location,
                source = CallerSource.EXTERNAL_API,
                spamLevel = when {
                    spamScore >= 75 -> SpamLevel.HIGH
                    spamScore >= 40 -> SpamLevel.CAUTION
                    else -> SpamLevel.NORMAL
                },
                spamScore = spamScore,
                spamReason = if (isSpam) "Flagged by external lookup API" else ""
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun testApi(sampleNumber: String, config: ApiConfig): Pair<Boolean, String> {
        if (config.endpointUrl.isBlank()) return false to "Enter an API endpoint URL first."
        var conn: HttpURLConnection? = null
        return try {
            val norm = IndianNumberIntel.normalizeNumber(sampleNumber)
            val digits = IndianNumberIntel.digitsOnly(sampleNumber)
            val info = queryCustomApi(sampleNumber, norm, digits, config)
            if (info != null) {
                true to "OK • Found: ${info.displayName} | ${info.location} | ${info.carrier} (Spam score: ${info.spamScore})"
            } else {
                // Make lightweight diagnostic request
                val encoded = URLEncoder.encode(norm, "UTF-8")
                val u = if (config.endpointUrl.contains("{")) {
                    config.endpointUrl
                        .replace("{number}", encoded)
                        .replace("{digits}", digits)
                        .replace("{last10}", IndianNumberIntel.last10Digits(sampleNumber))
                } else "${config.endpointUrl}?number=$encoded"
                conn = (URL(u).openConnection() as HttpURLConnection).apply {
                    connectTimeout = config.timeoutMs
                    readTimeout = config.timeoutMs
                    if (config.apiKey.isNotBlank()) {
                        setRequestProperty(config.apiKeyHeader, "${config.apiKeyPrefix}${config.apiKey}")
                    }
                }
                val code = conn.responseCode
                false to "HTTP $code — check URL, API key, or JSON field paths."
            }
        } catch (e: Exception) {
            false to "Error: ${e.message ?: "Connection failed"}"
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractPath(root: JSONObject, path: String): String {
        if (path.isBlank()) return ""
        val parts = path.split(".")
        var cur: Any? = root
        for (part in parts) {
            cur = when (cur) {
                is JSONObject -> if (cur.has(part) && !cur.isNull(part)) cur.get(part) else return ""
                is JSONArray -> {
                    val idx = part.toIntOrNull() ?: return ""
                    if (idx in 0 until cur.length()) cur.get(idx) else return ""
                }
                else -> return ""
            }
        }
        return cur?.toString()?.takeUnless { it == "null" }?.trim().orEmpty()
    }

    private fun parseSpamScore(raw: String): Int {
        if (raw.isBlank()) return 10
        val lower = raw.lowercase()
        return when {
            lower == "true" || lower == "spam" || lower == "scam" || lower == "high" -> 85
            lower == "false" || lower == "safe" || lower == "none" -> 5
            else -> raw.toDoubleOrNull()?.let { v ->
                if (v <= 1.0 && v > 0.0) (v * 100).toInt() else v.toInt().coerceIn(0, 100)
            } ?: 15
        }
    }
}

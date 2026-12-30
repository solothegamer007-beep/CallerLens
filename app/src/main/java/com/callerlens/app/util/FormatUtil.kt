package com.callerlens.app.util

import android.content.Context
import android.graphics.Color
import android.text.format.DateUtils
import com.callerlens.app.model.SpamLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FormatUtil {

    private val avatarPalette = intArrayOf(
        Color.parseColor("#2563EB"),
        Color.parseColor("#0D9488"),
        Color.parseColor("#7C3AED"),
        Color.parseColor("#0284C7"),
        Color.parseColor("#059669"),
        Color.parseColor("#4F46E5"),
        Color.parseColor("#0891B2")
    )

    fun initials(name: String, fallbackNumber: String): String {
        val clean = name.trim()
        if (clean.isEmpty() || clean.startsWith("Unknown", ignoreCase = true) || clean.startsWith("Private", ignoreCase = true)) {
            return if (fallbackNumber.any { it.isDigit() }) "#" else "?"
        }
        val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
            words.isNotEmpty() -> words[0].take(2).uppercase(Locale.getDefault())
            else -> "?"
        }
    }

    fun avatarColor(seed: String, spamLevel: SpamLevel): Int {
        return when (spamLevel) {
            SpamLevel.HIGH, SpamLevel.BLOCKED -> Color.parseColor("#DC2626")
            SpamLevel.CAUTION -> Color.parseColor("#D97706")
            SpamLevel.SAFE -> Color.parseColor("#059669")
            SpamLevel.NORMAL -> avatarPalette[abs(seed.hashCode()) % avatarPalette.size]
        }
    }

    fun spamBadgeColor(spamLevel: SpamLevel): Int = when (spamLevel) {
        SpamLevel.HIGH, SpamLevel.BLOCKED -> Color.parseColor("#EF4444")
        SpamLevel.CAUTION -> Color.parseColor("#F59E0B")
        SpamLevel.SAFE -> Color.parseColor("#10B981")
        SpamLevel.NORMAL -> Color.parseColor("#3B82F6")
    }

    fun spamBadgeBgColor(spamLevel: SpamLevel): Int = when (spamLevel) {
        SpamLevel.HIGH, SpamLevel.BLOCKED -> Color.parseColor("#3B1518")
        SpamLevel.CAUTION -> Color.parseColor("#38280D")
        SpamLevel.SAFE -> Color.parseColor("#0E3228")
        SpamLevel.NORMAL -> Color.parseColor("#152A4A")
    }

    fun formatRelativeTime(context: Context, timestampMs: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - timestampMs
        return when {
            diff < 60_000L -> "Just now"
            diff < DateUtils.DAY_IN_MILLIS -> DateUtils.getRelativeTimeSpanString(
                timestampMs, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE
            ).toString()
            else -> SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(timestampMs))
        }
    }

    fun parseSpamLevel(name: String): SpamLevel = try {
        SpamLevel.valueOf(name)
    } catch (_: Exception) {
        SpamLevel.NORMAL
    }
}

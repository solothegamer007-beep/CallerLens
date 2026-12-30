package com.callerlens.app.util

import android.graphics.Color
import android.text.format.DateUtils
import com.callerlens.app.model.SpamLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object FormatUtil {

    private val avatarPalette = intArrayOf(
        Color.parseColor("#0891B2"),
        Color.parseColor("#06B6D4"),
        Color.parseColor("#0E7490"),
        Color.parseColor("#0D9488"),
        Color.parseColor("#0284C7"),
        Color.parseColor("#14B8A6"),
        Color.parseColor("#155E75")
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
        SpamLevel.HIGH, SpamLevel.BLOCKED -> Color.parseColor("#B91C1C")
        SpamLevel.CAUTION -> Color.parseColor("#B45309")
        SpamLevel.SAFE -> Color.parseColor("#047857")
        SpamLevel.NORMAL -> Color.parseColor("#0E7490")
    }

    fun spamBadgeBgColor(spamLevel: SpamLevel): Int = when (spamLevel) {
        SpamLevel.HIGH, SpamLevel.BLOCKED -> Color.parseColor("#FEE2E2")
        SpamLevel.CAUTION -> Color.parseColor("#FEF3C7")
        SpamLevel.SAFE -> Color.parseColor("#D1FAE5")
        SpamLevel.NORMAL -> Color.parseColor("#CFFAFE")
    }

    fun formatRelativeTime(timestampMs: Long): String {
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

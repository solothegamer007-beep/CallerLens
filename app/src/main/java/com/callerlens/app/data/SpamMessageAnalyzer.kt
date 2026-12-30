package com.callerlens.app.data

data class SmsSpamVerdict(
    val isSpam: Boolean,
    val score: Int,
    val reason: String
)

/**
 * Fast offline spam & scam SMS detector tuned for common Indian fraud patterns.
 */
object SpamMessageAnalyzer {

    private val highRiskPhrases = listOf(
        "kyc" to "Fake KYC update warning",
        "account will be blocked" to "Fake bank account suspension threat",
        "account suspended" to "Fake account suspension alert",
        "electricity bill" to "Common electricity disconnect scam",
        "power will be disconnected" to "Common electricity disconnect scam",
        "won rs" to "Lottery / prize scam",
        "you have won" to "Lottery / prize scam",
        "lucky draw" to "Lottery / prize scam",
        "free loan" to "Unsolicited loan spam",
        "pre-approved loan" to "Promotional loan spam",
        "instant loan" to "Promotional loan spam",
        "part time job" to "Task/job fraud pattern",
        "earn daily" to "Work-from-home scam pattern",
        "digital arrest" to "Impersonation / digital arrest scam",
        "parcel held" to "Fake customs/courier scam",
        "share otp" to "OTP theft warning",
        "send otp" to "OTP theft warning",
        "click below link" to "Suspicious phishing call-to-action",
        "pan card update" to "Fake PAN/KYC phishing scam",
        "credit limit increase" to "Unsolicited credit card promo"
    )

    private val suspiciousDomains = listOf(
        "bit.ly", "tinyurl.com", "t.ly", "cutt.ly", "rb.gy", "is.gd", "shorturl.at"
    )

    fun analyze(sender: String, body: String, isKnownContact: Boolean, isBlockedSender: Boolean): SmsSpamVerdict {
        if (isBlockedSender) {
            return SmsSpamVerdict(true, 100, "Sender is on your blocklist")
        }

        val lower = body.lowercase()
        var score = 0
        val reasons = mutableListOf<String>()

        for ((phrase, label) in highRiskPhrases) {
            if (lower.contains(phrase)) {
                score += if (phrase.contains("otp") || phrase.contains("kyc") || phrase.contains("disconnected") || phrase.contains("digital arrest")) 55 else 35
                if (label !in reasons) reasons.add(label)
            }
        }

        val hasShortLink = suspiciousDomains.any { lower.contains(it) }
        val hasRawHttp = lower.contains("http://") || lower.contains(".apk")
        if (hasShortLink) {
            score += 40
            reasons.add("Contains shortened phishing-style link")
        }
        if (hasRawHttp) {
            score += 30
            reasons.add("Contains insecure link or APK download")
        }

        val senderIntel = IndianNumberIntel.analyze(sender)
        if (senderIntel.isTelemarketer140) {
            score += 55
            reasons.add("TRAI 140 telemarketer sender")
        }

        // Ignore mild promotional text from trusted saved contacts unless explicit OTP/phishing link
        if (isKnownContact && !hasShortLink && !hasRawHttp && score < 70) {
            return SmsSpamVerdict(false, 5, "")
        }

        val clamped = score.coerceIn(0, 100)
        return SmsSpamVerdict(
            isSpam = clamped >= 50,
            score = clamped,
            reason = reasons.take(2).joinToString(" • ")
        )
    }
}

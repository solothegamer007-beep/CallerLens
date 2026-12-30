package com.callerlens.app.data

import com.callerlens.app.model.SpamLevel

data class NumberIntel(
    val normalizedNumber: String,
    val digitsOnly: String,
    val suggestedLabel: String,
    val category: String,
    val carrier: String,
    val location: String,
    val spamLevel: SpamLevel,
    val spamScore: Int,
    val spamReason: String,
    val isIndianNumber: Boolean,
    val isTelemarketer140: Boolean = false
)

object IndianNumberIntel {

    private val countryCodes = mapOf(
        "91" to "India",
        "1" to "USA / Canada",
        "44" to "United Kingdom",
        "971" to "UAE",
        "966" to "Saudi Arabia",
        "65" to "Singapore",
        "61" to "Australia",
        "49" to "Germany",
        "33" to "France",
        "81" to "Japan",
        "86" to "China",
        "92" to "Pakistan",
        "880" to "Bangladesh",
        "977" to "Nepal",
        "94" to "Sri Lanka",
        "60" to "Malaysia",
        "62" to "Indonesia",
        "63" to "Philippines",
        "66" to "Thailand",
        "234" to "Nigeria",
        "27" to "South Africa",
        "7" to "Russia / Kazakhstan"
    )

    // Common high-risk unsolicited international prefixes seen in India
    private val cautionIntlPrefixes = setOf("234", "92", "880", "252", "220", "232", "255", "855")

    // TRAI 1600 / 160 series prefixes assigned for regulated banking/financial service calls
    private val trai160Notes = listOf(
        "1600" to "Regulated Banking / BFSI Service",
        "1601" to "Regulated Insurance / Financial",
        "160" to "TRAI Service / Transactional Call"
    )

    // Major Indian STD landline area codes
    private val stdCodes = mapOf(
        "11" to "Delhi NCR",
        "22" to "Mumbai",
        "33" to "Kolkata",
        "44" to "Chennai",
        "80" to "Bengaluru",
        "40" to "Hyderabad",
        "20" to "Pune",
        "79" to "Ahmedabad",
        "141" to "Jaipur",
        "172" to "Chandigarh",
        "522" to "Lucknow",
        "484" to "Kochi",
        "471" to "Thiruvananthapuram",
        "422" to "Coimbatore",
        "731" to "Indore",
        "755" to "Bhopal",
        "712" to "Nagpur",
        "261" to "Surat",
        "265" to "Vadodara",
        "612" to "Patna",
        "674" to "Bhubaneswar",
        "361" to "Guwahati",
        "120" to "Noida",
        "124" to "Gurugram",
        "413" to "Puducherry",
        "891" to "Visakhapatnam",
        "452" to "Madurai",
        "821" to "Mysuru"
    )

    // Initial 2-digit/3-digit Indian mobile series circle hints (approximate due to MNP)
    // Note: Mobile Number Portability (MNP) means original circle/carrier is indicative.
    private val seriesCircleHints = mapOf(
        // Jio dominant series
        "620" to Pair("Jio / Multi-Circle", "Bihar & Jharkhand"),
        "623" to Pair("Jio", "Punjab"),
        "626" to Pair("Jio", "Madhya Pradesh & CG"),
        "628" to Pair("Jio", "Punjab / Kerala"),
        "629" to Pair("Jio", "West Bengal / Kolkata"),
        "630" to Pair("Jio", "Andhra Pradesh & Telangana"),
        "635" to Pair("Jio", "Gujarat"),
        "636" to Pair("Jio", "Karnataka"),
        "637" to Pair("Jio", "Rajasthan / Odisha"),
        "638" to Pair("Jio", "Tamil Nadu / UP"),
        "639" to Pair("Jio", "UP East / West"),
        "700" to Pair("Jio", "Assam / WB / MP"),
        "701" to Pair("Jio", "Delhi / UP / Rajasthan"),
        "702" to Pair("Jio", "Maharashtra / Gujarat"),
        "703" to Pair("Jio", "AP & Telangana / Maharashtra"),
        "704" to Pair("Jio", "Delhi / UP / Maharashtra"),
        "705" to Pair("Jio", "Maharashtra / UP / J&K"),
        "706" to Pair("Jio", "Rajasthan / Bihar / MP"),
        "707" to Pair("Jio", "Odisha / Rajasthan / AP"),
        "708" to Pair("Jio", "Punjab / UP / Assam"),
        "709" to Pair("Jio", "AP & Telangana / WB"),
        "790" to Pair("Jio", "Tamil Nadu / UP / Bihar"),
        "797" to Pair("Jio", "Maharashtra / WB / Bihar"),
        "798" to Pair("Jio", "Delhi / AP / UP"),
        "799" to Pair("Jio", "Gujarat / Karnataka / AP"),
        "879" to Pair("Jio / Airtel", "Maharashtra / AP"),
        "882" to Pair("Jio / Airtel", "Delhi / MP / Bihar"),
        "888" to Pair("Jio / Airtel", "Karnataka / AP / UP"),
        "890" to Pair("Jio / Airtel", "Karnataka / WB"),
        "891" to Pair("Jio / Airtel", "AP & Telangana"),
        "892" to Pair("Jio", "Tamil Nadu / Delhi / UP"),
        "893" to Pair("Jio", "Karnataka / UP"),
        "895" to Pair("Jio / Airtel", "Rajasthan / UP / AP"),
        "896" to Pair("Jio / Airtel", "Punjab / MP / Assam"),
        "897" to Pair("Jio / Airtel", "Karnataka / Maharashtra / AP"),
        "898" to Pair("Jio / Airtel", "Odisha / MP / Bihar"),
        "899" to Pair("Jio / Airtel", "Maharashtra / AP"),
        "930" to Pair("Jio", "MP / UP / Bihar"),
        "931" to Pair("Jio", "Delhi NCR"),
        "932" to Pair("Jio", "Mumbai / Maharashtra"),
        "933" to Pair("Jio", "Kolkata / Bihar / UP"),
        "934" to Pair("Jio", "Karnataka / AP / TN"),
        "935" to Pair("Jio", "Delhi / Haryana / Karnataka"),
        "936" to Pair("Jio", "Tamil Nadu"),
        "937" to Pair("Jio", "Maharashtra / Gujarat / WB"),
        "938" to Pair("Jio", "Tamil Nadu / Odisha"),
        "939" to Pair("Jio", "AP & Telangana"),

        // Airtel / Vi / BSNL classic ranges
        "981" to Pair("Airtel / Vi", "Delhi NCR / Punjab"),
        "982" to Pair("Airtel / Vi", "Mumbai / Maharashtra / Gujarat"),
        "983" to Pair("Airtel / Vi", "Kolkata / UP / WB"),
        "984" to Pair("Airtel / Vi", "South India (TN / KA / AP / KL)"),
        "986" to Pair("Airtel / Vi", "Maharashtra / AP / Assam"),
        "987" to Pair("Airtel / Vi", "Delhi / Punjab / Kolkata"),
        "988" to Pair("Airtel / Vi", "Karnataka / TN / AP"),
        "989" to Pair("Airtel / Vi", "Delhi / Mumbai / MP"),
        "990" to Pair("Airtel / Vi", "Karnataka / Gujarat / AP"),
        "991" to Pair("Airtel / Vi", "Delhi / UP / Punjab"),
        "992" to Pair("Airtel / Vi", "Maharashtra / Gujarat / Rajasthan"),
        "993" to Pair("Airtel / Vi", "Bihar / Odisha / WB"),
        "994" to Pair("Airtel / Vi", "TN / AP / Kerala"),
        "995" to Pair("Airtel / Vi", "Delhi / UP / AP"),
        "996" to Pair("Airtel / Vi", "Mumbai / Maharashtra / TN"),
        "997" to Pair("Airtel / Vi", "Delhi / Maharashtra / Haryana"),
        "998" to Pair("Airtel / Vi", "Karnataka / AP / Mumbai"),
        "999" to Pair("Airtel / Vi", "Delhi / UP / AP"),
        "970" to Pair("Airtel / Vi", "AP & Telangana / Maharashtra"),
        "971" to Pair("Airtel / Vi", "Delhi / UP / Gujarat"),
        "972" to Pair("Airtel / Vi", "Gujarat / Haryana"),
        "973" to Pair("Airtel / Vi", "Karnataka / WB"),
        "974" to Pair("Airtel / Vi", "Karnataka / Kerala / WB"),
        "975" to Pair("Airtel / Vi", "UP / MP / Assam"),
        "976" to Pair("Airtel / Vi", "Maharashtra / Mumbai"),
        "977" to Pair("Airtel / Vi", "Odisha / Bihar / Punjab"),
        "978" to Pair("Airtel / Vi", "Tamil Nadu / Rajasthan"),
        "979" to Pair("Airtel / Vi", "Tamil Nadu / UP / J&K"),
        "960" to Pair("Airtel / Vi", "Karnataka / Maharashtra / Bihar"),
        "961" to Pair("Airtel / Vi", "Delhi / AP / UP"),
        "962" to Pair("Airtel / Vi", "UP / Maharashtra / J&K"),
        "963" to Pair("Airtel / Vi", "Karnataka / Kerala / Bihar"),
        "964" to Pair("Airtel / Vi", "Punjab / AP / UP"),
        "965" to Pair("Airtel / Vi", "Delhi / Maharashtra / TN"),
        "966" to Pair("Airtel / Vi", "AP / Maharashtra / Rajasthan"),
        "967" to Pair("Airtel / Vi", "UP / Odisha / Kolkata"),
        "968" to Pair("Airtel / Vi", "Delhi / Karnataka / MP"),
        "969" to Pair("Airtel / Vi", "MP / UP / Assam"),
        "950" to Pair("Airtel / Vi", "AP / Punjab / Kerala"),
        "951" to Pair("Airtel / Vi", "Gujarat / Karnataka / UP"),
        "952" to Pair("Airtel / Vi", "Maharashtra / Bihar"),
        "953" to Pair("Airtel / Vi", "Karnataka / Gujarat / UP"),
        "954" to Pair("Airtel / Vi", "Delhi / UP / Kerala"),
        "955" to Pair("Airtel / Vi", "Delhi / Maharashtra / UP"),
        "956" to Pair("Airtel / Vi", "Delhi / UP / Assam"),
        "957" to Pair("Airtel / Vi", "AP / Bihar / Rajasthan"),
        "958" to Pair("Airtel / Vi", "Delhi / Maharashtra / Odisha"),
        "959" to Pair("Airtel / Vi", "Delhi / AP / UP"),
        "941" to Pair("BSNL", "UP / Rajasthan / J&K / HP"),
        "942" to Pair("BSNL", "Maharashtra / Gujarat / MP"),
        "943" to Pair("BSNL", "East India (WB / Odisha / Bihar)"),
        "944" to Pair("BSNL", "South India (TN / KA / AP / KL)"),
        "945" to Pair("BSNL", "Uttar Pradesh"),
        "946" to Pair("BSNL", "Punjab / Haryana / HP"),
        "947" to Pair("BSNL", "MP / Bihar / Northeast"),
        "948" to Pair("BSNL", "Karnataka / AP / TN"),
        "949" to Pair("BSNL", "AP / Telangana / Kerala")
    )

    // Finer 4-digit prefixes for top metro clarity
    private val exact4CircleHints = mapOf(
        "9810" to Pair("Airtel", "Delhi NCR"),
        "9811" to Pair("Vi", "Delhi NCR"),
        "9818" to Pair("Airtel", "Delhi NCR"),
        "9820" to Pair("Vi", "Mumbai"),
        "9821" to Pair("Airtel", "Mumbai"),
        "9830" to Pair("Vi", "Kolkata"),
        "9831" to Pair("Airtel", "Kolkata"),
        "9840" to Pair("Airtel", "Chennai"),
        "9841" to Pair("Airtel", "Chennai"),
        "9845" to Pair("Airtel", "Karnataka"),
        "9848" to Pair("Vi", "Andhra Pradesh & Telangana"),
        "9849" to Pair("Airtel", "Andhra Pradesh & Telangana"),
        "9880" to Pair("Airtel", "Karnataka"),
        "9884" to Pair("Vi", "Chennai"),
        "9886" to Pair("Vi", "Karnataka"),
        "9900" to Pair("Airtel", "Karnataka"),
        "9910" to Pair("Airtel", "Delhi NCR"),
        "9920" to Pair("Vi", "Mumbai"),
        "9940" to Pair("Airtel", "Chennai"),
        "9980" to Pair("Airtel", "Karnataka")
    )

    fun normalizeNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return ""

        return when {
            digits.length == 10 && digits[0] in '6'..'9' -> "+91$digits"
            digits.length == 11 && digits.startsWith("0") && digits[1] in '6'..'9' -> "+91${digits.substring(1)}"
            digits.length == 12 && digits.startsWith("91") && digits[2] in '6'..'9' -> "+$digits"
            digits.startsWith("00") && digits.length > 4 -> "+${digits.substring(2)}"
            hasPlus -> "+$digits"
            else -> digits
        }
    }

    fun digitsOnly(raw: String): String = raw.filter { it.isDigit() }

    fun last10Digits(raw: String): String {
        val d = digitsOnly(raw)
        return if (d.length > 10) d.takeLast(10) else d
    }

    fun analyze(rawNumber: String): NumberIntel {
        val normalized = normalizeNumber(rawNumber)
        val digits = digitsOnly(rawNumber)

        if (digits.isEmpty()) {
            return NumberIntel(
                normalizedNumber = "",
                digitsOnly = "",
                suggestedLabel = "Private / Hidden Caller",
                category = "Hidden ID",
                carrier = "Unknown",
                location = "Number Withheld",
                spamLevel = SpamLevel.CAUTION,
                spamScore = 50,
                spamReason = "Caller withheld their phone number",
                isIndianNumber = false
            )
        }

        // Handle Indian local formats stripped of +91 or 0
        val indiaBody = when {
            normalized.startsWith("+91") -> normalized.removePrefix("+91")
            digits.startsWith("91") && digits.length >= 12 -> digits.substring(2)
            digits.startsWith("0") && digits.length in 10..11 -> digits.substring(1)
            else -> digits
        }

        // 1. TRAI 140 Telemarketer series (spam/promo calls in India)
        if (indiaBody.startsWith("140") && indiaBody.length >= 7) {
            return NumberIntel(
                normalizedNumber = if (normalized.startsWith("+")) normalized else "+91$indiaBody",
                digitsOnly = digits,
                suggestedLabel = "Telemarketer (140 Series)",
                category = "Promotional / Spam",
                carrier = "TRAI Registered Telemarketer",
                location = "India",
                spamLevel = SpamLevel.HIGH,
                spamScore = 82,
                spamReason = "TRAI 140 series is reserved for promotional/telemarketing calls",
                isIndianNumber = true,
                isTelemarketer140 = true
            )
        }

        // 2. TRAI 160 / 1600 regulated Banking & Financial service calls
        trai160Notes.firstOrNull { indiaBody.startsWith(it.first) }?.let { (_, desc) ->
            return NumberIntel(
                normalizedNumber = if (normalized.startsWith("+")) normalized else "+91$indiaBody",
                digitsOnly = digits,
                suggestedLabel = desc,
                category = "Service / Banking",
                carrier = "TRAI 160 Series",
                location = "India",
                spamLevel = SpamLevel.SAFE,
                spamScore = 5,
                spamReason = "Verified TRAI regulated service/transactional prefix",
                isIndianNumber = true
            )
        }

        // 3. Toll-Free & Support lines (1800 / 1860)
        if (digits.startsWith("1800") || digits.startsWith("01800") || indiaBody.startsWith("1800")) {
            return NumberIntel(
                normalizedNumber = indiaBody,
                digitsOnly = digits,
                suggestedLabel = "Toll-Free Support Line",
                category = "Customer Care",
                carrier = "Toll-Free",
                location = "India",
                spamLevel = SpamLevel.NORMAL,
                spamScore = 10,
                spamReason = "",
                isIndianNumber = true
            )
        }

        if (digits.startsWith("1860") || indiaBody.startsWith("1860")) {
            return NumberIntel(
                normalizedNumber = indiaBody,
                digitsOnly = digits,
                suggestedLabel = "Business Support Line",
                category = "Customer Care",
                carrier = "1860 Service",
                location = "India",
                spamLevel = SpamLevel.NORMAL,
                spamScore = 12,
                spamReason = "",
                isIndianNumber = true
            )
        }

        // 4. Short codes / Emergency / Helpline
        if (digits.length in 3..5) {
            val label = when (digits) {
                "100", "112" -> "Emergency / Police"
                "101" -> "Fire Emergency"
                "108", "102" -> "Ambulance"
                "198" -> "Telecom Complaint"
                "1909" -> "TRAI DND Helpline"
                "1930" -> "Cyber Crime Helpline"
                "181" -> "Women Helpline"
                "1098" -> "Childline"
                else -> "Service Short Code"
            }
            return NumberIntel(
                normalizedNumber = digits,
                digitsOnly = digits,
                suggestedLabel = label,
                category = "Helpline / Service",
                carrier = "India Network",
                location = "India",
                spamLevel = SpamLevel.SAFE,
                spamScore = 0,
                spamReason = "",
                isIndianNumber = true
            )
        }

        // 5. Indian Mobile (10 digits starting with 6-9)
        if (indiaBody.length == 10 && indiaBody[0] in '6'..'9') {
            val p4 = indiaBody.substring(0, 4)
            val p3 = indiaBody.substring(0, 3)
            val hint = exact4CircleHints[p4] ?: seriesCircleHints[p3]
            val carrier = hint?.first ?: when (indiaBody[0]) {
                '6' -> "Jio / Mobile (India)"
                '7' -> "Jio / Airtel / Vi"
                '8' -> "Airtel / Vi / Jio"
                else -> "Indian Mobile"
            }
            val location = hint?.second?.let { "$it, India" } ?: "India (Circle via MNP)"

            val repeatAnomaly = isSuspiciousPattern(indiaBody)
            return NumberIntel(
                normalizedNumber = "+91$indiaBody",
                digitsOnly = digits,
                suggestedLabel = "Unknown Caller",
                category = if (repeatAnomaly) "Suspicious Pattern" else "Mobile • India",
                carrier = "$carrier (orig.)",
                location = location,
                spamLevel = if (repeatAnomaly) SpamLevel.CAUTION else SpamLevel.NORMAL,
                spamScore = if (repeatAnomaly) 45 else 10,
                spamReason = if (repeatAnomaly) "Unusual repetitive/sequential digit pattern" else "",
                isIndianNumber = true
            )
        }

        // 6. Indian Landline with STD code
        if (normalized.startsWith("+91") || digits.startsWith("0")) {
            val match = stdCodes.entries.sortedByDescending { it.key.length }
                .firstOrNull { indiaBody.startsWith(it.key) }
            if (match != null && indiaBody.length in 9..11) {
                return NumberIntel(
                    normalizedNumber = "+91$indiaBody",
                    digitsOnly = digits,
                    suggestedLabel = "Landline (${match.value})",
                    category = "Landline / Office",
                    carrier = "Fixed Line",
                    location = "${match.value}, India",
                    spamLevel = SpamLevel.NORMAL,
                    spamScore = 15,
                    spamReason = "",
                    isIndianNumber = true
                )
            }
        }

        // 7. International Numbers
        if (normalized.startsWith("+") && !normalized.startsWith("+91")) {
            val stripped = normalized.removePrefix("+")
            val match = countryCodes.entries.sortedByDescending { it.key.length }
                .firstOrNull { stripped.startsWith(it.key) }
            val country = match?.value ?: "International"
            val isCaution = match != null && cautionIntlPrefixes.contains(match.key)
            return NumberIntel(
                normalizedNumber = normalized,
                digitsOnly = digits,
                suggestedLabel = "$country Caller",
                category = if (isCaution) "International Risk" else "International",
                carrier = "Global Network",
                location = country,
                spamLevel = if (isCaution) SpamLevel.HIGH else SpamLevel.CAUTION,
                spamScore = if (isCaution) 78 else 42,
                spamReason = if (isCaution) "Frequently spoofed/scam international prefix (+${match?.key})"
                else "Unexpected international call outside India",
                isIndianNumber = false
            )
        }

        return NumberIntel(
            normalizedNumber = normalized,
            digitsOnly = digits,
            suggestedLabel = "Unknown Caller",
            category = "Unverified",
            carrier = "Unknown",
            location = "Unknown Region",
            spamLevel = SpamLevel.NORMAL,
            spamScore = 20,
            spamReason = "",
            isIndianNumber = false
        )
    }

    private fun isSuspiciousPattern(body: String): Boolean {
        val tail = body.takeLast(6)
        if (tail.toSet().size <= 1) return true
        if (tail == "123456" || tail == "654321" || tail == "000000") return true
        return false
    }
}

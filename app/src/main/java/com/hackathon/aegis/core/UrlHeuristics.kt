package com.hackathon.aegis.core

object UrlHeuristics {

    private val shorteners = listOf(
        "bit.ly", "tinyurl.com", "cutt.ly", "rb.gy", "is.gd", "t.co", "ow.ly", "shorturl.at", "tiny.cc"
    )

    private val urlRegex = Regex("(?:https?://|www\\.)[^\\s\"'<>]+", RegexOption.IGNORE_CASE)
    private val otpRegex = Regex("(?i)\\botp\\b")
    private val cardRegex = Regex("\\b\\d{16}\\b")
    private val upiWord = Regex("(?i)\\b(upi|gpay|phonepe|paytm|bank account)\\b")
    private val urgency = Regex("(?i)\\b(urgent|immediately|within \\d+ (minutes|hours)|block\\w*|suspend\\w*)\\b")

    fun analyze(text: String): List<Pair<Float, String>> {
        val reasons = mutableListOf<Pair<Float, String>>()
        val urls = urlRegex.findAll(text).map { it.value }.toList()
        for (raw in urls) {
            val url = raw.lowercase()
            if (url.startsWith("http://")) {
                reasons.add(0.15f to "Link uses insecure http:// instead of https://")
            }
            if (url.contains("xn--")) {
                reasons.add(0.25f to "Domain uses punycode (xn--) which can imitate real brands")
            }
            val domainPart = url.substringAfter("//", url).substringBefore('/')
            val digits = domainPart.filter { it.isDigit() }.length
            if (domainPart.length >= 6 && digits.toFloat() / domainPart.length > 0.5f) {
                reasons.add(0.2f to "Domain is mostly numbers, common in fake bank/UPI links")
            }
            if (shorteners.any { url.contains(it) }) {
                reasons.add(0.2f to "Link shortener hides the real destination")
            }
            if (url.contains("upi-") || url.contains("-upi") || url.contains("kyc-") || url.contains("-kyc")) {
                reasons.add(0.25f to "Domain fakes a bank/UPI/KYC keyword")
            }
            if (url.count { it == '.' } >= 4) {
                reasons.add(0.1f to "Unusually many dots in the link")
            }
        }
        if (cardRegex.containsMatchIn(text) && otpRegex.containsMatchIn(text)) {
            reasons.add(0.2f to "Message mixes card numbers with OTP requests")
        }
        if (upiWord.containsMatchIn(text) && urgency.containsMatchIn(text)) {
            reasons.add(0.25f to "Creates urgency around a payment app")
        }
        return reasons
    }
}

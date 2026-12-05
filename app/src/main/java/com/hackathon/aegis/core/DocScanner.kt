package com.hackathon.aegis.core

object DocScanner {

    data class Finding(val category: String, val value: String, val masked: String, val suggestion: String)

    private val cardRegex = Regex("\\b(?:\\d{4}[\\s-]?){3}\\d{4}\\b")
    private val aadhaarRegex = Regex("(?<!\\d)\\d{4}\\s?\\d{4}\\s?\\d{4}(?!\\s?\\d)")
    private val panRegex = Regex("\\b[A-Z]{5}\\d{4}[A-Z]\\b")
    private val phoneRegex = Regex("(?:\\+91[\\s-]?)?\\b[6-9]\\d{9}\\b")
    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val dobRegex = Regex("\\b(?:0?[1-9]|[12]\\d|3[01])[/\\-.](?:0?[1-9]|1[0-2])[/\\-.](?:19|20)\\d{2}\\b")

    fun scan(text: String): List<Finding> {
        val findings = mutableListOf<Finding>()

        // Mask longer number groups first so card chunks are not misread as IDs.
        var work = text
        for (m in cardRegex.findAll(text)) {
            work = work.replace(m.value, " ".repeat(m.value.length))
        }

        cardRegex.findAll(text).mapTo(findings) {
            Finding("Card-like number", it.value, mask(it.value, 4), "Never share a full card number — mask all but the last 4 digits")
        }
        aadhaarRegex.findAll(work).mapTo(findings) {
            Finding("Aadhaar-like ID", it.value, mask(it.value, 4), "Aadhaar numbers should almost never be shared — mask or remove")
        }
        panRegex.findAll(work).mapTo(findings) {
            Finding("PAN number", it.value, mask(it.value, 3), "PAN is a strong identity — remove unless legally required")
        }
        phoneRegex.findAll(work).mapTo(findings) {
            Finding("Phone number", it.value, mask(it.value, 4), "Consider removing the phone number before sharing")
        }
        emailRegex.findAll(work).mapTo(findings) {
            Finding("Email address", it.value, maskEmail(it.value), "Remove or mask the email if the recipient does not need it")
        }
        dobRegex.findAll(work).mapTo(findings) {
            Finding("Date of birth", it.value, "\u2022\u2022/\u2022\u2022/" + it.value.takeLast(4), "A date of birth enables identity fraud — consider removing")
        }

        return findings.distinctBy { it.category + it.value }
    }

    fun riskScore(findings: List<Finding>): Int {
        var s = 0
        for (f in findings) {
            s += when (f.category) {
                "Aadhaar-like ID" -> 30
                "Card-like number" -> 30
                "PAN number" -> 25
                "Date of birth" -> 12
                "Phone number" -> 10
                "Email address" -> 8
                else -> 5
            }
        }
        return if (s > 100) 100 else s
    }

    private fun mask(value: String, keep: Int): String {
        val v = value.replace(" ", "").replace("-", "")
        if (v.length <= keep) return "\u2022".repeat(v.length)
        return "\u2022".repeat(v.length - keep) + v.takeLast(keep)
    }

    private fun maskEmail(email: String): String {
        val at = email.indexOf('@')
        if (at <= 1) return "\u2022\u2022\u2022" + email.substring(at)
        return email.take(2) + "\u2022\u2022\u2022" + email.substring(at)
    }
}

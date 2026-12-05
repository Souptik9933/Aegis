package com.hackathon.aegis.core

import com.hackathon.aegis.AegisState
import java.util.concurrent.ConcurrentLinkedQueue

object ScamClassifier {

    data class Phrase(val phrase: String, val weight: Float)

    val PHRASES = listOf(
        Phrase("digital arrest", 1.0f),
        Phrase("safe account", 0.9f),
        Phrase("don't tell anyone", 0.9f),
        Phrase("do not tell anyone", 0.9f),
        Phrase("send your otp", 0.9f),
        Phrase("share your otp", 0.9f),
        Phrase("police will arrest", 0.9f),
        Phrase("under investigation", 0.8f),
        Phrase("transfer money now", 0.8f),
        Phrase("video call police", 0.8f),
        Phrase("stay on the call", 0.7f),
        Phrase("do not disconnect", 0.7f),
        Phrase("don't disconnect", 0.7f),
        Phrase("transfer the money", 0.7f),
        Phrase("your account is frozen", 0.7f),
        Phrase("account will be blocked", 0.6f),
        Phrase("your aadhaar", 0.5f),
        Phrase("kyc expired", 0.5f)
    )

    private const val WINDOW_MS = 5 * 60 * 1000L
    private const val ARM_THRESHOLD = 0.75f
    private const val ARM_DURATION_MS = 10 * 60 * 1000L

    private data class Hit(val time: Long, val weight: Float)
    private val hits = ConcurrentLinkedQueue<Hit>()

    private fun normalize(s: String) = s.lowercase().replace("\u2019", "'")

    fun feed(text: String): Float {
        val t = normalize(text)
        for (p in PHRASES) {
            if (t.contains(p.phrase)) {
                hits.add(Hit(System.currentTimeMillis(), p.weight))
            }
        }
        return computeScore()
    }

    fun currentScore(): Float = computeScore()

    private fun computeScore(): Float {
        val now = System.currentTimeMillis()
        while (true) {
            val head = hits.peek() ?: break
            if (now - head.time > WINDOW_MS) hits.poll() else break
        }
        var sum = 0f
        for (h in hits) sum += h.weight
        val capped = if (sum > 1f) 1f else sum
        if (capped >= ARM_THRESHOLD) {
            AegisState.arm(now + ARM_DURATION_MS)
        }
        AegisState.setRisk(capped)
        return capped
    }

    enum class Verdict { LIKELY_SAFE, SUSPICIOUS, DANGEROUS }

    data class Analysis(val score: Float, val verdict: Verdict, val reasons: List<String>)

    fun analyzeText(text: String): Analysis {
        val t = normalize(text)
        val reasons = mutableListOf<String>()
        var score = 0f
        for (p in PHRASES) {
            if (t.contains(p.phrase)) {
                score += p.weight
                reasons.add("Scam phrase found: \"${p.phrase}\"")
            }
        }
        val urlReasons = UrlHeuristics.analyze(text)
        reasons.addAll(urlReasons.map { it.second })
        score += urlReasons.sumOf { it.first.toDouble() }.toFloat()
        if (score > 1f) score = 1f
        val verdict = when {
            score >= 0.7f -> Verdict.DANGEROUS
            score >= 0.35f -> Verdict.SUSPICIOUS
            else -> Verdict.LIKELY_SAFE
        }
        return Analysis(score, verdict, reasons)
    }
}

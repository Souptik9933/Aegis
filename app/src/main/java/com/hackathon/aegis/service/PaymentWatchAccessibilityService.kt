package com.hackathon.aegis.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.hackathon.aegis.AegisState
import com.hackathon.aegis.overlay.CoolingOffOverlay

class PaymentWatchAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!AegisState.isArmedNow()) return
        if (System.currentTimeMillis() < AegisState.suppressedUntil) return
        val pkg = event.packageName?.toString() ?: return
        if (!WATCHED_PACKAGES.contains(pkg)) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) return

        val text = collectText()
        val pinScreen = text.contains("enter upi pin", ignoreCase = true)
        val payingScreen = PAYING_REGEX.containsMatchIn(text)
        if (pinScreen || payingScreen) {
            val amount = AMOUNT_REGEX.find(text)?.value
            CoolingOffOverlay.show(this, amount)
        }
    }

    override fun onInterrupt() {
        // No continuous feedback to interrupt.
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    private fun collectText(): String {
        val sb = StringBuilder()
        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null) return
            node.text?.let { sb.append(it).append(' ') }
            node.contentDescription?.let { sb.append(it).append(' ') }
            for (i in 0 until node.childCount) {
                walk(node.getChild(i))
            }
        }
        try {
            walk(rootInActiveWindow)
        } catch (e: Exception) {
            // Window can disappear mid-walk; ignore.
        }
        return sb.toString()
    }

    companion object {
        val WATCHED_PACKAGES = setOf(
            "com.google.android.apps.nbu.paisa.user",
            "net.one97.paytm",
            "com.phonepe.app",
            "com.hackathon.aegis.mockupi"
        )
        val PAYING_REGEX = Regex("paying[^0-9]{0,20}[0-9]", RegexOption.IGNORE_CASE)
        val AMOUNT_REGEX = Regex("\u20B9?\\s?[0-9][0-9,]{1,12}")

        var instance: PaymentWatchAccessibilityService? = null
    }
}

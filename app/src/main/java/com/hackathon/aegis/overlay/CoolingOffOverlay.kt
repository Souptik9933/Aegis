package com.hackathon.aegis.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.CountDownTimer
import android.view.Gravity
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.Toast
import com.hackathon.aegis.AegisState
import com.hackathon.aegis.core.SmsGuardian
import com.hackathon.aegis.databinding.OverlayCoolingOffBinding

object CoolingOffOverlay {

    private const val DURATION_MS = 45_000L
    private const val INTERVAL_MS = 250L

    private var binding: OverlayCoolingOffBinding? = null
    private var timer: CountDownTimer? = null

    fun show(service: AccessibilityService, amount: String?) {
        if (binding != null) return
        val wm = service.getSystemService(WindowManager::class.java) ?: return
        val b = OverlayCoolingOffBinding.inflate(LayoutInflater.from(service))
        binding = b

        b.txtOverlayAmount.text = amount ?: "A payment screen was detected"
        b.txtOverlayReason.text =
            "This payment started while Aegis heard scam patterns on your current call. Real agencies never demand instant transfers."

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.BOTTOM

        b.btnOverlayContinue.setOnClickListener {
            AegisState.suppressedUntil = System.currentTimeMillis() + 60_000L
            dismiss(wm)
            Toast.makeText(service, "Cooling-off skipped — Aegis keeps watching", Toast.LENGTH_LONG).show()
        }
        b.btnOverlayGuardian.setOnClickListener {
            SmsGuardian.sendAlert(service)
            AegisState.disarm()
            dismiss(wm)
        }
        b.btnOverlayCancel.setOnClickListener {
            AegisState.disarm()
            dismiss(wm)
            Toast.makeText(service, "Guardian disarmed. Close the payment app if you did not mean to pay.", Toast.LENGTH_LONG).show()
        }

        try {
            wm.addView(b.root, params)
        } catch (e: Exception) {
            binding = null
            return
        }

        timer = object : CountDownTimer(DURATION_MS, INTERVAL_MS) {
            override fun onTick(msRemaining: Long) {
                b.txtOverlayCountdown.text = (msRemaining / 1000).toString()
            }

            override fun onFinish() {
                dismiss(wm)
                Toast.makeText(service, "Cooling-off ended. Think twice before paying.", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun dismiss(wm: WindowManager) {
        timer?.cancel()
        timer = null
        binding?.let {
            try {
                wm.removeView(it.root)
            } catch (e: Exception) {
                // View may already be removed.
            }
        }
        binding = null
    }
}

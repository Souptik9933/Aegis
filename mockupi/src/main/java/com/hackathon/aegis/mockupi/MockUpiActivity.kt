package com.hackathon.aegis.mockupi

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.hackathon.aegis.mockupi.databinding.ActivityMockUpiBinding

class MockUpiActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMockUpiBinding
    private var pin = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMockUpiBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnPay.setOnClickListener {
            pin = ""
            renderDots()
            showScreen(binding.screenPin)
        }

        val keys = listOf(
            binding.key1, binding.key2, binding.key3,
            binding.key4, binding.key5, binding.key6,
            binding.key7, binding.key8, binding.key9
        )
        for (k in keys) {
            k.setOnClickListener { addDigit((it as Button).text.toString()) }
        }
        binding.key0.setOnClickListener { addDigit("0") }
        binding.keyDel.setOnClickListener {
            if (pin.isNotEmpty()) {
                pin = pin.dropLast(1)
                renderDots()
            }
        }
        binding.btnAgain.setOnClickListener {
            pin = ""
            renderDots()
            showScreen(binding.screenMain)
        }
    }

    private fun addDigit(d: String) {
        if (pin.length >= 4) return
        pin += d
        renderDots()
        if (pin.length == 4) {
            Handler(Looper.getMainLooper()).postDelayed({
                showScreen(binding.screenDone)
                Toast.makeText(this, "Mock payment successful — no real money moved", Toast.LENGTH_SHORT).show()
            }, 600)
        }
    }

    private fun renderDots() {
        val dots = listOf(binding.dot1, binding.dot2, binding.dot3, binding.dot4)
        for (i in dots.indices) {
            dots[i].alpha = if (i < pin.length) 1f else 0.15f
        }
    }

    private fun showScreen(v: View) {
        binding.screenMain.visibility = if (v == binding.screenMain) View.VISIBLE else View.GONE
        binding.screenPin.visibility = if (v == binding.screenPin) View.VISIBLE else View.GONE
        binding.screenDone.visibility = if (v == binding.screenDone) View.VISIBLE else View.GONE
    }
}

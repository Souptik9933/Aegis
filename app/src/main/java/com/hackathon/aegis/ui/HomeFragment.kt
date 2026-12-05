package com.hackathon.aegis.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.ValueAnimator
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.hackathon.aegis.AegisState
import com.hackathon.aegis.R
import com.hackathon.aegis.core.ModelManager
import com.hackathon.aegis.core.ScamClassifier
import com.hackathon.aegis.databinding.FragmentHomeBinding
import com.hackathon.aegis.service.CallListenService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private var pulse: ValueAnimator? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val prefs = requireContext().getSharedPreferences("aegis_prefs", Context.MODE_PRIVATE)

        binding.toggleCallguard.setChecked(prefs.getBoolean("callguard_enabled", true), animate = false)
        binding.toggleCallguard.onCheckedChangeListener = { on ->
            prefs.edit().putBoolean("callguard_enabled", on).apply()
            if (on) {
                val micGranted = ContextCompat.checkSelfPermission(
                    requireContext(), Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (micGranted) CallListenService.start(requireContext())
            } else {
                CallListenService.stop(requireContext())
            }
        }

        binding.cardModel.setOnClickListener { downloadModel() }
        binding.btnA11y.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        binding.btnBattery.setOnClickListener { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }

        viewLifecycleOwner.lifecycleScope.launch {
            AegisState.risk.collect { r ->
                binding.riskMeter.setRisk(r)
                binding.txtRisk.text = "${(r * 100).toInt()}%"
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            AegisState.transcript.collect { t ->
                binding.txtTranscript.text = t.ifBlank { getString(R.string.transcript_empty) }
                binding.scrollTranscript.post { binding.scrollTranscript.fullScroll(View.FOCUS_DOWN) }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            AegisState.partial.collect { p ->
                binding.txtPartial.text = p
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            AegisState.caller.collect { c -> updateCaller(c) }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            AegisState.modelStatus.collect { s ->
                binding.txtModelStatus.text = s
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            AegisState.armedUntil.collect { updateArmed(it) }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                val until = AegisState.armedUntil.value
                if (until != null && until > System.currentTimeMillis()) {
                    val secs = ((until - System.currentTimeMillis()) / 1000) + 1
                    binding.txtArmedCountdown.text = getString(R.string.armed_countdown_fmt, secs)
                }
                ScamClassifier.currentScore()
                delay(1000)
            }
        }
        updateCaller(AegisState.caller.value)
        updateArmed(AegisState.armedUntil.value)
    }

    private fun updateCaller(c: com.hackathon.aegis.CallerInfo?) {
        if (c == null) {
            binding.txtCaller.text = getString(R.string.no_call)
            binding.txtBadge.visibility = View.GONE
            binding.cardDidyouknow.visibility = View.GONE
        } else if (c.verified == true) {
            binding.txtCaller.text = getString(R.string.verified_caller_fmt, c.registryName ?: "Verified", c.number)
            binding.txtBadge.text = getString(R.string.badge_verified)
            binding.txtBadge.setBackgroundResource(R.drawable.bg_badge_green)
            binding.txtBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.green))
            binding.txtBadge.visibility = View.VISIBLE
            binding.cardDidyouknow.visibility = View.GONE
        } else {
            val display = c.number.ifBlank { "call in progress" }
            binding.txtCaller.text = getString(R.string.unknown_caller_fmt, display)
            binding.txtBadge.text = getString(R.string.badge_unknown)
            binding.txtBadge.setBackgroundResource(R.drawable.bg_badge_red)
            binding.txtBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.red))
            binding.txtBadge.visibility = View.VISIBLE
            binding.cardDidyouknow.visibility = View.VISIBLE
        }
    }

    private fun updateArmed(until: Long?) {
        val active = until != null && until > System.currentTimeMillis()
        binding.cardArmed.visibility = if (active) View.VISIBLE else View.GONE
        if (active && pulse == null) {
            pulse = ValueAnimator.ofFloat(0.25f, 1f).apply {
                duration = 700
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener { binding.dotPulse.alpha = it.animatedValue as Float }
                start()
            }
        } else if (!active) {
            pulse?.cancel()
            pulse = null
        }
    }

    private fun downloadModel() {
        val ctx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    ModelManager.ensureModel(ctx) { p ->
                        if (p >= 0) AegisState.setModelStatus("Downloading speech model… $p%")
                        else AegisState.setModelStatus("Extracting speech model…")
                    }
                }
                AegisState.setModelStatus(getString(R.string.model_ready))
            } catch (e: Exception) {
                AegisState.setModelStatus(getString(R.string.model_failed))
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        pulse?.cancel()
        pulse = null
        _binding = null
    }
}

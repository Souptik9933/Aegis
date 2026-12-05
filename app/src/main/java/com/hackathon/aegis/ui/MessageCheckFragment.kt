package com.hackathon.aegis.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.hackathon.aegis.R
import com.hackathon.aegis.core.ScamClassifier
import com.hackathon.aegis.databinding.FragmentMessageCheckBinding

class MessageCheckFragment : Fragment() {

    private var _binding: FragmentMessageCheckBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMessageCheckBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.btnAnalyze.setOnClickListener {
            val text = binding.inputMessage.text?.toString().orEmpty()
            binding.cardResult.visibility = View.VISIBLE
            if (text.isBlank()) {
                binding.txtVerdict.text = getString(R.string.msg_empty)
                binding.txtVerdict.setTextColor(ContextCompat.getColor(requireContext(), R.color.amber))
                binding.txtReasons.text = ""
                return@setOnClickListener
            }
            val analysis = ScamClassifier.analyzeText(text)
            val pct = (analysis.score * 100).toInt()
            when (analysis.verdict) {
                ScamClassifier.Verdict.LIKELY_SAFE -> {
                    binding.txtVerdict.text = getString(R.string.verdict_safe_fmt, pct)
                    binding.txtVerdict.setTextColor(ContextCompat.getColor(requireContext(), R.color.green))
                }
                ScamClassifier.Verdict.SUSPICIOUS -> {
                    binding.txtVerdict.text = getString(R.string.verdict_suspicious_fmt, pct)
                    binding.txtVerdict.setTextColor(ContextCompat.getColor(requireContext(), R.color.amber))
                }
                ScamClassifier.Verdict.DANGEROUS -> {
                    binding.txtVerdict.text = getString(R.string.verdict_dangerous_fmt, pct)
                    binding.txtVerdict.setTextColor(ContextCompat.getColor(requireContext(), R.color.red))
                }
            }
            binding.txtReasons.text = if (analysis.reasons.isEmpty()) {
                getString(R.string.no_warnings)
            } else {
                analysis.reasons.joinToString("\n") { "\u2022 $it" }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

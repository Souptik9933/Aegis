package com.hackathon.aegis.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.hackathon.aegis.R
import com.hackathon.aegis.core.SmsGuardian
import com.hackathon.aegis.core.VerifiedCallerRegistry
import com.hackathon.aegis.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val prefs = requireContext().getSharedPreferences(SmsGuardian.PREFS, Context.MODE_PRIVATE)
        binding.inputMyName.setText(prefs.getString(SmsGuardian.KEY_MY_NAME, ""))
        binding.inputGuardian.setText(prefs.getString(SmsGuardian.KEY_GUARDIAN, ""))

        binding.btnSaveGuardian.setOnClickListener {
            val name = binding.inputMyName.text?.toString()?.trim().orEmpty()
            val number = binding.inputGuardian.text?.toString()?.trim().orEmpty()
            if (number.filter { it.isDigit() }.length < 6) {
                Toast.makeText(requireContext(), getString(R.string.guardian_invalid), Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            prefs.edit()
                .putString(SmsGuardian.KEY_MY_NAME, name)
                .putString(SmsGuardian.KEY_GUARDIAN, number)
                .apply()
            Toast.makeText(requireContext(), getString(R.string.guardian_saved), Toast.LENGTH_SHORT).show()
        }

        binding.btnTestAlert.setOnClickListener {
            SmsGuardian.sendAlert(requireContext())
        }

        binding.txtRegistryStatus.text = VerifiedCallerRegistry.statusText()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

package com.hackathon.aegis.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.hackathon.aegis.R
import com.hackathon.aegis.core.SmsGuardian
import com.hackathon.aegis.core.VerifiedCallerRegistry
import com.hackathon.aegis.databinding.ActivityMainBinding
import com.hackathon.aegis.service.CallListenService

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private fun prefs() = getSharedPreferences(SmsGuardian.PREFS, MODE_PRIVATE)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val micGranted = result[Manifest.permission.RECORD_AUDIO] == true
        if (micGranted && prefs().getBoolean("callguard_enabled", true)) {
            CallListenService.start(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        VerifiedCallerRegistry.load(applicationContext)

        binding.bottomNav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_message -> MessageCheckFragment()
                R.id.nav_docs -> DocScanFragment()
                R.id.nav_guardian -> SettingsFragment()
                else -> HomeFragment()
            }
            showFragment(fragment)
            true
        }
        binding.bottomNav.setOnItemReselectedListener { }

        val savedId = savedInstanceState?.getInt(KEY_TAB) ?: R.id.nav_home
        if (savedId == R.id.nav_home) {
            showFragment(HomeFragment())
        } else {
            binding.bottomNav.selectedItemId = savedId
        }

        requestNeededPermissions()
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.fade_in, R.anim.fade_out)
            .replace(R.id.fragment_container, fragment)
            .commit()
    }

    private fun requestNeededPermissions() {
        val wanted = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.SEND_SMS
        )
        if (Build.VERSION.SDK_INT >= 33) {
            wanted.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val toRequest = wanted.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (toRequest.isNotEmpty()) {
            permissionLauncher.launch(toRequest.toTypedArray())
        } else if (prefs().getBoolean("callguard_enabled", true)) {
            CallListenService.start(this)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, binding.bottomNav.selectedItemId)
    }

    companion object {
        private const val KEY_TAB = "selected_tab"
    }
}

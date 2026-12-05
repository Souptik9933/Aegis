package com.hackathon.aegis.core

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telephony.SmsManager
import android.widget.Toast
import androidx.core.content.ContextCompat

object SmsGuardian {

    const val PREFS = "aegis_prefs"
    const val KEY_GUARDIAN = "guardian_number"
    const val KEY_MY_NAME = "my_name"

    fun alertMessage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val name = prefs.getString(KEY_MY_NAME, "")?.ifBlank { null } ?: "Someone you know"
        return "Aegis alert: $name is about to make a large payment during a call flagged as a likely scam. Please call them right now."
    }

    fun sendAlert(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val number = prefs.getString(KEY_GUARDIAN, "") ?: ""
        if (number.isBlank()) {
            Toast.makeText(context, "Set a Guardian number in the Guardian tab first", Toast.LENGTH_LONG).show()
            return false
        }
        val text = alertMessage(context)
        return try {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                val sms: SmsManager = if (Build.VERSION.SDK_INT >= 31) {
                    context.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                sms.sendMultipartTextMessage(number, null, sms.divideMessage(text), null, null)
                Toast.makeText(context, "Guardian alerted by SMS", Toast.LENGTH_LONG).show()
                true
            } else {
                openSmsApp(context, number, text)
            }
        } catch (e: Exception) {
            openSmsApp(context, number, text)
        }
    }

    private fun openSmsApp(context: Context, number: String, text: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))
            intent.putExtra("sms_body", text)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            Toast.makeText(context, "Opening the messages app to alert your Guardian", Toast.LENGTH_LONG).show()
            true
        } catch (e: Exception) {
            false
        }
    }
}

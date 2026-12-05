package com.hackathon.aegis

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.hackathon.aegis.service.CallListenService
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import org.vosk.LibVosk
import org.vosk.LogLevel

class AegisApp : Application() {

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        LibVosk.setLogLevel(LogLevel.WARNINGS)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CallListenService.CHANNEL_ID, "CallGuard", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel("aegis_alerts", "Aegis alerts", NotificationManager.IMPORTANCE_HIGH)
        )
    }
}

package com.hackathon.aegis.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.hackathon.aegis.AegisState
import com.hackathon.aegis.CallerInfo
import com.hackathon.aegis.R
import com.hackathon.aegis.core.ModelManager
import com.hackathon.aegis.core.ScamClassifier
import com.hackathon.aegis.core.VerifiedCallerRegistry
import com.hackathon.aegis.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer

class CallListenService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var listening = false

    private var telephonyManager: TelephonyManager? = null

    private val phoneListener = object : PhoneStateListener() {
        override fun onCallStateChanged(state: Int, phoneNumber: String?) {
            when (state) {
                TelephonyManager.CALL_STATE_RINGING -> onIncomingCall(phoneNumber)
                TelephonyManager.CALL_STATE_OFFHOOK -> onCallStarted(phoneNumber)
                TelephonyManager.CALL_STATE_IDLE -> onCallEnded()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        VerifiedCallerRegistry.load(this)
        startInForeground()
        registerPhoneListener()
        scope.launch {
            AegisState.armedUntil.collect { updateArmedNotification(it) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterPhoneListener()
        listening = false
        scope.cancel()
    }

    private fun registerPhoneListener() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return
        telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        @Suppress("DEPRECATION")
        telephonyManager?.listen(phoneListener, PhoneStateListener.LISTEN_CALL_STATE)
    }

    private fun unregisterPhoneListener() {
        @Suppress("DEPRECATION")
        telephonyManager?.listen(phoneListener, PhoneStateListener.LISTEN_NONE)
    }

    private fun startInForeground() {
        val notification = buildNotification(null)
        if (Build.VERSION.SDK_INT >= 30) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(armedUntil: Long?): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("Aegis CallGuard active")
            .setContentText(if (armedUntil != null) "Guardian ARMED — watching payment screens" else "Listening for scam patterns (on-device)")
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (armedUntil != null) {
            builder.setUsesChronometer(true)
            builder.setChronometerCountsDown(true)
            builder.setWhen(armedUntil)
        }
        return builder.build()
    }

    private fun updateArmedNotification(armedUntil: Long?) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(armedUntil))
    }

    private fun onIncomingCall(number: String?) {
        AegisState.resetForNewCall()
        setCallerInfo(number)
    }

    private fun onCallStarted(number: String?) {
        if (AegisState.caller.value == null) setCallerInfo(number)
        startMic()
    }

    private fun onCallEnded() {
        listening = false
    }

    private fun setCallerInfo(number: String?) {
        val entry = VerifiedCallerRegistry.lookup(number)
        AegisState.setCaller(
            CallerInfo(
                number = number ?: "unknown",
                displayName = null,
                verified = entry != null,
                registryName = entry?.name
            )
        )
    }

    private fun startMic() {
        if (listening) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            AegisState.setModelStatus("Microphone permission missing — grant it and reopen Aegis")
            return
        }
        listening = true
        scope.launch {
            try {
                LibVosk.setLogLevel(LogLevel.WARNINGS)
                AegisState.setModelStatus("Preparing speech model…")
                val model: Model = ModelManager.ensureModel(this@CallListenService) { progress ->
                    if (progress >= 0) AegisState.setModelStatus("Downloading speech model… $progress%")
                    else AegisState.setModelStatus("Extracting speech model… (one time)")
                }
                if (!listening) return@launch
                AegisState.setModelStatus("Speech model ready — listening")
                val sampleRate = 16000
                val minBuf = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val record = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf, 8192)
                )
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    AegisState.setModelStatus("Microphone unavailable on this device")
                    record.release()
                    return@launch
                }
                record.startRecording()
                val recognizer = Recognizer(model, sampleRate.toFloat())
                val buffer = ShortArray(4096)
                while (listening) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        if (recognizer.acceptWaveform(buffer, read)) {
                            val text = JSONObject(recognizer.result).optString("text")
                            if (text.isNotBlank()) {
                                AegisState.appendTranscript(text)
                                ScamClassifier.feed(text)
                            }
                        } else {
                            val partial = JSONObject(recognizer.partialResult).optString("partial")
                            if (partial.isNotBlank()) AegisState.setPartial(partial)
                        }
                    }
                }
                record.stop()
                record.release()
                recognizer.close()
                AegisState.setModelStatus("Speech model ready")
            } catch (e: Exception) {
                AegisState.setModelStatus("Listening error: ${e.message}")
            } finally {
                listening = false
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "aegis_callguard"
        const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, CallListenService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CallListenService::class.java))
        }
    }
}

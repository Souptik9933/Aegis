package com.hackathon.aegis

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class CallerInfo(
    val number: String,
    val displayName: String?,
    val verified: Boolean?,
    val registryName: String?
)

object AegisState {

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript

    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial

    private val _risk = MutableStateFlow(0f)
    val risk: StateFlow<Float> = _risk

    private val _armedUntil = MutableStateFlow<Long?>(null)
    val armedUntil: StateFlow<Long?> = _armedUntil

    private val _caller = MutableStateFlow<CallerInfo?>(null)
    val caller: StateFlow<CallerInfo?> = _caller

    private val _modelStatus = MutableStateFlow("Tap to download the speech model (40 MB, one time)")
    val modelStatus: StateFlow<String> = _modelStatus

    @Volatile
    var suppressedUntil: Long = 0L

    fun appendTranscript(line: String) {
        _transcript.value = _transcript.value + "\n" + line
    }

    fun setPartial(text: String) {
        _partial.value = text
    }

    fun setRisk(value: Float) {
        _risk.value = value
    }

    fun arm(until: Long) {
        _armedUntil.value = until
    }

    fun disarm() {
        _armedUntil.value = null
    }

    fun setCaller(info: CallerInfo?) {
        _caller.value = info
    }

    fun setModelStatus(status: String) {
        _modelStatus.value = status
    }

    fun isArmedNow(): Boolean = (_armedUntil.value ?: 0L) > System.currentTimeMillis()

    fun resetForNewCall() {
        _transcript.value = ""
        _partial.value = ""
        setRisk(0f)
    }
}

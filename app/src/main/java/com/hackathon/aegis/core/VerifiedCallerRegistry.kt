package com.hackathon.aegis.core

import android.content.Context
import android.util.Base64
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.json.JSONObject

object VerifiedCallerRegistry {

    // Ed25519 public key matching the private key that signed assets/registry.json
    private const val PUBLIC_KEY_HEX = "f665ecceb2f1ee01323c675ff8edcd4f97949f0f02e588df7e4f7f802bb65658"

    data class Entry(val name: String, val number: String, val type: String)

    private var entries: List<Entry> = emptyList()
    private var valid = false
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        try {
            val data = context.assets.open("registry.json").use { it.readBytes() }
            val sig = context.assets.open("registry.sig").use { it.readBytes().decodeToString().trim() }
            valid = verify(data, sig)
            if (valid) {
                val json = JSONObject(String(data))
                val arr = json.getJSONArray("entries")
                val list = mutableListOf<Entry>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(Entry(o.getString("name"), o.getString("number"), o.getString("type")))
                }
                entries = list
            }
        } catch (e: Exception) {
            valid = false
            entries = emptyList()
        }
    }

    private fun verify(data: ByteArray, sigBase64: String): Boolean {
        return try {
            val pub = hexToBytes(PUBLIC_KEY_HEX)
            val key = Ed25519PublicKeyParameters(pub, 0)
            val verifier = Ed25519Signer()
            verifier.init(false, key)
            verifier.update(data, 0, data.size)
            verifier.verifySignature(Base64.decode(sigBase64, Base64.NO_WRAP))
        } catch (e: Exception) {
            false
        }
    }

    fun isSignatureValid(): Boolean = valid

    fun lookup(rawNumber: String?): Entry? {
        if (rawNumber.isNullOrBlank()) return null
        val digits = rawNumber.filter { it.isDigit() }
        val last10 = if (digits.length >= 10) digits.takeLast(10) else digits
        for (e in entries) {
            val ed = e.number.filter { it.isDigit() }
            val eLast = if (ed.length >= 10) ed.takeLast(10) else ed
            if (last10 == eLast) return e
        }
        return null
    }

    fun statusText(): String =
        if (valid) "Signed caller registry loaded and verified"
        else "Registry signature INVALID — every caller is treated as unknown"

    private fun hexToBytes(hex: String): ByteArray {
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            out[i] = ((Character.digit(hex[i * 2], 16) shl 4) + Character.digit(hex[i * 2 + 1], 16)).toByte()
        }
        return out
    }
}

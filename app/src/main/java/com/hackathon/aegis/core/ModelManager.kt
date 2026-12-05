package com.hackathon.aegis.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.vosk.Model
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

object ModelManager {

    private const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-en-in-0.4.zip"
    private const val MODEL_DIR_NAME = "vosk-model-small-en-in-0.4"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var model: Model? = null

    fun modelDir(context: Context): File = File(context.filesDir, "vosk/$MODEL_DIR_NAME")

    fun isModelReady(context: Context): Boolean =
        model != null || modelDir(context).resolve("conf/model.conf").exists()

    suspend fun ensureModel(context: Context, onProgress: (Int) -> Unit): Model {
        model?.let { return it }
        return withContext(Dispatchers.IO) {
            model?.let { return@withContext it }
            val dir = modelDir(context)
            if (!dir.resolve("conf/model.conf").exists()) {
                download(context, onProgress)
                unzip(context, onProgress)
            }
            val m = Model(dir.absolutePath)
            model = m
            m
        }
    }

    private fun download(context: Context, onProgress: (Int) -> Unit) {
        val tmp = File(context.filesDir, "model.zip")
        val request = Request.Builder().url(MODEL_URL).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Model download failed: HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty model response")
            val total = body.contentLength()
            var done = 0L
            body.byteStream().use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        output.write(buf, 0, read)
                        done += read
                        if (total > 0) onProgress(((done * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
        }
    }

    private fun unzip(context: Context, onProgress: (Int) -> Unit) {
        val tmp = File(context.filesDir, "model.zip")
        val dest = File(context.filesDir, "vosk")
        dest.mkdirs()
        ZipInputStream(tmp.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            var count = 0
            while (entry != null) {
                val out = File(dest, entry.name)
                if (!out.canonicalPath.startsWith(dest.canonicalPath)) throw SecurityException("Unsafe zip entry")
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { zis.copyTo(it) }
                }
                zis.closeEntry()
                count++
                if (count % 40 == 0) onProgress(-1)
                entry = zis.nextEntry
            }
        }
        tmp.delete()
    }
}

package com.phoneuse.app

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.Base64

/**
 * "Gemini voice": replies read with Google's Gemini TTS through the Gemini API key saved in Settings, which sounds
 * far better than the phone's engine. Null means "let the phone's engine read it": no key, no network, or a failed
 * request, so reading aloud always works offline.
 *
 * The text is read in whatever language it is written in, so one voice serves Hindi, English and the rest. A plain
 * request returns a complete WAV file (24 kHz, mono, 16-bit), which the phone's media player plays as it is.
 */
internal object GeminiVoice {
    private const val TAG = "GeminiVoice"
    private const val MODEL = "gemini-3.8-flash-tts"
    private const val URL = "https://generativelanguage.googleapis.com/v1beta/interactions"

    /** A prebuilt studio voice; the language comes from the text, not from the voice. */
    private const val VOICE = "Kore"

    /** Reads [text] aloud into a cache file, or returns null when the phone's own engine should read it. */
    suspend fun read(context: Context, text: String): File? = withContext(Dispatchers.IO) {
        val key = runCatching { AppGraph.settings.providerKey(AuthMode.GEMINI).first() }
            .getOrNull().orEmpty()
        if (key.isBlank()) return@withContext null
        val body = buildJsonObject {
            put("model", MODEL)
            putJsonArray("input") {
                addJsonObject {
                    put("type", "user_input")
                    putJsonArray("content") {
                        addJsonObject {
                            put("type", "text")
                            put("text", text)
                        }
                    }
                }
            }
            putJsonObject("response_format") {
                put("type", "audio")
                put("mime_type", "audio/wav")
            }
            putJsonObject("generation_config") {
                putJsonArray("speech_config") { addJsonObject { put("voice", VOICE) } }
            }
        }.toString()
        val request = Request.Builder()
            .url(URL)
            .header("x-goog-api-key", key)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        try {
            AppGraph.http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "Gemini voice unavailable (${response.code})")
                    return@withContext null
                }
                val audio = audioOf(response.body?.string().orEmpty()) ?: return@withContext null
                File.createTempFile("gemini-reply", ".wav", context.cacheDir).apply { writeBytes(audio) }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gemini voice unreachable", e)
            null
        }
    }

    /** The first audio block's bytes: the REST answer keeps base64 audio in steps[].content[].data. */
    private fun audioOf(json: String): ByteArray? = runCatching {
        val steps = Json.parseToJsonElement(json).jsonObject["steps"]?.jsonArray ?: return null
        for (step in steps) {
            val content = step.jsonObject["content"]?.jsonArray ?: continue
            for (part in content) {
                val data = part.jsonObject["data"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (data.isNotEmpty()) return Base64.getDecoder().decode(data)
            }
        }
        null
    }.getOrNull()
}

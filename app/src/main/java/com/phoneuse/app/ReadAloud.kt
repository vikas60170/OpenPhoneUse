package com.phoneuse.app

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.phoneuse.i18n.Lang
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * "소리 내어 읽기": replies read one at a time (a new one replaces the last). The Gemini voice reads them when a
 * Gemini key is saved in Settings; otherwise, or when it cannot answer, the phone's own text-to-speech does, so
 * reading aloud works offline too. The phone's engine starts on first use; text asked for before it is ready is
 * spoken once it is.
 */
object ReadAloud {
    private const val TAG = "ReadAloud"
    private const val UTTERANCE = "phoneuse-reply"

    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: Pair<String, Locale>? = null

    /** The Gemini reading now playing, when the phone's engine is not the one speaking. */
    private var player: MediaPlayer? = null

    /** Each reading's chunks share a number; only the last chunk's end clears [speaking]. */
    private var reading = 0

    /** Bumped by every new reading, so a Gemini answer that arrives after the user moved on is dropped. */
    private var requested = 0

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastChunk: String? = null

    private val _speaking = MutableStateFlow(false)

    /** True while a reply is being read; the chat's menu offers "읽기 멈추기" then. */
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    /** Reads [text] (Markdown marks dropped) in [language] (a BCP-47 tag; null = the device language, or Hindi when the app runs in Hindi). */
    fun speak(context: Context, text: String, language: String? = null) {
        val plain = plain(text)
        if (plain.isBlank()) return
        val app = context.applicationContext
        val locale = language?.let { Locale.forLanguageTag(it) }
            ?: if (Lang.hindi) Locale.forLanguageTag("hi-IN") else Locale.getDefault()
        val id = synchronized(this) {
            stopNow()
            ++requested
        }
        scope.launch {
            val voice = runCatching { AppGraph.settings.replyVoice.first() }
                .getOrDefault(SettingsStore.DEFAULT_REPLY_VOICE)
            val wav = when (voice) {
                ReplyVoice.GEMINI -> GeminiVoice.read(app, plain) ?: offline(app, plain, locale)
                ReplyVoice.OFFLINE -> offline(app, plain, locale)
                ReplyVoice.SYSTEM -> null
            }
            if (synchronized(this@ReadAloud) { requested != id }) {
                wav?.delete()
                return@launch
            }
            if (wav != null && play(wav)) return@launch
            synchronized(this@ReadAloud) { speakOnPhone(app, plain, locale) }
        }
    }

    /** The offline voice, when its package for [locale]'s language is already on the phone. */
    private suspend fun offline(context: Context, text: String, locale: Locale): File? =
        if (OfflineVoice.downloaded(context, locale.language)) OfflineVoice.read(context, text, locale.language) else null

    @Synchronized
    fun stop() = stopNow()

    private fun stopNow() {
        pending = null
        lastChunk = null
        player?.let { media ->
            runCatching { media.stop() }
            runCatching { media.release() }
        }
        player = null
        tts?.stop()
        _speaking.value = false
    }

    /** Plays a Gemini reading; false when it cannot play, so the phone's engine reads the reply instead. */
    private fun play(file: File): Boolean {
        val media = MediaPlayer()
        return try {
            media.setDataSource(file.absolutePath)
            media.setOnCompletionListener { done(it, file) }
            media.setOnErrorListener { failed, _, _ ->
                done(failed, file)
                true
            }
            media.prepare()
            media.start()
            synchronized(this) {
                player = media
                _speaking.value = true
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Gemini reading would not play", e)
            runCatching { media.release() }
            file.delete()
            false
        }
    }

    private fun done(media: MediaPlayer, file: File) {
        synchronized(this) {
            if (player === media) {
                player = null
                _speaking.value = false
            }
        }
        runCatching { media.release() }
        file.delete()
    }

    @Synchronized
    private fun speakOnPhone(context: Context, text: String, locale: Locale) {
        val engine = tts
        if (engine == null) {
            pending = text to locale
            tts = TextToSpeech(context) { status -> onInit(status) }
            return
        }
        if (!ready) {
            pending = text to locale
            return
        }
        say(engine, text, locale)
    }

    @Synchronized
    private fun onInit(status: Int) {
        val engine = tts ?: return
        if (status != TextToSpeech.SUCCESS) {
            Log.w(TAG, "text-to-speech unavailable ($status)")
            engine.shutdown()
            tts = null
            pending = null
            return
        }
        ready = true
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _speaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == lastChunk) _speaking.value = false
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == lastChunk) _speaking.value = false
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId == lastChunk) _speaking.value = false
            }
        })
        pending?.let { (text, locale) -> say(engine, text, locale) }
        pending = null
    }

    private fun say(engine: TextToSpeech, text: String, locale: Locale) {
        if (engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE) engine.language = locale
        // Long answers go in pieces the engine accepts; the first flushes whatever was being read.
        val max = TextToSpeech.getMaxSpeechInputLength() - 1
        val parts = text.chunked(max)
        val id = ++reading
        lastChunk = "$UTTERANCE-$id-${parts.lastIndex}"
        parts.forEachIndexed { i, part ->
            engine.speak(part, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "$UTTERANCE-$id-$i")
        }
    }

    /** The reply as it should sound: no Markdown marks, links read by their text. */
    fun plain(markdown: String): String =
        markdown
            .replace(Regex("""```[\s\S]*?```"""), " ")
            .replace(Regex("""!?\[([^\]]*)]\((?:[^()]|\([^()]*\))*\)"""), "$1")
            .replace(Regex("""(?m)^\s{0,3}(#{1,6}\s+|>\s?|[-*+]\s+|\d+\.\s+)"""), "")
            .replace(Regex("""[*_`~|]"""), "")
            .replace(Regex("""[ \t]+"""), " ")
            .trim()
}

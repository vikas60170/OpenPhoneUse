package com.phoneuse.app

import android.content.Context
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * "Offline voice": replies read by a neural voice that runs on the phone itself, so they sound good with no network
 * and no key. The engine is sherpa-onnx with Piper voices; a voice is downloaded once per language into the app's
 * files and stays there. Null means "let another voice read it": no voice for that language, no download yet, or a
 * failure, so reading aloud always has the phone's own engine to fall back on.
 */
internal object OfflineVoice {
    private const val TAG = "OfflineVoice"
    private const val BASE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/"

    /** The Piper voice offered for each language: the engine's own package name. */
    private val PACKAGES = mapOf(
        "hi" to "vits-piper-hi_IN-rohan-medium-int8",
        "en" to "vits-piper-en_US-amy-low-int8",
    )

    /** The loaded engine per package: reading a 60 MB model again for every reply would be slow. */
    private val engines = HashMap<String, OfflineTts>()

    /** A voice is offered for [language] when one is listed for it (the language part of a tag such as hi-IN). */
    fun has(language: String): Boolean = PACKAGES.containsKey(language.lowercase(Locale.ROOT).substringBefore('-'))

    /** True when the voice for [language] is already on the phone, so a reply can be read without a download. */
    fun downloaded(context: Context, language: String): Boolean {
        val pkg = packageOf(language) ?: return false
        return File(File(context.filesDir, "voices/$pkg"), "ready").exists()
    }

    /** Downloads the voice for [language] now, for Settings' "Offline voice"; true when it is on the phone. */
    suspend fun ensure(context: Context, language: String): Boolean = withContext(Dispatchers.IO) {
        val pkg = packageOf(language) ?: return@withContext false
        if (downloaded(context, language)) return@withContext true
        download(pkg, File(context.filesDir, "voices/$pkg"))
    }

    /** Reads [text] into a WAV file with the offline voice, or returns null when another voice should read it. */
    suspend fun read(context: Context, text: String, language: String): File? = withContext(Dispatchers.IO) {
        val pkg = packageOf(language) ?: return@withContext null
        val dir = File(context.filesDir, "voices/$pkg")
        if (!downloaded(context, language) && !download(pkg, dir)) return@withContext null
        val engine = engine(dir) ?: return@withContext null
        val audio = runCatching { engine.generate(text, 0, 1.0f) }.getOrNull() ?: return@withContext null
        val out = File.createTempFile("offline-reply", ".wav", context.cacheDir)
        if (audio.save(out.absolutePath)) out else {
            out.delete()
            null
        }
    }

    /** Downloads a voice once: the package is a bzip2 tarball, which Android cannot open by itself. */
    private fun download(pkg: String, dir: File): Boolean {
        val partial = File(dir.parentFile, "$pkg.part")
        return try {
            dir.parentFile?.mkdirs()
            val connection = URL(BASE + pkg + ".tar.bz2").openConnection() as HttpURLConnection
            connection.connectTimeout = 30_000
            connection.readTimeout = 120_000
            connection.instanceFollowRedirects = true
            val ok = connection.responseCode in 200..299
            if (!ok) {
                Log.w(TAG, "voice download refused (${connection.responseCode})")
                connection.disconnect()
                return false
            }
            connection.inputStream.use { input ->
                partial.outputStream().use { output -> input.copyTo(output) }
            }
            connection.disconnect()
            partial.inputStream().use { raw ->
                BZip2CompressorInputStream(raw).use { bz ->
                    TarArchiveInputStream(bz).use { tar ->
                        var entry = tar.nextEntry
                        while (entry != null) {
                            val target = File(dir, entry.name)
                            if (!target.canonicalPath.startsWith(dir.canonicalPath)) return false
                            if (entry.isDirectory) {
                                target.mkdirs()
                            } else {
                                target.parentFile?.mkdirs()
                                target.outputStream().use { out -> tar.copyTo(out) }
                            }
                            entry = tar.nextEntry
                        }
                    }
                }
            }
            partial.delete()
            File(dir, "ready").writeText(pkg)
            true
        } catch (e: Exception) {
            Log.w(TAG, "voice download failed", e)
            partial.delete()
            false
        }
    }

    private fun engine(dir: File): OfflineTts? {
        val pkg = dir.name
        engines[pkg]?.let { return it }
        val onnx = dir.walkTopDown().firstOrNull { it.isFile && it.name.endsWith(".onnx") } ?: return null
        val tokens = dir.walkTopDown().firstOrNull { it.isFile && it.name == "tokens.txt" } ?: return null
        val dataDir = dir.walkTopDown().firstOrNull { it.isDirectory && it.name == "espeak-ng-data" }
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = onnx.absolutePath,
                    tokens = tokens.absolutePath,
                    dataDir = dataDir?.absolutePath.orEmpty(),
                ),
                numThreads = 2,
            ),
        )
        val tts = runCatching { OfflineTts(assetManager = null, config = config) }.getOrNull()
        if (tts == null) Log.w(TAG, "voice would not load from ${dir.name}")
        else engines[pkg] = tts
        return tts
    }

    private fun packageOf(language: String): String? =
        PACKAGES[language.lowercase(Locale.ROOT).substringBefore('-')]
}

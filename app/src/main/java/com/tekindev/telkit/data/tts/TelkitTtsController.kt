package com.tekindev.telkit.data.tts

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.tekindev.telkit.data.logging.AppErrorLogger
import com.tekindev.telkit.data.preferences.TtsSettings
import java.util.Locale

data class TtsVoiceInfo(
    val name: String,
    val label: String,
    val isTurkish: Boolean,
)

/**
 * Splits text into TTS-safe chunks respecting sentence, newline, and word boundaries
 * without dropping words.
 */
fun splitTextForTts(
    text: String,
    maxChunkLength: Int = 1500,
): List<String> {
    val normalized = text.trim()
    if (normalized.isEmpty()) return emptyList()
    val limit = maxChunkLength.coerceAtLeast(100)
    if (normalized.length <= limit) return listOf(normalized)

    val chunks = mutableListOf<String>()
    var remaining = normalized

    while (remaining.length > limit) {
        val window = remaining.substring(0, limit)
        val sentenceBreak = findLastSentenceBreak(window, minIndex = limit / 3)
        val splitAt = when {
            sentenceBreak > 0 -> sentenceBreak
            else -> {
                val newlineBreak = window.lastIndexOf('\n')
                val spaceBreak = window.lastIndexOf(' ')
                when {
                    newlineBreak >= limit / 3 -> newlineBreak + 1
                    spaceBreak >= limit / 4 -> spaceBreak + 1
                    else -> limit
                }
            }
        }
        val chunk = remaining.substring(0, splitAt).trim()
        if (chunk.isNotEmpty()) {
            chunks.add(chunk)
        }
        remaining = remaining.substring(splitAt).trimStart()
    }

    if (remaining.isNotEmpty()) {
        chunks.add(remaining)
    }
    return chunks
}

private fun findLastSentenceBreak(window: String, minIndex: Int): Int {
    for (i in window.length - 1 downTo minIndex) {
        val ch = window[i]
        if (ch == '.' || ch == '!' || ch == '?' || ch == ';' || ch == '\n') {
            val nextIsBoundary = i == window.lastIndex || window[i + 1].isWhitespace()
            if (nextIsBoundary) {
                return i + 1
            }
        }
    }
    return -1
}

class TelkitTtsController(
    context: Context,
    private val onReadyChanged: (Boolean) -> Unit = {},
    private val onVoicesLoaded: (List<TtsVoiceInfo>) -> Unit = {},
    private val onBlockFinished: (utteranceId: String) -> Unit = {},
    private val onError: (String) -> Unit = {},
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isReady: Boolean = false
    private var availableVoices: List<Voice> = emptyList()
    private var preferredLocale: Locale = Locale("tr", "TR")

    @Volatile
    var engineLabel: String = ""
        private set

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            mainHandler.post {
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@post
                    val enginePkg = runCatching { engine.defaultEngine }.getOrNull().orEmpty()
                    engineLabel = enginePkg

                    runCatching {
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                        engine.setAudioAttributes(attrs)
                    }.onFailure { err ->
                        AppErrorLogger.warn("TTS", "AudioAttributes ayarlanamadı (${err.javaClass.simpleName})")
                    }

                    val trLocale = Locale("tr", "TR")
                    val trResult = runCatching { engine.setLanguage(trLocale) }
                        .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                    val resolvedResult = if (trResult == TextToSpeech.LANG_MISSING_DATA ||
                        trResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        val fallback = Locale.getDefault()
                        preferredLocale = fallback
                        runCatching { engine.setLanguage(fallback) }
                            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
                    } else {
                        preferredLocale = trLocale
                        trResult
                    }

                    engine.setOnUtteranceProgressListener(
                        object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) = Unit

                            override fun onDone(utteranceId: String?) {
                                if (!utteranceId.isNullOrBlank()) {
                                    mainHandler.post { onBlockFinished(utteranceId) }
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                AppErrorLogger.error("TTS", "Ses motoru konuşma hatası (kod yok)")
                                mainHandler.post { onError("Ses motoru bu paragrafı okuyamadı.") }
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                AppErrorLogger.error("TTS", "Ses motoru konuşma hatası (kod=$errorCode)")
                                mainHandler.post { onError("Ses motoru hatası ($errorCode).") }
                            }
                        },
                    )

                    val allVoices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptyList())
                    val installedOfflineVoices = allVoices.filter { voice ->
                        val notInstalled = voice.features
                            ?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
                        !voice.isNetworkConnectionRequired && !notInstalled
                    }

                    val turkishVoices = installedOfflineVoices.filter {
                        it.locale.language.equals("tr", ignoreCase = true)
                    }
                    availableVoices = (if (turkishVoices.isNotEmpty()) turkishVoices else installedOfflineVoices)
                        .sortedBy { it.name }

                    val voiceInfos = availableVoices.mapIndexed { idx, voice ->
                        val langName = voice.locale.getDisplayLanguage(Locale("tr", "TR"))
                            .replaceFirstChar { it.uppercase(Locale("tr", "TR")) }
                        val country = voice.locale.country.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                        TtsVoiceInfo(
                            name = voice.name,
                            label = "$langName$country — Ses ${idx + 1}",
                            isTurkish = voice.locale.language.equals("tr", ignoreCase = true),
                        )
                    }

                    AppErrorLogger.info(
                        "TTS",
                        "Hazır: motor=${enginePkg.ifBlank { "bilinmiyor" }}, trDilKod=$trResult, " +
                            "aktifDilKod=$resolvedResult, toplamSes=${allVoices.size}, " +
                            "kuruluCevrimdisi=${installedOfflineVoices.size}, kuruluTr=${turkishVoices.size}",
                    )

                    isReady = true
                    onVoicesLoaded(voiceInfos)
                    onReadyChanged(true)
                } else {
                    isReady = false
                    AppErrorLogger.error("TTS", "Motor başlatılamadı (status=$status)")
                    onReadyChanged(false)
                    onError("Cihazda çevrimdışı metin okuma motoru başlatılamadı.")
                }
            }
        }
    }

    fun speak(
        text: String,
        settings: TtsSettings,
        utteranceId: String,
    ): Boolean {
        val engine = tts ?: return false
        if (!isReady || text.isBlank()) return false

        val maxLen = runCatching { TextToSpeech.getMaxSpeechInputLength() }
            .getOrDefault(4000)
            .coerceAtLeast(500)
        val safeText = if (text.length > maxLen) text.take(maxLen) else text

        engine.setPitch(settings.androidPitch())
        engine.setSpeechRate(settings.speechRate.coerceIn(0.5f, 2.5f))

        val requestedVoice = settings.voiceName
        if (!requestedVoice.isNullOrBlank()) {
            val chosen = availableVoices.firstOrNull { it.name == requestedVoice }
            if (chosen != null) {
                runCatching { engine.voice = chosen }
                    .onFailure { err ->
                        AppErrorLogger.warn("TTS", "Seçili ses uygulanamadı (${err.javaClass.simpleName})")
                    }
            } else {
                AppErrorLogger.warn("TTS", "Seçili ses kurulu değil, sistem varsayılan diline dönülüyor")
                applyDefaultLanguage(engine)
            }
        } else {
            // Do not overwrite engine.voice with an arbitrary first voice; use system default for Turkish.
            applyDefaultLanguage(engine)
        }

        val result = engine.speak(safeText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.SUCCESS) {
            AppErrorLogger.info("TTS", "Konuşma başladı (uzunluk=${safeText.length}, ozelSes=${!requestedVoice.isNullOrBlank()})")
            return true
        }

        AppErrorLogger.warn("TTS", "Konuşma başarısız (kod=$result, uzunluk=${safeText.length}), varsayılan dille tekrar deneniyor")
        applyDefaultLanguage(engine)
        val retryResult = engine.speak(safeText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (retryResult == TextToSpeech.SUCCESS) {
            AppErrorLogger.info("TTS", "Tekrar deneme başarılı (uzunluk=${safeText.length})")
            return true
        }

        AppErrorLogger.error("TTS", "Tekrar deneme başarısız (kod=$retryResult, uzunluk=${safeText.length})")
        return false
    }

    private fun applyDefaultLanguage(engine: TextToSpeech) {
        val trResult = runCatching { engine.setLanguage(Locale("tr", "TR")) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (trResult == TextToSpeech.LANG_MISSING_DATA ||
            trResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            runCatching { engine.setLanguage(preferredLocale) }
        }
    }

    fun speakSample(settings: TtsSettings): Boolean = speak(
        text = "Telkit ile kitaplarını internetsiz, gözlerini dinlendirerek dinleyebilirsin.",
        settings = settings,
        utteranceId = "telkit_sample",
    )

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
    }
}

package com.tekindev.telkit.data.tts

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.tekindev.telkit.data.preferences.TtsSettings
import java.util.Locale

data class TtsVoiceInfo(
    val name: String,
    val label: String,
    val isTurkish: Boolean,
)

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

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            mainHandler.post {
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@post
                    val trLocale = Locale("tr", "TR")
                    val langResult = engine.setLanguage(trLocale)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                        langResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        engine.setLanguage(Locale.getDefault())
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
                                mainHandler.post { onError("Ses motoru bu paragrafı okuyamadı.") }
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                mainHandler.post { onError("Ses motoru hatası ($errorCode).") }
                            }
                        },
                    )

                    val offlineVoices = runCatching {
                        engine.voices
                            ?.filter { !it.isNetworkConnectionRequired }
                            .orEmpty()
                    }.getOrDefault(emptyList())

                    val turkishVoices = offlineVoices.filter {
                        it.locale.language.equals("tr", ignoreCase = true)
                    }
                    availableVoices = (if (turkishVoices.isNotEmpty()) turkishVoices else offlineVoices)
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

                    isReady = true
                    onVoicesLoaded(voiceInfos)
                    onReadyChanged(true)
                } else {
                    isReady = false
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

        engine.setPitch(settings.androidPitch())
        engine.setSpeechRate(settings.speechRate.coerceIn(0.5f, 2.5f))

        if (!settings.voiceName.isNullOrBlank()) {
            val chosen = availableVoices.firstOrNull { it.name == settings.voiceName }
            if (chosen != null) {
                runCatching { engine.voice = chosen }
            }
        } else {
            val defaultTr = availableVoices.firstOrNull {
                it.locale.language.equals("tr", ignoreCase = true)
            }
            if (defaultTr != null) {
                runCatching { engine.voice = defaultTr }
            }
        }

        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        return result == TextToSpeech.SUCCESS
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

package com.mydayai.app.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.mydayai.app.data.local.VoiceConfigEntity
import java.util.Locale

data class FrenchVoiceOption(
    val name: String,
    val label: String,
    val genderHint: String,
    val isOfflineReady: Boolean
)

class FrenchVoiceEngine(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)
    private var isReady = false
    private var pendingText: String? = null
    private var pendingConfig: VoiceConfigEntity? = null
    var lastSpokenText: String = ""
        private set

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.FRENCH
            isReady = true
            val text = pendingText
            val cfg = pendingConfig
            if (text != null && cfg != null) {
                pendingText = null
                pendingConfig = null
                speak(text, cfg)
            }
        }
    }

    fun getFrenchVoices(): List<FrenchVoiceOption> {
        val engine = tts ?: return emptyList()
        return engine.voices
            .filter { it.locale.language == "fr" }
            .sortedBy { it.name }
            .map { v ->
                val lower = v.name.lowercase()
                val gender = when {
                    listOf("fem", "frf", "amelie", "hortense", "julie", "sfr", "tpf").any { lower.contains(it) } -> "Féminine"
                    listOf("mal", "frm", "thomas", "paul", "henri", "tpm", "sm").any { lower.contains(it) } -> "Masculine"
                    else -> "Française"
                }
                FrenchVoiceOption(
                    name = v.name,
                    label = "${v.name} ($gender)",
                    genderHint = gender,
                    isOfflineReady = !v.isNetworkConnectionRequired
                )
            }
    }

    fun speak(text: String, config: VoiceConfigEntity) {
        if (text.isBlank()) return
        lastSpokenText = text
        if (!isReady) {
            pendingText = text
            pendingConfig = config
            return
        }
        val engine = tts ?: return
        engine.language = Locale.FRENCH
        engine.setSpeechRate(config.speechRate.coerceIn(0.6f, 1.5f))

        val selected = selectVoice(engine.voices, config)
        if (selected != null) {
            engine.voice = selected
            engine.setPitch(1.0f)
        } else {
            engine.setPitch(
                when (config.preferredGender) {
                    "MALE" -> 0.88f
                    "FEMALE" -> 1.08f
                    else -> 1.0f
                }
            )
        }

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, config.volume.coerceIn(0f, 1f))
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "MYDAY_TTS_${System.currentTimeMillis()}")
    }

    fun repeatLast(config: VoiceConfigEntity) {
        if (lastSpokenText.isNotBlank()) {
            speak(lastSpokenText, config)
        }
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }

    private fun selectVoice(voices: Set<Voice>?, config: VoiceConfigEntity): Voice? {
        val frVoices = voices?.filter { it.locale.language == "fr" }.orEmpty()
        if (frVoices.isEmpty()) return null

        config.selectedVoiceName?.let { name ->
            frVoices.firstOrNull { it.name == name }?.let { return it }
        }

        val preferOffline = frVoices.sortedBy { if (it.isNetworkConnectionRequired) 1 else 0 }
        return when (config.preferredGender) {
            "FEMALE" -> preferOffline.firstOrNull { v ->
                val l = v.name.lowercase()
                listOf("fem", "frf", "amelie", "hortense", "julie").any { l.contains(it) }
            } ?: preferOffline.firstOrNull()
            "MALE" -> preferOffline.firstOrNull { v ->
                val l = v.name.lowercase()
                listOf("mal", "frm", "thomas", "paul", "henri").any { l.contains(it) }
            } ?: preferOffline.firstOrNull()
            else -> preferOffline.firstOrNull()
        }
    }
}

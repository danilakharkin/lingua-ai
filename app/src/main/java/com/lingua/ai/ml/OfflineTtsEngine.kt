package com.lingua.ai.ml

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.lingua.ai.domain.SupportedLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class TtsAvailabilityStatus(
    val language: SupportedLanguage = SupportedLanguage.RUSSIAN,
    val isAvailable: Boolean = true,
    val warningMessage: String? = null
)

@Singleton
class OfflineTtsEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "OfflineTtsEngine"
        const val SPEED_NORMAL = 1.0f
        const val SPEED_SLOW = 0.65f
    }

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _availabilityStatus = MutableStateFlow(TtsAvailabilityStatus())
    val availabilityStatus: StateFlow<TtsAvailabilityStatus> = _availabilityStatus.asStateFlow()

    init {
        tts = TextToSpeech(context, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isInitialized = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    _isSpeaking.value = false
                }
            })
        } else {
            Log.e(TAG, "TTS initialization failed with status: $status")
        }
    }

    fun checkLanguageAvailability(langCode: String): TtsAvailabilityStatus {
        val lang = SupportedLanguage.fromCode(langCode)
        val engine = tts
        if (!isInitialized || engine == null) {
            return TtsAvailabilityStatus(language = lang, isAvailable = true, warningMessage = null)
        }

        val locale = lang.toJavaLocale()
        val availability = engine.isLanguageAvailable(locale)
        val hasOfflineVoice = engine.voices?.any {
            it.locale.language == locale.language && !it.isNetworkConnectionRequired
        } ?: false

        val warning = when {
            availability == TextToSpeech.LANG_MISSING_DATA ||
                availability == TextToSpeech.LANG_NOT_SUPPORTED ->
                "Системный офлайн-голос для языка «${lang.displayName}» (${lang.ttsLocale}) не установлен в настройках Android."
            !hasOfflineVoice ->
                "Для языка «${lang.displayName}» (${lang.ttsLocale}) может потребоваться загрузка офлайн-пакета речи в настройках Android."
            else -> null
        }

        val status = TtsAvailabilityStatus(
            language = lang,
            isAvailable = warning == null,
            warningMessage = warning
        )
        _availabilityStatus.value = status
        return status
    }

    fun speak(text: String, langCode: String, speed: Float = SPEED_NORMAL) {
        if (!isInitialized || text.isBlank()) return
        val engine = tts ?: return

        val lang = SupportedLanguage.fromCode(langCode)
        val locale = lang.toJavaLocale()
        checkLanguageAvailability(lang.code)

        engine.setLanguage(locale)

        val offlineVoice = engine.voices
            ?.firstOrNull { voice ->
                voice.locale.language == locale.language && !voice.isNetworkConnectionRequired
            }
        if (offlineVoice != null) {
            engine.voice = offlineVoice
        }

        val effectiveSpeed = if (speed <= 0.8f) SPEED_SLOW else SPEED_NORMAL
        engine.setSpeechRate(effectiveSpeed)

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, UUID.randomUUID().toString())
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
    }

    fun stop() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isInitialized = false
        _isSpeaking.value = false
    }
}
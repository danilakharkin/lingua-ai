package com.lingua.ai.domain

import java.util.Locale

enum class OcrScript {
    LATIN,
    CHINESE,
    ARABIC
}

enum class SupportedLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val nllbToken: String,
    val isRtl: Boolean,
    val ttsLocale: String,
    val voskModelName: String,
    val ocrScript: OcrScript
) {
    KAZAKH(
        code = "kk",
        displayName = "Казахский",
        nativeName = "Қазақша",
        nllbToken = "kaz_Cyrl",
        isRtl = false,
        ttsLocale = "kk-KZ",
        voskModelName = "vosk-model-small-kz-0.15",
        ocrScript = OcrScript.LATIN
    ),
    RUSSIAN(
        code = "ru",
        displayName = "Русский",
        nativeName = "Русский",
        nllbToken = "rus_Cyrl",
        isRtl = false,
        ttsLocale = "ru-RU",
        voskModelName = "vosk-model-small-ru-0.22",
        ocrScript = OcrScript.LATIN
    ),
    ENGLISH(
        code = "en",
        displayName = "Английский",
        nativeName = "English",
        nllbToken = "eng_Latn",
        isRtl = false,
        ttsLocale = "en-US",
        voskModelName = "vosk-model-small-en-us-0.15",
        ocrScript = OcrScript.LATIN
    ),
    FRENCH(
        code = "fr",
        displayName = "Французский",
        nativeName = "Français",
        nllbToken = "fra_Latn",
        isRtl = false,
        ttsLocale = "fr-FR",
        voskModelName = "vosk-model-small-fr-0.22",
        ocrScript = OcrScript.LATIN
    ),
    SPANISH(
        code = "es",
        displayName = "Испанский",
        nativeName = "Español",
        nllbToken = "spa_Latn",
        isRtl = false,
        ttsLocale = "es-ES",
        voskModelName = "vosk-model-small-es-0.42",
        ocrScript = OcrScript.LATIN
    ),
    CHINESE(
        code = "zh",
        displayName = "Китайский",
        nativeName = "中文",
        nllbToken = "zho_Hans",
        isRtl = false,
        ttsLocale = "zh-CN",
        voskModelName = "vosk-model-small-cn-0.22",
        ocrScript = OcrScript.CHINESE
    ),
    ARABIC(
        code = "ar",
        displayName = "Арабский",
        nativeName = "العربية",
        nllbToken = "arb_Arab",
        isRtl = true,
        ttsLocale = "ar-SA",
        voskModelName = "vosk-model-ar-mgb2-0.4",
        ocrScript = OcrScript.ARABIC
    );

    fun toJavaLocale(): Locale = Locale.forLanguageTag(ttsLocale)

    companion object {
        fun fromCode(code: String): SupportedLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}
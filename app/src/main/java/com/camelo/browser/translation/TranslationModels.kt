package com.camelo.browser.translation

data class TranslationLanguage(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val isRtl: Boolean,
) {
    companion object {
        val ENGLISH = TranslationLanguage("en", "English", "English", isRtl = false)
        val ARABIC = TranslationLanguage("ar", "Arabic", "العربية", isRtl = true)

        val SUPPORTED: List<TranslationLanguage> = listOf(ENGLISH, ARABIC)

        fun byCode(code: String?): TranslationLanguage? =
            SUPPORTED.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }

        fun oppositeOf(lang: TranslationLanguage): TranslationLanguage =
            if (lang.code == ARABIC.code) ENGLISH else ARABIC
    }
}

enum class TranslationPhase {
    IDLE,
    DETECTING,
    CONSENT_REQUIRED,
    DOWNLOADING_PACK,
    TRANSLATING,
    TRANSLATED,
    ERROR,
}

data class TranslationBarState(
    val isVisible: Boolean = false,
    val tabId: String = "",
    val pageUrl: String = "",
    val phase: TranslationPhase = TranslationPhase.IDLE,
    val detectedSourceLanguage: TranslationLanguage = TranslationLanguage.ENGLISH,
    val sourceLanguage: TranslationLanguage = TranslationLanguage.ENGLISH,
    val targetLanguage: TranslationLanguage = TranslationLanguage.ARABIC,
    val progressPercent: Int = 0,
    val translatedCount: Int = 0,
    val hasPasswordFieldWarning: Boolean = false,
    val errorMessage: String? = null,
    val engineLabel: String = "MyMemory Free API",
    val isExternalService: Boolean = true,
    val pendingPackSizeBytes: Long = 0L,
)

data class DomTextItem(
    val id: Int,
    val text: String,
)

data class LanguageDetectionResult(
    val ok: Boolean,
    val language: TranslationLanguage,
    val hasPasswordField: Boolean,
)

enum class LanguagePackStatus {
    NOT_REQUIRED_ONLINE,
    NOT_INSTALLED,
    DOWNLOADING,
    INSTALLED,
    FAILED,
    RUNTIME_UNAVAILABLE,
}

data class LanguagePackInfo(
    val id: String,
    val fromCode: String,
    val toCode: String,
    val displayName: String,
    val sizeBytes: Long,
    val status: LanguagePackStatus,
    val sha256: String? = null,
    val downloadUrl: String? = null,
    val note: String = "",
)

interface TranslationEngine {
    val id: String
    val displayName: String
    val isExternalService: Boolean
    val privacyNotice: String

    suspend fun translateBatch(
        texts: List<String>,
        sourceLang: String,
        targetLang: String,
    ): Result<List<String>>
}

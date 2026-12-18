package com.camelo.browser.translation

/**
 * Thread-safe, bounded in-memory LRU translation cache.
 * Deliberately never writes page text to disk and refuses sensitive strings
 * (emails, URLs, card-like numbers, credential keywords).
 */
class TranslationCache(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    private val lock = Any()
    private val entries = object : LinkedHashMap<CacheKey, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, String>?): Boolean =
            size > maxEntries
    }

    private data class CacheKey(
        val sourceLang: String,
        val targetLang: String,
        val text: String,
    )

    fun get(sourceLang: String, targetLang: String, text: String): String? {
        val normalized = text.trim()
        if (normalized.isEmpty()) return null
        synchronized(lock) {
            return entries[CacheKey(sourceLang, targetLang, normalized)]
        }
    }

    fun put(sourceLang: String, targetLang: String, sourceText: String, translatedText: String) {
        val cleanSource = sourceText.trim()
        val cleanTarget = translatedText.trim()
        if (cleanSource.isEmpty() || cleanTarget.isEmpty()) return
        if (SensitiveTextGuard.isSensitive(cleanSource)) return
        synchronized(lock) {
            entries[CacheKey(sourceLang, targetLang, cleanSource)] = cleanTarget
        }
    }

    fun size(): Int = synchronized(lock) { entries.size }

    fun clear() {
        synchronized(lock) { entries.clear() }
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 400
    }
}

object SensitiveTextGuard {
    private val EMAIL_REGEX = Regex("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", RegexOption.IGNORE_CASE)
    private val URL_REGEX = Regex("^(https?://|www\\.)\\S+$", RegexOption.IGNORE_CASE)
    private val LONG_DIGITS_REGEX = Regex("(?:\\d[ -]?){12,19}")
    private val SECRET_KEY_REGEX = Regex(
        "(password|passwd|secret|bearer|api[_-]?key|access[_-]?token)\\s*[:=]\\s*\\S+",
        RegexOption.IGNORE_CASE,
    )
    private val LETTER_REGEX = Regex("\\p{L}")

    fun isSensitive(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true
        return EMAIL_REGEX.containsMatchIn(trimmed) ||
            LONG_DIGITS_REGEX.containsMatchIn(trimmed) ||
            SECRET_KEY_REGEX.containsMatchIn(trimmed)
    }

    fun shouldSkipTranslation(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.length < 2) return true
        if (URL_REGEX.matches(trimmed)) return true
        if (!LETTER_REGEX.containsMatchIn(trimmed)) return true
        return isSensitive(trimmed)
    }
}

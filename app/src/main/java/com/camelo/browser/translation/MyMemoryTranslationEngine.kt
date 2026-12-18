package com.camelo.browser.translation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Lightweight zero-APK-overhead translation engine backed by the free MyMemory API
 * (https://api.mymemory.translated.net).
 *
 * Verified live constraints:
 * - No API key or paid account required.
 * - Free anonymous quota: 5,000 characters/day (reports clear error when exhausted).
 * - Strict 500-character query limit per request -> packs batches safely under 420 chars /
 *   450 UTF-8 bytes using [[i]] ... ||| markers, with safe single-item & sentence fallback.
 * - Privacy: text sent to MyMemory may enter its public translation memory, so CAMELO
 *   always shows an explicit disclosure before translating and excludes sensitive DOM nodes.
 */
class MyMemoryTranslationEngine(
    private val httpGet: (String) -> Pair<Int, String> = ::defaultHttpGet,
) : TranslationEngine {

    override val id: String = "mymemory-free"
    override val displayName: String = "MyMemory Free API"
    override val isExternalService: Boolean = true
    override val privacyNotice: String =
        "Uses MyMemory Free API over HTTPS (5,000 chars/day anonymous limit, no API key). " +
            "Do not translate private or confidential pages because translated segments may enter MyMemory's public memory."

    override suspend fun translateBatch(
        texts: List<String>,
        sourceLang: String,
        targetLang: String,
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        if (texts.isEmpty()) return@withContext Result.success(emptyList())
        if (sourceLang.equals(targetLang, ignoreCase = true)) {
            return@withContext Result.success(texts)
        }

        val results = MutableList(texts.size) { texts[it] }
        val batches = packIntoBatches(texts)

        for (batch in batches) {
            if (batch.size == 1) {
                val (idx, text) = batch.first()
                val single = translateSingleSafe(text, sourceLang, targetLang)
                if (single.isFailure) return@withContext Result.failure(single.exceptionOrNull()!!)
                results[idx] = single.getOrThrow()
            } else {
                val joined = batch.mapIndexed { localIdx, pair ->
                    "[[$localIdx]] ${pair.second.trim()}"
                }.joinToString(BATCH_DELIMITER)

                val batchRes = requestTranslation(joined, sourceLang, targetLang)
                if (batchRes.isFailure) {
                    return@withContext Result.failure(batchRes.exceptionOrNull()!!)
                }
                val parsed = unpackBatch(batchRes.getOrThrow(), batch.size)
                if (parsed != null) {
                    batch.forEachIndexed { localIdx, pair ->
                        results[pair.first] = parsed[localIdx]
                    }
                } else {
                    // Fallback per item if upstream modified any marker delimiter.
                    for ((origIdx, itemText) in batch) {
                        val single = translateSingleSafe(itemText, sourceLang, targetLang)
                        if (single.isFailure) return@withContext Result.failure(single.exceptionOrNull()!!)
                        results[origIdx] = single.getOrThrow()
                    }
                }
            }
        }
        Result.success(results)
    }

    private fun translateSingleSafe(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): Result<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.success(text)
        if (clean.length <= MAX_CHARS_PER_REQUEST && clean.toByteArray(Charsets.UTF_8).size <= MAX_BYTES_PER_REQUEST) {
            return requestTranslation(clean, sourceLang, targetLang)
        }
        val chunks = splitLongText(clean)
        val out = StringBuilder()
        for (chunk in chunks) {
            val res = requestTranslation(chunk, sourceLang, targetLang)
            if (res.isFailure) return res
            if (out.isNotEmpty()) out.append(' ')
            out.append(res.getOrThrow().trim())
        }
        return Result.success(out.toString())
    }

    private fun requestTranslation(
        text: String,
        sourceLang: String,
        targetLang: String,
    ): Result<String> = runCatching {
        val encodedQ = URLEncoder.encode(text, Charsets.UTF_8.name())
        val langPair = URLEncoder.encode("$sourceLang|$targetLang", Charsets.UTF_8.name())
        val url = "$ENDPOINT?q=$encodedQ&langpair=$langPair"
        val (status, body) = httpGet(url)
        if (status == 429) {
            throw IllegalStateException("Daily free translation limit reached. Try again later.")
        }
        if (status !in 200..299) {
            throw IllegalStateException("Translation service unavailable (HTTP $status).")
        }
        val root = JSONObject(body)
        if (root.optBoolean("quotaFinished", false)) {
            throw IllegalStateException("Daily free translation quota reached (MyMemory 5,000 chars/day).")
        }
        val respStatus = root.optInt("responseStatus", 200)
        if (respStatus !in 200..299) {
            val details = root.optString("responseDetails", "").take(120)
            throw IllegalStateException(details.ifBlank { "Translation error ($respStatus)." })
        }
        val translated = root.optJSONObject("responseData")
            ?.optString("translatedText", "")
            ?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Empty translation response.")
        translated
    }

    internal fun packIntoBatches(texts: List<String>): List<List<Pair<Int, String>>> {
        val batches = mutableListOf<MutableList<Pair<Int, String>>>()
        var current = mutableListOf<Pair<Int, String>>()
        var currentChars = 0
        var currentBytes = 0

        texts.forEachIndexed { idx, raw ->
            val clean = raw.trim()
            val entryChars = clean.length + MARKER_OVERHEAD_CHARS
            val entryBytes = clean.toByteArray(Charsets.UTF_8).size + MARKER_OVERHEAD_BYTES
            val exceeds = current.isNotEmpty() && (
                currentChars + entryChars > MAX_CHARS_PER_REQUEST ||
                    currentBytes + entryBytes > MAX_BYTES_PER_REQUEST ||
                    current.size >= MAX_ITEMS_PER_BATCH
                )
            if (exceeds) {
                batches.add(current)
                current = mutableListOf()
                currentChars = 0
                currentBytes = 0
            }
            if (entryChars > MAX_CHARS_PER_REQUEST || entryBytes > MAX_BYTES_PER_REQUEST) {
                if (current.isNotEmpty()) {
                    batches.add(current)
                    current = mutableListOf()
                    currentChars = 0
                    currentBytes = 0
                }
                batches.add(mutableListOf(idx to clean))
            } else {
                current.add(idx to clean)
                currentChars += entryChars
                currentBytes += entryBytes
            }
        }
        if (current.isNotEmpty()) batches.add(current)
        return batches
    }

    internal fun unpackBatch(joinedResponse: String, expectedCount: Int): List<String>? {
        val matches = MARKER_REGEX.findAll(joinedResponse).toList()
        if (matches.size != expectedCount) return null
        val out = MutableList(expectedCount) { "" }
        for (i in matches.indices) {
            val match = matches[i]
            val idx = match.groupValues[1].toIntOrNull() ?: return null
            if (idx !in 0 until expectedCount) return null
            val start = match.range.last + 1
            val end = if (i + 1 < matches.size) matches[i + 1].range.first else joinedResponse.length
            var segment = joinedResponse.substring(start, end).trim()
            if (segment.endsWith("|||")) {
                segment = segment.removeSuffix("|||").trim()
            }
            if (segment.startsWith("|||")) {
                segment = segment.removePrefix("|||").trim()
            }
            if (segment.isEmpty()) return null
            out[idx] = segment
        }
        return out
    }

    internal fun splitLongText(text: String): List<String> {
        val result = mutableListOf<String>()
        val sentences = text.split(SENTENCE_SPLIT_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
        var buf = StringBuilder()

        fun flush() {
            if (buf.isNotEmpty()) {
                result.add(buf.toString().trim())
                buf = StringBuilder()
            }
        }

        for (sentence in sentences) {
            if (sentence.length <= MAX_CHARS_PER_REQUEST &&
                sentence.toByteArray(Charsets.UTF_8).size <= MAX_BYTES_PER_REQUEST
            ) {
                val candidate = if (buf.isEmpty()) sentence else "$buf $sentence"
                if (candidate.length <= MAX_CHARS_PER_REQUEST &&
                    candidate.toByteArray(Charsets.UTF_8).size <= MAX_BYTES_PER_REQUEST
                ) {
                    buf = StringBuilder(candidate)
                } else {
                    flush()
                    buf = StringBuilder(sentence)
                }
            } else {
                flush()
                val words = sentence.split(WHITESPACE_REGEX)
                for (word in words) {
                    val candidate = if (buf.isEmpty()) word else "$buf $word"
                    if (candidate.length <= MAX_CHARS_PER_REQUEST &&
                        candidate.toByteArray(Charsets.UTF_8).size <= MAX_BYTES_PER_REQUEST
                    ) {
                        buf = StringBuilder(candidate)
                    } else {
                        flush()
                        buf = StringBuilder(word.take(MAX_CHARS_PER_REQUEST))
                    }
                }
            }
        }
        flush()
        return result
    }

    companion object {
        private const val ENDPOINT = "https://api.mymemory.translated.net/get"
        private const val BATCH_DELIMITER = " ||| "
        private const val MAX_CHARS_PER_REQUEST = 420
        private const val MAX_BYTES_PER_REQUEST = 450
        private const val MAX_ITEMS_PER_BATCH = 6
        private const val MARKER_OVERHEAD_CHARS = 14
        private const val MARKER_OVERHEAD_BYTES = 14
        private val MARKER_REGEX = Regex("\\[\\[(\\d+)]]")
        private val SENTENCE_SPLIT_REGEX = Regex("(?<=[.!?؟。])\\s+")
        private val WHITESPACE_REGEX = Regex("\\s+")

        private fun defaultHttpGet(url: String): Pair<Int, String> {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("User-Agent", "CAMELO-Browser/1.0")
                setRequestProperty("Accept", "application/json")
            }
            return try {
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                code to body
            } finally {
                conn.disconnect()
            }
        }
    }
}

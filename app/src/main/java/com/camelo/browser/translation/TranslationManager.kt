package com.camelo.browser.translation

import android.webkit.WebView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Orchestrates page language detection, user consent for external translation services,
 * bounded in-memory caching, batched translation, dynamic MutationObserver updates,
 * language swapping, and exact DOM restoration without reloading the page.
 * Never logs page content or translated text.
 */
class TranslationManager(
    val injector: TranslationInjector,
    val cache: TranslationCache = TranslationCache(),
    val languagePackManager: LanguagePackManager,
    private val engine: TranslationEngine = MyMemoryTranslationEngine(),
) {
    private val _state = MutableStateFlow(
        TranslationBarState(
            engineLabel = engine.displayName,
            isExternalService = engine.isExternalService,
        ),
    )
    val state: StateFlow<TranslationBarState> = _state.asStateFlow()

    private val _externalConsentGranted = MutableStateFlow(false)
    val externalConsentGranted: StateFlow<Boolean> = _externalConsentGranted.asStateFlow()

    private var activeJob: Job? = null
    private var observerJob: Job? = null

    fun setExternalConsentGranted(granted: Boolean) {
        _externalConsentGranted.value = granted
    }

    fun startForPage(
        scope: CoroutineScope,
        tabId: String,
        webView: WebView,
        pageUrl: String?,
        consentAlreadyGranted: Boolean,
    ) {
        if (!DOMTextExtractor.isTranslatableUrl(pageUrl)) {
            _state.value = TranslationBarState(
                isVisible = true,
                tabId = tabId,
                pageUrl = pageUrl.orEmpty(),
                phase = TranslationPhase.ERROR,
                errorMessage = "This page cannot be translated.",
                engineLabel = engine.displayName,
                isExternalService = engine.isExternalService,
            )
            return
        }

        cancelJobs()
        _externalConsentGranted.value = consentAlreadyGranted
        _state.value = TranslationBarState(
            isVisible = true,
            tabId = tabId,
            pageUrl = pageUrl.orEmpty(),
            phase = TranslationPhase.DETECTING,
            engineLabel = engine.displayName,
            isExternalService = engine.isExternalService,
        )

        activeJob = scope.launch {
            val detection = injector.detectLanguage(webView, pageUrl)
            if (!detection.ok) {
                _state.update {
                    it.copy(
                        phase = TranslationPhase.ERROR,
                        errorMessage = "Page security policy blocked script injection.",
                    )
                }
                return@launch
            }
            val detected = detection.language
            val suggestedTarget = TranslationLanguage.oppositeOf(detected)
            val needsConsent = engine.isExternalService && !_externalConsentGranted.value

            _state.update {
                it.copy(
                    detectedSourceLanguage = detected,
                    sourceLanguage = detected,
                    targetLanguage = suggestedTarget,
                    hasPasswordFieldWarning = detection.hasPasswordField,
                    phase = if (needsConsent) TranslationPhase.CONSENT_REQUIRED else TranslationPhase.TRANSLATING,
                )
            }

            if (!needsConsent) {
                executeTranslation(scope, webView, detected, suggestedTarget)
            }
        }
    }

    fun confirmAndTranslate(scope: CoroutineScope, webView: WebView) {
        _externalConsentGranted.value = true
        val snapshot = _state.value
        if (!snapshot.isVisible) return
        cancelJobs()
        activeJob = scope.launch {
            val ready = injector.ensureInjected(webView, snapshot.pageUrl)
            if (!ready) {
                _state.update {
                    it.copy(
                        phase = TranslationPhase.ERROR,
                        errorMessage = "Page security policy blocked script injection.",
                    )
                }
                return@launch
            }
            executeTranslation(scope, webView, snapshot.sourceLanguage, snapshot.targetLanguage)
        }
    }

    fun swapLanguages(scope: CoroutineScope, webView: WebView) {
        val current = _state.value
        val newSource = current.targetLanguage
        val newTarget = current.sourceLanguage
        cancelJobs()
        _state.update {
            it.copy(
                sourceLanguage = newSource,
                targetLanguage = newTarget,
                errorMessage = null,
                progressPercent = 0,
            )
        }
        val shouldTranslateNow = current.phase == TranslationPhase.TRANSLATED ||
            current.phase == TranslationPhase.TRANSLATING ||
            (!engine.isExternalService || _externalConsentGranted.value)
        if (!shouldTranslateNow) {
            _state.update { it.copy(phase = TranslationPhase.CONSENT_REQUIRED) }
            return
        }
        activeJob = scope.launch {
            injector.restore(webView)
            executeTranslation(scope, webView, newSource, newTarget)
        }
    }

    fun restoreOriginal(scope: CoroutineScope, webView: WebView?, hideBar: Boolean = true) {
        cancelJobs()
        val previous = _state.value
        if (webView != null) {
            scope.launch { injector.restore(webView) }
        }
        _state.value = if (hideBar) {
            TranslationBarState(
                engineLabel = engine.displayName,
                isExternalService = engine.isExternalService,
            )
        } else {
            previous.copy(
                phase = TranslationPhase.CONSENT_REQUIRED,
                progressPercent = 0,
                translatedCount = 0,
                errorMessage = null,
            )
        }
    }

    fun onPageNavigatedOrClosed(tabId: String) {
        if (_state.value.tabId == tabId) {
            cancelJobs()
            _state.value = TranslationBarState(
                engineLabel = engine.displayName,
                isExternalService = engine.isExternalService,
            )
        }
    }

    fun clearCache() {
        cache.clear()
    }

    fun dismissBar() {
        cancelJobs()
        _state.value = TranslationBarState(
            engineLabel = engine.displayName,
            isExternalService = engine.isExternalService,
        )
    }

    private suspend fun executeTranslation(
        scope: CoroutineScope,
        webView: WebView,
        sourceLang: TranslationLanguage,
        targetLang: TranslationLanguage,
    ) {
        if (!languagePackManager.isPackReady(sourceLang.code, targetLang.code)) {
            _state.update {
                it.copy(
                    phase = TranslationPhase.ERROR,
                    errorMessage = "Language pack is not installed for ${sourceLang.englishName} → ${targetLang.englishName}.",
                )
            }
            return
        }

        _state.update {
            it.copy(
                phase = TranslationPhase.TRANSLATING,
                progressPercent = 10,
                translatedCount = 0,
                errorMessage = null,
            )
        }

        val items = injector.extractInitialItems(webView, DOMTextExtractor.DEFAULT_INITIAL_LIMIT)
        if (items.isEmpty()) {
            _state.update {
                it.copy(
                    phase = TranslationPhase.TRANSLATED,
                    progressPercent = 100,
                    translatedCount = 0,
                )
            }
            return
        }

        val appliedResult = translateAndApplyItems(
            webView = webView,
            items = items,
            sourceLang = sourceLang.code,
            targetLang = targetLang.code,
            onProgress = { pct, count ->
                _state.update { it.copy(progressPercent = pct.coerceIn(10, 98), translatedCount = count) }
            },
        )

        if (appliedResult.isFailure) {
            _state.update {
                it.copy(
                    phase = TranslationPhase.ERROR,
                    errorMessage = appliedResult.exceptionOrNull()?.message ?: "Translation failed.",
                )
            }
            return
        }

        val totalApplied = appliedResult.getOrThrow()
        _state.update {
            it.copy(
                phase = TranslationPhase.TRANSLATED,
                progressPercent = 100,
                translatedCount = totalApplied,
                errorMessage = null,
            )
        }

        // Start observing dynamic DOM mutations (lazy-loaded feeds, comments, SPAs)
        val observing = injector.startObserver(webView)
        if (observing) {
            startObserverLoop(scope, webView, sourceLang.code, targetLang.code)
        }
    }

    private fun startObserverLoop(
        scope: CoroutineScope,
        webView: WebView,
        sourceLang: String,
        targetLang: String,
    ) {
        observerJob?.cancel()
        observerJob = scope.launch {
            while (isActive && _state.value.phase == TranslationPhase.TRANSLATED) {
                delay(DOMObserver.POLL_INTERVAL_MS)
                val pending = injector.pendingObserverCount(webView)
                if (pending <= 0) continue
                val items = injector.extractPendingItems(webView, DOMTextExtractor.DEFAULT_PENDING_LIMIT)
                if (items.isEmpty()) continue
                val res = translateAndApplyItems(
                    webView = webView,
                    items = items,
                    sourceLang = sourceLang,
                    targetLang = targetLang,
                    onProgress = { _, _ -> },
                )
                if (res.isSuccess) {
                    val delta = res.getOrThrow()
                    if (delta > 0) {
                        _state.update { it.copy(translatedCount = it.translatedCount + delta) }
                    }
                } else {
                    // Stop polling quietly on quota/network error to avoid spamming requests.
                    break
                }
            }
        }
    }

    internal suspend fun translateAndApplyItems(
        webView: WebView,
        items: List<DomTextItem>,
        sourceLang: String,
        targetLang: String,
        onProgress: (percent: Int, appliedCount: Int) -> Unit,
    ): Result<Int> {
        val toApply = mutableListOf<DomTextItem>()
        val uncached = mutableListOf<DomTextItem>()

        for (item in items) {
            val cached = cache.get(sourceLang, targetLang, item.text)
            if (cached != null) {
                toApply.add(DomTextItem(item.id, cached))
            } else if (!SensitiveTextGuard.shouldSkipTranslation(item.text)) {
                uncached.add(item)
            }
        }

        var appliedTotal = 0
        if (toApply.isNotEmpty()) {
            appliedTotal += injector.applyTranslations(webView, toApply, targetLang)
            onProgress(25, appliedTotal)
        }

        if (uncached.isEmpty()) return Result.success(appliedTotal)

        val chunkSize = 12
        val chunks = uncached.chunked(chunkSize)
        for ((chunkIndex, chunk) in chunks.withIndex()) {
            val sourceTexts = chunk.map { it.text }
            val result = engine.translateBatch(sourceTexts, sourceLang, targetLang)
            if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)

            val translatedTexts = result.getOrThrow()
            val mapped = mutableListOf<DomTextItem>()
            chunk.forEachIndexed { idx, original ->
                val translated = translatedTexts.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                cache.put(sourceLang, targetLang, original.text, translated)
                mapped.add(DomTextItem(original.id, translated))
            }
            if (mapped.isNotEmpty()) {
                appliedTotal += injector.applyTranslations(webView, mapped, targetLang)
            }
            val pct = 25 + (((chunkIndex + 1).toFloat() / chunks.size.toFloat()) * 70f).toInt()
            onProgress(pct, appliedTotal)
        }

        return Result.success(appliedTotal)
    }

    private fun cancelJobs() {
        activeJob?.cancel()
        activeJob = null
        observerJob?.cancel()
        observerJob = null
    }
}

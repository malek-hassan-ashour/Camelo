package com.camelo.browser.ui.browser

import com.camelo.browser.data.preferences.SearchEngine
import com.camelo.browser.privacy.TrackerMatch
import com.camelo.browser.privacy.UrlClassifier

data class BrowserTab(
    val id: String,
    val title: String = "New Tab",
    val url: String = "",
    val isNewTabPage: Boolean = true,
    val isIncognito: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isCameloPlayer: Boolean = false,
    val cameloPlayerVideoId: String? = null,
    val trackersBlockedOnPage: List<TrackerMatch> = emptyList(),
    val adClickExemptionDomain: String? = null,
    val loadErrorMessage: String? = null,
    val isOfflineError: Boolean = false,
) {
    val displayHost: String
        get() = UrlClassifier.extractHost(url) ?: url
}

sealed interface OmnibarSuggestion {
    val title: String
    val subtitle: String
    val url: String

    data class SearchQuery(
        val query: String,
        val searchEngine: SearchEngine,
    ) : OmnibarSuggestion {
        override val title: String = query
        override val subtitle: String = searchEngine.displayName
        override val url: String = UrlClassifier.resolveInputToUrl(
            rawInput = query,
            searchEngine = searchEngine,
        )
    }

    data class DirectUrl(
        override val url: String,
    ) : OmnibarSuggestion {
        override val title: String = url
        override val subtitle: String = ""
    }

    data class HistoryMatch(
        override val title: String,
        override val url: String,
    ) : OmnibarSuggestion {
        override val subtitle: String = url
    }

    data class BookmarkMatch(
        override val title: String,
        override val url: String,
    ) : OmnibarSuggestion {
        override val subtitle: String = url
    }
}

sealed interface SegmentPromptState {
    data class AskToSkip(val segmentStartSec: Int, val segmentEndSec: Int) : SegmentPromptState
    data class UndoSkip(val segmentStartSec: Int, val segmentEndSec: Int) : SegmentPromptState
}

data class CameloPlayerOverlayOffer(
    val tabId: String,
    val videoId: String,
    val originalUrl: String,
)

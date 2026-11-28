package com.example.model

import androidx.compose.ui.graphics.Color

enum class SearchEngine(
    val displayName: String,
    val searchUrlTemplate: String,
    val homeUrl: String
) {
    GOOGLE(
        displayName = "Google",
        searchUrlTemplate = "https://www.google.com/search?q=%s",
        homeUrl = "https://www.google.com"
    ),
    DUCKDUCKGO(
        displayName = "DuckDuckGo",
        searchUrlTemplate = "https://duckduckgo.com/?q=%s",
        homeUrl = "https://duckduckgo.com"
    ),
    BING(
        displayName = "Bing",
        searchUrlTemplate = "https://www.bing.com/search?q=%s",
        homeUrl = "https://www.bing.com"
    ),
    BRAVE(
        displayName = "Brave Search",
        searchUrlTemplate = "https://search.brave.com/search?q=%s",
        homeUrl = "https://search.brave.com"
    ),
    WIKIPEDIA(
        displayName = "Wikipedia",
        searchUrlTemplate = "https://en.wikipedia.org/wiki/Special:Search?search=%s",
        homeUrl = "https://en.wikipedia.org"
    )
}

data class BrowserTab(
    val id: String,
    val title: String = "New Tab",
    val url: String = "",
    val isIncognito: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isDesktopMode: Boolean = false,
    val errorMessage: String? = null,
    val lastAccessedAt: Long = System.currentTimeMillis()
)

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val javaScriptEnabled: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val forceDarkWebPages: Boolean = false,
    val doNotTrack: Boolean = true,
    val liteModeEnabled: Boolean = true,
    val blockImages: Boolean = false
)

sealed interface BrowserOverlay {
    data object None : BrowserOverlay
    data object TabSwitcher : BrowserOverlay
    data object Bookmarks : BrowserOverlay
    data object History : BrowserOverlay
    data object Settings : BrowserOverlay
    data object MoreMenu : BrowserOverlay
}

data class SpeedDialItem(
    val title: String,
    val url: String,
    val badgeColor: Color
)

data class OmniboxSuggestion(
    val title: String,
    val url: String,
    val isBookmark: Boolean
)

data class FindInPageState(
    val isVisible: Boolean = false,
    val query: String = "",
    val activeMatchIndex: Int = 0,
    val totalMatches: Int = 0
)

data class SslWarningState(
    val tabId: String,
    val url: String,
    val primaryErrorDescription: String
)

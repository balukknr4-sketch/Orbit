package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserDatabase
import com.example.data.local.HistoryEntity
import com.example.data.repository.BrowserRepository
import com.example.data.repository.SettingsRepository
import com.example.model.BrowserOverlay
import com.example.model.BrowserSettings
import com.example.model.BrowserTab
import com.example.model.FindInPageState
import com.example.model.OmniboxSuggestion
import com.example.model.SearchEngine
import com.example.model.SpeedDialItem
import com.example.model.SslWarningState
import com.example.ui.theme.OrbitCyanPrimary
import com.example.ui.theme.OrbitSecondary
import com.example.ui.theme.OrbitTertiary
import com.example.ui.theme.SecureGreen
import com.example.ui.theme.WarningAmber
import com.example.util.UrlUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface WebViewCommand {
    data class LoadUrl(val tab: BrowserTab, val url: String, val settings: BrowserSettings) : WebViewCommand
    data class Reload(val tabId: String) : WebViewCommand
    data class Stop(val tabId: String) : WebViewCommand
    data class GoBack(val tabId: String) : WebViewCommand
    data class GoForward(val tabId: String) : WebViewCommand
    data class FindAll(val tabId: String, val query: String) : WebViewCommand
    data class FindNext(val tabId: String, val forward: Boolean) : WebViewCommand
    data class ClearFind(val tabId: String) : WebViewCommand
    data class DestroyTab(val tabId: String, val isIncognito: Boolean) : WebViewCommand
    data class ApplySettings(val tabs: List<BrowserTab>, val settings: BrowserSettings) : WebViewCommand
    data class ClearWebData(val clearCache: Boolean, val clearCookies: Boolean) : WebViewCommand
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    private val database = BrowserDatabase.getInstance(application)
    private val repository = BrowserRepository(
        bookmarkDao = database.bookmarkDao(),
        historyDao = database.historyDao(),
        tabDao = database.tabDao()
    )
    private val settingsRepository = SettingsRepository(application)

    private val initialTab = BrowserTab(id = UUID.randomUUID().toString())

    private val _tabs = MutableStateFlow(listOf(initialTab))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTab.id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    val activeTab: StateFlow<BrowserTab> = combine(_tabs, _activeTabId) { tabList, id ->
        tabList.firstOrNull { it.id == id } ?: tabList.first()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialTab)

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<BrowserSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, BrowserSettings())

    val isCurrentPageBookmarked: StateFlow<Boolean> = combine(activeTab, bookmarks) { tab, list ->
        !UrlUtils.isHomePage(tab.url) && list.any { it.url == tab.url }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _overlay = MutableStateFlow<BrowserOverlay>(BrowserOverlay.None)
    val overlay: StateFlow<BrowserOverlay> = _overlay.asStateFlow()

    private val _findInPage = MutableStateFlow(FindInPageState())
    val findInPage: StateFlow<FindInPageState> = _findInPage.asStateFlow()

    private val _favicons = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val favicons: StateFlow<Map<String, Bitmap>> = _favicons.asStateFlow()

    private val _sslWarning = MutableStateFlow<SslWarningState?>(null)
    val sslWarning: StateFlow<SslWarningState?> = _sslWarning.asStateFlow()

    private val _commands = MutableSharedFlow<WebViewCommand>(extraBufferCapacity = 32)
    val commands: SharedFlow<WebViewCommand> = _commands.asSharedFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var lastRecordedHistoryUrl: String? = null
    private var lastRecordedHistoryTime: Long = 0L

    val defaultSpeedDials: List<SpeedDialItem> = listOf(
        SpeedDialItem("Wikipedia", "https://en.wikipedia.org", OrbitCyanPrimary),
        SpeedDialItem("DuckDuckGo", "https://duckduckgo.com", WarningAmber),
        SpeedDialItem("GitHub", "https://github.com", OrbitTertiary),
        SpeedDialItem("MDN Web Docs", "https://developer.mozilla.org", OrbitSecondary),
        SpeedDialItem("Hacker News", "https://news.ycombinator.com", WarningAmber),
        SpeedDialItem("OpenStreetMap", "https://www.openstreetmap.org", SecureGreen),
        SpeedDialItem("BBC News", "https://www.bbc.com/news", OrbitCyanPrimary),
        SpeedDialItem("Archive.org", "https://archive.org", OrbitTertiary)
    )

    init {
        viewModelScope.launch {
            val savedTabs = repository.loadPersistedTabs()
            if (savedTabs.isNotEmpty()) {
                val mostRecent = savedTabs.maxByOrNull { it.lastAccessedAt } ?: savedTabs.first()
                _tabs.value = savedTabs
                _activeTabId.value = mostRecent.id
            }
        }
    }

    fun setOverlay(target: BrowserOverlay) {
        _overlay.value = target
    }

    fun closeOverlay() {
        _overlay.value = BrowserOverlay.None
    }

    fun navigateInput(rawInput: String) {
        val resolved = UrlUtils.resolveInputToUrl(rawInput, settings.value.searchEngine)
        if (resolved.isNotBlank()) {
            loadUrlInActiveTab(resolved)
        }
    }

    fun loadUrlInActiveTab(url: String) {
        val current = activeTab.value
        val updatedTab = current.copy(
            url = url,
            title = if (UrlUtils.isHomePage(url)) {
                if (current.isIncognito) "Private Tab" else "New Tab"
            } else {
                UrlUtils.extractDisplayHost(url)
            },
            isLoading = !UrlUtils.isHomePage(url),
            progress = if (UrlUtils.isHomePage(url)) 0 else 15,
            errorMessage = null,
            lastAccessedAt = System.currentTimeMillis()
        )
        updateTab(updatedTab)
        closeFindInPage()
        _overlay.value = BrowserOverlay.None
        _commands.tryEmit(WebViewCommand.LoadUrl(updatedTab, url, settings.value))
        persistRegularTabs()
    }

    fun goHomeInActiveTab() {
        val current = activeTab.value
        val updatedTab = current.copy(
            url = "",
            title = if (current.isIncognito) "Private Tab" else "New Tab",
            isLoading = false,
            progress = 0,
            errorMessage = null,
            lastAccessedAt = System.currentTimeMillis()
        )
        updateTab(updatedTab)
        closeFindInPage()
        _commands.tryEmit(WebViewCommand.LoadUrl(updatedTab, "", settings.value))
        persistRegularTabs()
    }

    fun openNewTab(url: String = "", isIncognito: Boolean = false) {
        val newTab = BrowserTab(
            id = UUID.randomUUID().toString(),
            title = if (url.isNotBlank()) UrlUtils.extractDisplayHost(url) else if (isIncognito) "Private Tab" else "New Tab",
            url = url,
            isIncognito = isIncognito,
            isLoading = !UrlUtils.isHomePage(url),
            progress = if (UrlUtils.isHomePage(url)) 0 else 15
        )
        _tabs.update { it + newTab }
        _activeTabId.value = newTab.id
        _overlay.value = BrowserOverlay.None
        closeFindInPage()
        if (!UrlUtils.isHomePage(url)) {
            _commands.tryEmit(WebViewCommand.LoadUrl(newTab, url, settings.value))
        }
        persistRegularTabs()
    }

    fun selectTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _activeTabId.value = tabId
        updateTab(target.copy(lastAccessedAt = System.currentTimeMillis()))
        _overlay.value = BrowserOverlay.None
        closeFindInPage()
        persistRegularTabs()
    }

    fun closeTab(tabId: String) {
        val currentList = _tabs.value
        val closing = currentList.firstOrNull { it.id == tabId } ?: return
        val remaining = currentList.filterNot { it.id == tabId }

        _commands.tryEmit(WebViewCommand.DestroyTab(tabId, closing.isIncognito))
        _favicons.update { it - tabId }

        if (remaining.isEmpty()) {
            val fresh = BrowserTab(
                id = UUID.randomUUID().toString(),
                isIncognito = closing.isIncognito,
                title = if (closing.isIncognito) "Private Tab" else "New Tab"
            )
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
        } else {
            _tabs.value = remaining
            if (_activeTabId.value == tabId) {
                val sameMode = remaining.lastOrNull { it.isIncognito == closing.isIncognito }
                    ?: remaining.last()
                _activeTabId.value = sameMode.id
            }
        }
        persistRegularTabs()
    }

    fun closeAllTabs(incognitoOnly: Boolean) {
        val currentList = _tabs.value
        val toClose = if (incognitoOnly) currentList.filter { it.isIncognito } else currentList.filterNot { it.isIncognito }
        toClose.forEach { tab ->
            _commands.tryEmit(WebViewCommand.DestroyTab(tab.id, tab.isIncognito))
            _favicons.update { it - tab.id }
        }
        val remaining = currentList.filterNot { tab -> toClose.any { it.id == tab.id } }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab(id = UUID.randomUUID().toString(), title = "New Tab")
            _tabs.value = listOf(fresh)
            _activeTabId.value = fresh.id
        } else {
            _tabs.value = remaining
            if (remaining.none { it.id == _activeTabId.value }) {
                _activeTabId.value = remaining.last().id
            }
        }
        persistRegularTabs()
    }

    fun reloadOrStopActiveTab() {
        val current = activeTab.value
        if (UrlUtils.isHomePage(current.url)) return
        if (current.isLoading) {
            _commands.tryEmit(WebViewCommand.Stop(current.id))
            updateTab(current.copy(isLoading = false, progress = 0))
        } else {
            updateTab(current.copy(isLoading = true, progress = 15, errorMessage = null))
            _commands.tryEmit(WebViewCommand.Reload(current.id))
        }
    }

    fun goBackInActiveTab() {
        val current = activeTab.value
        if (current.canGoBack) {
            _commands.tryEmit(WebViewCommand.GoBack(current.id))
        } else if (!UrlUtils.isHomePage(current.url)) {
            goHomeInActiveTab()
        }
    }

    fun goForwardInActiveTab() {
        val current = activeTab.value
        if (current.canGoForward) {
            _commands.tryEmit(WebViewCommand.GoForward(current.id))
        }
    }

    fun toggleDesktopMode() {
        val current = activeTab.value
        val nextDesktop = !current.isDesktopMode
        val updated = current.copy(isDesktopMode = nextDesktop)
        updateTab(updated)
        _commands.tryEmit(WebViewCommand.ApplySettings(_tabs.value, settings.value))
        if (!UrlUtils.isHomePage(updated.url)) {
            _commands.tryEmit(WebViewCommand.Reload(updated.id))
        }
        _snackbarEvents.tryEmit(
            if (nextDesktop) "Desktop site enabled" else "Mobile site enabled"
        )
        persistRegularTabs()
    }

    fun toggleBookmarkForActiveTab() {
        val current = activeTab.value
        if (UrlUtils.isHomePage(current.url)) return
        viewModelScope.launch {
            val added = repository.toggleBookmark(current.title, current.url)
            _snackbarEvents.tryEmit(if (added) "Bookmark saved" else "Bookmark removed")
        }
    }

    fun addCustomBookmark(title: String, rawUrl: String) {
        val resolved = UrlUtils.resolveInputToUrl(rawUrl, settings.value.searchEngine)
        if (UrlUtils.isHomePage(resolved)) return
        viewModelScope.launch {
            repository.addBookmark(title, resolved)
            _snackbarEvents.tryEmit("Bookmark added")
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(id)
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _snackbarEvents.tryEmit("Browsing history cleared")
        }
    }

    fun clearBrowsingData(clearHistory: Boolean, clearCache: Boolean, clearCookies: Boolean) {
        viewModelScope.launch {
            if (clearHistory) {
                repository.clearHistory()
            }
            if (clearCache || clearCookies) {
                _commands.tryEmit(WebViewCommand.ClearWebData(clearCache, clearCookies))
            }
            _snackbarEvents.tryEmit("Selected browsing data cleared")
        }
    }

    fun updateSearchEngine(engine: SearchEngine) {
        viewModelScope.launch { settingsRepository.setSearchEngine(engine) }
    }

    fun updateJavaScriptEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setJavaScriptEnabled(enabled)
            _commands.tryEmit(WebViewCommand.ApplySettings(_tabs.value, settings.value.copy(javaScriptEnabled = enabled)))
        }
    }

    fun updateBlockThirdPartyCookies(blocked: Boolean) {
        viewModelScope.launch {
            settingsRepository.setBlockThirdPartyCookies(blocked)
            _commands.tryEmit(WebViewCommand.ApplySettings(_tabs.value, settings.value.copy(blockThirdPartyCookies = blocked)))
        }
    }

    fun updateForceDarkWebPages(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setForceDarkWebPages(enabled)
            _commands.tryEmit(WebViewCommand.ApplySettings(_tabs.value, settings.value.copy(forceDarkWebPages = enabled)))
        }
    }

    fun updateDoNotTrack(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDoNotTrack(enabled) }
    }

    fun updateLiteMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setLiteModeEnabled(enabled)
            _commands.tryEmit(
                WebViewCommand.ApplySettings(_tabs.value, settings.value.copy(liteModeEnabled = enabled))
            )
            _snackbarEvents.tryEmit(
                if (enabled) "Lite Mode enabled (saves RAM & battery)" else "Lite Mode disabled"
            )
        }
    }

    fun updateBlockImages(blocked: Boolean) {
        viewModelScope.launch {
            settingsRepository.setBlockImages(blocked)
            _commands.tryEmit(
                WebViewCommand.ApplySettings(_tabs.value, settings.value.copy(blockImages = blocked))
            )
            val current = activeTab.value
            if (!UrlUtils.isHomePage(current.url)) {
                _commands.tryEmit(WebViewCommand.Reload(current.id))
            }
            _snackbarEvents.tryEmit(
                if (blocked) "Data Saver: images hidden" else "Images enabled"
            )
        }
    }

    // Find in page
    fun openFindInPage() {
        _overlay.value = BrowserOverlay.None
        _findInPage.value = FindInPageState(isVisible = true)
    }

    fun updateFindQuery(query: String) {
        _findInPage.update { it.copy(query = query) }
        _commands.tryEmit(WebViewCommand.FindAll(activeTab.value.id, query))
    }

    fun findNext(forward: Boolean) {
        _commands.tryEmit(WebViewCommand.FindNext(activeTab.value.id, forward))
    }

    fun closeFindInPage() {
        if (_findInPage.value.isVisible) {
            _findInPage.value = FindInPageState(isVisible = false)
            _commands.tryEmit(WebViewCommand.ClearFind(activeTab.value.id))
        }
    }

    // WebView callbacks
    fun onPageStarted(tabId: String, url: String, canGoBack: Boolean, canGoForward: Boolean) {
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(
                        url = url,
                        isLoading = true,
                        progress = 15,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward,
                        errorMessage = null
                    )
                } else tab
            }
        }
    }

    fun onPageFinished(tabId: String, url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) {
        var targetTab: BrowserTab? = null
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId) {
                    val resolvedTitle = title.ifBlank { UrlUtils.extractDisplayHost(url) }
                    val updated = tab.copy(
                        url = url,
                        title = resolvedTitle,
                        isLoading = false,
                        progress = 100,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward
                    )
                    targetTab = updated
                    updated
                } else tab
            }
        }

        val finished = targetTab ?: return
        if (!finished.isIncognito && !UrlUtils.isHomePage(url)) {
            val now = System.currentTimeMillis()
            if (url != lastRecordedHistoryUrl || now - lastRecordedHistoryTime > 4000L) {
                lastRecordedHistoryUrl = url
                lastRecordedHistoryTime = now
                viewModelScope.launch {
                    repository.recordHistoryVisit(finished.title, url)
                }
            }
        }
        persistRegularTabs()
    }

    fun onProgressChanged(tabId: String, progress: Int) {
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId && !UrlUtils.isHomePage(tab.url)) {
                    tab.copy(
                        progress = progress,
                        isLoading = progress in 1..99
                    )
                } else tab
            }
        }
    }

    fun onTitleReceived(tabId: String, title: String) {
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId && !UrlUtils.isHomePage(tab.url)) {
                    tab.copy(title = title)
                } else tab
            }
        }
    }

    fun onFaviconReceived(tabId: String, icon: Bitmap?) {
        if (icon != null) {
            _favicons.update { it + (tabId to icon) }
        }
    }

    fun onPageError(tabId: String, errorDescription: String) {
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(isLoading = false, progress = 0, errorMessage = errorDescription)
                } else tab
            }
        }
    }

    fun onSslError(tabId: String, url: String, description: String) {
        _sslWarning.value = SslWarningState(tabId, url, description)
    }

    fun dismissSslWarning() {
        _sslWarning.value = null
    }

    fun onFindResults(tabId: String, activeOrdinal: Int, totalMatches: Int) {
        if (activeTab.value.id == tabId && _findInPage.value.isVisible) {
            _findInPage.update {
                it.copy(activeMatchIndex = activeOrdinal, totalMatches = totalMatches)
            }
        }
    }

    fun notifyDownloadStarted(fileName: String) {
        _snackbarEvents.tryEmit("Downloading $fileName")
    }

    fun getSuggestions(query: String): List<OmniboxSuggestion> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val bookmarkMatches = bookmarks.value
            .filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
            .take(4)
            .map { OmniboxSuggestion(it.title, it.url, isBookmark = true) }

        val historyMatches = history.value
            .filter { h ->
                (h.title.lowercase().contains(q) || h.url.lowercase().contains(q)) &&
                    bookmarkMatches.none { it.url == h.url }
            }
            .distinctBy { it.url }
            .take(5)
            .map { OmniboxSuggestion(it.title, it.url, isBookmark = false) }

        return (bookmarkMatches + historyMatches).take(6)
    }

    private fun updateTab(updated: BrowserTab) {
        _tabs.update { list ->
            list.map { if (it.id == updated.id) updated else it }
        }
    }

    private fun persistRegularTabs() {
        val snapshot = _tabs.value
        viewModelScope.launch {
            repository.persistTabs(snapshot)
        }
    }
}

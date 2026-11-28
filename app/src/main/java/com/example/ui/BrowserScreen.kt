package com.example.ui

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.BrowserOverlay
import com.example.ui.components.BookmarksSheet
import com.example.ui.components.ChromeOverflowMenu
import com.example.ui.components.FindInPageBar
import com.example.ui.components.HistorySheet
import com.example.ui.components.OmniboxBar
import com.example.ui.components.SettingsSheet
import com.example.ui.components.StartPage
import com.example.ui.components.TabSwitcherSheet
import com.example.ui.theme.OrbitBrowserTheme
import com.example.util.UrlUtils
import com.example.webview.WebViewPool

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    webViewPool: WebViewPool,
    fullscreenVideoView: View?,
    onExitFullscreenVideo: () -> Unit,
    onSslDecision: (proceed: Boolean) -> Unit,
    onShareUrl: (title: String, url: String) -> Unit
) {
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val overlay by viewModel.overlay.collectAsStateWithLifecycle()
    val findInPage by viewModel.findInPage.collectAsStateWithLifecycle()
    val favicons by viewModel.favicons.collectAsStateWithLifecycle()
    val sslWarning by viewModel.sslWarning.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isCurrentPageBookmarked.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var omniboxFocusTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.commands.collect { command ->
            when (command) {
                is WebViewCommand.LoadUrl ->
                    webViewPool.loadUrl(command.tab.id, command.url, command.settings, command.tab)
                is WebViewCommand.Reload ->
                    webViewPool.reload(command.tabId)
                is WebViewCommand.Stop ->
                    webViewPool.stopLoading(command.tabId)
                is WebViewCommand.GoBack ->
                    webViewPool.goBack(command.tabId)
                is WebViewCommand.GoForward ->
                    webViewPool.goForward(command.tabId)
                is WebViewCommand.FindAll ->
                    webViewPool.findAll(command.tabId, command.query)
                is WebViewCommand.FindNext ->
                    webViewPool.findNext(command.tabId, command.forward)
                is WebViewCommand.ClearFind ->
                    webViewPool.clearFind(command.tabId)
                is WebViewCommand.DestroyTab ->
                    webViewPool.destroyTab(command.tabId, command.isIncognito)
                is WebViewCommand.ApplySettings ->
                    webViewPool.applySettingsToAll(command.tabs, command.settings)
                is WebViewCommand.ClearWebData ->
                    webViewPool.clearAllWebData(command.clearCache, command.clearCookies)
            }
        }
    }

    val isHome = UrlUtils.isHomePage(activeTab.url)

    BackHandler(
        enabled = fullscreenVideoView != null ||
            findInPage.isVisible ||
            activeTab.canGoBack ||
            !isHome
    ) {
        when {
            fullscreenVideoView != null -> onExitFullscreenVideo()
            findInPage.isVisible -> viewModel.closeFindInPage()
            activeTab.canGoBack -> viewModel.goBackInActiveTab()
            !isHome -> viewModel.goHomeInActiveTab()
        }
    }

    OrbitBrowserTheme(isIncognito = activeTab.isIncognito) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    )
                },
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Column {
                        OmniboxBar(
                            tab = activeTab,
                            tabCount = tabs.size,
                            searchEngine = settings.searchEngine,
                            focusTrigger = omniboxFocusTrigger,
                            suggestionsProvider = viewModel::getSuggestions,
                            onSubmitInput = { viewModel.navigateInput(it) },
                            onSelectSuggestion = { viewModel.loadUrlInActiveTab(it) },
                            onHome = { viewModel.goHomeInActiveTab() },
                            onBack = { viewModel.goBackInActiveTab() },
                            onForward = { viewModel.goForwardInActiveTab() },
                            onReloadOrStop = { viewModel.reloadOrStopActiveTab() },
                            onOpenTabSwitcher = { viewModel.setOverlay(BrowserOverlay.TabSwitcher) },
                            onOpenMenu = { viewModel.setOverlay(BrowserOverlay.MoreMenu) },
                            overflowMenuContent = {
                                ChromeOverflowMenu(
                                    expanded = overlay == BrowserOverlay.MoreMenu,
                                    isOnWebPage = !isHome,
                                    isLoading = activeTab.isLoading,
                                    canGoForward = activeTab.canGoForward,
                                    isBookmarked = isBookmarked,
                                    isDesktopMode = activeTab.isDesktopMode,
                                    isForceDarkPages = settings.forceDarkWebPages,
                                    isBlockImages = settings.blockImages,
                                    bookmarkCount = bookmarks.size,
                                    onDismiss = { viewModel.closeOverlay() },
                                    onForward = { viewModel.goForwardInActiveTab() },
                                    onToggleBookmark = { viewModel.toggleBookmarkForActiveTab() },
                                    onSharePage = { onShareUrl(activeTab.title, activeTab.url) },
                                    onReloadOrStop = { viewModel.reloadOrStopActiveTab() },
                                    onNewTab = { viewModel.openNewTab(isIncognito = false) },
                                    onNewPrivateTab = { viewModel.openNewTab(isIncognito = true) },
                                    onOpenBookmarks = { viewModel.setOverlay(BrowserOverlay.Bookmarks) },
                                    onOpenHistory = { viewModel.setOverlay(BrowserOverlay.History) },
                                    onFindInPage = { viewModel.openFindInPage() },
                                    onToggleDesktopMode = { viewModel.toggleDesktopMode() },
                                    onToggleForceDark = { viewModel.updateForceDarkWebPages(it) },
                                    onToggleBlockImages = { viewModel.updateBlockImages(it) },
                                    onOpenSettings = { viewModel.setOverlay(BrowserOverlay.Settings) }
                                )
                            }
                        )
                        FindInPageBar(
                            state = findInPage,
                            onQueryChange = { viewModel.updateFindQuery(it) },
                            onFindPrev = { viewModel.findNext(forward = false) },
                            onFindNext = { viewModel.findNext(forward = true) },
                            onClose = { viewModel.closeFindInPage() }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when {
                        isHome -> {
                            StartPage(
                                isIncognito = activeTab.isIncognito,
                                searchEngine = settings.searchEngine,
                                speedDials = viewModel.defaultSpeedDials,
                                bookmarks = bookmarks,
                                recentHistory = history,
                                onSearchTap = { omniboxFocusTrigger++ },
                                onOpenUrl = { viewModel.loadUrlInActiveTab(it) },
                                onOpenBookmarks = { viewModel.setOverlay(BrowserOverlay.Bookmarks) },
                                onOpenHistory = { viewModel.setOverlay(BrowserOverlay.History) },
                                onOpenPrivateTab = { viewModel.openNewTab(isIncognito = true) }
                            )
                        }

                        activeTab.errorMessage != null -> {
                            PageErrorView(
                                url = activeTab.url,
                                errorMessage = activeTab.errorMessage.orEmpty(),
                                onRetry = { viewModel.reloadOrStopActiveTab() },
                                onGoHome = { viewModel.goHomeInActiveTab() }
                            )
                        }

                        else -> {
                            key(activeTab.id) {
                                AndroidView(
                                    factory = {
                                        webViewPool.getOrCreateWebView(activeTab, settings).also { wv ->
                                            (wv.parent as? ViewGroup)?.removeView(wv)
                                        }
                                    },
                                    update = { _ -> },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .navigationBarsPadding()
                                        .testTag("active_webview")
                                )
                            }
                        }
                    }
                }
            }

            // Full-Screen Overlays
            AnimatedVisibility(
                visible = overlay == BrowserOverlay.TabSwitcher,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                TabSwitcherSheet(
                    tabs = tabs,
                    activeTabId = activeTab.id,
                    favicons = favicons,
                    onSelectTab = { viewModel.selectTab(it) },
                    onCloseTab = { viewModel.closeTab(it) },
                    onNewTab = { isPrivate -> viewModel.openNewTab(isIncognito = isPrivate) },
                    onCloseAll = { incognitoOnly -> viewModel.closeAllTabs(incognitoOnly) },
                    onDismiss = { viewModel.closeOverlay() }
                )
            }

            AnimatedVisibility(
                visible = overlay == BrowserOverlay.Bookmarks,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                BookmarksSheet(
                    bookmarks = bookmarks,
                    onOpenUrl = { viewModel.loadUrlInActiveTab(it) },
                    onAddBookmark = { title, url -> viewModel.addCustomBookmark(title, url) },
                    onDeleteBookmark = { viewModel.deleteBookmark(it) },
                    onDismiss = { viewModel.closeOverlay() }
                )
            }

            AnimatedVisibility(
                visible = overlay == BrowserOverlay.History,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                HistorySheet(
                    history = history,
                    onOpenUrl = { viewModel.loadUrlInActiveTab(it) },
                    onDeleteItem = { viewModel.deleteHistoryItem(it) },
                    onClearAll = { viewModel.clearHistory() },
                    onDismiss = { viewModel.closeOverlay() }
                )
            }

            AnimatedVisibility(
                visible = overlay == BrowserOverlay.Settings,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SettingsSheet(
                    settings = settings,
                    onSelectSearchEngine = { viewModel.updateSearchEngine(it) },
                    onToggleJavaScript = { viewModel.updateJavaScriptEnabled(it) },
                    onToggleBlockThirdPartyCookies = { viewModel.updateBlockThirdPartyCookies(it) },
                    onToggleForceDark = { viewModel.updateForceDarkWebPages(it) },
                    onToggleDoNotTrack = { viewModel.updateDoNotTrack(it) },
                    onToggleLiteMode = { viewModel.updateLiteMode(it) },
                    onToggleBlockImages = { viewModel.updateBlockImages(it) },
                    onClearBrowsingData = { h, c, ck -> viewModel.clearBrowsingData(h, c, ck) },
                    onDismiss = { viewModel.closeOverlay() }
                )
            }

            // Fullscreen HTML5 Video Overlay
            if (fullscreenVideoView != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = {
                            (fullscreenVideoView.parent as? ViewGroup)?.removeView(fullscreenVideoView)
                            fullscreenVideoView
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // SSL Certificate Warning Dialog
            sslWarning?.let { warning ->
                AlertDialog(
                    onDismissRequest = { onSslDecision(false) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    title = { Text("Your connection is not private") },
                    text = {
                        Text(
                            "${warning.primaryErrorDescription}\n\nURL: ${UrlUtils.extractDisplayHost(warning.url)}"
                        )
                    },
                    confirmButton = {
                        Button(onClick = { onSslDecision(false) }) {
                            Text("Back to safety")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { onSslDecision(true) }) {
                            Text("Proceed anyway", color = MaterialTheme.colorScheme.error)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PageErrorView(
    url: String,
    errorMessage: String,
    onRetry: () -> Unit,
    onGoHome: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(28.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = "This site can't be reached",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = "${UrlUtils.extractDisplayHost(url)}\n$errorMessage",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onGoHome,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Home")
                }
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reload")
                }
            }
        }
    }
}

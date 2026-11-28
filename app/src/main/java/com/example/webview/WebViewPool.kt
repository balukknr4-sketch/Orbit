package com.example.webview

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.BrowserSettings
import com.example.model.BrowserTab
import com.example.util.UrlUtils

interface WebViewCallbacks {
    fun onPageStarted(tabId: String, url: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onPageFinished(tabId: String, url: String, title: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleReceived(tabId: String, title: String)
    fun onFaviconReceived(tabId: String, icon: Bitmap?)
    fun onPageError(tabId: String, errorDescription: String)
    fun onSslError(tabId: String, url: String, errorDescription: String, handler: SslErrorHandler)
    fun onFindResults(tabId: String, activeOrdinal: Int, totalMatches: Int)
    fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onHideCustomView()
    fun onShowFileChooser(callback: ValueCallback<Array<Uri>>, acceptTypes: Array<String>)
    fun onDownloadStarted(fileName: String)
}

class WebViewPool(
    private val context: Context,
    private val callbacks: WebViewCallbacks
) {
    private val webViews = LinkedHashMap<String, WebView>(8, 0.75f, true)
    private val defaultUserAgent: String by lazy { WebSettings.getDefaultUserAgent(context) }

    fun getOrCreateWebView(
        tab: BrowserTab,
        settings: BrowserSettings,
        loadInitialUrl: Boolean = true
    ): WebView {
        val existing = webViews[tab.id]
        if (existing != null) {
            existing.onResume()
            applySettings(existing, tab, settings)
            pauseBackgroundTabs(activeTabId = tab.id, liteMode = settings.liteModeEnabled)
            return existing
        }

        evictOldestIfNeeded(activeTabId = tab.id, liteMode = settings.liteModeEnabled)

        val webView = createConfiguredWebView(tab, settings)
        webViews[tab.id] = webView
        pauseBackgroundTabs(activeTabId = tab.id, liteMode = settings.liteModeEnabled)

        if (loadInitialUrl && !UrlUtils.isHomePage(tab.url)) {
            val headers = if (settings.doNotTrack) mapOf("DNT" to "1") else emptyMap()
            webView.loadUrl(tab.url, headers)
        }
        return webView
    }

    fun applySettingsToAll(tabs: List<BrowserTab>, settings: BrowserSettings) {
        tabs.forEach { tab ->
            webViews[tab.id]?.let { wv -> applySettings(wv, tab, settings) }
        }
    }

    fun loadUrl(tabId: String, url: String, settings: BrowserSettings, tab: BrowserTab) {
        val webView = getOrCreateWebView(tab, settings, loadInitialUrl = false)
        if (UrlUtils.isHomePage(url)) {
            webView.stopLoading()
            webView.loadUrl("about:blank")
        } else {
            val headers = if (settings.doNotTrack) mapOf("DNT" to "1") else emptyMap()
            webView.loadUrl(url, headers)
        }
    }

    fun reload(tabId: String) {
        webViews[tabId]?.reload()
    }

    fun stopLoading(tabId: String) {
        webViews[tabId]?.stopLoading()
    }

    fun goBack(tabId: String) {
        webViews[tabId]?.let { if (it.canGoBack()) it.goBack() }
    }

    fun goForward(tabId: String) {
        webViews[tabId]?.let { if (it.canGoForward()) it.goForward() }
    }

    fun findAll(tabId: String, query: String) {
        val wv = webViews[tabId] ?: return
        if (query.isEmpty()) {
            wv.clearMatches()
            callbacks.onFindResults(tabId, 0, 0)
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(tabId: String, forward: Boolean) {
        webViews[tabId]?.findNext(forward)
    }

    fun clearFind(tabId: String) {
        webViews[tabId]?.clearMatches()
    }

    fun destroyTab(tabId: String, isIncognito: Boolean) {
        webViews.remove(tabId)?.let { wv ->
            destroyWebViewInstance(wv, clearPrivacy = isIncognito)
        }
    }

    fun clearAllWebData(clearCache: Boolean, clearCookies: Boolean) {
        if (clearCache) {
            webViews.values.forEach { it.clearCache(true) }
            WebStorage.getInstance().deleteAllData()
        }
        if (clearCookies) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }

    fun destroyAll() {
        webViews.values.forEach { wv ->
            destroyWebViewInstance(wv, clearPrivacy = false)
        }
        webViews.clear()
    }

    private fun pauseBackgroundTabs(activeTabId: String, liteMode: Boolean) {
        if (!liteMode) return
        webViews.forEach { (id, wv) ->
            if (id != activeTabId) {
                wv.onPause()
            }
        }
    }

    private fun evictOldestIfNeeded(activeTabId: String, liteMode: Boolean) {
        val maxActive = if (liteMode) 3 else 6
        if (webViews.size < maxActive) return
        val iterator = webViews.entries.iterator()
        while (webViews.size >= maxActive && iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key != activeTabId) {
                val wv = entry.value
                iterator.remove()
                destroyWebViewInstance(wv, clearPrivacy = false)
            }
        }
    }

    private fun destroyWebViewInstance(wv: WebView, clearPrivacy: Boolean) {
        (wv.parent as? ViewGroup)?.removeView(wv)
        wv.stopLoading()
        if (clearPrivacy) {
            wv.clearHistory()
            wv.clearFormData()
            wv.clearCache(true)
        }
        wv.destroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(tab: BrowserTab, browserSettings: BrowserSettings): WebView {
        return WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFocusable = true
            isFocusableInTouchMode = true

            applySettings(this, tab, browserSettings)

            setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
                if (isDoneCounting) {
                    val displayIndex = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0
                    callbacks.onFindResults(tab.id, displayIndex, numberOfMatches)
                }
            }

            setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                if (url.isNullOrBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
                    return@DownloadListener
                }
                try {
                    val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                    val request = DownloadManager.Request(Uri.parse(url)).apply {
                        setMimeType(mimeType)
                        val cookies = CookieManager.getInstance().getCookie(url)
                        if (!cookies.isNullOrEmpty()) {
                            addRequestHeader("cookie", cookies)
                        }
                        addRequestHeader("User-Agent", userAgent)
                        setTitle(fileName)
                        setDescription("Downloading via Orbit")
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                        } else {
                            setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                        }
                    }
                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    dm.enqueue(request)
                    callbacks.onDownloadStarted(fileName)
                } catch (_: Exception) {
                    // Ignore malformed or unsupported download URIs
                }
            })

            webViewClient = object : WebViewClient() {
                private fun handleExternalUri(uri: Uri?): Boolean {
                    uri ?: return false
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    if (scheme == "http" || scheme == "https" || scheme == "about") {
                        return false
                    }
                    return try {
                        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        true
                    } catch (_: ActivityNotFoundException) {
                        true
                    }
                }

                // Required for Android 6 (API 23) where 2-arg WebResourceRequest overload is not called
                @Deprecated("Deprecated in API 24")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    return handleExternalUri(url?.let(Uri::parse))
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    return handleExternalUri(request?.url)
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    val safeUrl = url.orEmpty()
                    if (!UrlUtils.isHomePage(safeUrl)) {
                        callbacks.onPageStarted(
                            tabId = tab.id,
                            url = safeUrl,
                            canGoBack = view?.canGoBack() == true,
                            canGoForward = view?.canGoForward() == true
                        )
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    val safeUrl = url.orEmpty()
                    if (!UrlUtils.isHomePage(safeUrl)) {
                        callbacks.onPageFinished(
                            tabId = tab.id,
                            url = safeUrl,
                            title = view?.title.orEmpty(),
                            canGoBack = view?.canGoBack() == true,
                            canGoForward = view?.canGoForward() == true
                        )
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        val msg = error?.description?.toString()?.ifBlank { null }
                            ?: "Unable to load this page"
                        callbacks.onPageError(tab.id, msg)
                    }
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?
                ) {
                    if (handler != null) {
                        val reason = when (error?.primaryError) {
                            SslError.SSL_EXPIRED -> "This site's security certificate has expired."
                            SslError.SSL_IDMISMATCH -> "The security certificate does not match this domain."
                            SslError.SSL_NOTYETVALID -> "This site's security certificate is not yet valid."
                            SslError.SSL_UNTRUSTED -> "The certificate authority is not trusted."
                            else -> "This site's security certificate could not be verified."
                        }
                        callbacks.onSslError(tab.id, error?.url.orEmpty(), reason, handler)
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    callbacks.onProgressChanged(tab.id, newProgress)
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        callbacks.onTitleReceived(tab.id, title)
                    }
                }

                override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
                    callbacks.onFaviconReceived(tab.id, icon)
                }

                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (view != null && callback != null) {
                        callbacks.onShowCustomView(view, callback)
                    }
                }

                override fun onHideCustomView() {
                    callbacks.onHideCustomView()
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    if (filePathCallback == null) return false
                    val types = fileChooserParams?.acceptTypes
                        ?.filter { it.isNotBlank() }
                        ?.toTypedArray()
                        ?: arrayOf("*/*")
                    callbacks.onShowFileChooser(filePathCallback, types)
                    return true
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applySettings(
        webView: WebView,
        tab: BrowserTab,
        browserSettings: BrowserSettings
    ) {
        webView.settings.apply {
            javaScriptEnabled = browserSettings.javaScriptEnabled
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            loadsImagesAutomatically = !browserSettings.blockImages
            blockNetworkImage = browserSettings.blockImages
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }

            if (tab.isIncognito) {
                @Suppress("DEPRECATION")
                saveFormData = false
                cacheMode = WebSettings.LOAD_NO_CACHE
            } else {
                cacheMode = WebSettings.LOAD_DEFAULT
            }

            val desiredUa = if (tab.isDesktopMode) UrlUtils.DESKTOP_USER_AGENT else defaultUserAgent
            if (userAgentString != desiredUa) {
                userAgentString = desiredUa
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                isAlgorithmicDarkeningAllowed = browserSettings.forceDarkWebPages
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                forceDark = if (browserSettings.forceDarkWebPages) {
                    WebSettings.FORCE_DARK_ON
                } else {
                    WebSettings.FORCE_DARK_OFF
                }
            }
        }

        CookieManager.getInstance().setAcceptThirdPartyCookies(
            webView,
            !tab.isIncognito && !browserSettings.blockThirdPartyCookies
        )
    }
}

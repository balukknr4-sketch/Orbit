package com.example

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.ui.BrowserScreen
import com.example.ui.BrowserViewModel
import com.example.webview.WebViewCallbacks
import com.example.webview.WebViewPool

class MainActivity : ComponentActivity() {
    private val viewModel: BrowserViewModel by viewModels()

    private var pendingSslHandler: SslErrorHandler? = null
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null
    private var fullscreenViewState by mutableStateOf<View?>(null)
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pendingFileCallback?.onReceiveValue(uris.toTypedArray())
        pendingFileCallback = null
    }

    private lateinit var webViewPool: WebViewPool

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        webViewPool = WebViewPool(
            context = this,
            callbacks = object : WebViewCallbacks {
                override fun onPageStarted(
                    tabId: String,
                    url: String,
                    canGoBack: Boolean,
                    canGoForward: Boolean
                ) {
                    viewModel.onPageStarted(tabId, url, canGoBack, canGoForward)
                }

                override fun onPageFinished(
                    tabId: String,
                    url: String,
                    title: String,
                    canGoBack: Boolean,
                    canGoForward: Boolean
                ) {
                    viewModel.onPageFinished(tabId, url, title, canGoBack, canGoForward)
                }

                override fun onProgressChanged(tabId: String, progress: Int) {
                    viewModel.onProgressChanged(tabId, progress)
                }

                override fun onTitleReceived(tabId: String, title: String) {
                    viewModel.onTitleReceived(tabId, title)
                }

                override fun onFaviconReceived(tabId: String, icon: Bitmap?) {
                    viewModel.onFaviconReceived(tabId, icon)
                }

                override fun onPageError(tabId: String, errorDescription: String) {
                    viewModel.onPageError(tabId, errorDescription)
                }

                override fun onSslError(
                    tabId: String,
                    url: String,
                    errorDescription: String,
                    handler: SslErrorHandler
                ) {
                    pendingSslHandler?.cancel()
                    pendingSslHandler = handler
                    viewModel.onSslError(tabId, url, errorDescription)
                }

                override fun onFindResults(tabId: String, activeOrdinal: Int, totalMatches: Int) {
                    viewModel.onFindResults(tabId, activeOrdinal, totalMatches)
                }

                override fun onShowCustomView(
                    view: View,
                    callback: WebChromeClient.CustomViewCallback
                ) {
                    fullscreenCallback?.onCustomViewHidden()
                    fullscreenCallback = callback
                    fullscreenViewState = view
                }

                override fun onHideCustomView() {
                    fullscreenViewState = null
                    fullscreenCallback = null
                }

                override fun onShowFileChooser(
                    callback: ValueCallback<Array<Uri>>,
                    acceptTypes: Array<String>
                ) {
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = callback
                    val mimeTypes = if (acceptTypes.isEmpty()) arrayOf("*/*") else acceptTypes
                    fileChooserLauncher.launch(mimeTypes)
                }

                override fun onDownloadStarted(fileName: String) {
                    viewModel.notifyDownloadStarted(fileName)
                }
            }
        )

        handleExternalViewIntent(intent)

        setContent {
            BrowserScreen(
                viewModel = viewModel,
                webViewPool = webViewPool,
                fullscreenVideoView = fullscreenViewState,
                onExitFullscreenVideo = {
                    fullscreenCallback?.onCustomViewHidden()
                    fullscreenCallback = null
                    fullscreenViewState = null
                },
                onSslDecision = { proceed ->
                    if (proceed) {
                        pendingSslHandler?.proceed()
                    } else {
                        pendingSslHandler?.cancel()
                    }
                    pendingSslHandler = null
                    viewModel.dismissSslWarning()
                },
                onShareUrl = { title, url ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        putExtra(Intent.EXTRA_TEXT, url)
                    }
                    startActivity(Intent.createChooser(shareIntent, "Share link"))
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalViewIntent(intent)
    }

    private fun handleExternalViewIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val dataUrl = intent.dataString
            if (!dataUrl.isNullOrBlank()) {
                viewModel.openNewTab(url = dataUrl, isIncognito = false)
            }
        }
    }

    override fun onDestroy() {
        pendingSslHandler?.cancel()
        pendingSslHandler = null
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        if (::webViewPool.isInitialized) {
            webViewPool.destroyAll()
        }
        super.onDestroy()
    }
}

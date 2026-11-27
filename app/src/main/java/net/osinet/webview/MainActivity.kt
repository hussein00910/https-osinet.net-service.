package net.osinet.webview

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.webkit.DownloadListener
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.http.SslError
import android.widget.Button
import android.widget.ProgressBar

/** إعدادات الموقع. غيّر START_URL إن أردت أن يبدأ التطبيق من صفحة أخرى. */
private object SiteConfig {
    const val START_URL = "https://osinet.net/index.htm"
    const val ROOT_HOST = "osinet.net"
}

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar
    private lateinit var errorView: View

    private var lastRequestedUrl: String = SiteConfig.START_URL
    private var hasError = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        progressBar = findViewById(R.id.progressBar)
        errorView = findViewById(R.id.errorView)
        findViewById<Button>(R.id.retryButton).setOnClickListener { retry() }

        applyInsets(findViewById(R.id.root))
        setupWebView()
        registerBackHandling()

        webView.loadUrl(SiteConfig.START_URL)
    }

    // ---------------------------------------------------------------- WebView

    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true          // الموقع يحتاج JavaScript
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            loadWithOverviewMode = true
            useWideViewPort = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }

        webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                if (isInternal(uri)) return false
                openExternally(uri)
                return true
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                hasError = false
                url?.let { lastRequestedUrl = it }
                progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView, url: String?) {
                progressBar.visibility = View.GONE
                if (!hasError) showContent()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                // نعرض شاشة الخطأ فقط عند فشل الصفحة الرئيسية وليس الموارد الفرعية.
                if (request.isForMainFrame) {
                    hasError = true
                    lastRequestedUrl = request.url.toString()
                    showError()
                }
            }

            // لا نتجاوز أبدًا أخطاء شهادة SSL.
            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError
            ) {
                handler.cancel()
                hasError = true
                showError()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progressBar.progress = newProgress
            }
        }

        // التنزيلات تُفتح في المتصفح/تطبيق مناسب بدل التعامل معها داخل التطبيق.
        webView.setDownloadListener(DownloadListener { url, _, _, _, _ ->
            openExternally(Uri.parse(url))
        })
    }

    private fun isInternal(uri: Uri): Boolean {
        if (uri.scheme != "https") return false
        val host = uri.host ?: return false
        return host == SiteConfig.ROOT_HOST || host.endsWith(".${SiteConfig.ROOT_HOST}")
    }

    private fun openExternally(uri: Uri) {
        val intent = when (uri.scheme) {
            "tel" -> Intent(Intent.ACTION_DIAL, uri)
            "mailto" -> Intent(Intent.ACTION_SENDTO, uri)
            else -> Intent(Intent.ACTION_VIEW, uri)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // لا يوجد تطبيق يعالج هذا الرابط؛ نتجاهله بهدوء.
        }
    }

    // ------------------------------------------------------------ Error state

    private fun showError() {
        progressBar.visibility = View.GONE
        webView.visibility = View.INVISIBLE
        errorView.visibility = View.VISIBLE
    }

    private fun showContent() {
        errorView.visibility = View.GONE
        webView.visibility = View.VISIBLE
    }

    private fun retry() {
        errorView.visibility = View.GONE
        webView.visibility = View.VISIBLE
        webView.loadUrl(lastRequestedUrl)
    }

    // --------------------------------------------------------------- Back nav

    private fun registerBackHandling() {
        if (Build.VERSION.SDK_INT >= 33) registerBackCallback()
    }

    @android.annotation.TargetApi(33)
    private fun registerBackCallback() {
        onBackInvokedDispatcher.registerOnBackInvokedCallback(
            android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
        ) { handleBack() }
    }

    private fun handleBack() {
        if (webView.canGoBack()) webView.goBack() else finish()
    }

    @Deprecated("Used only below API 33; API 33+ uses OnBackInvokedCallback.")
    override fun onBackPressed() {
        if (Build.VERSION.SDK_INT >= 33) {
            super.onBackPressed()
        } else if (webView.canGoBack()) {
            webView.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    // ----------------------------------------------------------------- Insets

    /** مع targetSdk 35+ يرسم التطبيق خلف أشرطة النظام، فنضيف حشوة بمقدارها. */
    private fun applyInsets(root: View) {
        root.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val types = WindowInsets.Type.systemBars() or
                    WindowInsets.Type.displayCutout() or
                    WindowInsets.Type.ime()
                val bars = insets.getInsets(types)
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
            }
            insets
        }
    }

    // -------------------------------------------------------------- Lifecycle

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onPause() {
        webView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }
}

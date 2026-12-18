package ru.dolyatv.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingBackupContent: String? = null
    private var usingLocalFallback = false

    companion object {
        private const val REQUEST_FILE = 1001
        private const val REQUEST_SAVE = 1002
        private const val LIVE_URL = "https://mironskiy.github.io/tv/"
        private const val LOCAL_URL = "file:///android_asset/index.html"

        private fun isTrustedAppUrl(uri: Uri): Boolean {
            val path = uri.path.orEmpty()
            return uri.scheme == "https" &&
                uri.host == "mironskiy.github.io" &&
                (uri.port == -1 || uri.port == 443) &&
                (path == "/tv" || path.startsWith("/tv/"))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 9, 9)
        window.navigationBarColor = android.graphics.Color.rgb(8, 9, 9)
        window.decorView.systemUiVisibility = 0

        webView = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(8, 9, 9))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            settings.allowFileAccessFromFileURLs = false
            settings.allowUniversalAccessFromFileURLs = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return true
                    // Разрешаем переходы только внутри опубликованного приложения.
                    // Внешние сайты не получают доступ к AndroidStorage bridge.
                    return !isTrustedAppUrl(uri)
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true && view != null) {
                        showLocalFallback(view)
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    if (request?.isForMainFrame == true &&
                        errorResponse != null &&
                        errorResponse.statusCode >= 400 &&
                        view != null
                    ) {
                        showLocalFallback(view)
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(
                    view: WebView?,
                    callback: ValueCallback<Array<Uri>>,
                    params: FileChooserParams?
                ): Boolean {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = callback
                    val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    return try {
                        startActivityForResult(intent, REQUEST_FILE)
                        true
                    } catch (_: Exception) {
                        filePathCallback = null
                        false
                    }
                }
            }

            addJavascriptInterface(AndroidStorageBridge(), "AndroidStorage")
        }

        setContentView(webView)
        // Основной интерфейс берётся с GitHub Pages: изменения сайта доступны
        // без пересборки APK. При отсутствии сети используем встроенную копию.
        webView.loadUrl(LIVE_URL)
    }

    private fun showLocalFallback(view: WebView) {
        if (usingLocalFallback) return
        usingLocalFallback = true
        view.loadUrl(LOCAL_URL)
        Toast.makeText(this, "Нет связи. Открыта встроенная версия приложения.", Toast.LENGTH_LONG).show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_FILE) {
            val callback = filePathCallback
            filePathCallback = null
            callback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
            return
        }
        if (requestCode == REQUEST_SAVE) {
            val content = pendingBackupContent
            pendingBackupContent = null
            if (resultCode == RESULT_OK && data?.data != null && content != null) {
                try {
                    contentResolver.openOutputStream(data.data!!)?.use {
                        it.write(content.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(this, "Резервная копия сохранена", Toast.LENGTH_LONG).show()
                } catch (_: Exception) {
                    Toast.makeText(this, "Не удалось сохранить файл", Toast.LENGTH_LONG).show()
                }
            }
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    private inner class AndroidStorageBridge {
        @JavascriptInterface
        fun getItem(key: String): String? =
            getSharedPreferences(SalesData.PREFS, MODE_PRIVATE).getString(key, null)

        @JavascriptInterface
        fun setItem(key: String, value: String) {
            if (key == SalesData.KEY) {
                try {
                    val data = JSONObject(value)
                    if (!SalesData.valid(data)) return
                    SalesData.save(this@MainActivity, data)
                } catch (_: Exception) {
                    return
                }
            } else {
                getSharedPreferences(SalesData.PREFS, MODE_PRIVATE)
                    .edit().putString(key, value).apply()
            }
        }

        @JavascriptInterface
        fun saveBackup(name: String, content: String) {
            runOnUiThread {
                pendingBackupContent = content
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    putExtra(Intent.EXTRA_TITLE, name)
                }
                try {
                    startActivityForResult(intent, REQUEST_SAVE)
                } catch (_: Exception) {
                    pendingBackupContent = null
                    Toast.makeText(
                        this@MainActivity,
                        "Не удалось открыть сохранение файла",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        @JavascriptInterface
        fun copyText(content: String) {
            runOnUiThread {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Доля ТВ", content))
                Toast.makeText(this@MainActivity, "Скопировано", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

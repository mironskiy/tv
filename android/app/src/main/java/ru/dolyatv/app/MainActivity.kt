package ru.dolyatv.app

import android.app.Activity
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var webView: WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 9, 9)
        window.navigationBarColor = android.graphics.Color.rgb(8, 9, 9)
        window.decorView.systemUiVisibility = 0

        webView = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(8, 9, 9))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            webViewClient = WebViewClient()
            addJavascriptInterface(AndroidStorageBridge(), "AndroidStorage")
        }
        setContentView(webView)
        webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    private inner class AndroidStorageBridge {
        @JavascriptInterface
        fun getItem(key: String): String? {
            return getSharedPreferences(SalesData.PREFS, MODE_PRIVATE).getString(key, null)
        }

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
    }
}
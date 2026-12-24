package cz.plyn.app

import android.app.Activity
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var web: WebView

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        // Jen přibalená stránka; odkazy ven se neotevírají.
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
        }
        web.addJavascriptInterface(Bridge(), "Android")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
        Updater.listener = { text ->
            runOnUiThread { web.evaluateJavascript("window.status_ && status_(" + JSONObject.quote(text) + ")", null) }
        }
    }

    override fun onDestroy() {
        Updater.listener = null
        web.destroy()
        super.onDestroy()
    }

    private inner class Bridge {
        @JavascriptInterface fun version(): String = BuildConfig.VERSION_NAME
        @JavascriptInterface fun update() = Updater.run(applicationContext)
    }
}

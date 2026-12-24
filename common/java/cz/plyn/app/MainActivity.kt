package cz.plyn.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast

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
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    private inner class Bridge {
        @JavascriptInterface fun version(): String = BuildConfig.VERSION_NAME

        // Repozitář může být neveřejný, proto se vydání otevírá v prohlížeči s přihlášením.
        @JavascriptInterface fun update() = runOnUiThread {
            val url = "https://github.com/${BuildConfig.REPO}/releases/latest"
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this@MainActivity, "Není k dispozici prohlížeč.", Toast.LENGTH_LONG).show()
            }
        }
    }
}

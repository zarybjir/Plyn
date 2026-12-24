package cz.plyn.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

private const val NOMSYS_WEB = "https://nomsys.czgs.cz/en/login"
private const val NOMSYS_API = "https://nomsys-api.czgs.cz"
private const val CAMS_PORTAL = "https://portal.cams.net4gas.cz/"
private const val CAMS_CAPACITY = CAMS_PORTAL + "usy-cams-capacityg01/10700000000000000000000000000010/"
private const val CAMS_CCM = CAMS_PORTAL + "usy-camsg01-ccm/10300000000000000000000000000010/"

/** Appka pouze čte: NomSys jen metodou GET, z CAMS jen tyto příkazy. */
private val CAMS_READ = mapOf(
    "company/getBasicInfo" to CAMS_CCM,
    "capacityRequest/initCreate" to CAMS_CAPACITY,
    "capacityRequest/list" to CAMS_CAPACITY,
)

class MainActivity : Activity() {
    private lateinit var ui: WebView
    private lateinit var login: LinearLayout
    private val sites = HashMap<String, WebView>()
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // Přihlášení z minulého spuštění se nepřenáší.
        CookieManager.getInstance().removeAllCookies(null)
        WebStorage.getInstance().deleteAllData()

        ui = newWebView()
        ui.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
        }
        ui.addJavascriptInterface(Bridge(), "Android")
        login = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            visibility = View.GONE
            addView(Button(context).apply {
                text = "Zpět do appky"
                setOnClickListener { closeLogin() }
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        val root = FrameLayout(this)
        root.addView(ui)
        root.addView(login, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)
        ui.loadUrl("file:///android_asset/index.html")
        Updater.listener = { text -> js("window.status_ && status_(" + JSONObject.quote(text) + ")") }
    }

    private fun newWebView(): WebView = WebView(this).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
    }

    /** Originální web daného systému. Nemá žádný přístup k funkcím appky. */
    private fun site(system: String): WebView = sites.getOrPut(system) {
        newWebView().apply {
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                    request.url.scheme != "https"
            }
            loadUrl(if (system == "nomsys") NOMSYS_WEB else CAMS_PORTAL)
        }
    }

    private fun showLogin(system: String) {
        val view = site(system)
        if (login.childCount > 1) login.removeViewAt(1)
        login.addView(view, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        login.visibility = View.VISIBLE
    }

    private fun closeLogin() {
        login.visibility = View.GONE
        js("window.returned && returned()")
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (login.visibility != View.VISIBLE) {
            @Suppress("DEPRECATION")
            super.onBackPressed()
            return
        }
        val view = login.getChildAt(1) as? WebView
        if (view != null && view.canGoBack()) view.goBack() else closeLogin()
    }

    private fun js(code: String) = main.post { ui.evaluateJavascript(code, null) }

    private fun reply(id: Int, ok: Boolean, text: String) {
        js("reply($id,$ok," + JSONObject.quote(text) + ")")
    }

    private fun nomsysRequest(method: String, path: String): Pair<Int, String> {
        val cookies = CookieManager.getInstance()
        val c = URL(NOMSYS_API + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 20_000
        c.readTimeout = 60_000
        c.instanceFollowRedirects = false
        c.setRequestProperty("Accept", "application/json")
        c.setRequestProperty("Origin", "https://nomsys.czgs.cz")
        cookies.getCookie(NOMSYS_API)?.let { c.setRequestProperty("Cookie", it) }
        if (method == "POST") {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write("{}".toByteArray()) }
        }
        val status = c.responseCode
        c.headerFields.filterKeys { it.equals("Set-Cookie", ignoreCase = true) }.values.flatten()
            .forEach { cookies.setCookie(NOMSYS_API, it) }
        val stream = if (status < 400) c.inputStream else c.errorStream
        return status to (stream?.bufferedReader()?.use { it.readText() } ?: "")
    }

    private fun nomsysGet(id: Int, path: String) = thread {
        try {
            var (status, body) = nomsysRequest("GET", path)
            if (status == 401 && nomsysRequest("POST", "/refresh").first < 300) {
                val again = nomsysRequest("GET", path)
                status = again.first
                body = again.second
            }
            when {
                status == 401 -> reply(id, false, "Nejste přihlášen do NomSys.")
                status >= 300 -> reply(id, false, "NomSys odpověděl chybou $status. " + body.take(300))
                else -> reply(id, true, body)
            }
        } catch (e: Exception) {
            reply(id, false, "NomSys není dostupný: ${e.message}")
        }
    }

    private fun camsGet(id: Int, command: String, args: String) {
        val base = CAMS_READ[command] ?: return reply(id, false, "Nepovolený příkaz.")
        val view = sites["cams"]
        if (view == null || view.url?.startsWith(CAMS_PORTAL) != true) {
            return reply(id, false, "Nejste přihlášen do CAMS.")
        }
        val dto = JSONObject(args)
        if (command == "company/getBasicInfo") {
            val cookie = CookieManager.getInstance().getCookie(CAMS_PORTAL)
                ?.split(";")?.map { it.trim() }?.firstOrNull { it.startsWith("organization=") }
            if (cookie != null) dto.put("id", cookie.substringAfter("="))
        }
        val key = "__plyn$id"
        view.evaluateJavascript(
            """(async()=>{try{const l=await Uu5Loader.import("uu_plus4u5g01");
            const r=await l.Common.Calls.call("get",${JSONObject.quote(base + command)},$dto);
            window.$key=JSON.stringify({ok:true,data:r.data})}
            catch(e){const m=[e.dtoOut,e.data,e.response&&e.response.data].map(x=>x&&x.uuAppErrorMap).find(x=>x);
            window.$key=JSON.stringify({ok:false,text:m?Object.keys(m).join("; "):String(e.message||"neznámá chyba")})}})()""",
            null,
        )
        poll(view, id, key, 120)
    }

    private fun poll(view: WebView, id: Int, key: String, tries: Int) {
        main.postDelayed({
            view.evaluateJavascript("window.$key||null") { raw ->
                val value = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull()
                when {
                    value != null -> {
                        view.evaluateJavascript("delete window.$key", null)
                        val result = JSONObject(value)
                        if (result.getBoolean("ok")) reply(id, true, result.opt("data").toString())
                        else reply(id, false, "CAMS: " + result.optString("text"))
                    }
                    tries > 0 -> poll(view, id, key, tries - 1)
                    else -> reply(id, false, "CAMS neodpověděl.")
                }
            }
        }, 500)
    }

    override fun onDestroy() {
        Updater.listener = null
        main.removeCallbacksAndMessages(null)
        ui.destroy()
        sites.values.forEach { it.destroy() }
        super.onDestroy()
    }

    private inner class Bridge {
        @JavascriptInterface fun version(): String = BuildConfig.VERSION_NAME
        @JavascriptInterface fun update() = Updater.run(applicationContext)
        @JavascriptInterface fun login(system: String) { main.post { showLogin(system) } }
        @JavascriptInterface fun nomsys(id: Int, path: String) { nomsysGet(id, path) }
        @JavascriptInterface fun cams(id: Int, command: String, args: String) { main.post { camsGet(id, command, args) } }
        @JavascriptInterface fun logout() {
            main.post {
                nomsysLogout()
                sites.values.forEach { it.destroy() }
                sites.clear()
                if (login.childCount > 1) login.removeViewAt(1)
                WebStorage.getInstance().deleteAllData()
            }
        }
    }

    private fun nomsysLogout() = thread {
        runCatching { nomsysRequest("GET", "/logout") }
        main.post { CookieManager.getInstance().removeAllCookies(null) }
    }
}

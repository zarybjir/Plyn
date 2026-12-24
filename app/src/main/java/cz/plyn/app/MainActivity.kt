package cz.plyn.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.Toast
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

private const val CODE_INPUT = "[...document.querySelectorAll('input')].find(i=>i.offsetParent&&" +
    "['text','tel','number'].includes(i.type)&&i.id!=='userNameInput')"
private const val PAGE_STATE = "(()=>{const e=document.getElementById('errorText');if(e&&e.textContent.trim())return 'error';" +
    "const p=document.getElementById('passwordInput');if(p&&p.offsetParent)return 'password';" +
    "return $CODE_INPUT?'code':''})()"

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

    private var camsRun = 0

    private fun field(hint: String, type: Int, autofill: String) = EditText(this).apply {
        this.hint = hint
        inputType = type
        setAutofillHints(autofill)
    }

    private fun ask(title: String, fields: List<EditText>, ok: () -> Unit, web: (() -> Unit)? = null) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 16, 48, 0)
            fields.forEach { addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)) }
        }
        val dialog = AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton("Přihlásit") { _, _ -> ok() }
            .setNegativeButton("Zrušit") { _, _ -> camsRun++ }
        if (web != null) dialog.setNeutralButton("Přes web") { _, _ -> web() }
        dialog.setCancelable(false).show()
    }

    private fun status(text: String, error: Boolean = false) =
        js("window.say && say(" + JSONObject.quote(text) + ",$error)")

    /** Jméno a heslo se nikam neukládají, jen se odešlou přihlašované službě. */
    private fun startLogin(system: String) {
        val name = field("Uživatelské jméno", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, View.AUTOFILL_HINT_USERNAME)
        val pass = field("Heslo", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, View.AUTOFILL_HINT_PASSWORD)
        ask(if (system == "nomsys") "NomSys" else "CAMS", listOf(name, pass), {
            val user = name.text.toString().trim()
            val secret = pass.text.toString()
            pass.text.clear()
            status("Přihlašování…")
            if (system == "nomsys") nomsysLogin(user, secret) else camsLogin(user, secret)
        }, { showLogin(system) })
    }

    private fun nomsysLogin(user: String, secret: String) = thread {
        try {
            val body = JSONObject().put("username", user).put("password", secret).toString()
            val status = nomsysRequest("POST", "/login", body).first
            if (status < 300) status("Přihlášeno.")
            else status("Přihlášení do NomSys se nepodařilo (chyba $status).", true)
        } catch (e: Exception) {
            status("NomSys není dostupný: ${e.message}", true)
        }
    }

    /**
     * Vyplní přihlašovací stránku NET4GAS na pozadí. Údaje se vkládají jen na adfs.net4gas.cz.
     * Když stránka vypadá jinak, než se čeká, zobrazí se a přihlášení se dokončí ručně.
     */
    private fun camsLogin(user: String, secret: String) {
        sites.remove("cams")?.destroy()
        if (login.childCount > 1) login.removeViewAt(1)
        val view = site("cams")
        val run = ++camsRun
        var password: String? = secret
        var codeAsked = false
        var idle = 0

        fun step() {
            if (run != camsRun || sites["cams"] !== view) return
            val url = Uri.parse(view.url ?: "")
            val adfs = url.scheme == "https" && url.host == "adfs.net4gas.cz"
            if (password == null && url.scheme == "https" && url.host == "portal.cams.net4gas.cz") {
                if (login.visibility == View.VISIBLE) closeLogin()
                status("Přihlášeno.")
                return
            }
            idle++
            if (idle == 30 && login.visibility != View.VISIBLE) {
                Toast.makeText(this, "Dokončete přihlášení na stránce NET4GAS.", Toast.LENGTH_LONG).show()
                showLogin("cams")
            }
            if (idle > 600) return
            val next = { main.postDelayed({ step() }, 700); Unit }
            if (!adfs || login.visibility == View.VISIBLE && password == null) return next()
            view.evaluateJavascript(PAGE_STATE) { raw ->
                when (runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull()) {
                    "password" -> {
                        val value = password
                        if (value != null) {
                            password = null
                            idle = 0
                            view.evaluateJavascript(
                                "document.getElementById('userNameInput').value=" + JSONObject.quote(user) +
                                    ";document.getElementById('passwordInput').value=" + JSONObject.quote(value) +
                                    ";document.getElementById('submitButton').click()", null)
                        }
                    }
                    "error" -> if (password == null) {
                        status("CAMS přihlášení odmítl. Zkontrolujte jméno, heslo nebo kód.", true)
                        return@evaluateJavascript
                    }
                    "code" -> if (!codeAsked) {
                        codeAsked = true
                        val code = field("Kód z autentizační aplikace", InputType.TYPE_CLASS_NUMBER, "smsOTPCode")
                        ask("Druhý faktor", listOf(code), {
                            idle = 0
                            view.evaluateJavascript(
                                "(()=>{const i=$CODE_INPUT;if(!i)return;i.value=" + JSONObject.quote(code.text.toString().trim()) +
                                    ";i.dispatchEvent(new Event('input',{bubbles:true}));const f=i.form;" +
                                    "const b=f&&f.querySelector('[type=submit],#submitButton');b?b.click():f&&f.submit()})()", null)
                        }, { showLogin("cams") })
                    }
                }
                next()
            }
        }
        step()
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

    private fun nomsysRequest(method: String, path: String, payload: String = "{}"): Pair<Int, String> {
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
            c.outputStream.use { it.write(payload.toByteArray()) }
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
        @JavascriptInterface fun login(system: String) { main.post { startLogin(system) } }
        @JavascriptInterface fun nomsys(id: Int, path: String) { nomsysGet(id, path) }
        @JavascriptInterface fun cams(id: Int, command: String, args: String) { main.post { camsGet(id, command, args) } }
        @JavascriptInterface fun logout() {
            main.post {
                camsRun++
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

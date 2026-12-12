package com.sayit.world

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader
import java.util.Locale
import org.json.JSONObject

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var webView: WebView
    private lateinit var root: FrameLayout
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    private var pendingSave: String? = null

    /** Save a progress backup (XML) wherever the person chooses: no storage permission needed. */
    private val saveDoc = registerForActivityResult(ActivityResultContracts.CreateDocument("text/xml")) { uri: Uri? ->
        val text = pendingSave; pendingSave = null
        var ok = false
        if (uri != null && text != null) {
            try { contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }; ok = true } catch (_: Exception) {}
        }
        webView.evaluateJavascript("window.padamFileSaved&&window.padamFileSaved(${if (ok) "true" else if (uri == null) "null" else "false"})", null)
    }

    /** Pick a backup file to restore. */
    private val openDoc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val text = try { contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } } catch (_: Exception) { null }
        webView.evaluateJavascript("window.padamFileOpened&&window.padamFileOpened(${JSONObject.quote(text ?: "")})", null)
    }

    /** Language tags like "hi-IN" or "zh-CN" from the page. */
    private fun localeOf(tag: String): Locale = Locale.forLanguageTag(tag)

    /* Other voice apps on the phone (e.g. eSpeak NG or SM Myanmar TTS), used when the default one
       has no voice for a language, such as Burmese on Pixel phones. */
    private val extra = java.util.concurrent.ConcurrentHashMap<String, TextToSpeech>()
    private val extraReady: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    private val langSet = HashMap<TextToSpeech, String>()

    private fun loadOtherEngines() {
        val main = tts ?: return
        val def = try { main.defaultEngine } catch (_: Exception) { null }
        for (e in try { main.engines } catch (_: Exception) { emptyList() }) {
            if (e.name == def || extra.containsKey(e.name)) continue
            extra[e.name] = TextToSpeech(this, { st ->
                if (st == TextToSpeech.SUCCESS) {
                    extraReady.add(e.name)
                    runOnUiThread { if (::webView.isInitialized) webView.evaluateJavascript("window.padamRecheck&&window.padamRecheck()", null) }
                }
            }, e.name)
        }
    }

    private fun canSpeak(engine: TextToSpeech, tag: String): Locale? {
        val loc = localeOf(tag)
        for (c in listOf(loc, Locale.forLanguageTag(loc.language))) {
            val r = try { engine.isLanguageAvailable(c) } catch (_: Exception) { TextToSpeech.LANG_NOT_SUPPORTED }
            if (r >= TextToSpeech.LANG_AVAILABLE) return c
        }
        return null
    }

    /** The default voice app if it has the language, otherwise the first other voice app that does. */
    private fun pick(tag: String): Pair<TextToSpeech, Locale>? {
        tts?.let { if (ttsReady) canSpeak(it, tag)?.let { l -> return Pair(it, l) } }
        for ((name, e) in extra) if (name in extraReady) canSpeak(e, tag)?.let { l -> return Pair(e, l) }
        return null
    }

    private fun useLanguage(engine: TextToSpeech, loc: Locale, tag: String): Boolean {
        if (langSet[engine] != tag) {
            val r = engine.setLanguage(loc)
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return false
            langSet[engine] = tag
        }
        return true
    }

    /** Called from the page's JavaScript as AndroidTTS.* */
    inner class TtsBridge {
        @JavascriptInterface
        fun speak(text: String, rate: Float, lang: String) {
            runOnUiThread {
                val (engine, loc) = pick(lang) ?: return@runOnUiThread
                if (!useLanguage(engine, loc, lang)) return@runOnUiThread
                (listOfNotNull(tts) + extra.values).forEach { if (it !== engine) try { it.stop() } catch (_: Exception) {} }
                engine.setSpeechRate(rate.coerceIn(0.3f, 2.0f))
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sayit")
            }
        }

        /** True if any voice app on this phone can speak the language. */
        @JavascriptInterface
        fun isReady(lang: String): Boolean = pick(lang) != null

        /** Opens the system screen that downloads voices. */
        @JavascriptInterface
        fun installVoice(lang: String) {
            runOnUiThread {
                try {
                    startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                } catch (e: Exception) {
                    try { startActivity(Intent("com.android.settings.TTS_SETTINGS")) } catch (_: Exception) {}
                }
            }
        }

        /** Export: ask where to save the XML backup. */
        @JavascriptInterface
        fun saveFile(name: String, text: String) {
            runOnUiThread { pendingSave = text; try { saveDoc.launch(name) } catch (_: Exception) { pendingSave = null } }
        }

        /** Restore: let the person pick a backup file. */
        @JavascriptInterface
        fun openFile() {
            runOnUiThread { try { openDoc.launch(arrayOf("text/xml", "application/xml", "text/plain", "*/*")) } catch (_: Exception) {} }
        }

        /** Colors the status bar and navigation bar to match the language's flag. */
        @JavascriptInterface
        fun setBarColor(hex: String) {
            runOnUiThread {
                try {
                    val c = Color.parseColor(hex)
                    root.setBackgroundColor(c)
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = c
                    // Dark icons on light colors (grey splash, white flags), white icons otherwise.
                    val lum = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255
                    WindowCompat.getInsetsController(window, root).apply {
                        isAppearanceLightStatusBars = lum > 0.6
                        isAppearanceLightNavigationBars = lum > 0.6
                    }
                } catch (_: Exception) {}
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        // Serves the files in app/src/main/assets at a local https address, fully offline.
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true   // keeps your saved progress
        webView.addJavascriptInterface(TtsBridge(), "AndroidTTS")
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)
        }

        // The app draws its own space for the status bar and navigation bar, so the
        // header never hides behind them (needed on Android 15+, works on Android 8+).
        val start = ContextCompat.getColor(this, R.color.page_bg)   // same as the splash screen, light or dark
        val lightStart = (0.299 * Color.red(start) + 0.587 * Color.green(start) + 0.114 * Color.blue(start)) / 255 > 0.6
        root = FrameLayout(this)
        root.setBackgroundColor(start)
        root.addView(webView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(root)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = start
        }
        WindowCompat.getInsetsController(window, root).apply {
            isAppearanceLightStatusBars = lightStart       // dark icons on the light splash, light icons in dark mode
            isAppearanceLightNavigationBars = lightStart
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            WindowInsetsCompat.CONSUMED
        }
        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) loadOtherEngines()
    }

    override fun onResume() {
        super.onResume()
        langSet.clear()    // re-check the voice after the person installs one
        if (ttsReady) loadOtherEngines()   // pick up a voice app installed while Padam was open
        if (::webView.isInitialized) webView.evaluateJavascript("window.padamRecheck&&window.padamRecheck()", null)
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        extra.values.forEach { try { it.shutdown() } catch (_: Exception) {} }
        webView.destroy()
        super.onDestroy()
    }
}

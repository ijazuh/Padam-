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
    private var currentLang = ""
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

    private fun useLanguage(tag: String): Boolean {
        val engine = tts ?: return false
        if (tag != currentLang) {
            val r = engine.setLanguage(localeOf(tag))
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return false
            currentLang = tag
        }
        return true
    }

    /** Called from the page's JavaScript as AndroidTTS.* */
    inner class TtsBridge {
        @JavascriptInterface
        fun speak(text: String, rate: Float, lang: String) {
            val engine = tts ?: return
            if (!ttsReady) return
            runOnUiThread {
                if (!useLanguage(lang)) return@runOnUiThread
                engine.setSpeechRate(rate.coerceIn(0.3f, 2.0f))
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sayit")
            }
        }

        /** True if this phone can speak the language. */
        @JavascriptInterface
        fun isReady(lang: String): Boolean {
            val engine = tts ?: return false
            if (!ttsReady) return false
            val r = engine.isLanguageAvailable(localeOf(lang))
            return r >= TextToSpeech.LANG_AVAILABLE
        }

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
    }

    override fun onResume() {
        super.onResume()
        currentLang = ""   // re-check the voice after the person installs one
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        webView.destroy()
        super.onDestroy()
    }
}

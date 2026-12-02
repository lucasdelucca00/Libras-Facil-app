package br.edu.librasfacil.finalapp.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONObject
import org.json.JSONTokener

data class AvatarState(val ready: Boolean = false, val phase: String = "loading", val message: String = "Carregando avatar 3D…")

/** Owns the WebView. Only the local document is evaluated; no native bridge is exposed to remote iframes. */
class VLibrasPlayer(private val context: Context, private val host: FrameLayout, private val onState: (AvatarState) -> Unit) {
    private var web: WebView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var released = false
    private var documentReady = false
    private var lastGloss: String? = null
    private var speed = 1.0
    private var generation = 0
    private var lastState: AvatarState? = null
    private var resumed = true

    @SuppressLint("SetJavaScriptEnabled")
    fun load() {
        if (released) return
        generation++
        val current = generation
        handler.removeCallbacksAndMessages(null)
        documentReady = false
        lastState = null
        web?.let { host.removeView(it); it.stopLoading(); it.destroy() }
        publish(AvatarState())
        val view = WebView(context)
        web = view
        view.setBackgroundColor(Color.TRANSPARENT)
        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onJsAlert(view: WebView, url: String?, message: String?, result: android.webkit.JsResult): Boolean {
                result.confirm()
                publish(AvatarState(false, "error", "O player não conseguiu iniciar. Verifique o suporte a WebGL e recarregue."))
                return true
            }
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = request.isForMainFrame
            override fun onPageFinished(view: WebView, url: String?) {
                if (released || generation != current) return
                documentReady = true
                view.evaluateJavascript("window.setAvatarSpeed && setAvatarSpeed($speed)", null)
                lastGloss?.let(::play)
                poll(current)
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) publish(AvatarState(false, "error", "Não foi possível carregar a área do avatar."))
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                generation++
                handler.removeCallbacksAndMessages(null)
                documentReady = false
                host.removeView(view)
                view.destroy()
                web = null
                publish(AvatarState(false, "error", "O renderizador do avatar foi encerrado. Toque em recarregar."))
                return true
            }
        }
        host.addView(view, FrameLayout.LayoutParams(-1, -1))
        val script = context.assets.open("player.js").bufferedReader().use { it.readText() }
        val html = context.assets.open("avatar.html").bufferedReader().use { it.readText() }.replace("/* PLAYER_SCRIPT */", script)
        view.loadDataWithBaseURL("https://app.librasfacil.invalid/", html, "text/html", "UTF-8", null)
    }

    private fun poll(current: Int) {
        if (released || !resumed || current != generation || !documentReady) return
        web?.evaluateJavascript("window.avatarState ? JSON.stringify(window.avatarState) : null") { raw ->
            if (released || current != generation) return@evaluateJavascript
            runCatching {
                val value = JSONTokener(raw).nextValue() as? String ?: return@runCatching
                val state = JSONObject(value)
                publish(AvatarState(state.optBoolean("ready"), state.optString("phase"), state.optString("message")))
            }
            handler.postDelayed({ poll(current) }, 500)
        }
    }

    private fun publish(state: AvatarState) { if (state != lastState) { lastState = state; onState(state) } }
    fun play(gloss: String) {
        lastGloss = gloss
        if (documentReady) web?.evaluateJavascript("window.playGloss && playGloss(${JSONObject.quote(gloss)})", null)
    }
    fun stop() { lastGloss = null; if (documentReady) web?.evaluateJavascript("window.stopGloss && stopGloss()", null) }
    fun setSpeed(value: Double) { speed = value; if (documentReady) web?.evaluateJavascript("window.setAvatarSpeed && setAvatarSpeed($value)", null) }
    fun pause() { resumed = false; handler.removeCallbacksAndMessages(null); web?.onPause() }
    fun resume() { if (!resumed) { resumed = true; web?.onResume(); poll(generation) } }
    fun release() {
        released = true; generation++
        handler.removeCallbacksAndMessages(null)
        web?.let { host.removeView(it); it.stopLoading(); it.destroy() }
        web = null
    }
}

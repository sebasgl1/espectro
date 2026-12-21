package io.github.sebasgl1.espectro

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.io.ByteArrayInputStream
import java.io.IOException

/** Muestra el juego (index.html, incluido en la app) a pantalla completa y sin internet. */
class MainActivity : Activity() {
    lateinit var web: WebView
        private set

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // que no se apague en plena discusión
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) WebView.setWebContentsDebuggingEnabled(true)

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true // nombres, fantasmas y partida guardada
            settings.mediaPlaybackRequiresUserGesture = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.textZoom = 100
            settings.setSupportZoom(false) // varios dedos mueven fantasmas, no hacen zoom
            overScrollMode = View.OVER_SCROLL_NEVER
            addJavascriptInterface(Nativo(), "Nativo")
            webViewClient = Cliente()
        }
        val marco = FrameLayout(this)
        marco.setBackgroundColor(Color.WHITE)
        marco.addView(web, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(marco)

        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
            // Deja libre la cámara de la pantalla y el teclado
            marco.setOnApplyWindowInsetsListener { v, insets ->
                val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(i.left, i.top, i.right, i.bottom)
                WindowInsets.CONSUMED
            }
        }
        web.loadUrl("https://$SITIO/index.html")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) pantallaCompleta()
    }

    @Suppress("DEPRECATION")
    private fun pantallaCompleta() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.apply {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        }
    }

    /** Atrás: el juego decide (cerrar una ventana, preguntar si salen, volver al inicio). Si no hay nada que cerrar, sale. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        web.evaluateJavascript("!!(window.atras&&atras())") { if (it != "true") finish() }
    }

    override fun onPause() { super.onPause(); web.onPause() }
    override fun onResume() { super.onResume(); web.onResume() }
    override fun onDestroy() { web.destroy(); super.onDestroy() }

    inner class Nativo {
        @JavascriptInterface
        fun copiar(texto: String) = runOnUiThread {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Espectro", texto))
        }
    }

    /** Entrega los archivos incluidos en la app; nada sale a internet. */
    private inner class Cliente : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
            val nombre = request.url.lastPathSegment.orEmpty()
            val tipo = when (nombre.substringAfterLast('.')) {
                "html" -> "text/html"
                "css" -> "text/css"
                "woff2" -> "font/woff2"
                else -> null
            }
            if (request.url.host == SITIO && tipo != null) try {
                return WebResourceResponse(tipo, "utf-8", assets.open(nombre))
            } catch (_: IOException) {
            }
            return WebResourceResponse("text/plain", "utf-8", 404, "No existe", emptyMap(), ByteArrayInputStream(ByteArray(0)))
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = request.url.host != SITIO

        // Si Android cierra el motor web por falta de memoria, se abre de nuevo (la partida queda guardada)
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean { recreate(); return true }
    }

    private companion object {
        /** Dominio que Google reserva para archivos incluidos en apps. */
        const val SITIO = "appassets.androidplatform.net"
    }
}

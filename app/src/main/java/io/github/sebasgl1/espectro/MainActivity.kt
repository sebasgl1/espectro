package io.github.sebasgl1.espectro

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.Executors

/** Muestra el juego (index.html, incluido en la app) a pantalla completa y sin internet. */
class MainActivity : Activity() {
    lateinit var web: WebView
        private set
    private lateinit var marco: FrameLayout
    private lateinit var actualizador: Actualizador
    private val fondo = Executors.newSingleThreadExecutor()
    private var nueva: Version? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // que no se apague en plena discusión
        val pruebas = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (pruebas) WebView.setWebContentsDebuggingEnabled(true)
        actualizador = Actualizador(applicationContext, intent.getStringExtra("servidor")?.takeIf { pruebas } ?: Actualizador.SERVIDOR)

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
        marco = FrameLayout(this)
        pintaFondo(ajustes.getBoolean("oscuro", celularOscuro())) // como quedó la última vez, para abrir sin destello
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

    private val ajustes get() = getSharedPreferences("ajustes", MODE_PRIVATE)

    private fun celularOscuro() =
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    /** Fondo detrás del juego: se ve al abrir y junto a la cámara. Igual a --paper en index.html. */
    private fun pintaFondo(oscuro: Boolean) {
        val color = if (oscuro) Color.rgb(0x19, 0x10, 0x27) else Color.WHITE
        marco.setBackgroundColor(color)
        web.setBackgroundColor(color)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        web.evaluateJavascript("window.cambioTema&&cambioTema()", null)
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
    override fun onDestroy() { fondo.shutdown(); web.destroy(); super.onDestroy() }

    /** Le cuenta al juego en qué va la actualización (función actualiza de index.html). */
    private fun avisa(estado: String, vararg datos: Pair<String, Any>) = runOnUiThread {
        if (!isDestroyed) web.evaluateJavascript("window.actualiza&&actualiza(${JSONObject.quote(estado)},${JSONObject(mapOf(*datos))})", null)
    }

    private fun enFondo(tarea: () -> Unit) = fondo.execute {
        try { tarea() } catch (e: Exception) { avisa("error", "motivo" to if (e is java.net.UnknownHostException || e is java.net.ConnectException) "¿Hay internet?" else "Motivo: ${e.message}.") }
    }

    inner class Nativo {
        @JavascriptInterface
        fun version(): String = actualizador.nombreActual

        /** ¿El celular está en modo oscuro? */
        @JavascriptInterface
        fun oscuro(): Boolean = celularOscuro()

        /** El juego avisa con qué tema quedó. */
        @JavascriptInterface
        fun tema(oscuro: Boolean) = runOnUiThread {
            ajustes.edit().putBoolean("oscuro", oscuro).apply()
            pintaFondo(oscuro)
        }

        @JavascriptInterface
        fun buscar() = enFondo {
            nueva = actualizador.buscar()
            nueva?.let { avisa("hay", "nombre" to it.nombre, "notas" to it.notas, "kb" to it.tamano / 1024) } ?: avisa("aldia")
        }

        @JavascriptInterface
        fun actualizar() {
            if (!packageManager.canRequestPackageInstalls()) return avisa("permiso")
            enFondo {
                val v = nueva ?: return@enFondo avisa("aldia")
                var antes = -1
                val apk = actualizador.descargar(v) { if (it != antes) { antes = it; avisa("bajando", "avance" to it) } }
                avisa("instalando")
                actualizador.instalar(apk, confirmar = { startActivity(it) }, falla = { if (it == null) avisa("cancelada") else avisa("error", "motivo" to "Motivo: $it.") })
            }
        }

        @JavascriptInterface
        fun darPermiso() = runOnUiThread {
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
        }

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

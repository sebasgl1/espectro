package io.github.sebasgl1.espectro

import android.content.Intent
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** El juego dentro de la app, en un celular de verdad o virtual. */
@RunWith(AndroidJUnit4::class)
class JuegoTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private lateinit var app: MainActivity

    private fun js(codigo: String): String {
        var r = "sin respuesta"
        val listo = CountDownLatch(1)
        app.runOnUiThread { app.web.evaluateJavascript(codigo) { r = it; listo.countDown() } }
        listo.await(10, TimeUnit.SECONDS)
        return r
    }

    private fun espera(condicion: String) {
        val fin = SystemClock.uptimeMillis() + 30_000
        while (js("!!($condicion)") != "true") {
            check(SystemClock.uptimeMillis() < fin) { "No se cumplió: $condicion\n${estado()}" }
            SystemClock.sleep(150)
        }
    }

    /** Lo que hace falta para entender una falla: quién tiene el control de la pantalla y qué vieron los dedos. */
    private fun estado(): String {
        val ventana = inst.uiAutomation.executeShellCommand("dumpsys window").let { fd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().readLines().filter { "mCurrentFocus" in it }.joinToString { it.trim() }
        }
        return "foco=${app.hasWindowFocus()} $ventana\n" +
            "fase=" + js("JSON.stringify([JSON.parse(localStorage.getItem('espectro-partida')||'{}')].map(s=>[s.fase,s.pos])[0])") +
            "\ndedos=" + js("(window.dedos||[]).join(' ')")
    }

    @Before fun abrir() {
        app = inst.startActivitySync(Intent(inst.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        espera("document.readyState==='complete'&&document.querySelectorAll('.ficha').length>0")
        val fin = SystemClock.uptimeMillis() + 20_000
        while (!app.hasWindowFocus() && SystemClock.uptimeMillis() < fin) SystemClock.sleep(100)
        js("window.dedos=[];let n=0;for(const t of['pointerdown','pointermove','pointerup','pointercancel'])addEventListener(t,e=>{if(t!=='pointermove'||n++%6===0)dedos.push(t.slice(7)+e.pointerId+'@'+Math.round(e.clientX)+','+Math.round(e.clientY)+'/'+Math.round(e.timeStamp)+(e.target.closest?.('.j')?.id||'-'))},true)")
    }

    @After fun cerrar() { js("localStorage.clear()"); app.finish(); inst.waitForIdleSync() }

    @Test fun abreSinInternetConSusLetras() {
        assertEquals("4", js("document.querySelectorAll('.ficha').length"))
        espera("[...document.fonts].some(f=>f.family.includes('Lilita')&&f.status==='loaded')")
        assertEquals("true", js("document.getElementById('grande').hidden"))
    }

    @Test fun dosDedosMuevenDosFantasmas() {
        js("document.getElementById('pensar-3').click();document.getElementById('jugar').click()")
        espera("JSON.parse(localStorage.getItem('espectro-partida')||'{}').fase==='pon'")
        SystemClock.sleep(600)
        // Varias veces seguidas y cambiando de lado: la falla de dos dedos era intermitente
        repeat(6) { vez -> arrastrarAmbos(if (vez % 2 == 0) .15f else .85f) }
    }

    private fun arrastrarAmbos(lado: Float) {
        val lugar = IntArray(2).also { app.web.getLocationOnScreen(it) }
        val n = js("(()=>{const d=devicePixelRatio,c=i=>{const r=document.getElementById('j'+i).getBoundingClientRect();return [(r.x+r.width/2)*d,(r.y+r.height/2)*d]},z=document.getElementById('zonas').getBoundingClientRect();return [...c(0),...c(1),z.width*d,(z.y+z.height/2)*d].join()})()")
            .trim('"').split(',').map { it.toFloat() }
        val desde = arrayOf(floatArrayOf(n[0], n[1]), floatArrayOf(n[2], n[3]))
        val hasta = arrayOf(floatArrayOf(n[4] * lado, n[5]), floatArrayOf(n[4] * (1 - lado), n[5]))
        val inicio = SystemClock.uptimeMillis()
        fun toque(accion: Int, dedos: Int, k: Float) {
            val p = Array(dedos) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }
            val c = Array(dedos) { i ->
                MotionEvent.PointerCoords().apply {
                    x = lugar[0] + desde[i][0] + (hasta[i][0] - desde[i][0]) * k
                    y = lugar[1] + desde[i][1] + (hasta[i][1] - desde[i][1]) * k
                    pressure = 1f; size = 1f
                }
            }
            val e = MotionEvent.obtain(inicio, SystemClock.uptimeMillis(), accion, dedos, p, c, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
            inst.uiAutomation.injectInputEvent(e, true); e.recycle()
        }
        val segundo = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        toque(MotionEvent.ACTION_DOWN, 1, 0f)
        toque(MotionEvent.ACTION_POINTER_DOWN or segundo, 2, 0f)
        for (k in 1..12) { toque(MotionEvent.ACTION_MOVE, 2, k / 12f); SystemClock.sleep(25) }
        repeat(8) { toque(MotionEvent.ACTION_MOVE, 2, 1f); SystemClock.sleep(25) }
        toque(MotionEvent.ACTION_POINTER_UP or segundo, 2, 1f)
        toque(MotionEvent.ACTION_UP, 1, 1f)
        val (izq, der) = if (lado < .5f) 0 to 1 else 1 to 0
        espera("(p=>p[$izq]&&p[$der]&&p[$izq].v<.35&&p[$der].v>.65)(JSON.parse(localStorage.getItem('espectro-partida')).pos)")
        SystemClock.sleep(500) // que terminen de acomodarse
    }

    @Test fun temaOscuroSeQuedaGuardado() {
        js("while(!document.getElementById('tema').textContent.includes('oscuro'))document.getElementById('tema').click()")
        assertEquals("\"rgb(25, 16, 39)\"", js("getComputedStyle(document.body).backgroundColor"))
        app.runOnUiThread { app.web.reload() }
        SystemClock.sleep(1000)
        espera("document.readyState==='complete'&&document.documentElement.dataset.tema==='oscuro'&&document.getElementById('tema').textContent.includes('oscuro')")
    }

    @Test fun atrasPreguntaAntesDeSalir() {
        js("document.getElementById('jugar').click()")
        espera("!document.getElementById('game').hidden")
        inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        espera("document.getElementById('dsalir').open")
        assertEquals(false, app.isFinishing)
    }
}

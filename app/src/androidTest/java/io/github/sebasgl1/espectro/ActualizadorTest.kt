package io.github.sebasgl1.espectro

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import kotlin.concurrent.thread

@RunWith(AndroidJUnit4::class)
class ActualizadorTest {
    private val archivos = mutableMapOf<String, ByteArray>()
    private val puerto = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val act = Actualizador(app, "http://127.0.0.1:${puerto.localPort}")

    init {
        thread(isDaemon = true) {
            while (!puerto.isClosed) runCatching {
                puerto.accept().use { s ->
                    val lee = s.getInputStream().bufferedReader()
                    val nombre = lee.readLine().split(' ')[1].trim('/')
                    while (lee.readLine().isNotEmpty()) Unit
                    val d = archivos[nombre]
                    s.getOutputStream().apply {
                        write("HTTP/1.1 ${if (d == null) "404 No" else "200 OK"}\r\nContent-Length: ${d?.size ?: 0}\r\nConnection: close\r\n\r\n".toByteArray())
                        d?.let { write(it) }; flush()
                    }
                }
            }
        }
    }

    @After fun cerrar() = puerto.close()

    private fun publica(codigo: Int, apk: ByteArray, sha: String = MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) }) {
        archivos["espectro.apk"] = apk
        archivos["version.json"] = """{"codigo":$codigo,"nombre":"9.9","tamano":${apk.size},"sha256":"$sha","notas":"Hola"}""".toByteArray()
    }

    @Test fun encuentraYDescarga() {
        val apk = ByteArray(40_000) { (it * 7).toByte() }
        publica(999, apk)
        val v = act.buscar()!!
        assertEquals("9.9", v.nombre)
        var ultimo = 0
        assertArrayEquals(apk, act.descargar(v) { ultimo = it }.readBytes())
        assertEquals(100, ultimo)
    }

    @Test fun siEstaAlDiaNoOfreceNada() { publica(1, ByteArray(10)); assertNull(act.buscar()) }

    @Test fun rechazaUnaDescargaDanada() {
        publica(999, ByteArray(500), "00")
        assertThrows(IOException::class.java) { act.descargar(act.buscar()!!) {} }
    }

    @Test fun avisaSiNoHayServidor() { assertThrows(IOException::class.java) { act.buscar() } }
}

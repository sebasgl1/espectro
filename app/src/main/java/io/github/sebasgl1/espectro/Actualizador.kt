package io.github.sebasgl1.espectro

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Lo que dice version.json, que se publica junto a cada APK. */
data class Version(val codigo: Long, val nombre: String, val tamano: Int, val sha256: String, val notas: String)

/**
 * Busca, descarga e instala la última versión publicada en GitHub. Es lo único de la app que usa internet,
 * y solo cuando alguien toca el botón. Android además rechaza cualquier APK firmada con otra llave.
 */
class Actualizador(private val ctx: Context, private val servidor: String = SERVIDOR) {
    @Suppress("DEPRECATION")
    private val paquete = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
    val nombreActual: String get() = paquete.versionName.orEmpty()

    @Suppress("DEPRECATION")
    private val codigoActual: Long get() = if (Build.VERSION.SDK_INT >= 28) paquete.longVersionCode else paquete.versionCode.toLong()

    /** La versión nueva, o null si ya está al día. */
    fun buscar(): Version? {
        val j = JSONObject(String(bajar("version.json", 100_000) {}))
        val v = Version(j.getLong("codigo"), j.getString("nombre"), j.getInt("tamano"), j.getString("sha256"), j.optString("notas"))
        return v.takeIf { it.codigo > codigoActual }
    }

    /** Descarga la APK y comprueba que llegó completa y sin cambios. [avance] va de 0 a 100. */
    fun descargar(v: Version, avance: (Int) -> Unit): File {
        if (v.tamano !in 1..MAXIMO) throw IOException("tamaño inválido")
        val datos = bajar("espectro.apk", v.tamano) { avance((it * 100L / v.tamano).toInt()) }
        val huella = MessageDigest.getInstance("SHA-256").digest(datos).joinToString("") { "%02x".format(it) }
        if (!huella.equals(v.sha256, ignoreCase = true)) throw IOException("la descarga llegó dañada")
        return File(ctx.cacheDir, "espectro.apk").apply { writeBytes(datos) }
    }

    private fun bajar(archivo: String, maximo: Int, avance: (Int) -> Unit): ByteArray {
        val c = URL("$servidor/$archivo").openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 20_000
            c.useCaches = false
            if (c.responseCode != 200) throw IOException("respuesta ${c.responseCode}")
            val sale = java.io.ByteArrayOutputStream()
            c.inputStream.use { entra ->
                val b = ByteArray(8192)
                while (true) {
                    val n = entra.read(b)
                    if (n < 0) break
                    sale.write(b, 0, n)
                    if (sale.size() > maximo) throw IOException("archivo más grande de lo esperado")
                    avance(sale.size())
                }
            }
            return sale.toByteArray()
        } finally {
            c.disconnect()
        }
    }

    /** Entrega la APK a Android, que pide la confirmación. [falla] recibe el motivo si no se instala (null si la persona canceló). */
    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    fun instalar(apk: File, confirmar: (Intent) -> Unit, falla: (String?) -> Unit) {
        val instalador = ctx.packageManager.packageInstaller
        val datos = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        datos.setAppPackageName(ctx.packageName)
        val id = instalador.createSession(datos)
        val accion = "${ctx.packageName}.INSTALACION.$id"
        val oye = object : BroadcastReceiver() {
            @Suppress("DEPRECATION")
            override fun onReceive(c: Context, i: Intent) {
                when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> { i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let(confirmar); return }
                    PackageInstaller.STATUS_SUCCESS -> {}
                    PackageInstaller.STATUS_FAILURE_ABORTED -> falla(null)
                    else -> falla(i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Android no la aceptó")
                }
                ctx.unregisterReceiver(this)
            }
        }
        if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(oye, IntentFilter(accion), Context.RECEIVER_NOT_EXPORTED)
        else ctx.registerReceiver(oye, IntentFilter(accion))
        val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0 // Android le agrega el resultado
        val aviso = PendingIntent.getBroadcast(ctx, id, Intent(accion).setPackage(ctx.packageName), PendingIntent.FLAG_UPDATE_CURRENT or mutable)
        instalador.openSession(id).use { s ->
            s.openWrite("espectro", 0, apk.length()).use { sale -> apk.inputStream().use { it.copyTo(sale) }; s.fsync(sale) }
            s.commit(aviso.intentSender)
        }
    }

    companion object {
        const val SERVIDOR = "https://github.com/sebasgl1/espectro/releases/latest/download"
        private const val MAXIMO = 50_000_000
    }
}

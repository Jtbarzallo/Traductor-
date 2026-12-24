package ec.jat.traductor

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.zip.ZipInputStream

/**
 * Lo que se guarda en el celular para trabajar sin internet. Se baja una sola vez y SOLO por WiFi:
 * la descarga queda amarrada a la red WiFi, así que si el WiFi se va, se corta; nunca pasa a datos móviles.
 */
object Modelos {
    enum class Paso { FALTA, BAJANDO, GUARDANDO, LISTO }
    const val TRADUCCION = "traduccion"
    private const val ORIGEN = "https://github.com/Jtbarzallo/Traductor-/releases/download/modelos-voz/"
    private const val ESPACIO = 350_000_000L        // lo que ocupa mientras descomprime, con holgura
    private const val INTENTOS = 6

    @Volatile var pasos: Map<String, Paso> = emptyMap(); private set
    @Volatile var porcentaje = 0; private set
    @Volatile var trabajando = false; private set
    @Volatile var problema: String? = null; private set

    fun paso(id: String) = pasos[id] ?: Paso.FALTA
    fun listo(id: String) = paso(id) == Paso.LISTO
    val completo get() = listo(TRADUCCION) && IDIOMAS.all { listo(it.codigo) }
    @Synchronized private fun poner(id: String, p: Paso) { pasos = pasos + (id to p) }

    fun carpeta(ctx: Context, i: Idioma) = File(ctx.noBackupFilesDir, i.archivo)

    /** La red WiFi, si hay. Todo lo que la app pide a internet sale por aquí. */
    fun red(ctx: Context): Network? {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        @Suppress("DEPRECATION")
        return cm.allNetworks.firstOrNull { n ->
            cm.getNetworkCapabilities(n)?.let { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) } == true
        }
    }
    fun hayWifi(ctx: Context) = red(ctx) != null

    /** Mira qué hay guardado de verdad. "fin" se llama en la pantalla. */
    fun revisar(ctx: Context, fin: () -> Unit) {
        if (trabajando) return fin()
        IDIOMAS.forEach { poner(it.codigo, if (carpeta(ctx, it).isDirectory) Paso.LISTO else Paso.FALTA) }
        RemoteModelManager.getInstance().isModelDownloaded(modeloEspanol()).addOnCompleteListener {
            if (!trabajando) poner(TRADUCCION, if (it.isSuccessful && it.result) Paso.LISTO else Paso.FALTA)
            fin()
        }
    }
    // el inglés es la base de ML Kit; el paquete que se baja es el de español
    private fun modeloEspanol() = TranslateRemoteModel.Builder(ES.codigo).build()

    fun bajar(c: Context) {
        val ctx = c.applicationContext
        synchronized(this) { if (trabajando) return; trabajando = true }
        problema = null
        Thread {
            try {
                if (ctx.noBackupFilesDir.usableSpace < ESPACIO) throw IOException("Falta espacio: libera unos 350 MB en el celular.")
                if (!listo(TRADUCCION)) bajarTraduccion(ctx)
                IDIOMAS.filter { !listo(it.codigo) }.forEach { bajarVoz(ctx, it) }
                Log.i(DIARIO, "MODELOS LISTOS")
            } catch (e: Exception) {
                Log.w(DIARIO, "bajar: $e")
                problema = if (hayWifi(ctx)) e.message ?: "La descarga falló." else "Se fue el WiFi. Al volver, toca Bajar: sigue desde donde quedó."
                pasos = pasos.mapValues { if (it.value == Paso.LISTO) Paso.LISTO else Paso.FALTA }
            } finally { trabajando = false }
        }.start()
    }

    private fun bajarTraduccion(ctx: Context) {
        poner(TRADUCCION, Paso.BAJANDO)
        val tarea = RemoteModelManager.getInstance().download(modeloEspanol(), DownloadConditions.Builder().requireWifi().build())
        val limite = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(10)
        while (true) try { Tasks.await(tarea, 3, TimeUnit.SECONDS); break }
        catch (e: TimeoutException) {
            if (red(ctx) == null) throw IOException("sin WiFi")
            if (System.currentTimeMillis() > limite) throw IOException("La traducción tarda demasiado en bajar. Prueba con otro WiFi.")
        } catch (e: ExecutionException) { throw IOException("No se pudo bajar la traducción. Prueba otra vez.", e) }
        poner(TRADUCCION, Paso.LISTO)
    }

    private fun bajarVoz(ctx: Context, i: Idioma) {
        poner(i.codigo, Paso.BAJANDO); porcentaje = 0
        val zip = File(ctx.noBackupFilesDir, i.archivo + ".zip.parte")
        for (intento in 1..INTENTOS) try { traer(ctx, i, zip); break }
        catch (e: IOException) {
            Log.w(DIARIO, "intento $intento: $e")
            if (intento == INTENTOS || red(ctx) == null) throw IOException("La descarga se cortó. Toca Bajar: sigue desde donde quedó.", e)
            Thread.sleep(3000)
        }
        poner(i.codigo, Paso.GUARDANDO)
        if (huella(zip) != i.sha256) { zip.delete(); throw IOException("El archivo llegó dañado. Toca Bajar otra vez.") }
        descomprimir(zip, carpeta(ctx, i)); zip.delete()
        poner(i.codigo, Paso.LISTO)
    }

    private fun traer(ctx: Context, i: Idioma, zip: File) {
        val red = red(ctx) ?: throw IOException("sin WiFi")
        var hay = zip.length()
        if (hay >= i.bytes) return                     // ya está entero: la huella dirá si está sano
        val c = red.openConnection(URL(ORIGEN + i.archivo + ".zip")) as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        if (hay > 0) c.setRequestProperty("Range", "bytes=$hay-")
        try {
            val sigue = c.responseCode == HttpURLConnection.HTTP_PARTIAL
            if (!sigue && c.responseCode != HttpURLConnection.HTTP_OK) throw IOException("respuesta ${c.responseCode}")
            if (sigue) Log.i(DIARIO, "sigue desde $hay") else hay = 0
            c.inputStream.use { e -> FileOutputStream(zip, sigue).use { s ->
                val b = ByteArray(65536)
                while (true) {
                    val n = e.read(b); if (n < 0) break
                    s.write(b, 0, n); hay += n; porcentaje = (hay * 100 / i.bytes).toInt().coerceAtMost(100)
                }
            } }
            if (hay < i.bytes) throw IOException("llegó incompleto: $hay")
        } finally { c.disconnect() }
    }

    private fun huella(f: File): String {
        val m = MessageDigest.getInstance("SHA-256"); val b = ByteArray(65536)
        f.inputStream().use { e -> while (true) { val n = e.read(b); if (n < 0) break; m.update(b, 0, n) } }
        return m.digest().joinToString("") { "%02x".format(it) }
    }

    /** Descomprime a un lado y solo al final le pone su nombre: nunca queda un modelo a medias. */
    private fun descomprimir(zip: File, destino: File) {
        val tmp = File(destino.path + ".tmp"); tmp.deleteRecursively()
        ZipInputStream(zip.inputStream().buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val f = File(tmp, e.name.substringAfter('/'))       // quita la carpeta de afuera
                if (!f.canonicalPath.startsWith(tmp.canonicalPath)) throw IOException("archivo no válido")
                if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { z.copyTo(it) } }
            }
        }
        destino.deleteRecursively()
        if (!tmp.renameTo(destino)) throw IOException("No se pudo guardar en el celular.")
    }
}
